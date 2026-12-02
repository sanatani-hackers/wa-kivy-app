package main

import (
	"bytes"
	"context"
	"encoding/binary"
	"io"
	"math"
	"net"
	"strconv"
	"testing"
	"time"

	meowcaller "github.com/purpshell/meowcaller"
)

func TestLivePCMSourceLargeBuffer(t *testing.T) {
	if livePCMBufferCap != 150 {
		t.Fatalf("expected livePCMBufferCap == 150, got %d", livePCMBufferCap)
	}

	src, err := newLivePCMSource(6)
	if err != nil {
		t.Fatalf("newLivePCMSource failed: %v", err)
	}
	defer func() { _ = src.Close() }()

	conn, err := net.DialTimeout("tcp", "127.0.0.1:"+strconv.Itoa(src.port), 2*time.Second)
	if err != nil {
		t.Fatalf("dial livePCMSource failed: %v", err)
	}

	// Build a single 60ms frame with constant 0.5 float32 sample (int16 = 16384)
	oneFrame := make([]byte, livePCMFrameBytes)
	for i := 0; i < meowcaller.FrameSamples; i++ {
		binary.LittleEndian.PutUint16(oneFrame[2*i:], uint16(int16(16384)))
	}

	// Send 3 frames (< prebuf=6): ReadFrame must return (nil, nil) while prebuffering
	for i := 0; i < 3; i++ {
		if _, err := conn.Write(oneFrame); err != nil {
			t.Fatalf("write prebuf partial frame %d: %v", i, err)
		}
	}
	deadline := time.Now().Add(1 * time.Second)
	for len(src.frames) < 3 && time.Now().Before(deadline) {
		time.Sleep(5 * time.Millisecond)
	}
	if f, rerr := src.ReadFrame(); f != nil || rerr != nil {
		t.Fatalf("expected (nil, nil) before prebuf threshold, got (%v, %v)", f != nil, rerr)
	}

	// Send 5 more frames (total 8 >= prebuf=6)
	for i := 0; i < 5; i++ {
		if _, err := conn.Write(oneFrame); err != nil {
			t.Fatalf("write frame %d: %v", i+3, err)
		}
	}
	deadline = time.Now().Add(1 * time.Second)
	for len(src.frames) < 8 && time.Now().Before(deadline) {
		time.Sleep(5 * time.Millisecond)
	}

	for idx := 0; idx < 8; idx++ {
		f, rerr := src.ReadFrame()
		if rerr != nil || len(f) != meowcaller.FrameSamples {
			t.Fatalf("frame %d unexpected: len=%d err=%v", idx, len(f), rerr)
		}
		if math.Abs(float64(f[0]-0.5)) > 1e-4 || math.Abs(float64(f[len(f)-1]-0.5)) > 1e-4 {
			t.Fatalf("frame %d sample mismatch: first=%f last=%f", idx, f[0], f[len(f)-1])
		}
	}

	// Close socket and expect io.EOF once drained
	_ = conn.Close()
	eofSeen := false
	deadline = time.Now().Add(1 * time.Second)
	for time.Now().Before(deadline) {
		_, rerr := src.ReadFrame()
		if rerr == io.EOF {
			eofSeen = true
			break
		}
		time.Sleep(5 * time.Millisecond)
	}
	if !eofSeen {
		t.Fatal("expected io.EOF after socket close")
	}

	if err := src.Close(); err != nil {
		t.Fatalf("first Close error: %v", err)
	}
	if err := src.Close(); err != nil {
		t.Fatalf("second Close error: %v", err)
	}
}

func writeFramedAU(t *testing.T, w io.Writer, au []byte) {
	t.Helper()
	var hdr [4]byte
	binary.BigEndian.PutUint32(hdr[:], uint32(len(au)))
	if _, err := w.Write(hdr[:]); err != nil {
		t.Fatalf("write AU header: %v", err)
	}
	if _, err := w.Write(au); err != nil {
		t.Fatalf("write AU payload: %v", err)
	}
}

