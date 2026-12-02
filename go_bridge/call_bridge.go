package main

/*
#include <stdlib.h>
#include <stdbool.h>
#include "python/pythonptr.h"
*/
import "C"

import (
	"bytes"
	"context"
	"encoding/binary"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"net"
	"os"
	"path/filepath"
	"strings"
	"sync"
	"sync/atomic"
	"time"
	"unsafe"

	meowcaller "github.com/purpshell/meowcaller"
	"github.com/purpshell/meowcaller/rtp"
	"github.com/rs/zerolog"
	"go.mau.fi/whatsmeow"
)

type callClientEntry struct {
	mu    sync.Mutex
	mc    *meowcaller.Client
	calls map[string]*callHandle
}

type callHandle struct {
	uuid      string
	id        string
	call      *meowcaller.Call
	player    *meowcaller.Player
	mixer     *callAudioMixer
	direction string

	mu               sync.Mutex
	audioPath        string
	audioLoop        bool
	audioGen         uint64
	audioState       string // idle | playing | paused
	audioCancel      context.CancelFunc
	micCancel        context.CancelFunc
	micPort          int
	audioRec         meowcaller.AudioSink
	audioRecPath     string
	videoRec         meowcaller.VideoSink
	videoRecPath     string
	remoteAudioTx    *liveRemoteAudioStream
	remoteVideoTx    *liveRemoteVideoStream
	videoCancel      context.CancelFunc
	videoPath        string
	videoLoop        bool
	videoMediaActive bool
	cameraActive     bool
	cameraCancel     context.CancelFunc
	ended            bool
}

var (
	callCbMu    sync.RWMutex
	callEventCb C.ptr_to_python_function_string

	callMgrMu   sync.RWMutex
	callClients = make(map[string]*callClientEntry)
)

func emitCallEvent(uuid string, payload map[string]any) {
	if payload == nil {
		return
	}
	payload["uuid"] = uuid
	payload["ts"] = time.Now().Unix()

	b, err := json.Marshal(payload)
	if err != nil {
		return
	}

	callCbMu.RLock()
	cb := callEventCb
	callCbMu.RUnlock()
	if cb == nil {
		return
	}

	cUUID := C.CString(uuid)
	defer C.free(unsafe.Pointer(cUUID))
	cJSON := C.CString(string(b))
	defer C.free(unsafe.Pointer(cJSON))
	C.call_c_func_string(cb, cUUID, cJSON)
}

func callJSONOK(extra map[string]any) *C.char {
	out := map[string]any{"ok": true}
	for k, v := range extra {
		out[k] = v
	}
	b, _ := json.Marshal(out)
	return C.CString(string(b))
}

func callJSONErr(msg string) *C.char {
	b, _ := json.Marshal(map[string]any{"ok": false, "error": msg})
	return C.CString(string(b))
}

func phaseString(p meowcaller.CallPhase) string {
	switch p {
	case meowcaller.CallPhaseIdle:
		return "idle"
	case meowcaller.CallPhaseCalling:
		return "calling"
	case meowcaller.CallPhaseRinging:
		return "ringing"
	case meowcaller.CallPhaseConnecting:
		return "connecting"
	case meowcaller.CallPhaseActive:
		return "active"
	case meowcaller.CallPhaseEnded:
		return "ended"
	case meowcaller.CallPhaseWaitingRoom:
		return "waiting_room"
	default:
		return fmt.Sprintf("unknown_%d", int(p))
	}
}

type bridgeLogWriter struct {
	uuid string
}

func (w bridgeLogWriter) Write(p []byte) (int, error) {
	txt := strings.TrimSpace(string(p))
	if txt != "" {
		emitCallEvent(w.uuid, map[string]any{
			"event": "log",
			"msg":   txt,
		})
	}
	return len(p), nil
}

func initCallClient(uuid string, wa *whatsmeow.Client) {
	if wa == nil {
		return
	}
	logger := zerolog.New(zerolog.ConsoleWriter{
		Out:        bridgeLogWriter{uuid: uuid},
		NoColor:    true,
		TimeFormat: "15:04:05",
	}).Level(zerolog.InfoLevel)

	mc := meowcaller.NewClient(wa, meowcaller.WithLogger(logger))
	entry := &callClientEntry{
		mc:    mc,
		calls: make(map[string]*callHandle),
	}

	callMgrMu.Lock()
	callClients[uuid] = entry
	callMgrMu.Unlock()

	mc.OnIncomingCall(func(call *meowcaller.Call) {
		if call == nil {
			return
		}
		h := registerCallHandle(uuid, entry, call, "in")
		emitCallEvent(uuid, map[string]any{
			"event":     "incoming",
			"call_id":   call.ID(),
			"peer":      call.Peer().String(),
			"direction": "in",
			"is_video":  call.IsVideo(),
			"phase":     phaseString(call.State()),
		})
		_ = h
	})
}

func cleanupCallClient(uuid string) {
	callMgrMu.Lock()
	entry, ok := callClients[uuid]
	if ok {
		delete(callClients, uuid)
	}
	callMgrMu.Unlock()
	if !ok || entry == nil {
		return
	}
	entry.mu.Lock()
	handles := make([]*callHandle, 0, len(entry.calls))
	for _, h := range entry.calls {
		handles = append(handles, h)
	}
	entry.calls = make(map[string]*callHandle)
	entry.mu.Unlock()

	for _, h := range handles {
		h.cleanup("client_stopped")
		if h.call != nil && h.call.State() != meowcaller.CallPhaseEnded {
			_ = h.call.Hangup()
		}
	}
}

func registerCallHandle(uuid string, entry *callClientEntry, call *meowcaller.Call, direction string) *callHandle {
	player := meowcaller.NewPlayer()
	mixer := newCallAudioMixer()
	call.Subscribe(player)

	h := &callHandle{
		uuid:       uuid,
		id:         call.ID(),
		call:       call,
		player:     player,
		mixer:      mixer,
		direction:  direction,
		audioState: "idle",
	}
	player.Play(mixer)
	ensureMediaReceiversAttached(h)

	entry.mu.Lock()
	entry.calls[call.ID()] = h
	entry.mu.Unlock()

	call.OnReady(func() {
		emitCallEvent(uuid, map[string]any{
			"event":     "ready",
			"call_id":   call.ID(),
			"peer":      call.Peer().String(),
			"direction": direction,
			"is_video":  call.IsVideo(),
			"phase":     phaseString(call.State()),
		})
	})

	call.OnPeerAccept(func() {
		emitCallEvent(uuid, map[string]any{
			"event":     "peer_accept",
			"call_id":   call.ID(),
			"peer":      call.Peer().String(),
			"direction": direction,
			"is_video":  call.IsVideo(),
			"phase":     phaseString(call.State()),
		})
	})

	call.OnStateChange(func(phase meowcaller.CallPhase) {
		emitCallEvent(uuid, map[string]any{
			"event":     "state",
			"call_id":   call.ID(),
			"peer":      call.Peer().String(),
			"direction": direction,
			"is_video":  call.IsVideo(),
			"phase":     phaseString(phase),
		})
	})

	call.OnMuteState(func(muted bool) {
		emitCallEvent(uuid, map[string]any{
			"event":   "mute_state",
			"call_id": call.ID(),
			"muted":   muted,
		})
	})

	call.OnVideoState(func(vs meowcaller.VideoState) {
		emitCallEvent(uuid, map[string]any{
			"event":         "video_state",
			"call_id":       call.ID(),
			"peer":          call.Peer().String(),
			"video_active":  vs.Active,
			"video_upgrade": vs.Upgrade,
			"orientation":   vs.Orientation,
			"raw":           vs.Raw,
		})
	})

	call.OnEnd(func(reason string) {
		h.cleanup(reason)
		entry.mu.Lock()
		delete(entry.calls, call.ID())
		entry.mu.Unlock()

		emitCallEvent(uuid, map[string]any{
			"event":     "end",
			"call_id":   call.ID(),
			"peer":      call.Peer().String(),
			"direction": direction,
			"is_video":  call.IsVideo(),
			"reason":    reason,
			"phase":     "ended",
		})
	})

	return h
}

func (h *callHandle) cleanup(reason string) {
	h.mu.Lock()
	if h.ended {
		h.mu.Unlock()
		return
	}
	h.ended = true
	h.audioLoop = false
	h.audioGen++
	h.audioState = "idle"
	h.videoMediaActive = false
	h.cameraActive = false
	vCancel := h.videoCancel
	h.videoCancel = nil
	cCancel := h.cameraCancel
	h.cameraCancel = nil
	aCancel := h.audioCancel
	h.audioCancel = nil
	mCancel := h.micCancel
	h.micCancel = nil
	aRec := h.audioRec
	h.audioRec = nil
	vRec := h.videoRec
	h.videoRec = nil
	rAudio := h.remoteAudioTx
	h.remoteAudioTx = nil
	rVideo := h.remoteVideoTx
	h.remoteVideoTx = nil
	h.mu.Unlock()

	if cCancel != nil {
		cCancel()
	}
	if vCancel != nil {
		vCancel()
	}
	if aCancel != nil {
		aCancel()
	}
	if mCancel != nil {
		mCancel()
	}
	if h.mixer != nil {
		_ = h.mixer.Close()
	}
	if h.player != nil {
		h.player.OnFinish(nil)
		h.player.Stop()
	}
	if aRec != nil {
		_ = aRec.Close()
	}
	if vRec != nil {
		_ = vRec.Close()
	}
	if rAudio != nil {
		_ = rAudio.Close()
	}
	if rVideo != nil {
		_ = rVideo.Close()
	}
}

func getCallClient(uuid string) (*callClientEntry, error) {
	callMgrMu.RLock()
	entry := callClients[uuid]
	callMgrMu.RUnlock()
	if entry == nil || entry.mc == nil {
		return nil, errors.New("call engine not initialized for session")
	}
	return entry, nil
}

func getCallHandle(uuid, callID string) (*callClientEntry, *callHandle, error) {
	entry, err := getCallClient(uuid)
	if err != nil {
		return nil, nil, err
	}
	entry.mu.Lock()
	h := entry.calls[callID]
	entry.mu.Unlock()
	if h == nil || h.call == nil {
		return entry, nil, fmt.Errorf("active call not found: %s", callID)
	}
	return entry, h, nil
}

func openAudioSource(path string) (meowcaller.AudioSource, error) {
	// Inspect first 16 bytes for format detection before trusting extension
	f, err := os.Open(path)
	if err != nil {
		return nil, err
	}
	var hdr [16]byte
	n, _ := f.Read(hdr[:])
	_ = f.Close()
	magic := hdr[:n]
	ext := strings.ToLower(filepath.Ext(path))

	switch {
	case len(magic) >= 12 && bytes.Equal(magic[:4], []byte("RIFF")) && bytes.Equal(magic[8:12], []byte("WAVE")):
		return meowcaller.WAVFile(path)
	case len(magic) >= 4 && bytes.Equal(magic[:4], []byte("OggS")):
		return meowcaller.OpusFile(path)
	case len(magic) >= 3 && bytes.Equal(magic[:3], []byte("ID3")),
		len(magic) >= 2 && magic[0] == 0xFF && (magic[1]&0xE0) == 0xE0:
		return meowcaller.MP3File(path)
	case ext == ".wav":
		return meowcaller.WAVFile(path)
	case ext == ".ogg" || ext == ".opus":
		return meowcaller.OpusFile(path)
	default:
		if src, err := meowcaller.MP3File(path); err == nil {
			return src, nil
		}
		if src, err := meowcaller.WAVFile(path); err == nil {
			return src, nil
		}
		return meowcaller.OpusFile(path)
	}
}

const (
	livePCMFrameBytes = meowcaller.FrameSamples * 2 // 960 * 2 = 1920 bytes (60ms @ 16kHz mono s16le)
	livePCMBufferCap  = 150                         // 150 frames = 9.0s jitter buffer
	livePCMMinPrebuf  = 4                           // 4 frames = 240ms initial prebuffer
	livePCMMaxPrebuf  = 30                          // 30 frames = 1.8s max initial prebuffer

	liveVideoBufferCap  = 45              // 45 frames = 3.0s @ 15fps
	liveVideoMinPrebuf  = 4               // 4 frames default video prebuffer
	liveVideoMaxPrebuf  = 15              // 15 frames = 1.0s @ 15fps max prebuffer
	liveVideoMaxAUBytes = 4 * 1024 * 1024 // 4 MiB max single Annex-B AU
)

// livePCMSource reads raw 16kHz mono s16le PCM over a 127.0.0.1 loopback TCP socket
// into a bounded frame channel so network jitter never blocks meowcaller's 60ms RTP clock.
// TCP flow control naturally backpressures the upstream Java/FFmpeg decoder.
type livePCMSource struct {
	ln        net.Listener
	port      int
	prebuf    int
	frames    chan []float32
	stopCh    chan struct{}
	closedCh  chan struct{}
	closeOnce sync.Once
	started   atomic.Bool
	sawData   atomic.Bool

	mu   sync.Mutex
	conn net.Conn
}

func newLivePCMSource(prebufFrames int) (*livePCMSource, error) {
	ln, err := net.Listen("tcp", "127.0.0.1:0")
	if err != nil {
		return nil, err
	}
	tcpAddr, ok := ln.Addr().(*net.TCPAddr)
	if !ok {
		_ = ln.Close()
		return nil, errors.New("unexpected listener addr type")
	}
	if prebufFrames < 1 {
		prebufFrames = livePCMMinPrebuf
	} else if prebufFrames > livePCMMaxPrebuf {
		prebufFrames = livePCMMaxPrebuf
	}
	s := &livePCMSource{
		ln:       ln,
		port:     tcpAddr.Port,
		prebuf:   prebufFrames,
		frames:   make(chan []float32, livePCMBufferCap),
		stopCh:   make(chan struct{}),
		closedCh: make(chan struct{}),
	}
	go s.acceptAndPump()
	return s, nil
}

func (s *livePCMSource) acceptAndPump() {
	defer func() {
		close(s.frames)
		close(s.closedCh)
		_ = s.ln.Close()
	}()

	if tcpLn, ok := s.ln.(*net.TCPListener); ok {
		_ = tcpLn.SetDeadline(time.Now().Add(25 * time.Second))
	}
	conn, err := s.ln.Accept()
	if err != nil {
		return
	}
	_ = s.ln.Close()

	s.mu.Lock()
	select {
	case <-s.stopCh:
		s.mu.Unlock()
		_ = conn.Close()
		return
	default:
		s.conn = conn
	}
	s.mu.Unlock()
	defer func() {
		s.mu.Lock()
		if s.conn == conn {
			s.conn = nil
		}
		s.mu.Unlock()
		_ = conn.Close()
	}()

	// Bound kernel TCP receive window (~69 KiB) so backpressure engages smoothly around the 9s jitter buffer
	if tc, ok := conn.(*net.TCPConn); ok {
		_ = tc.SetReadBuffer(livePCMFrameBytes * 36)
	}

	raw := make([]byte, livePCMFrameBytes)
	for {
		n, rerr := io.ReadFull(conn, raw)
		if n > 0 {
			for i := n; i < livePCMFrameBytes; i++ {
				raw[i] = 0
			}
			frame := make([]float32, meowcaller.FrameSamples)
			for i := range frame {
				frame[i] = float32(int16(binary.LittleEndian.Uint16(raw[2*i:]))) / 32768.0
			}
			s.sawData.Store(true)
			select {
			case s.frames <- frame:
			case <-s.stopCh:
				return
			}
		}
		if rerr != nil {
			return
		}
	}
}

func (s *livePCMSource) ReadFrame() ([]float32, error) {
	select {
	case <-s.stopCh:
		return nil, io.EOF
	default:
	}

	if !s.started.Load() {
		streamClosed := false
		select {
		case <-s.closedCh:
			streamClosed = true
		default:
		}
		if len(s.frames) >= s.prebuf || streamClosed {
			s.started.Store(true)
		} else {
			return nil, nil
		}
	}

	select {
	case frame, ok := <-s.frames:
		if !ok {
			return nil, io.EOF
		}
		return frame, nil
	case <-s.stopCh:
		return nil, io.EOF
	default:
		// Momentary network underrun: emit silence cleanly without stalling VoIP loop
		return nil, nil
	}
}

func (s *livePCMSource) Close() error {
	s.closeOnce.Do(func() {
		close(s.stopCh)
		_ = s.ln.Close()
		s.mu.Lock()
		c := s.conn
		s.conn = nil
		s.mu.Unlock()
		if c != nil {
			_ = c.Close()
		}
	})
	return nil
}

// liveVideoSource reads length-prefixed ([4B big-endian len][Annex-B AU]) H.264 access units
// over a 127.0.0.1 loopback TCP socket into a bounded channel for live video calls.
type liveVideoSource struct {
	ln        net.Listener
	port      int
	prebuf    int
	aus       chan []byte
	stopCh    chan struct{}
	closedCh  chan struct{}
	closeOnce sync.Once
	started   atomic.Bool
	sawData   atomic.Bool

	mu   sync.Mutex
	conn net.Conn
}