func TestLiveVideoSourceFraming(t *testing.T) {
	vsrc, err := newLiveVideoSource(3)
	if err != nil {
		t.Fatalf("newLiveVideoSource failed: %v", err)
	}
	defer func() { _ = vsrc.Close() }()

	conn, err := net.DialTimeout("tcp", "127.0.0.1:"+strconv.Itoa(vsrc.port), 2*time.Second)
	if err != nil {
		t.Fatalf("dial liveVideoSource failed: %v", err)
	}

	sps := []byte{0x00, 0x00, 0x00, 0x01, 0x67, 0x42, 0xC0, 0x1E}
	pps := []byte{0x00, 0x00, 0x00, 0x01, 0x68, 0xCE, 0x3C, 0x80}
	idr := []byte{0x00, 0x00, 0x00, 0x01, 0x65, 0x88, 0x84, 0x21}
	pFrame := []byte{0x00, 0x00, 0x00, 0x01, 0x41, 0x9A, 0x24, 0x6C}

	au1In := append(append(append([]byte(nil), sps...), pps...), idr...)
	// Also test bare IDR without SPS/PPS after SPS/PPS were seen (config packet + IDR)
	configOnly := append(append([]byte(nil), sps...), pps...)

	writeFramedAU(t, conn, au1In)
	writeFramedAU(t, conn, pFrame)
	writeFramedAU(t, conn, configOnly)
	writeFramedAU(t, conn, idr)
	_ = conn.Close()

	ctx, cancel := context.WithTimeout(context.Background(), 2*time.Second)
	defer cancel()

	got1, err := vsrc.ReadAU(ctx)
	if err != nil {
		t.Fatalf("ReadAU #1 error: %v", err)
	}
	if !bytes.Equal(got1, au1In) {
		t.Fatalf("AU #1 mismatch: got %x want %x", got1, au1In)
	}

	got2, err := vsrc.ReadAU(ctx)
	if err != nil {
		t.Fatalf("ReadAU #2 error: %v", err)
	}
	if !bytes.Equal(got2, pFrame) {
		t.Fatalf("AU #2 mismatch: got %x want %x", got2, pFrame)
	}

	// Config-only packet folds SPS+PPS into the subsequent bare IDR
	got3, err := vsrc.ReadAU(ctx)
	if err != nil {
		t.Fatalf("ReadAU #3 error: %v", err)
	}
	if !bytes.Equal(got3, au1In) {
		t.Fatalf("AU #3 (prepended SPS/PPS on IDR) mismatch: got %x want %x", got3, au1In)
	}

	if _, err := vsrc.ReadAU(ctx); err != io.EOF {
		t.Fatalf("expected io.EOF after drain, got %v", err)
	}

	if err := vsrc.Close(); err != nil {
		t.Fatalf("first Close error: %v", err)
	}
	if err := vsrc.Close(); err != nil {
		t.Fatalf("second Close error: %v", err)
	}
}

type fixedTestAudioSource struct {
	val    float32
	rem    int
	closed bool
}

func (f *fixedTestAudioSource) ReadFrame() ([]float32, error) {
	if f.closed || f.rem <= 0 {
		return nil, io.EOF
	}
	f.rem--
	buf := make([]float32, meowcaller.FrameSamples)
	for i := range buf {
		buf[i] = f.val
	}
	return buf, nil
}

func (f *fixedTestAudioSource) Close() error {
	f.closed = true
	return nil
}