func newLiveVideoSource(prebufFrames int) (*liveVideoSource, error) {
	ln, err := net.Listen("tcp", "127.0.0.1:0")
	if err != nil {
		return nil, err
	}
	tcpAddr, ok := ln.Addr().(*net.TCPAddr)
	if !ok {
		_ = ln.Close()
		return nil, errors.New("unexpected listener addr type")
	}
	if prebufFrames < 1 {
		prebufFrames = liveVideoMinPrebuf
	} else if prebufFrames > liveVideoMaxPrebuf {
		prebufFrames = liveVideoMaxPrebuf
	}
	s := &liveVideoSource{
		ln:       ln,
		port:     tcpAddr.Port,
		prebuf:   prebufFrames,
		aus:      make(chan []byte, liveVideoBufferCap),
		stopCh:   make(chan struct{}),
		closedCh: make(chan struct{}),
	}
	go s.acceptAndPump()
	return s, nil
}

func (s *liveVideoSource) acceptAndPump() {
	defer func() {
		close(s.aus)
		close(s.closedCh)
		_ = s.ln.Close()
	}()

	if tcpLn, ok := s.ln.(*net.TCPListener); ok {
		_ = tcpLn.SetDeadline(time.Now().Add(25 * time.Second))
	}
	conn, err := s.ln.Accept()
	if err != nil {
		return
	}
	_ = s.ln.Close()

	s.mu.Lock()
	select {
	case <-s.stopCh:
		s.mu.Unlock()
		_ = conn.Close()
		return
	default:
		s.conn = conn
	}
	s.mu.Unlock()
	defer func() {
		s.mu.Lock()
		if s.conn == conn {
			s.conn = nil
		}
		s.mu.Unlock()
		_ = conn.Close()
	}()

	if tc, ok := conn.(*net.TCPConn); ok {
		_ = tc.SetReadBuffer(512 * 1024)
	}

	var sps, pps []byte
	var sentFirst bool
	var lenBuf [4]byte

	for {
		if _, err := io.ReadFull(conn, lenBuf[:]); err != nil {
			return
		}
		n := binary.BigEndian.Uint32(lenBuf[:])
		if n == 0 || n > liveVideoMaxAUBytes {
			return
		}
		raw := make([]byte, n)
		if _, err := io.ReadFull(conn, raw); err != nil {
			return
		}
		au, ok := normalizeVideoAU(raw, &sps, &pps, &sentFirst)
		if !ok {
			continue
		}
		s.sawData.Store(true)
		select {
		case s.aus <- au:
		case <-s.stopCh:
			return
		}
	}
}

func (s *liveVideoSource) ReadAU(ctx context.Context) ([]byte, error) {
	select {
	case <-s.stopCh:
		return nil, io.EOF
	case <-ctx.Done():
		return nil, ctx.Err()
	default:
	}

	if !s.started.Load() {
		ticker := time.NewTicker(15 * time.Millisecond)
		defer ticker.Stop()
		for !s.started.Load() {
			if len(s.aus) >= s.prebuf {
				s.started.Store(true)
				break
			}
			select {
			case <-s.closedCh:
				s.started.Store(true)
			case <-s.stopCh:
				return nil, io.EOF
			case <-ctx.Done():
				return nil, ctx.Err()
			case <-ticker.C:
			}
		}
	}

	select {
	case au, ok := <-s.aus:
		if !ok {
			return nil, io.EOF
		}
		return au, nil
	case <-s.stopCh:
		return nil, io.EOF
	case <-ctx.Done():
		return nil, ctx.Err()
	}
}

func (s *liveVideoSource) Close() error {
	s.closeOnce.Do(func() {
		close(s.stopCh)
		_ = s.ln.Close()
		s.mu.Lock()
		c := s.conn
		s.conn = nil
		s.mu.Unlock()
		if c != nil {
			_ = c.Close()
		}
	})
	return nil
}

// --------------------------------------------------------------------------- Dual-Source Mixer & Remote Streamers

type callAudioMixer struct {
	mu           sync.Mutex
	mode         string // "mic" | "media" | "mix"
	micGain      float32
	mediaGain    float32
	micMuted     bool
	mediaPaused  bool
	micSrc       meowcaller.AudioSource
	mediaSrc     meowcaller.AudioSource
	mediaGen     uint64
	mediaFinish  func()
	closed       bool
}

func newCallAudioMixer() *callAudioMixer {
	return &callAudioMixer{
		mode:      "mic",
		micGain:   1.0,
		mediaGain: 1.0,
	}
}

func (m *callAudioMixer) Configure(mode string, micGainPct, mediaGainPct int, micMuted bool) {
	m.mu.Lock()
	defer m.mu.Unlock()
	switch strings.ToLower(strings.TrimSpace(mode)) {
	case "mic", "media", "mix":
		m.mode = strings.ToLower(strings.TrimSpace(mode))
	}
	if micGainPct >= 0 {
		if micGainPct > 150 {
			micGainPct = 150
		}
		m.micGain = float32(micGainPct) / 100.0
	}
	if mediaGainPct >= 0 {
		if mediaGainPct > 150 {
			mediaGainPct = 150
		}
		m.mediaGain = float32(mediaGainPct) / 100.0
	}
	m.micMuted = micMuted
}

func (m *callAudioMixer) SetMicSource(src meowcaller.AudioSource) {
	m.mu.Lock()
	old := m.micSrc
	m.micSrc = src
	m.mu.Unlock()
	if old != nil && old != src {
		_ = old.Close()
	}
}

func (m *callAudioMixer) SetMediaSource(src meowcaller.AudioSource, gen uint64, onFinish func()) {
	m.mu.Lock()
	old := m.mediaSrc
	m.mediaSrc = src
	m.mediaGen = gen
	m.mediaFinish = onFinish
	m.mediaPaused = false
	if src != nil && m.mode == "mic" {
		m.mode = "media"
	}
	m.mu.Unlock()
	if old != nil && old != src {
		_ = old.Close()
	}
}

func (m *callAudioMixer) SetMediaPaused(paused bool) {
	m.mu.Lock()
	m.mediaPaused = paused
	m.mu.Unlock()
}

func (m *callAudioMixer) ClearMedia() {
	m.mu.Lock()
	old := m.mediaSrc
	m.mediaSrc = nil
	m.mediaFinish = nil
	m.mediaPaused = false
	if m.mode == "media" {
		m.mode = "mic"
	}
	m.mu.Unlock()
	if old != nil {
		_ = old.Close()
	}
}

func (m *callAudioMixer) Snapshot() (mode string, micPct, mediaPct int, micMuted bool) {
	m.mu.Lock()
	defer m.mu.Unlock()
	return m.mode, int(m.micGain*100.0 + 0.5), int(m.mediaGain*100.0 + 0.5), m.micMuted
}

func (m *callAudioMixer) ReadFrame() ([]float32, error) {
	m.mu.Lock()
	if m.closed {
		m.mu.Unlock()
		return nil, io.EOF
	}
	mode := m.mode
	micGain := m.micGain
	mediaGain := m.mediaGain
	micMuted := m.micMuted
	mediaPaused := m.mediaPaused
	micSrc := m.micSrc
	mediaSrc := m.mediaSrc
	mediaGen := m.mediaGen
	mediaFinish := m.mediaFinish
	m.mu.Unlock()

	var micFrame []float32
	useMic := !micMuted && (mode == "mic" || mode == "mix") && micGain > 0.001
	if micSrc != nil {
		mf, merr := micSrc.ReadFrame()
		if merr == io.EOF {
			m.mu.Lock()
			if m.micSrc == micSrc {
				m.micSrc = nil
			}
			m.mu.Unlock()
			_ = micSrc.Close()
		} else if merr == nil && useMic && len(mf) > 0 {
			micFrame = mf
		}
	}

	var mediaFrame []float32
	useMedia := !mediaPaused && (mode == "media" || mode == "mix") && mediaGain > 0.001
	if mediaSrc != nil && useMedia {
		af, aerr := mediaSrc.ReadFrame()
		if aerr == nil && len(af) > 0 {
			mediaFrame = af
		} else if aerr != nil {
			if len(af) > 0 && aerr == io.EOF {
				mediaFrame = af
			}
			m.mu.Lock()
			var cb func()
			if m.mediaSrc == mediaSrc && m.mediaGen == mediaGen {
				m.mediaSrc = nil
				cb = mediaFinish
				m.mediaFinish = nil
				if m.mode == "media" {
					m.mode = "mic"
				}
			}
			m.mu.Unlock()
			_ = mediaSrc.Close()
			if cb != nil {
				go cb()
			}
		}
	}

	if micFrame == nil && mediaFrame == nil {
		return nil, nil
	}

	out := make([]float32, meowcaller.FrameSamples)
	for i := 0; i < meowcaller.FrameSamples; i++ {
		var s float32
		if micFrame != nil && i < len(micFrame) {
			s += micFrame[i] * micGain
		}
		if mediaFrame != nil && i < len(mediaFrame) {
			s += mediaFrame[i] * mediaGain
		}
		if s > 1.0 {
			s = 1.0
		} else if s < -1.0 {
			s = -1.0
		}
		out[i] = s
	}
	return out, nil
}

func (m *callAudioMixer) Close() error {
	m.mu.Lock()
	if m.closed {
		m.mu.Unlock()
		return nil
	}
	m.closed = true
	mic := m.micSrc
	m.micSrc = nil
	media := m.mediaSrc
	m.mediaSrc = nil
	m.mediaFinish = nil
	m.mu.Unlock()
	if mic != nil {
		_ = mic.Close()
	}
	if media != nil {
		_ = media.Close()
	}
	return nil
}

type liveRemoteAudioStream struct {
	ln        net.Listener
	port      int
	frames    chan []byte
	stopCh    chan struct{}
	closeOnce sync.Once
	mu        sync.Mutex
	conn      net.Conn
}

func newLiveRemoteAudioStream() (*liveRemoteAudioStream, error) {
	ln, err := net.Listen("tcp", "127.0.0.1:0")
	if err != nil {
		return nil, err
	}
	addr, ok := ln.Addr().(*net.TCPAddr)
	if !ok {
		_ = ln.Close()
		return nil, errors.New("unexpected listener addr")
	}
	s := &liveRemoteAudioStream{
		ln:     ln,
		port:   addr.Port,
		frames: make(chan []byte, 64),
		stopCh: make(chan struct{}),
	}
	go s.acceptLoop()
	return s, nil
}

func (s *liveRemoteAudioStream) acceptLoop() {
	for {
		conn, err := s.ln.Accept()
		if err != nil {
			return
		}
		s.mu.Lock()
		old := s.conn
		s.conn = conn
		s.mu.Unlock()
		if old != nil {
			_ = old.Close()
		}
		for {
			select {
			case <-s.stopCh:
				_ = conn.Close()
				return
			case pkt, ok := <-s.frames:
				if !ok {
					_ = conn.Close()
					return
				}
				if _, werr := conn.Write(pkt); werr != nil {
					_ = conn.Close()
					goto nextConn
				}
			}
		}
	nextConn:
	}
}

func (s *liveRemoteAudioStream) Push(frame []float32) {
	if len(frame) == 0 {
		return
	}
	buf := make([]byte, len(frame)*2)
	for i, sample := range frame {
		if sample > 1.0 {
			sample = 1.0
		} else if sample < -1.0 {
			sample = -1.0
		}
		v := int16(sample * 32767.0)
		binary.LittleEndian.PutUint16(buf[2*i:], uint16(v))
	}
	select {
	case <-s.stopCh:
		return
	default:
	}
	select {
	case s.frames <- buf:
	default:
		// Drop oldest frame under extreme stall so audio latency stays low
		select {
		case <-s.frames:
		default:
		}
		select {
		case s.frames <- buf:
		default:
		}
	}
}

func (s *liveRemoteAudioStream) Close() error {
	s.closeOnce.Do(func() {
		close(s.stopCh)
		_ = s.ln.Close()
		s.mu.Lock()
		c := s.conn
		s.conn = nil
		s.mu.Unlock()
		if c != nil {
			_ = c.Close()
		}
	})
	return nil
}

type liveRemoteVideoStream struct {
	ln        net.Listener
	port      int
	aus       chan []byte
	stopCh    chan struct{}
	closeOnce sync.Once
	mu        sync.Mutex
	conn      net.Conn
}

func newLiveRemoteVideoStream() (*liveRemoteVideoStream, error) {
	ln, err := net.Listen("tcp", "127.0.0.1:0")
	if err != nil {
		return nil, err
	}
	addr, ok := ln.Addr().(*net.TCPAddr)
	if !ok {
		_ = ln.Close()
		return nil, errors.New("unexpected listener addr")
	}
	s := &liveRemoteVideoStream{
		ln:     ln,
		port:   addr.Port,
		aus:    make(chan []byte, 32),
		stopCh: make(chan struct{}),
	}
	go s.acceptLoop()
	return s, nil
}

func (s *liveRemoteVideoStream) acceptLoop() {
	var hdr [4]byte
	for {
		conn, err := s.ln.Accept()
		if err != nil {
			return
		}
		s.mu.Lock()
		old := s.conn
		s.conn = conn
		s.mu.Unlock()
		if old != nil {
			_ = old.Close()
		}
		for {
			select {
			case <-s.stopCh:
				_ = conn.Close()
				return
			case au, ok := <-s.aus:
				if !ok {
					_ = conn.Close()
					return
				}
				binary.BigEndian.PutUint32(hdr[:], uint32(len(au)))
				if _, werr := conn.Write(hdr[:]); werr != nil {
					_ = conn.Close()
					goto nextVConn
				}
				if _, werr := conn.Write(au); werr != nil {
					_ = conn.Close()
					goto nextVConn
				}
			}
		}
	nextVConn:
	}
}

func (s *liveRemoteVideoStream) Push(au []byte) {
	if len(au) == 0 {
		return
	}
	cp := append([]byte(nil), au...)
	select {
	case <-s.stopCh:
		return
	default:
	}
	select {
	case s.aus <- cp:
	default:
		select {
		case <-s.aus:
		default:
		}
		select {
		case s.aus <- cp:
		default:
		}
	}
}

func (s *liveRemoteVideoStream) Close() error {
	s.closeOnce.Do(func() {
		close(s.stopCh)
		_ = s.ln.Close()
		s.mu.Lock()
		c := s.conn
		s.conn = nil
		s.mu.Unlock()
		if c != nil {
			_ = c.Close()
		}
	})
	return nil
}

func ensureMediaReceiversAttached(h *callHandle) {
	h.call.Receive(meowcaller.SinkFunc(func(frame []float32) {
		h.mu.Lock()
		aRec := h.audioRec
		rAudio := h.remoteAudioTx
		h.mu.Unlock()
		if rAudio != nil {
			rAudio.Push(frame)
		}
		if aRec != nil {
			_ = aRec.WriteFrame(frame)
		}
	}))
	h.call.ReceiveVideo(meowcaller.VideoSinkFunc(func(au []byte) {
		h.mu.Lock()
		vRec := h.videoRec
		rVideo := h.remoteVideoTx
		h.mu.Unlock()
		if rVideo != nil {
			rVideo.Push(au)
		}
		if vRec != nil {
			_ = vRec.WriteVideo(au)
		}
	}))
}

func ensureH264Params(au [][]byte, sps, pps []byte) [][]byte {
	if sps == nil && pps == nil {
		return au
	}
	var hasSPS, hasPPS bool
	for _, n := range au {
		if len(n) == 0 {
			continue
		}
		switch n[0] & 0x1F {
		case 7:
			hasSPS = true
		case 8:
			hasPPS = true
		}
	}
	var prefix [][]byte
	if !hasSPS && sps != nil {
		prefix = append(prefix, sps)
	}
	if !hasPPS && pps != nil {
		prefix = append(prefix, pps)
	}
	if len(prefix) == 0 {
		return au
	}
	return append(prefix, au...)
}

func joinAnnexBNALUs(items [][]byte) []byte {
	var buf bytes.Buffer
	for _, n := range items {
		buf.Write([]byte{0x00, 0x00, 0x00, 0x01})
		buf.Write(n)
	}
	return buf.Bytes()
}

func normalizeVideoAU(raw []byte, sps, pps *[]byte, sentFirst *bool) ([]byte, bool) {
	nalus := rtp.SplitAnnexB(raw)
	if len(nalus) == 0 {
		return nil, false
	}
	var hasIDR, hasVCL bool
	filtered := make([][]byte, 0, len(nalus))
	for _, n := range nalus {
		if len(n) == 0 {
			continue
		}
		naluType := n[0] & 0x1F
		switch naluType {
		case 7:
			*sps = append([]byte(nil), n...)
		case 8:
			*pps = append([]byte(nil), n...)
		case 5:
			hasIDR = true
			hasVCL = true
		case 1, 2, 3, 4:
			hasVCL = true
		}
		filtered = append(filtered, n)
	}
	if !hasVCL {
		return nil, false
	}
	if hasIDR || (sentFirst != nil && !*sentFirst) {
		filtered = ensureH264Params(filtered, *sps, *pps)
	}
	if sentFirst != nil {
		*sentFirst = true
	}
	return joinAnnexBNALUs(filtered), true
}

func loadH264AccessUnits(h264Path string) ([][]byte, error) {
	raw, err := os.ReadFile(h264Path)
	if err != nil {
		return nil, err
	}
	nalus := rtp.SplitAnnexB(raw)
	if len(nalus) == 0 {
		return nil, fmt.Errorf("no H.264 NAL units found in %s", h264Path)
	}

	var sps, pps []byte
	var aus [][]byte
	var pending [][]byte

	for _, n := range nalus {
		if len(n) == 0 {
			continue
		}
		naluType := n[0] & 0x1F
		switch naluType {
		case 7:
			sps = append([]byte(nil), n...)
		case 8:
			pps = append([]byte(nil), n...)
		}
		pending = append(pending, n)
		if naluType == 1 || naluType == 5 {
			if naluType == 5 {
				pending = ensureH264Params(pending, sps, pps)
			}
			aus = append(aus, joinAnnexBNALUs(pending))
			pending = nil
		}
	}
	if len(pending) > 0 {
		aus = append(aus, joinAnnexBNALUs(pending))
	}
	if len(aus) == 0 {
		return nil, fmt.Errorf("no H.264 access units built from %s", h264Path)
	}
	return aus, nil
}