func TestCallAudioMixerAndRemoteStreams(t *testing.T) {
	mixer := newCallAudioMixer()
	defer func() { _ = mixer.Close() }()

	mic := &fixedTestAudioSource{val: 0.25, rem: 10}
	media := &fixedTestAudioSource{val: 0.50, rem: 2}
	mixer.SetMicSource(mic)
	finished := make(chan struct{}, 1)
	mixer.SetMediaSource(media, 1, func() { finished <- struct{}{} })

	// SetMediaSource auto-switched "mic" -> "media"
	mode, _, _, _ := mixer.Snapshot()
	if mode != "media" {
		t.Fatalf("expected auto-switch to media, got %s", mode)
	}

	// Mix mode with gains: mic=100%, media=50% => 0.25*1 + 0.5*0.5 = 0.50
	mixer.Configure("mix", 100, 50, false)
	frame1, err := mixer.ReadFrame()
	if err != nil || len(frame1) != meowcaller.FrameSamples {
		t.Fatalf("mix frame1 err=%v len=%d", err, len(frame1))
	}
	if math.Abs(float64(frame1[0]-0.50)) > 1e-4 {
		t.Fatalf("expected mixed 0.50, got %f", frame1[0])
	}

	// Mute mic: only media*0.5 = 0.25
	mixer.Configure("mix", 100, 50, true)
	frame2, err := mixer.ReadFrame()
	if err != nil || math.Abs(float64(frame2[0]-0.25)) > 1e-4 {
		t.Fatalf("expected muted mic mix 0.25, got %f (err=%v)", frame2[0], err)
	}

	// Media EOF on next read: must fire callback without stopping mic
	mixer.Configure("mix", 100, 100, false)
	_, err = mixer.ReadFrame()
	if err != nil {
		t.Fatalf("mixer must stay alive after media EOF, got err=%v", err)
	}
	select {
	case <-finished:
	case <-time.After(1 * time.Second):
		t.Fatal("expected media finish callback")
	}

	// Mic continues flowing seamlessly
	frame4, err := mixer.ReadFrame()
	if err != nil || math.Abs(float64(frame4[0]-0.25)) > 1e-4 {
		t.Fatalf("expected mic 0.25 after media end, got %f (err=%v)", frame4[0], err)
	}

	// Test liveRemoteAudioStream & liveRemoteVideoStream loopback
	ra, err := newLiveRemoteAudioStream()
	if err != nil {
		t.Fatalf("newLiveRemoteAudioStream failed: %v", err)
	}
	defer func() { _ = ra.Close() }()
	rConn, err := net.DialTimeout("tcp", "127.0.0.1:"+strconv.Itoa(ra.port), 2*time.Second)
	if err != nil {
		t.Fatalf("dial remote audio: %v", err)
	}
	defer func() { _ = rConn.Close() }()
	pcmIn := make([]float32, meowcaller.FrameSamples)
	pcmIn[0] = 0.5
	ra.Push(pcmIn)
	pcmOut := make([]byte, livePCMFrameBytes)
	_ = rConn.SetReadDeadline(time.Now().Add(2 * time.Second))
	if _, err := io.ReadFull(rConn, pcmOut); err != nil {
		t.Fatalf("read remote audio: %v", err)
	}
	sample0 := int16(binary.LittleEndian.Uint16(pcmOut[:2]))
	if sample0 < 16000 || sample0 > 16500 {
		t.Fatalf("unexpected remote audio sample0: %d", sample0)
	}

	rv, err := newLiveRemoteVideoStream()
	if err != nil {
		t.Fatalf("newLiveRemoteVideoStream failed: %v", err)
	}
	defer func() { _ = rv.Close() }()
	vConn, err := net.DialTimeout("tcp", "127.0.0.1:"+strconv.Itoa(rv.port), 2*time.Second)
	if err != nil {
		t.Fatalf("dial remote video: %v", err)
	}
	defer func() { _ = vConn.Close() }()
	auSample := []byte{0x00, 0x00, 0x00, 0x01, 0x65, 0x11, 0x22}
	rv.Push(auSample)
	var hdr [4]byte
	_ = vConn.SetReadDeadline(time.Now().Add(2 * time.Second))
	if _, err := io.ReadFull(vConn, hdr[:]); err != nil {
		t.Fatalf("read video hdr: %v", err)
	}
	gotLen := binary.BigEndian.Uint32(hdr[:])
	gotAU := make([]byte, gotLen)
	if _, err := io.ReadFull(vConn, gotAU); err != nil {
		t.Fatalf("read video payload: %v", err)
	}
	if !bytes.Equal(gotAU, auSample) {
		t.Fatalf("remote video AU mismatch")
	}
}