// --------------------------------------------------------------------------- Exported C FFI Functions

//export CallRegisterCallback
func CallRegisterCallback(cb C.ptr_to_python_function_string) *C.char {
	callCbMu.Lock()
	callEventCb = cb
	callCbMu.Unlock()
	return callJSONOK(nil)
}

//export CallPlace
func CallPlace(id *C.char, target *C.char, isVideo C.int) *C.char {
	uuid := C.GoString(id)
	tgt := strings.TrimSpace(C.GoString(target))
	if tgt == "" {
		return callJSONErr("target number/JID required")
	}
	entry, err := getCallClient(uuid)
	if err != nil {
		return callJSONErr(err.Error())
	}

	ctx, cancel := context.WithTimeout(context.Background(), 25*time.Second)
	defer cancel()

	call, err := entry.mc.CallWithOptions(ctx, tgt, meowcaller.CallOptions{Video: isVideo != 0})
	if err != nil {
		return callJSONErr(err.Error())
	}
	registerCallHandle(uuid, entry, call, "out")
	return callJSONOK(map[string]any{
		"call_id":  call.ID(),
		"peer":     call.Peer().String(),
		"is_video": isVideo != 0,
		"phase":    phaseString(call.State()),
	})
}

//export CallAnswer
func CallAnswer(id *C.char, callID *C.char) *C.char {
	_, h, err := getCallHandle(C.GoString(id), C.GoString(callID))
	if err != nil {
		return callJSONErr(err.Error())
	}
	if err := h.call.Answer(); err != nil {
		return callJSONErr(err.Error())
	}
	return callJSONOK(map[string]any{"call_id": h.id, "phase": phaseString(h.call.State())})
}

//export CallDecline
func CallDecline(id *C.char, callID *C.char) *C.char {
	_, h, err := getCallHandle(C.GoString(id), C.GoString(callID))
	if err != nil {
		return callJSONErr(err.Error())
	}
	if err := h.call.Reject(); err != nil {
		return callJSONErr(err.Error())
	}
	return callJSONOK(map[string]any{"call_id": h.id})
}

//export CallHangup
func CallHangup(id *C.char, callID *C.char) *C.char {
	_, h, err := getCallHandle(C.GoString(id), C.GoString(callID))
	if err != nil {
		return callJSONErr(err.Error())
	}
	if err := h.call.Hangup(); err != nil {
		return callJSONErr(err.Error())
	}
	return callJSONOK(map[string]any{"call_id": h.id})
}

//export CallPlayAudio
func CallPlayAudio(id *C.char, callID *C.char, path *C.char, loop C.int) *C.char {
	uuid := C.GoString(id)
	cid := C.GoString(callID)
	filePath := strings.TrimSpace(C.GoString(path))
	if filePath == "" {
		return callJSONErr("audio file path required")
	}

	_, h, err := getCallHandle(uuid, cid)
	if err != nil {
		return callJSONErr(err.Error())
	}
	src, err := openAudioSource(filePath)
	if err != nil {
		return callJSONErr(fmt.Sprintf("decode audio failed: %v", err))
	}

	h.mu.Lock()
	if h.ended {
		h.mu.Unlock()
		_ = src.Close()
		return callJSONErr("call already ended")
	}
	oldACancel := h.audioCancel
	var oldVCancel context.CancelFunc
	if h.videoMediaActive {
		oldVCancel = h.videoCancel
		h.videoCancel = nil
		h.videoMediaActive = false
		h.videoPath = ""
		h.videoLoop = false
	}
	h.audioCancel = nil
	h.audioGen++
	myGen := h.audioGen
	h.audioPath = filePath
	h.audioLoop = loop != 0
	h.audioState = "playing"
	h.mu.Unlock()
	if oldVCancel != nil {
		oldVCancel()
	}
	if oldACancel != nil {
		oldACancel()
	}

	var attachFinish func(gen uint64)
	attachFinish = func(gen uint64) {
		onDone := func() {
			go func() {
				h.mu.Lock()
				stillMine := !h.ended && h.audioGen == gen
				shouldLoop := stillMine && h.audioLoop
				curPath := h.audioPath
				if stillMine && !shouldLoop {
					h.audioState = "idle"
				}
				h.mu.Unlock()

				if !stillMine {
					return
				}
				if shouldLoop {
					nextSrc, openErr := openAudioSource(curPath)
					if openErr == nil {
						h.mu.Lock()
						valid := !h.ended && h.audioGen == gen && h.audioLoop
						h.mu.Unlock()
						if valid {
							attachFinish(gen)
							h.mixer.SetMediaSource(nextSrc, gen, func() { attachFinish(gen) })
							return
						}
						_ = nextSrc.Close()
					}
					emitCallEvent(uuid, map[string]any{
						"event":   "audio_error",
						"call_id": cid,
						"path":    curPath,
						"error":   fmt.Sprintf("%v", openErr),
					})
					return
				}
				emitCallEvent(uuid, map[string]any{
					"event":   "audio_finish",
					"call_id": cid,
					"path":    curPath,
				})
			}()
		}
		h.mixer.SetMediaSource(src, gen, onDone)
	}

	// Keep helper self-contained for loop recursion
	var onFileEnd func()
	onFileEnd = func() {
		go func() {
			h.mu.Lock()
			stillMine := !h.ended && h.audioGen == myGen
			shouldLoop := stillMine && h.audioLoop
			curPath := h.audioPath
			if stillMine && !shouldLoop {
				h.audioState = "idle"
			}
			h.mu.Unlock()
			if !stillMine {
				return
			}
			if shouldLoop {
				nextSrc, openErr := openAudioSource(curPath)
				if openErr == nil {
					h.mu.Lock()
					valid := !h.ended && h.audioGen == myGen && h.audioLoop
					h.mu.Unlock()
					if valid {
						h.mixer.SetMediaSource(nextSrc, myGen, onFileEnd)
						return
					}
					_ = nextSrc.Close()
				}
				emitCallEvent(uuid, map[string]any{
					"event":   "audio_error",
					"call_id": cid,
					"path":    curPath,
					"error":   fmt.Sprintf("%v", openErr),
				})
				return
			}
			emitCallEvent(uuid, map[string]any{
				"event":   "audio_finish",
				"call_id": cid,
				"path":    curPath,
			})
		}()
	}
	_ = attachFinish
	h.mixer.SetMediaSource(src, myGen, onFileEnd)

	return callJSONOK(map[string]any{
		"call_id": cid,
		"path":    filePath,
		"loop":    loop != 0,
	})
}

//export CallPlayPCMStream
func CallPlayPCMStream(id *C.char, callID *C.char, label *C.char, prebufFrames C.int) *C.char {
	uuid := C.GoString(id)
	cid := C.GoString(callID)
	lbl := ""
	if label != nil {
		lbl = strings.TrimSpace(C.GoString(label))
	}
	if lbl == "" {
		lbl = "Live Audio Stream"
	}

	_, h, err := getCallHandle(uuid, cid)
	if err != nil {
		return callJSONErr(err.Error())
	}

	src, err := newLivePCMSource(int(prebufFrames))
	if err != nil {
		return callJSONErr(fmt.Sprintf("failed starting PCM stream socket: %v", err))
	}

	h.mu.Lock()
	if h.ended {
		h.mu.Unlock()
		_ = src.Close()
		return callJSONErr("call already ended")
	}
	oldACancel := h.audioCancel
	var oldVCancel context.CancelFunc
	if h.videoMediaActive {
		oldVCancel = h.videoCancel
		h.videoCancel = nil
		h.videoMediaActive = false
		h.videoPath = ""
		h.videoLoop = false
	}
	h.audioCancel = func() { _ = src.Close() }
	h.audioGen++
	myGen := h.audioGen
	h.audioPath = lbl
	h.audioLoop = false
	h.audioState = "playing"
	h.mu.Unlock()
	if oldVCancel != nil {
		oldVCancel()
	}
	if oldACancel != nil {
		oldACancel()
	}

	h.mixer.SetMediaSource(src, myGen, func() {
		go func() {
			_ = src.Close()
			h.mu.Lock()
			stillMine := !h.ended && h.audioGen == myGen
			if stillMine {
				h.audioState = "idle"
			}
			h.mu.Unlock()
			if !stillMine {
				return
			}
			if !src.sawData.Load() {
				emitCallEvent(uuid, map[string]any{
					"event":   "audio_error",
					"call_id": cid,
					"path":    lbl,
					"error":   "PCM stream closed before receiving any audio frames",
				})
				return
			}
			emitCallEvent(uuid, map[string]any{
				"event":   "audio_finish",
				"call_id": cid,
				"path":    lbl,
			})
		}()
	})

	return callJSONOK(map[string]any{
		"call_id": cid,
		"port":    src.port,
		"label":   lbl,
		"gen":     myGen,
	})
}

//export CallPauseAudio
func CallPauseAudio(id *C.char, callID *C.char) *C.char {
	_, h, err := getCallHandle(C.GoString(id), C.GoString(callID))
	if err != nil {
		return callJSONErr(err.Error())
	}
	h.mu.Lock()
	h.audioState = "paused"
	h.mu.Unlock()
	h.mixer.SetMediaPaused(true)
	return callJSONOK(map[string]any{"call_id": h.id, "audio_state": "paused"})
}

//export CallResumeAudio
func CallResumeAudio(id *C.char, callID *C.char) *C.char {
	_, h, err := getCallHandle(C.GoString(id), C.GoString(callID))
	if err != nil {
		return callJSONErr(err.Error())
	}
	h.mu.Lock()
	h.audioState = "playing"
	h.mu.Unlock()
	h.mixer.SetMediaPaused(false)
	return callJSONOK(map[string]any{"call_id": h.id, "audio_state": "playing"})
}

//export CallStopAudio
func CallStopAudio(id *C.char, callID *C.char) *C.char {
	_, h, err := getCallHandle(C.GoString(id), C.GoString(callID))
	if err != nil {
		return callJSONErr(err.Error())
	}
	h.mu.Lock()
	aCancel := h.audioCancel
	h.audioCancel = nil
	var vCancel context.CancelFunc
	if h.videoMediaActive {
		vCancel = h.videoCancel
		h.videoCancel = nil
		h.videoMediaActive = false
		h.videoPath = ""
		h.videoLoop = false
	}
	h.audioLoop = false
	h.audioGen++
	h.audioState = "idle"
	h.audioPath = ""
	h.mu.Unlock()
	if vCancel != nil {
		vCancel()
	}
	if aCancel != nil {
		aCancel()
	}
	h.mixer.ClearMedia()
	return callJSONOK(map[string]any{"call_id": h.id, "audio_state": "idle"})
}

//export CallPlayVideo
func CallPlayVideo(id *C.char, callID *C.char, h264Path *C.char, fps C.int, loop C.int) *C.char {
	return CallPlayAV(id, callID, h264Path, nil, fps, loop)
}

//export CallPlayAV
func CallPlayAV(id *C.char, callID *C.char, h264Path *C.char, audioPath *C.char, fps C.int, loop C.int) *C.char {
	uuid := C.GoString(id)
	cid := C.GoString(callID)
	vPath := strings.TrimSpace(C.GoString(h264Path))
	aPath := ""
	if audioPath != nil {
		aPath = strings.TrimSpace(C.GoString(audioPath))
	}
	if vPath == "" {
		return callJSONErr("H.264 file path required")
	}
	fpsInt := int(fps)
	if fpsInt <= 0 || fpsInt > 60 {
		fpsInt = 15
	}

	_, h, err := getCallHandle(uuid, cid)
	if err != nil {
		return callJSONErr(err.Error())
	}
	aus, err := loadH264AccessUnits(vPath)
	if err != nil {
		return callJSONErr(err.Error())
	}

	var firstAudioSrc meowcaller.AudioSource
	if aPath != "" {
		firstAudioSrc, err = openAudioSource(aPath)
		if err != nil {
			emitCallEvent(uuid, map[string]any{
				"event":   "audio_error",
				"call_id": cid,
				"path":    aPath,
				"error":   fmt.Sprintf("video audio decode failed: %v", err),
			})
			aPath = ""
		}
	}

	ctx, cancel := context.WithCancel(context.Background())

	h.mu.Lock()
	if h.ended {
		h.mu.Unlock()
		cancel()
		if firstAudioSrc != nil {
			_ = firstAudioSrc.Close()
		}
		return callJSONErr("call already ended")
	}
	oldCancel := h.videoCancel
	oldCamCancel := h.cameraCancel
	h.cameraCancel = nil
	h.cameraActive = false
	h.videoCancel = cancel
	h.videoPath = vPath
	h.videoLoop = loop != 0
	h.videoMediaActive = true
	var oldACancel context.CancelFunc
	var myAudioGen uint64
	if firstAudioSrc != nil {
		oldACancel = h.audioCancel
		h.audioCancel = nil
		h.audioGen++
		myAudioGen = h.audioGen
		h.audioPath = aPath
		h.audioLoop = loop != 0
		h.audioState = "playing"
	}
	h.mu.Unlock()

	if oldCamCancel != nil {
		oldCamCancel()
	}
	if oldCancel != nil {
		oldCancel()
	}
	if oldACancel != nil {
		oldACancel()
	}

	frameDur := time.Second / time.Duration(fpsInt)
	shouldLoop := loop != 0

	var onAVAudioEnd func()
	onAVAudioEnd = func() {
		go func() {
			h.mu.Lock()
			stillMine := !h.ended && h.audioGen == myAudioGen
			wantLoop := stillMine && h.audioLoop
			curA := h.audioPath
			if stillMine && !wantLoop {
				h.audioState = "idle"
			}
			h.mu.Unlock()
			if !stillMine || !wantLoop || curA == "" {
				return
			}
			if nxt, oerr := openAudioSource(curA); oerr == nil {
				h.mu.Lock()
				ok := !h.ended && h.audioGen == myAudioGen && h.audioLoop
				h.mu.Unlock()
				if ok {
					h.mixer.SetMediaSource(nxt, myAudioGen, onAVAudioEnd)
					return
				}
				_ = nxt.Close()
			}
		}()
	}

	go func() {
		defer func() {
			h.mu.Lock()
			h.videoMediaActive = false
			h.mu.Unlock()
			cancel()
		}()
		// Poll every 10ms until call becomes Active so video and audio start locked to t0
		for i := 0; i < 1500; i++ {
			if ctx.Err() != nil {
				if firstAudioSrc != nil {
					_ = firstAudioSrc.Close()
				}
				return
			}
			st := h.call.State()
			if st == meowcaller.CallPhaseActive {
				break
			}
			if st == meowcaller.CallPhaseEnded {
				if firstAudioSrc != nil {
					_ = firstAudioSrc.Close()
				}
				return
			}
			time.Sleep(10 * time.Millisecond)
		}

		// Launch synchronized audio & video right when Active begins
		if firstAudioSrc != nil {
			h.mu.Lock()
			valid := !h.ended && h.audioGen == myAudioGen
			h.mu.Unlock()
			if valid {
				h.mixer.SetMediaSource(firstAudioSrc, myAudioGen, onAVAudioEnd)
			} else {
				_ = firstAudioSrc.Close()
			}
		}

		startTime := time.Now()
		var sentCount int64

		for {
			for idx, au := range aus {
				if ctx.Err() != nil || h.call.State() == meowcaller.CallPhaseEnded {
					return
				}
				if err := h.call.SendVideoWithDuration(au, frameDur); err != nil {
					if idx == 0 {
						emitCallEvent(uuid, map[string]any{
							"event":   "video_error",
							"call_id": cid,
							"error":   err.Error(),
						})
					}
					if h.call.State() == meowcaller.CallPhaseEnded {
						return
					}
				}
				sentCount++
				targetAt := startTime.Add(time.Duration(sentCount) * frameDur)
				if waitDur := time.Until(targetAt); waitDur > 0 {
					select {
					case <-ctx.Done():
						return
					case <-time.After(waitDur):
					}
				} else if waitDur < -500*time.Millisecond {
					// Reset baseline clock if relay stalled so we don't fast-forward burst frames
					startTime = time.Now()
					sentCount = 0
				}
			}
			if !shouldLoop {
				emitCallEvent(uuid, map[string]any{
					"event":   "video_finish",
					"call_id": cid,
					"path":    vPath,
				})
				return
			}
		}
	}()

	return callJSONOK(map[string]any{
		"call_id":    cid,
		"path":       vPath,
		"audio_path": aPath,
		"frames":     len(aus),
		"fps":        fpsInt,
		"loop":       shouldLoop,
	})
}

//export CallPlayAVStream
func CallPlayAVStream(id *C.char, callID *C.char, label *C.char, fps C.int, prebufFrames C.int) *C.char {
	uuid := C.GoString(id)
	cid := C.GoString(callID)
	lbl := ""
	if label != nil {
		lbl = strings.TrimSpace(C.GoString(label))
	}
	if lbl == "" {
		lbl = "Live Video Stream"
	}

	fpsInt := int(fps)
	if fpsInt <= 0 || fpsInt > 30 {
		fpsInt = 15
	}
	prebufV := int(prebufFrames)
	if prebufV < 1 {
		prebufV = liveVideoMinPrebuf
	} else if prebufV > liveVideoMaxPrebuf {
		prebufV = liveVideoMaxPrebuf
	}

	_, h, err := getCallHandle(uuid, cid)
	if err != nil {
		return callJSONErr(err.Error())
	}

	aSrc, err := newLivePCMSource(int(prebufFrames))
	if err != nil {
		return callJSONErr(fmt.Sprintf("failed starting AV audio stream socket: %v", err))
	}
	vSrc, err := newLiveVideoSource(prebufV)
	if err != nil {
		_ = aSrc.Close()
		return callJSONErr(fmt.Sprintf("failed starting AV video stream socket: %v", err))
	}

	rawCtx, rawCancel := context.WithCancel(context.Background())
	var closeOnce sync.Once
	cancel := func() {
		closeOnce.Do(func() {
			rawCancel()
			_ = aSrc.Close()
			_ = vSrc.Close()
		})
	}

	h.mu.Lock()
	if h.ended {
		h.mu.Unlock()
		cancel()
		return callJSONErr("call already ended")
	}
	oldVCancel := h.videoCancel
	oldCamCancel := h.cameraCancel
	oldACancel := h.audioCancel
	h.cameraCancel = nil
	h.cameraActive = false
	h.videoCancel = cancel
	h.audioCancel = cancel
	h.videoMediaActive = true
	h.videoPath = lbl
	h.videoLoop = false
	h.audioGen++
	myGen := h.audioGen
	h.audioPath = lbl
	h.audioLoop = false
	h.audioState = "playing"
	h.mu.Unlock()

	if oldCamCancel != nil {
		oldCamCancel()
	}
	if oldVCancel != nil {
		oldVCancel()
	}
	if oldACancel != nil {
		oldACancel()
	}

	frameDur := time.Second / time.Duration(fpsInt)

	go func() {
		defer func() {
			h.mu.Lock()
			h.videoMediaActive = false
			h.mu.Unlock()
			cancel()
		}()
		for i := 0; i < 1500; i++ {
			if rawCtx.Err() != nil {
				return
			}
			st := h.call.State()
			if st == meowcaller.CallPhaseActive {
				break
			}
			if st == meowcaller.CallPhaseEnded {
				return
			}
			time.Sleep(10 * time.Millisecond)
		}
		if rawCtx.Err() != nil || h.call.State() != meowcaller.CallPhaseActive {
			return
		}

		h.mu.Lock()
		valid := !h.ended && h.audioGen == myGen
		h.mu.Unlock()
		if !valid {
			return
		}

		h.mixer.SetMediaSource(aSrc, myGen, func() {
			go func() {
				defer cancel()
				h.mu.Lock()
				stillMine := !h.ended && h.audioGen == myGen
				if stillMine {
					h.audioState = "idle"
				}
				h.mu.Unlock()
				if !stillMine {
					return
				}
				if !aSrc.sawData.Load() {
					emitCallEvent(uuid, map[string]any{
						"event":   "audio_error",
						"call_id": cid,
						"path":    lbl,
						"error":   "AV audio stream closed before receiving any PCM frames",
					})
					return
				}
				emitCallEvent(uuid, map[string]any{
					"event":   "audio_finish",
					"call_id": cid,
					"path":    lbl,
				})
			}()
		})

		var startTime time.Time
		var sentCount int64
		firstFrame := true

		for {
			au, err := vSrc.ReadAU(rawCtx)
			if err != nil {
				if err == io.EOF && rawCtx.Err() == nil && h.call.State() != meowcaller.CallPhaseEnded {
					emitCallEvent(uuid, map[string]any{
						"event":   "video_finish",
						"call_id": cid,
						"path":    lbl,
					})
					if aSrc.sawData.Load() {
						select {
						case <-rawCtx.Done():
						case <-time.After(10 * time.Second):
						}
					}
				}
				return
			}
			if rawCtx.Err() != nil || h.call.State() == meowcaller.CallPhaseEnded {
				return
			}
			if sentCount == 0 {
				startTime = time.Now()
			}
			if err := h.call.SendVideoWithDuration(au, frameDur); err != nil {
				if firstFrame {
					emitCallEvent(uuid, map[string]any{
						"event":   "video_error",
						"call_id": cid,
						"error":   err.Error(),
					})
				}
				if h.call.State() == meowcaller.CallPhaseEnded {
					return
				}
			}
			firstFrame = false
			sentCount++
			targetAt := startTime.Add(time.Duration(sentCount) * frameDur)
			if waitDur := time.Until(targetAt); waitDur > 0 {
				select {
				case <-rawCtx.Done():
					return
				case <-time.After(waitDur):
				}
			} else if waitDur < -500*time.Millisecond {
				startTime = time.Now()
				sentCount = 0
			}
		}
	}()

	return callJSONOK(map[string]any{
		"call_id":    cid,
		"audio_port": aSrc.port,
		"video_port": vSrc.port,
		"fps":        fpsInt,
		"label":      lbl,
		"gen":        myGen,
	})
}

//export CallStopVideoStream
func CallStopVideoStream(id *C.char, callID *C.char) *C.char {
	_, h, err := getCallHandle(C.GoString(id), C.GoString(callID))
	if err != nil {
		return callJSONErr(err.Error())
	}
	h.mu.Lock()
	cancel := h.videoCancel
	h.videoCancel = nil
	wasVideoMedia := h.videoMediaActive
	h.videoMediaActive = false
	h.videoPath = ""
	h.videoLoop = false
	if wasVideoMedia {
		h.audioLoop = false
		h.audioGen++
		h.audioState = "idle"
		h.audioPath = ""
	}
	h.mu.Unlock()
	if cancel != nil {
		cancel()
	}
	if wasVideoMedia {
		h.mixer.ClearMedia()
	}
	return callJSONOK(map[string]any{"call_id": h.id, "video_media_active": false})
}

//export CallStartVideo
func CallStartVideo(id *C.char, callID *C.char) *C.char {
	_, h, err := getCallHandle(C.GoString(id), C.GoString(callID))
	if err != nil {
		return callJSONErr(err.Error())
	}
	if err := h.call.StartVideo(); err != nil {
		return callJSONErr(err.Error())
	}
	return callJSONOK(map[string]any{"call_id": h.id})
}

//export CallAcceptVideo
func CallAcceptVideo(id *C.char, callID *C.char) *C.char {
	_, h, err := getCallHandle(C.GoString(id), C.GoString(callID))
	if err != nil {
		return callJSONErr(err.Error())
	}
	if err := h.call.AcceptVideo(); err != nil {
		return callJSONErr(err.Error())
	}
	return callJSONOK(map[string]any{"call_id": h.id})
}

//export CallStopVideo
func CallStopVideo(id *C.char, callID *C.char) *C.char {
	_, h, err := getCallHandle(C.GoString(id), C.GoString(callID))
	if err != nil {
		return callJSONErr(err.Error())
	}
	if err := h.call.StopVideo(); err != nil {
		return callJSONErr(err.Error())
	}
	return callJSONOK(map[string]any{"call_id": h.id})
}

//export CallRecordAudio
func CallRecordAudio(id *C.char, callID *C.char, wavPath *C.char) *C.char {
	_, h, err := getCallHandle(C.GoString(id), C.GoString(callID))
	if err != nil {
		return callJSONErr(err.Error())
	}
	outPath := strings.TrimSpace(C.GoString(wavPath))
	if outPath == "" {
		h.mu.Lock()
		old := h.audioRec
		h.audioRec = nil
		h.audioRecPath = ""
		h.mu.Unlock()
		if old != nil {
			_ = old.Close()
		}
		return callJSONOK(map[string]any{"call_id": h.id, "recording": false})
	}

	sink, err := meowcaller.WAVRecorder(outPath)
	if err != nil {
		return callJSONErr(err.Error())
	}
	h.mu.Lock()
	old := h.audioRec
	h.audioRec = sink
	h.audioRecPath = outPath
	h.mu.Unlock()
	if old != nil {
		_ = old.Close()
	}
	ensureMediaReceiversAttached(h)
	return callJSONOK(map[string]any{"call_id": h.id, "recording": true, "path": outPath})
}

//export CallRecordVideo
func CallRecordVideo(id *C.char, callID *C.char, h264Path *C.char) *C.char {
	_, h, err := getCallHandle(C.GoString(id), C.GoString(callID))
	if err != nil {
		return callJSONErr(err.Error())
	}
	outPath := strings.TrimSpace(C.GoString(h264Path))
	if outPath == "" {
		h.mu.Lock()
		old := h.videoRec
		h.videoRec = nil
		h.videoRecPath = ""
		h.mu.Unlock()
		if old != nil {
			_ = old.Close()
		}
		return callJSONOK(map[string]any{"call_id": h.id, "recording": false})
	}

	sink, err := meowcaller.AnnexBRecorder(outPath)
	if err != nil {
		return callJSONErr(err.Error())
	}
	h.mu.Lock()
	old := h.videoRec
	h.videoRec = sink
	h.videoRecPath = outPath
	h.mu.Unlock()
	if old != nil {
		_ = old.Close()
	}
	ensureMediaReceiversAttached(h)
	return callJSONOK(map[string]any{"call_id": h.id, "recording": true, "path": outPath})
}

//export CallStartMicStream
func CallStartMicStream(id *C.char, callID *C.char) *C.char {
	_, h, err := getCallHandle(C.GoString(id), C.GoString(callID))
	if err != nil {
		return callJSONErr(err.Error())
	}
	micSrc, err := newLivePCMSource(2)
	if err != nil {
		return callJSONErr(fmt.Sprintf("failed starting mic stream: %v", err))
	}
	h.mu.Lock()
	if h.ended {
		h.mu.Unlock()
		_ = micSrc.Close()
		return callJSONErr("call already ended")
	}
	oldCancel := h.micCancel
	h.micCancel = func() { _ = micSrc.Close() }
	h.micPort = micSrc.port
	h.mu.Unlock()
	if oldCancel != nil {
		oldCancel()
	}
	h.mixer.SetMicSource(micSrc)
	return callJSONOK(map[string]any{"call_id": h.id, "port": micSrc.port})
}

//export CallStopMicStream
func CallStopMicStream(id *C.char, callID *C.char) *C.char {
	_, h, err := getCallHandle(C.GoString(id), C.GoString(callID))
	if err != nil {
		return callJSONErr(err.Error())
	}
	h.mu.Lock()
	cancel := h.micCancel
	h.micCancel = nil
	h.micPort = 0
	h.mu.Unlock()
	h.mixer.SetMicSource(nil)
	if cancel != nil {
		cancel()
	}
	return callJSONOK(map[string]any{"call_id": h.id})
}

//export CallSetAudioMix
func CallSetAudioMix(id *C.char, callID *C.char, mode *C.char, micGainPct C.int, mediaGainPct C.int, micMuted C.int) *C.char {
	_, h, err := getCallHandle(C.GoString(id), C.GoString(callID))
	if err != nil {
		return callJSONErr(err.Error())
	}
	mStr := ""
	if mode != nil {
		mStr = C.GoString(mode)
	}
	h.mixer.Configure(mStr, int(micGainPct), int(mediaGainPct), micMuted != 0)
	curMode, curMic, curMedia, curMuted := h.mixer.Snapshot()
	return callJSONOK(map[string]any{
		"call_id":        h.id,
		"mode":           curMode,
		"mic_gain_pct":   curMic,
		"media_gain_pct": curMedia,
		"mic_muted":      curMuted,
	})
}

//export CallStartRemoteAudioStream
func CallStartRemoteAudioStream(id *C.char, callID *C.char) *C.char {
	_, h, err := getCallHandle(C.GoString(id), C.GoString(callID))
	if err != nil {
		return callJSONErr(err.Error())
	}
	tx, err := newLiveRemoteAudioStream()
	if err != nil {
		return callJSONErr(fmt.Sprintf("failed starting remote audio stream: %v", err))
	}
	h.mu.Lock()
	if h.ended {
		h.mu.Unlock()
		_ = tx.Close()
		return callJSONErr("call already ended")
	}
	old := h.remoteAudioTx
	h.remoteAudioTx = tx
	h.mu.Unlock()
	if old != nil {
		_ = old.Close()
	}
	ensureMediaReceiversAttached(h)
	return callJSONOK(map[string]any{"call_id": h.id, "port": tx.port})
}

//export CallStartRemoteVideoStream
func CallStartRemoteVideoStream(id *C.char, callID *C.char) *C.char {
	_, h, err := getCallHandle(C.GoString(id), C.GoString(callID))
	if err != nil {
		return callJSONErr(err.Error())
	}
	tx, err := newLiveRemoteVideoStream()
	if err != nil {
		return callJSONErr(fmt.Sprintf("failed starting remote video stream: %v", err))
	}
	h.mu.Lock()
	if h.ended {
		h.mu.Unlock()
		_ = tx.Close()
		return callJSONErr("call already ended")
	}
	old := h.remoteVideoTx
	h.remoteVideoTx = tx
	h.mu.Unlock()
	if old != nil {
		_ = old.Close()
	}
	ensureMediaReceiversAttached(h)
	return callJSONOK(map[string]any{"call_id": h.id, "port": tx.port})
}

//export CallStartCameraVideoStream
func CallStartCameraVideoStream(id *C.char, callID *C.char, fps C.int) *C.char {
	uuid := C.GoString(id)
	cid := C.GoString(callID)
	_, h, err := getCallHandle(uuid, cid)
	if err != nil {
		return callJSONErr(err.Error())
	}
	fpsInt := int(fps)
	if fpsInt <= 0 || fpsInt > 30 {
		fpsInt = 20
	}
	vSrc, err := newLiveVideoSource(2)
	if err != nil {
		return callJSONErr(fmt.Sprintf("failed starting camera video socket: %v", err))
	}
	rawCtx, rawCancel := context.WithCancel(context.Background())
	var closeOnce sync.Once
	cancel := func() {
		closeOnce.Do(func() {
			rawCancel()
			_ = vSrc.Close()
		})
	}

	h.mu.Lock()
	if h.ended {
		h.mu.Unlock()
		cancel()
		return callJSONErr("call already ended")
	}
	if h.videoMediaActive {
		h.mu.Unlock()
		cancel()
		return callJSONErr("Camera is locked while video playback is active")
	}
	oldCam := h.cameraCancel
	h.cameraCancel = cancel
	h.cameraActive = true
	h.mu.Unlock()
	if oldCam != nil {
		oldCam()
	}

	_ = h.call.StartVideo()
	frameDur := time.Second / time.Duration(fpsInt)
	go func() {
		defer func() {
			h.mu.Lock()
			h.cameraActive = false
			h.mu.Unlock()
			cancel()
		}()
		for {
			au, rerr := vSrc.ReadAU(rawCtx)
			if rerr != nil || rawCtx.Err() != nil || h.call.State() == meowcaller.CallPhaseEnded {
				return
			}
			_ = h.call.SendVideoWithDuration(au, frameDur)
		}
	}()
	return callJSONOK(map[string]any{"call_id": cid, "port": vSrc.port, "fps": fpsInt})
}

//export CallStopCameraVideoStream
func CallStopCameraVideoStream(id *C.char, callID *C.char) *C.char {
	_, h, err := getCallHandle(C.GoString(id), C.GoString(callID))
	if err != nil {
		return callJSONErr(err.Error())
	}
	h.mu.Lock()
	camCancel := h.cameraCancel
	h.cameraCancel = nil
	h.cameraActive = false
	h.mu.Unlock()
	if camCancel != nil {
		camCancel()
	}
	_ = h.call.StopVideo()
	return callJSONOK(map[string]any{"call_id": h.id, "camera_active": false})
}

//export CallSendReaction
func CallSendReaction(id *C.char, callID *C.char, emoji *C.char) *C.char {
	_, h, err := getCallHandle(C.GoString(id), C.GoString(callID))
	if err != nil {
		return callJSONErr(err.Error())
	}
	if err := h.call.SendReaction(C.GoString(emoji)); err != nil {
		return callJSONErr(err.Error())
	}
	return callJSONOK(map[string]any{"call_id": h.id})
}

//export CallListActive
func CallListActive(id *C.char) *C.char {
	entry, err := getCallClient(C.GoString(id))
	if err != nil {
		return callJSONOK(map[string]any{"calls": []any{}})
	}
	entry.mu.Lock()
	items := make([]map[string]any, 0, len(entry.calls))
	for _, h := range entry.calls {
		mixMode, micPct, mediaPct, micMuted := h.mixer.Snapshot()
		h.mu.Lock()
		items = append(items, map[string]any{
			"call_id":            h.id,
			"peer":               h.call.Peer().String(),
			"direction":          h.direction,
			"phase":              phaseString(h.call.State()),
			"is_video":           h.call.IsVideo(),
			"audio_state":        h.audioState,
			"audio_path":         h.audioPath,
			"audio_loop":         h.audioLoop,
			"video_path":         h.videoPath,
			"video_media_active": h.videoMediaActive,
			"camera_active":      h.cameraActive,
			"audio_mix_mode":     mixMode,
			"mic_gain_pct":       micPct,
			"media_gain_pct":     mediaPct,
			"mic_muted":          micMuted,
			"recording":          h.audioRec != nil,
		})
		h.mu.Unlock()
	}
	entry.mu.Unlock()
	return callJSONOK(map[string]any{"calls": items})
}
