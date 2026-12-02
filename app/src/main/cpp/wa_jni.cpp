#include <android/log.h>
#include <dlfcn.h>
#include <jni.h>

#include <cstdint>
#include <cstring>
#include <mutex>
#include <string>
#include <vector>

#define LOG_TAG "WA_JNI"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {

struct BytesReturn {
    char* data;
    size_t size;
};

struct ProxySettings {
    char* proxyAddress;
    bool noWebsocket;
    bool onlyLogin;
    bool noMedia;
};

using FnQrOrStatusCb = void (*)(char*, char*);
using FnEventBytesCb = void (*)(const char*, char*, size_t, int);
using FnLogBytesCb = void (*)(const char*, size_t);
using FnCallEventCb = void (*)(char*, char*);

// Function pointer typedefs matching libneonize.so C exports
using FnGetVersion = char* (*)();
using FnFreeString = void (*)(char*);
using FnFreeBytesStruct = void (*)(BytesReturn*);

using FnNeonize = char* (*)(
    const char* db,
    const char* id,
    const unsigned char* jidByte,
    int jidSize,
    int newDevice,
    const char* logLevel,
    FnQrOrStatusCb qrCb,
    FnQrOrStatusCb logStatus,
    FnEventBytesCb eventCb,
    FnLogBytesCb logCb,
    const unsigned char* subscribes,
    int lenSubscriber,
    const unsigned char* devicePropsBuf,
    int devicePropsSize,
    const unsigned char* pairphone,
    int pairphoneSize,
    ProxySettings* proxySettings
);

using FnStop = void (*)(const char*);
using FnStopAll = void (*)();
using FnDisconnect = void (*)(const char*);
using FnLogout = char* (*)(const char*);
using FnIsConnected = bool (*)(const char*);
using FnIsLoggedIn = bool (*)(const char*);
using FnPairPhone = BytesReturn* (*)(const char*, const unsigned char*, int);
using FnGetAllDevices = char* (*)(const char*, FnLogBytesCb);
using FnGetMe = BytesReturn* (*)(const char*);
using FnSendMessage = BytesReturn* (*)(const char*, const unsigned char*, int, const unsigned char*, int);
using FnSendPresence = char* (*)(const char*, const char*);
using FnSendChatPresence = char* (*)(const char*, const unsigned char*, int, int, int);
using FnSetPassive = char* (*)(const char*, bool);
using FnMarkRead = char* (*)(const char*, const char*, int, const unsigned char*, int, const unsigned char*, int, const char*);
using FnGetAllContacts = BytesReturn* (*)(const char*);
using FnGetJoinedGroups = BytesReturn* (*)(const char*);
using FnDownloadAny = BytesReturn* (*)(const char*, const unsigned char*, int);
using FnSubscribePresence = char* (*)(const char*, const unsigned char*, int);
using FnPutPinned = char* (*)(const char*, const unsigned char*, int, bool);
using FnPutArchived = char* (*)(const char*, const unsigned char*, int, bool);
using FnPutMutedUntil = char* (*)(const char*, const unsigned char*, int, float);
using FnBuildReaction = BytesReturn* (*)(const char*, const unsigned char*, int, const unsigned char*, int, const char*, const char*);
using FnIsOnWhatsApp = BytesReturn* (*)(const char*, const char*);
using FnGetProfilePicture = BytesReturn* (*)(const char*, const unsigned char*, int, const unsigned char*, int);
using FnUpload = BytesReturn* (*)(const char*, const unsigned char*, int, int);

// Shared Step 2 extended C signatures from libneonize.so
using FnIdOnlyBytes = BytesReturn* (*)(const char*);
using FnIdBoolBytes = BytesReturn* (*)(const char*, bool);
using FnIdStrBytes = BytesReturn* (*)(const char*, const char*);
using FnIdBufBytes = BytesReturn* (*)(const char*, const unsigned char*, int);
using FnIdBufBoolBytes = BytesReturn* (*)(const char*, const unsigned char*, int, bool);
using FnIdBufStr = char* (*)(const char*, const unsigned char*, int);
using FnIdTwoBufStr = char* (*)(const char*, const unsigned char*, int, const unsigned char*, int);
using FnIdBufCStrStr = char* (*)(const char*, const unsigned char*, int, const char*);
using FnIdBufBoolStr = char* (*)(const char*, const unsigned char*, int, bool);
using FnBuildEdit = BytesReturn* (*)(const char*, const unsigned char*, int, const char*, const unsigned char*, int);
using FnBuildRevoke = BytesReturn* (*)(const char*, const unsigned char*, int, const unsigned char*, int, const char*);
using FnPinMessage = BytesReturn* (*)(const char*, const unsigned char*, int, const unsigned char*, int, const char*, int);
using FnSetDefaultDisappearingTimer = char* (*)(const char*, int64_t);
using FnSetDisappearingTimer = char* (*)(const char*, const unsigned char*, int, int64_t, int64_t);
using FnSetPrivacySetting = BytesReturn* (*)(const char*, const char*, const char*);
using FnUpdateBlocklist = BytesReturn* (*)(const char*, const unsigned char*, int, const char*, const char*);
using FnUpdateGroupParticipants = BytesReturn* (*)(const char*, const unsigned char*, int, const unsigned char*, int, const char*);
using FnSetGroupTopic = char* (*)(const char*, const unsigned char*, int, const char*, const char*, const char*);
using FnGetNewsletterMessages = BytesReturn* (*)(const char*, const unsigned char*, int, int, int);
using FnGetNewsletterMessageUpdate = BytesReturn* (*)(const char*, const unsigned char*, int, int, int, int);
using FnNewsletterSendReaction = char* (*)(const char*, const unsigned char*, int, int, const char*, const char*);

using FnCallRegisterCallback = char* (*)(FnCallEventCb);
using FnCallPlace = char* (*)(const char*, const char*, int);
using FnCallIdAction = char* (*)(const char*, const char*);
using FnCallPlayAudio = char* (*)(const char*, const char*, const char*, int);
using FnCallPlayPCMStream = char* (*)(const char*, const char*, const char*, int);
using FnCallPlayAV = char* (*)(const char*, const char*, const char*, const char*, int, int);
using FnCallPlayAVStream = char* (*)(const char*, const char*, const char*, int, int);
using FnCallRecordOrReact = char* (*)(const char*, const char*, const char*);
using FnCallListActive = char* (*)(const char*);
using FnCallSetAudioMix = char* (*)(const char*, const char*, const char*, int, int, int);
using FnCallStartCam = char* (*)(const char*, const char*, int);

struct NeonizeApi {
    void* handle = nullptr;
    FnGetVersion GetVersion = nullptr;
    FnFreeString FreeString = nullptr;
    FnFreeBytesStruct FreeBytesStruct = nullptr;
    FnNeonize Neonize = nullptr;
    FnStop Stop = nullptr;
    FnStopAll StopAll = nullptr;
    FnDisconnect Disconnect = nullptr;
    FnLogout Logout = nullptr;
    FnIsConnected IsConnected = nullptr;
    FnIsLoggedIn IsLoggedIn = nullptr;
    FnPairPhone PairPhone = nullptr;
    FnGetAllDevices GetAllDevices = nullptr;
    FnGetMe GetMe = nullptr;
    FnSendMessage SendMessage = nullptr;
    FnSendPresence SendPresence = nullptr;
    FnSendChatPresence SendChatPresence = nullptr;
    FnSetPassive SetPassive = nullptr;
    FnMarkRead MarkRead = nullptr;
    FnGetAllContacts GetAllContacts = nullptr;
    FnGetJoinedGroups GetJoinedGroups = nullptr;
    FnDownloadAny DownloadAny = nullptr;
    FnSubscribePresence SubscribePresence = nullptr;
    FnPutPinned PutPinned = nullptr;
    FnPutArchived PutArchived = nullptr;
    FnPutMutedUntil PutMutedUntil = nullptr;
    FnBuildReaction BuildReaction = nullptr;
    FnIsOnWhatsApp IsOnWhatsApp = nullptr;
    FnGetProfilePicture GetProfilePicture = nullptr;
    FnUpload Upload = nullptr;

    // Extended protocol symbols
    FnBuildEdit BuildEdit = nullptr;
    FnBuildRevoke BuildRevoke = nullptr;
    FnPinMessage PinMessage = nullptr;
    FnSetDefaultDisappearingTimer SetDefaultDisappearingTimer = nullptr;
    FnSetDisappearingTimer SetDisappearingTimer = nullptr;
    FnIdBufBytes GetUserInfo = nullptr;
    FnIdBufBytes SetProfilePhoto = nullptr;
    FnSendPresence SetPushName = nullptr;
    FnCallPlayAudio SetStatusMessage = nullptr;
    FnIdBoolBytes GetContactQRLink = nullptr;
    FnIdStrBytes ResolveContactQRLink = nullptr;
    FnIdOnlyBytes GetPrivacySettings = nullptr;
    FnIdBoolBytes TryFetchPrivacySettings = nullptr;
    FnSetPrivacySetting SetPrivacySetting = nullptr;
    FnIdOnlyBytes GetStatusPrivacy = nullptr;
    FnIdStrBytes GetBlocklist = nullptr;
    FnUpdateBlocklist UpdateBlocklist = nullptr;
    FnIdBufBytes GetGroupInfo = nullptr;
    FnIdStrBytes GetGroupInfoFromLink = nullptr;
    FnIdBufBytes CreateGroup = nullptr;
    FnIdBufStr LeaveGroup = nullptr;
    FnIdBufBoolBytes GetGroupInviteLink = nullptr;
    FnIdStrBytes JoinGroupWithLink = nullptr;
    FnUpdateGroupParticipants UpdateGroupParticipants = nullptr;
    FnIdBufCStrStr SetGroupName = nullptr;
    FnSendMessage SetGroupPhoto = nullptr;
    FnSetGroupTopic SetGroupTopic = nullptr;
    FnIdBufBoolStr SetGroupAnnounce = nullptr;
    FnIdBufBoolStr SetGroupLocked = nullptr;
    FnIdBufBoolStr SetGroupJoinApprovalMode = nullptr;
    FnIdBufCStrStr SetGroupMemberAddMode = nullptr;
    FnIdBufBytes GetSubGroups = nullptr;
    FnIdBufBytes GetLinkedGroupsParticipants = nullptr;
    FnIdTwoBufStr LinkGroup = nullptr;
    FnIdTwoBufStr UnlinkGroup = nullptr;
    FnIdOnlyBytes GetSubscribedNewsletters = nullptr;
    FnIdBufBytes CreateNewsletter = nullptr;
    FnIdBufBytes GetNewsletterInfo = nullptr;
    FnIdStrBytes GetNewsletterInfoWithInvite = nullptr;
    FnGetNewsletterMessages GetNewsletterMessages = nullptr;
    FnGetNewsletterMessageUpdate GetNewsletterMessageUpdate = nullptr;
    FnIdBufStr FollowNewsletter = nullptr;
    FnIdBufStr UnfollowNewsletter = nullptr;
    FnIdBufBoolStr NewsletterToggleMute = nullptr;
    FnIdBufBytes NewsletterSubscribeLiveUpdates = nullptr;
    FnIdTwoBufStr NewsletterMarkViewed = nullptr;
    FnNewsletterSendReaction NewsletterSendReaction = nullptr;
    FnUpload UploadNewsletter = nullptr;
    FnIdBufCStrStr RejectCall = nullptr;

    FnCallRegisterCallback CallRegisterCallback = nullptr;
    FnCallPlace CallPlace = nullptr;
    FnCallIdAction CallAnswer = nullptr;
    FnCallIdAction CallDecline = nullptr;
    FnCallIdAction CallHangup = nullptr;
    FnCallPlayAudio CallPlayAudio = nullptr;
    FnCallPlayPCMStream CallPlayPCMStream = nullptr;
    FnCallIdAction CallPauseAudio = nullptr;
    FnCallIdAction CallResumeAudio = nullptr;
    FnCallIdAction CallStopAudio = nullptr;
    FnCallPlayAV CallPlayAV = nullptr;
    FnCallPlayAVStream CallPlayAVStream = nullptr;
    FnCallIdAction CallStopVideoStream = nullptr;
    FnCallIdAction CallStartVideo = nullptr;
    FnCallIdAction CallAcceptVideo = nullptr;
    FnCallIdAction CallStopVideo = nullptr;
    FnCallRecordOrReact CallRecordAudio = nullptr;
    FnCallRecordOrReact CallRecordVideo = nullptr;
    FnCallRecordOrReact CallSendReaction = nullptr;
    FnCallListActive CallListActive = nullptr;
    FnCallIdAction CallStartMicStream = nullptr;
    FnCallIdAction CallStopMicStream = nullptr;
    FnCallSetAudioMix CallSetAudioMix = nullptr;
    FnCallIdAction CallStartRemoteAudioStream = nullptr;
    FnCallIdAction CallStartRemoteVideoStream = nullptr;
    FnCallStartCam CallStartCameraVideoStream = nullptr;
    FnCallIdAction CallStopCameraVideoStream = nullptr;
};

JavaVM* g_jvm = nullptr;
std::mutex g_initMutex;
NeonizeApi g_api;
jobject g_bridgeObj = nullptr;
jmethodID g_onQrMethod = nullptr;
jmethodID g_onLoginStatusMethod = nullptr;
jmethodID g_onEventMethod = nullptr;
jmethodID g_onLogMethod = nullptr;
jmethodID g_onCallEventMethod = nullptr;
bool g_callCbRegistered = false;

class ScopedJniEnv {
public:
    ScopedJniEnv() {
        if (!g_jvm) return;
        jint rc = g_jvm->GetEnv(reinterpret_cast<void**>(&env_), JNI_VERSION_1_6);
        if (rc == JNI_EDETACHED) {
            if (g_jvm->AttachCurrentThread(&env_, nullptr) == JNI_OK) {
                attached_ = true;
            } else {
                env_ = nullptr;
            }
        } else if (rc != JNI_OK) {
            env_ = nullptr;
        }
    }

    ~ScopedJniEnv() {
        if (attached_ && g_jvm) {
            g_jvm->DetachCurrentThread();
        }
    }

    JNIEnv* get() const { return env_; }

private:
    JNIEnv* env_ = nullptr;
    bool attached_ = false;
};

// Convert arbitrary UTF-8 (including 4-byte emojis) into UTF-16 jstring without risking CheckJNI CESU-8 aborts.
jstring utf8ToJString(JNIEnv* env, const char* utf8) {
    if (!env || !utf8) return nullptr;
    const auto* bytes = reinterpret_cast<const uint8_t*>(utf8);
    size_t len = std::strlen(utf8);
    std::vector<jchar> out;
    out.reserve(len);

    size_t i = 0;
    while (i < len) {
        uint32_t cp = 0;
        uint8_t c = bytes[i];
        if (c < 0x80) {
            cp = c;
            i += 1;
        } else if ((c & 0xE0) == 0xC0 && i + 1 < len) {
            cp = ((c & 0x1F) << 6) | (bytes[i + 1] & 0x3F);
            i += 2;
        } else if ((c & 0xF0) == 0xE0 && i + 2 < len) {
            cp = ((c & 0x0F) << 12) | ((bytes[i + 1] & 0x3F) << 6) | (bytes[i + 2] & 0x3F);
            i += 3;
        } else if ((c & 0xF8) == 0xF0 && i + 3 < len) {
            cp = ((c & 0x07) << 18) | ((bytes[i + 1] & 0x3F) << 12) |
                 ((bytes[i + 2] & 0x3F) << 6) | (bytes[i + 3] & 0x3F);
            i += 4;
        } else {
            cp = 0xFFFD;
            i += 1;
        }

        if (cp <= 0xFFFF) {
            out.push_back(static_cast<jchar>(cp));
        } else {
            cp -= 0x10000;
            out.push_back(static_cast<jchar>(0xD800 + (cp >> 10)));
            out.push_back(static_cast<jchar>(0xDC00 + (cp & 0x3FF)));
        }
    }
    return env->NewString(out.data(), static_cast<jsize>(out.size()));
}

jstring consumeCString(JNIEnv* env, char* ptr) {
    if (!ptr) return nullptr;
    jstring result = utf8ToJString(env, ptr);
    if (g_api.FreeString) {
        g_api.FreeString(ptr);
    }
    return result;
}

jbyteArray consumeBytesReturn(JNIEnv* env, BytesReturn* br) {
    if (!br) return nullptr;
    jbyteArray arr = nullptr;
    if (br->data && br->size > 0) {
        arr = env->NewByteArray(static_cast<jsize>(br->size));
        if (arr) {
            env->SetByteArrayRegion(arr, 0, static_cast<jsize>(br->size), reinterpret_cast<const jbyte*>(br->data));
        }
    } else {
        arr = env->NewByteArray(0);
    }
    if (g_api.FreeBytesStruct) {
        g_api.FreeBytesStruct(br);
    }
    return arr;
}

std::string jstringToStdString(JNIEnv* env, jstring s) {
    if (!s) return {};
    const char* utf = env->GetStringUTFChars(s, nullptr);
    if (!utf) return {};
    std::string out(utf);
    env->ReleaseStringUTFChars(s, utf);
    return out;
}

std::vector<uint8_t> jbyteArrayToVec(JNIEnv* env, jbyteArray arr) {
    if (!arr) return {};
    jsize n = env->GetArrayLength(arr);
    if (n <= 0) return {};
    std::vector<uint8_t> buf(static_cast<size_t>(n));
    env->GetByteArrayRegion(arr, 0, n, reinterpret_cast<jbyte*>(buf.data()));
    return buf;
}

void clearIfException(JNIEnv* env, const char* where) {
    if (env && env->ExceptionCheck()) {
        LOGE("Unhandled Java exception in %s", where);
        env->ExceptionDescribe();
        env->ExceptionClear();
    }
}

void onGoQrCallback(char* uuid, char* qrCode) {
    ScopedJniEnv scoped;
    JNIEnv* env = scoped.get();
    if (!env || !g_bridgeObj || !g_onQrMethod) return;

    jstring jUuid = utf8ToJString(env, uuid ? uuid : "");
    jstring jQr = utf8ToJString(env, qrCode ? qrCode : "");
    env->CallVoidMethod(g_bridgeObj, g_onQrMethod, jUuid, jQr);
    clearIfException(env, "onGoQrCallback");
    if (jUuid) env->DeleteLocalRef(jUuid);
    if (jQr) env->DeleteLocalRef(jQr);
}

void onGoLoginStatusCallback(char* uuid, char* status) {
    ScopedJniEnv scoped;
    JNIEnv* env = scoped.get();
    if (!env || !g_bridgeObj || !g_onLoginStatusMethod) return;

    jstring jUuid = utf8ToJString(env, uuid ? uuid : "");
    jstring jStatus = utf8ToJString(env, status ? status : "");
    env->CallVoidMethod(g_bridgeObj, g_onLoginStatusMethod, jUuid, jStatus);
    clearIfException(env, "onGoLoginStatusCallback");
    if (jUuid) env->DeleteLocalRef(jUuid);
    if (jStatus) env->DeleteLocalRef(jStatus);
}

void onGoEventBytesCallback(const char* uuid, char* data, size_t size, int code) {
    ScopedJniEnv scoped;
    JNIEnv* env = scoped.get();
    if (!env || !g_bridgeObj || !g_onEventMethod) return;

    jstring jUuid = utf8ToJString(env, uuid ? uuid : "");
    jbyteArray jData = env->NewByteArray(static_cast<jsize>(size));
    if (jData && data && size > 0) {
        env->SetByteArrayRegion(jData, 0, static_cast<jsize>(size), reinterpret_cast<const jbyte*>(data));
    }
    env->CallVoidMethod(g_bridgeObj, g_onEventMethod, jUuid, jData, static_cast<jint>(code));
    clearIfException(env, "onGoEventBytesCallback");
    if (jUuid) env->DeleteLocalRef(jUuid);
    if (jData) env->DeleteLocalRef(jData);
}

void onGoLogBytesCallback(const char* data, size_t size) {
    ScopedJniEnv scoped;
    JNIEnv* env = scoped.get();
    if (!env || !g_bridgeObj || !g_onLogMethod) return;

    jbyteArray jData = env->NewByteArray(static_cast<jsize>(size));
    if (jData && data && size > 0) {
        env->SetByteArrayRegion(jData, 0, static_cast<jsize>(size), reinterpret_cast<const jbyte*>(data));
    }
    env->CallVoidMethod(g_bridgeObj, g_onLogMethod, jData);
    clearIfException(env, "onGoLogBytesCallback");
    if (jData) env->DeleteLocalRef(jData);
}

void onGoCallEventCallback(char* uuid, char* json) {
    ScopedJniEnv scoped;
    JNIEnv* env = scoped.get();
    if (!env || !g_bridgeObj || !g_onCallEventMethod) return;

    jstring jUuid = utf8ToJString(env, uuid ? uuid : "");
    jstring jJson = utf8ToJString(env, json ? json : "{}");
    env->CallVoidMethod(g_bridgeObj, g_onCallEventMethod, jUuid, jJson);
    clearIfException(env, "onGoCallEventCallback");
    if (jUuid) env->DeleteLocalRef(jUuid);
    if (jJson) env->DeleteLocalRef(jJson);
}

template <typename T>
bool resolveSym(void* handle, const char* name, T& target) {
    target = reinterpret_cast<T>(dlsym(handle, name));
    if (!target) {
        LOGE("Missing symbol in libneonize.so: %s (%s)", name, dlerror());
        return false;
    }
    return true;
}

template <typename T>
void resolveOptionalSym(void* handle, const char* name, T& target) {
    target = reinterpret_cast<T>(dlsym(handle, name));
    if (!target) {
        LOGE("Optional symbol missing in libneonize.so: %s", name);
    }
}

bool ensureApiLoaded() {
    if (g_api.handle) return true;
    void* handle = dlopen("libneonize.so", RTLD_NOW | RTLD_GLOBAL);
    if (!handle) {
        LOGE("dlopen(libneonize.so) failed: %s", dlerror());
        return false;
    }
    bool ok = true;
    ok &= resolveSym(handle, "GetVersion", g_api.GetVersion);
    ok &= resolveSym(handle, "FreeString", g_api.FreeString);
    ok &= resolveSym(handle, "FreeBytesStruct", g_api.FreeBytesStruct);
    ok &= resolveSym(handle, "Neonize", g_api.Neonize);
    ok &= resolveSym(handle, "Stop", g_api.Stop);
    ok &= resolveSym(handle, "StopAll", g_api.StopAll);
    ok &= resolveSym(handle, "Disconnect", g_api.Disconnect);
    ok &= resolveSym(handle, "Logout", g_api.Logout);
    ok &= resolveSym(handle, "IsConnected", g_api.IsConnected);
    ok &= resolveSym(handle, "IsLoggedIn", g_api.IsLoggedIn);
    ok &= resolveSym(handle, "PairPhone", g_api.PairPhone);
    ok &= resolveSym(handle, "GetAllDevices", g_api.GetAllDevices);
    ok &= resolveSym(handle, "GetMe", g_api.GetMe);
    ok &= resolveSym(handle, "SendMessage", g_api.SendMessage);
    ok &= resolveSym(handle, "SendPresence", g_api.SendPresence);
    ok &= resolveSym(handle, "SendChatPresence", g_api.SendChatPresence);
    ok &= resolveSym(handle, "SetPassive", g_api.SetPassive);
    ok &= resolveSym(handle, "MarkRead", g_api.MarkRead);
    ok &= resolveSym(handle, "GetAllContacts", g_api.GetAllContacts);
    ok &= resolveSym(handle, "GetJoinedGroups", g_api.GetJoinedGroups);
    ok &= resolveSym(handle, "DownloadAny", g_api.DownloadAny);
    ok &= resolveSym(handle, "SubscribePresence", g_api.SubscribePresence);
    ok &= resolveSym(handle, "PutPinned", g_api.PutPinned);
    ok &= resolveSym(handle, "PutArchived", g_api.PutArchived);
    ok &= resolveSym(handle, "PutMutedUntil", g_api.PutMutedUntil);
    ok &= resolveSym(handle, "BuildReaction", g_api.BuildReaction);
    ok &= resolveSym(handle, "IsOnWhatsApp", g_api.IsOnWhatsApp);
    ok &= resolveSym(handle, "GetProfilePicture", g_api.GetProfilePicture);
    ok &= resolveSym(handle, "Upload", g_api.Upload);

    ok &= resolveSym(handle, "CallRegisterCallback", g_api.CallRegisterCallback);
    ok &= resolveSym(handle, "CallPlace", g_api.CallPlace);
    ok &= resolveSym(handle, "CallAnswer", g_api.CallAnswer);
    ok &= resolveSym(handle, "CallDecline", g_api.CallDecline);
    ok &= resolveSym(handle, "CallHangup", g_api.CallHangup);
    ok &= resolveSym(handle, "CallPlayAudio", g_api.CallPlayAudio);
    ok &= resolveSym(handle, "CallPlayPCMStream", g_api.CallPlayPCMStream);
    ok &= resolveSym(handle, "CallPauseAudio", g_api.CallPauseAudio);
    ok &= resolveSym(handle, "CallResumeAudio", g_api.CallResumeAudio);
    ok &= resolveSym(handle, "CallStopAudio", g_api.CallStopAudio);
    ok &= resolveSym(handle, "CallPlayAV", g_api.CallPlayAV);
    ok &= resolveSym(handle, "CallPlayAVStream", g_api.CallPlayAVStream);
    ok &= resolveSym(handle, "CallStopVideoStream", g_api.CallStopVideoStream);
    ok &= resolveSym(handle, "CallStartVideo", g_api.CallStartVideo);
    ok &= resolveSym(handle, "CallAcceptVideo", g_api.CallAcceptVideo);
    ok &= resolveSym(handle, "CallStopVideo", g_api.CallStopVideo);
    ok &= resolveSym(handle, "CallRecordAudio", g_api.CallRecordAudio);
    ok &= resolveSym(handle, "CallRecordVideo", g_api.CallRecordVideo);
    ok &= resolveSym(handle, "CallSendReaction", g_api.CallSendReaction);
    ok &= resolveSym(handle, "CallListActive", g_api.CallListActive);

    if (!ok) {
        return false;
    }

    resolveOptionalSym(handle, "BuildEdit", g_api.BuildEdit);
    resolveOptionalSym(handle, "BuildRevoke", g_api.BuildRevoke);
    resolveOptionalSym(handle, "PinMessage", g_api.PinMessage);
    resolveOptionalSym(handle, "SetDefaultDisappearingTimer", g_api.SetDefaultDisappearingTimer);
    resolveOptionalSym(handle, "SetDisappearingTimer", g_api.SetDisappearingTimer);
    resolveOptionalSym(handle, "GetUserInfo", g_api.GetUserInfo);
    resolveOptionalSym(handle, "SetProfilePhoto", g_api.SetProfilePhoto);
    resolveOptionalSym(handle, "SetPushName", g_api.SetPushName);
    resolveOptionalSym(handle, "SetStatusMessage", g_api.SetStatusMessage);
    resolveOptionalSym(handle, "GetContactQRLink", g_api.GetContactQRLink);
    resolveOptionalSym(handle, "ResolveContactQRLink", g_api.ResolveContactQRLink);
    resolveOptionalSym(handle, "GetPrivacySettings", g_api.GetPrivacySettings);
    resolveOptionalSym(handle, "TryFetchPrivacySettings", g_api.TryFetchPrivacySettings);
    resolveOptionalSym(handle, "SetPrivacySetting", g_api.SetPrivacySetting);
    resolveOptionalSym(handle, "GetStatusPrivacy", g_api.GetStatusPrivacy);
    resolveOptionalSym(handle, "GetBlocklist", g_api.GetBlocklist);
    resolveOptionalSym(handle, "UpdateBlocklist", g_api.UpdateBlocklist);
    resolveOptionalSym(handle, "GetGroupInfo", g_api.GetGroupInfo);
    resolveOptionalSym(handle, "GetGroupInfoFromLink", g_api.GetGroupInfoFromLink);
    resolveOptionalSym(handle, "CreateGroup", g_api.CreateGroup);
    resolveOptionalSym(handle, "LeaveGroup", g_api.LeaveGroup);
    resolveOptionalSym(handle, "GetGroupInviteLink", g_api.GetGroupInviteLink);
    resolveOptionalSym(handle, "JoinGroupWithLink", g_api.JoinGroupWithLink);
    resolveOptionalSym(handle, "UpdateGroupParticipants", g_api.UpdateGroupParticipants);
    resolveOptionalSym(handle, "SetGroupName", g_api.SetGroupName);
    resolveOptionalSym(handle, "SetGroupPhoto", g_api.SetGroupPhoto);
    resolveOptionalSym(handle, "SetGroupTopic", g_api.SetGroupTopic);
    resolveOptionalSym(handle, "SetGroupAnnounce", g_api.SetGroupAnnounce);
    resolveOptionalSym(handle, "SetGroupLocked", g_api.SetGroupLocked);
    resolveOptionalSym(handle, "SetGroupJoinApprovalMode", g_api.SetGroupJoinApprovalMode);
    resolveOptionalSym(handle, "SetGroupMemberAddMode", g_api.SetGroupMemberAddMode);
    resolveOptionalSym(handle, "GetSubGroups", g_api.GetSubGroups);
    resolveOptionalSym(handle, "GetLinkedGroupsParticipants", g_api.GetLinkedGroupsParticipants);
    resolveOptionalSym(handle, "LinkGroup", g_api.LinkGroup);
    resolveOptionalSym(handle, "UnlinkGroup", g_api.UnlinkGroup);
    resolveOptionalSym(handle, "GetSubscribedNewsletters", g_api.GetSubscribedNewsletters);
    resolveOptionalSym(handle, "CreateNewsletter", g_api.CreateNewsletter);
    resolveOptionalSym(handle, "GetNewsletterInfo", g_api.GetNewsletterInfo);
    resolveOptionalSym(handle, "GetNewsletterInfoWithInvite", g_api.GetNewsletterInfoWithInvite);
    resolveOptionalSym(handle, "GetNewsletterMessages", g_api.GetNewsletterMessages);
    resolveOptionalSym(handle, "GetNewsletterMessageUpdate", g_api.GetNewsletterMessageUpdate);
    resolveOptionalSym(handle, "FollowNewsletter", g_api.FollowNewsletter);
    resolveOptionalSym(handle, "UnfollowNewsletter", g_api.UnfollowNewsletter);
    resolveOptionalSym(handle, "NewsletterToggleMute", g_api.NewsletterToggleMute);
    resolveOptionalSym(handle, "NewsletterSubscribeLiveUpdates", g_api.NewsletterSubscribeLiveUpdates);
    resolveOptionalSym(handle, "NewsletterMarkViewed", g_api.NewsletterMarkViewed);
    resolveOptionalSym(handle, "NewsletterSendReaction", g_api.NewsletterSendReaction);
    resolveOptionalSym(handle, "UploadNewsletter", g_api.UploadNewsletter);
    resolveOptionalSym(handle, "RejectCall", g_api.RejectCall);
    resolveOptionalSym(handle, "CallStartMicStream", g_api.CallStartMicStream);
    resolveOptionalSym(handle, "CallStopMicStream", g_api.CallStopMicStream);
    resolveOptionalSym(handle, "CallSetAudioMix", g_api.CallSetAudioMix);
    resolveOptionalSym(handle, "CallStartRemoteAudioStream", g_api.CallStartRemoteAudioStream);
    resolveOptionalSym(handle, "CallStartRemoteVideoStream", g_api.CallStartRemoteVideoStream);
    resolveOptionalSym(handle, "CallStartCameraVideoStream", g_api.CallStartCameraVideoStream);
    resolveOptionalSym(handle, "CallStopCameraVideoStream", g_api.CallStopCameraVideoStream);

    g_api.handle = handle;
    LOGI("Loaded libneonize.so symbols successfully");
    return true;
}

jbyteArray callIdOnlyBytes(JNIEnv* env, FnIdOnlyBytes fn, jstring uuid) {
    if (!ensureApiLoaded() || !fn) return nullptr;
    std::string id = jstringToStdString(env, uuid);
    return consumeBytesReturn(env, fn(id.c_str()));
}

jbyteArray callIdBoolBytes(JNIEnv* env, FnIdBoolBytes fn, jstring uuid, jboolean flag) {
    if (!ensureApiLoaded() || !fn) return nullptr;
    std::string id = jstringToStdString(env, uuid);
    return consumeBytesReturn(env, fn(id.c_str(), flag == JNI_TRUE));
}

jbyteArray callIdStrBytes(JNIEnv* env, FnIdStrBytes fn, jstring uuid, jstring arg) {
    if (!ensureApiLoaded() || !fn) return nullptr;
    std::string id = jstringToStdString(env, uuid);
    std::string a = jstringToStdString(env, arg);
    return consumeBytesReturn(env, fn(id.c_str(), a.c_str()));
}

jbyteArray callIdBufBytes(JNIEnv* env, FnIdBufBytes fn, jstring uuid, jbyteArray bufBytes) {
    if (!ensureApiLoaded() || !fn) return nullptr;
    std::string id = jstringToStdString(env, uuid);
    std::vector<uint8_t> buf = jbyteArrayToVec(env, bufBytes);
    return consumeBytesReturn(env, fn(id.c_str(), buf.empty() ? nullptr : buf.data(), static_cast<int>(buf.size())));
}

jstring callIdBufStr(JNIEnv* env, FnIdBufStr fn, jstring uuid, jbyteArray jidBytes) {
    if (!ensureApiLoaded() || !fn) return utf8ToJString(env, "libneonize.so symbol unavailable");
    std::string id = jstringToStdString(env, uuid);
    std::vector<uint8_t> jid = jbyteArrayToVec(env, jidBytes);
    return consumeCString(env, fn(id.c_str(), jid.empty() ? nullptr : jid.data(), static_cast<int>(jid.size())));
}

jstring callIdTwoBufStr(JNIEnv* env, FnIdTwoBufStr fn, jstring uuid, jbyteArray firstBytes, jbyteArray secondBytes) {
    if (!ensureApiLoaded() || !fn) return utf8ToJString(env, "libneonize.so symbol unavailable");
    std::string id = jstringToStdString(env, uuid);
    std::vector<uint8_t> b1 = jbyteArrayToVec(env, firstBytes);
    std::vector<uint8_t> b2 = jbyteArrayToVec(env, secondBytes);
    return consumeCString(
        env,
        fn(
            id.c_str(),
            b1.empty() ? nullptr : b1.data(),
            static_cast<int>(b1.size()),
            b2.empty() ? nullptr : b2.data(),
            static_cast<int>(b2.size())
        )
    );
}

jstring callIdBufCStrStr(JNIEnv* env, FnIdBufCStrStr fn, jstring uuid, jbyteArray jidBytes, jstring arg) {
    if (!ensureApiLoaded() || !fn) return utf8ToJString(env, "libneonize.so symbol unavailable");
    std::string id = jstringToStdString(env, uuid);
    std::vector<uint8_t> jid = jbyteArrayToVec(env, jidBytes);
    std::string s = jstringToStdString(env, arg);
    return consumeCString(env, fn(id.c_str(), jid.empty() ? nullptr : jid.data(), static_cast<int>(jid.size()), s.c_str()));
}

jstring callIdBufBoolStr(JNIEnv* env, FnIdBufBoolStr fn, jstring uuid, jbyteArray jidBytes, jboolean flag) {
    if (!ensureApiLoaded() || !fn) return utf8ToJString(env, "libneonize.so symbol unavailable");
    std::string id = jstringToStdString(env, uuid);
    std::vector<uint8_t> jid = jbyteArrayToVec(env, jidBytes);
    return consumeCString(env, fn(id.c_str(), jid.empty() ? nullptr : jid.data(), static_cast<int>(jid.size()), flag == JNI_TRUE));
}

}  // namespace

extern "C" JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM* vm, void* /*reserved*/) {
    g_jvm = vm;
    return JNI_VERSION_1_6;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeInit(JNIEnv* env, jobject /*thiz*/, jobject bridgeObj) {
    std::lock_guard<std::mutex> lock(g_initMutex);
    if (!ensureApiLoaded()) {
        return JNI_FALSE;
    }
    if (g_bridgeObj) {
        env->DeleteGlobalRef(g_bridgeObj);
        g_bridgeObj = nullptr;
    }
    g_bridgeObj = env->NewGlobalRef(bridgeObj);
    jclass cls = env->GetObjectClass(bridgeObj);
    g_onQrMethod = env->GetMethodID(cls, "onNativeQr", "(Ljava/lang/String;Ljava/lang/String;)V");
    g_onLoginStatusMethod = env->GetMethodID(cls, "onNativeLoginStatus", "(Ljava/lang/String;Ljava/lang/String;)V");
    g_onEventMethod = env->GetMethodID(cls, "onNativeEvent", "(Ljava/lang/String;[BI)V");
    g_onLogMethod = env->GetMethodID(cls, "onNativeLog", "([B)V");
    g_onCallEventMethod = env->GetMethodID(cls, "onNativeCallEvent", "(Ljava/lang/String;Ljava/lang/String;)V");
    env->DeleteLocalRef(cls);

    if (!g_onQrMethod || !g_onLoginStatusMethod || !g_onEventMethod || !g_onLogMethod || !g_onCallEventMethod) {
        LOGE("Failed resolving Kotlin callback methods on NeonizeBridge");
        return JNI_FALSE;
    }

    if (!g_callCbRegistered && g_api.CallRegisterCallback) {
        char* regRes = g_api.CallRegisterCallback(onGoCallEventCallback);
        if (regRes && g_api.FreeString) {
            g_api.FreeString(regRes);
        }
        g_callCbRegistered = true;
    }
    return JNI_TRUE;
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeGetVersion(JNIEnv* env, jobject /*thiz*/) {
    if (!ensureApiLoaded() || !g_api.GetVersion) return nullptr;
    return consumeCString(env, g_api.GetVersion());
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeStartNeonize(
    JNIEnv* env,
    jobject /*thiz*/,
    jstring dbPath,
    jstring uuid,
    jbyteArray jidBytes,
    jint newDevice,
    jstring logLevel,
    jbyteArray subscribers,
    jbyteArray devicePropsBytes,
    jbyteArray pairPhoneBytes
) {
    if (!ensureApiLoaded() || !g_api.Neonize) {
        return utf8ToJString(env, "libneonize.so not loaded");
    }
    std::string db = jstringToStdString(env, dbPath);
    std::string id = jstringToStdString(env, uuid);
    std::string lvl = jstringToStdString(env, logLevel);
    std::vector<uint8_t> jid = jbyteArrayToVec(env, jidBytes);
    std::vector<uint8_t> subs = jbyteArrayToVec(env, subscribers);
    std::vector<uint8_t> props = jbyteArrayToVec(env, devicePropsBytes);
    std::vector<uint8_t> pair = jbyteArrayToVec(env, pairPhoneBytes);

    char* err = g_api.Neonize(
        db.c_str(),
        id.c_str(),
        jid.empty() ? nullptr : jid.data(),
        static_cast<int>(jid.size()),
        static_cast<int>(newDevice),
        lvl.c_str(),
        onGoQrCallback,
        onGoLoginStatusCallback,
        onGoEventBytesCallback,
        onGoLogBytesCallback,
        subs.empty() ? nullptr : subs.data(),
        static_cast<int>(subs.size()),
        props.empty() ? nullptr : props.data(),
        static_cast<int>(props.size()),
        pair.empty() ? nullptr : pair.data(),
        static_cast<int>(pair.size()),
        nullptr
    );
    return consumeCString(env, err);
}

extern "C" JNIEXPORT void JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeStop(JNIEnv* env, jobject /*thiz*/, jstring uuid) {
    if (!ensureApiLoaded() || !g_api.Stop) return;
    std::string id = jstringToStdString(env, uuid);
    g_api.Stop(id.c_str());
}

extern "C" JNIEXPORT void JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeStopAll(JNIEnv* /*env*/, jobject /*thiz*/) {
    if (!ensureApiLoaded() || !g_api.StopAll) return;
    g_api.StopAll();
}

extern "C" JNIEXPORT void JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeDisconnect(JNIEnv* env, jobject /*thiz*/, jstring uuid) {
    if (!ensureApiLoaded() || !g_api.Disconnect) return;
    std::string id = jstringToStdString(env, uuid);
    g_api.Disconnect(id.c_str());
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeLogout(JNIEnv* env, jobject /*thiz*/, jstring uuid) {
    if (!ensureApiLoaded() || !g_api.Logout) return utf8ToJString(env, "libneonize.so not loaded");
    std::string id = jstringToStdString(env, uuid);
    return consumeCString(env, g_api.Logout(id.c_str()));
}

extern "C" JNIEXPORT jboolean JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeIsConnected(JNIEnv* env, jobject /*thiz*/, jstring uuid) {
    if (!ensureApiLoaded() || !g_api.IsConnected) return JNI_FALSE;
    std::string id = jstringToStdString(env, uuid);
    return g_api.IsConnected(id.c_str()) ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jboolean JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeIsLoggedIn(JNIEnv* env, jobject /*thiz*/, jstring uuid) {
    if (!ensureApiLoaded() || !g_api.IsLoggedIn) return JNI_FALSE;
    std::string id = jstringToStdString(env, uuid);
    return g_api.IsLoggedIn(id.c_str()) ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativePairPhone(
    JNIEnv* env,
    jobject /*thiz*/,
    jstring uuid,
    jbyteArray pairPhoneParamsBytes
) {
    if (!ensureApiLoaded() || !g_api.PairPhone) return nullptr;
    std::string id = jstringToStdString(env, uuid);
    std::vector<uint8_t> buf = jbyteArrayToVec(env, pairPhoneParamsBytes);
    BytesReturn* br = g_api.PairPhone(id.c_str(), buf.empty() ? nullptr : buf.data(), static_cast<int>(buf.size()));
    return consumeBytesReturn(env, br);
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeGetAllDevices(JNIEnv* env, jobject /*thiz*/, jstring dbPath) {
    if (!ensureApiLoaded() || !g_api.GetAllDevices) return nullptr;
    std::string db = jstringToStdString(env, dbPath);
    return consumeCString(env, g_api.GetAllDevices(db.c_str(), onGoLogBytesCallback));
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeGetMe(JNIEnv* env, jobject /*thiz*/, jstring uuid) {
    if (!ensureApiLoaded() || !g_api.GetMe) return nullptr;
    std::string id = jstringToStdString(env, uuid);
    return consumeBytesReturn(env, g_api.GetMe(id.c_str()));
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeSendPresence(
    JNIEnv* env,
    jobject /*thiz*/,
    jstring uuid,
    jstring presence
) {
    if (!ensureApiLoaded() || !g_api.SendPresence) return utf8ToJString(env, "libneonize.so not loaded");
    std::string id = jstringToStdString(env, uuid);
    std::string pres = jstringToStdString(env, presence);
    return consumeCString(env, g_api.SendPresence(id.c_str(), pres.c_str()));
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeSetPassive(
    JNIEnv* env,
    jobject /*thiz*/,
    jstring uuid,
    jboolean passive
) {
    if (!ensureApiLoaded() || !g_api.SetPassive) return utf8ToJString(env, "libneonize.so not loaded");
    std::string id = jstringToStdString(env, uuid);
    return consumeCString(env, g_api.SetPassive(id.c_str(), passive == JNI_TRUE));
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeSendMessage(
    JNIEnv* env,
    jobject /*thiz*/,
    jstring uuid,
    jbyteArray jidBytes,
    jbyteArray messageBytes
) {
    if (!ensureApiLoaded() || !g_api.SendMessage) return nullptr;
    std::string id = jstringToStdString(env, uuid);
    std::vector<uint8_t> jid = jbyteArrayToVec(env, jidBytes);
    std::vector<uint8_t> msg = jbyteArrayToVec(env, messageBytes);
    BytesReturn* br = g_api.SendMessage(
        id.c_str(),
        jid.empty() ? nullptr : jid.data(),
        static_cast<int>(jid.size()),
        msg.empty() ? nullptr : msg.data(),
        static_cast<int>(msg.size())
    );
    return consumeBytesReturn(env, br);
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeMarkRead(
    JNIEnv* env,
    jobject /*thiz*/,
    jstring uuid,
    jstring idsSpaceJoined,
    jint timestampSec,
    jbyteArray chatJidBytes,
    jbyteArray senderJidBytes,
    jstring receiptType
) {
    if (!ensureApiLoaded() || !g_api.MarkRead) return utf8ToJString(env, "libneonize.so not loaded");
    std::string id = jstringToStdString(env, uuid);
    std::string ids = jstringToStdString(env, idsSpaceJoined);
    std::string rtype = jstringToStdString(env, receiptType);
    std::vector<uint8_t> chat = jbyteArrayToVec(env, chatJidBytes);
    std::vector<uint8_t> sender = jbyteArrayToVec(env, senderJidBytes);
    return consumeCString(
        env,
        g_api.MarkRead(
            id.c_str(),
            ids.c_str(),
            static_cast<int>(timestampSec),
            chat.empty() ? nullptr : chat.data(),
            static_cast<int>(chat.size()),
            sender.empty() ? nullptr : sender.data(),
            static_cast<int>(sender.size()),
            rtype.c_str()
        )
    );
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeSendChatPresence(
    JNIEnv* env,
    jobject /*thiz*/,
    jstring uuid,
    jbyteArray jidBytes,
    jint state,
    jint media
) {
    if (!ensureApiLoaded() || !g_api.SendChatPresence) return utf8ToJString(env, "libneonize.so not loaded");
    std::string id = jstringToStdString(env, uuid);
    std::vector<uint8_t> jid = jbyteArrayToVec(env, jidBytes);
    return consumeCString(
        env,
        g_api.SendChatPresence(
            id.c_str(),
            jid.empty() ? nullptr : jid.data(),
            static_cast<int>(jid.size()),
            static_cast<int>(state),
            static_cast<int>(media)
        )
    );
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeGetAllContacts(JNIEnv* env, jobject /*thiz*/, jstring uuid) {
    if (!ensureApiLoaded() || !g_api.GetAllContacts) return nullptr;
    std::string id = jstringToStdString(env, uuid);
    return consumeBytesReturn(env, g_api.GetAllContacts(id.c_str()));
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeGetJoinedGroups(JNIEnv* env, jobject /*thiz*/, jstring uuid) {
    if (!ensureApiLoaded() || !g_api.GetJoinedGroups) return nullptr;
    std::string id = jstringToStdString(env, uuid);
    return consumeBytesReturn(env, g_api.GetJoinedGroups(id.c_str()));
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeDownloadAny(
    JNIEnv* env,
    jobject /*thiz*/,
    jstring uuid,
    jbyteArray messageBytes
) {
    if (!ensureApiLoaded() || !g_api.DownloadAny) return nullptr;
    std::string id = jstringToStdString(env, uuid);
    std::vector<uint8_t> msg = jbyteArrayToVec(env, messageBytes);
    return consumeBytesReturn(
        env,
        g_api.DownloadAny(id.c_str(), msg.empty() ? nullptr : msg.data(), static_cast<int>(msg.size()))
    );
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeSubscribePresence(
    JNIEnv* env,
    jobject /*thiz*/,
    jstring uuid,
    jbyteArray jidBytes
) {
    if (!ensureApiLoaded() || !g_api.SubscribePresence) return utf8ToJString(env, "libneonize.so not loaded");
    std::string id = jstringToStdString(env, uuid);
    std::vector<uint8_t> jid = jbyteArrayToVec(env, jidBytes);
    return consumeCString(
        env,
        g_api.SubscribePresence(id.c_str(), jid.empty() ? nullptr : jid.data(), static_cast<int>(jid.size()))
    );
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativePutPinned(
    JNIEnv* env,
    jobject /*thiz*/,
    jstring uuid,
    jbyteArray jidBytes,
    jboolean pinned
) {
    if (!ensureApiLoaded() || !g_api.PutPinned) return utf8ToJString(env, "libneonize.so not loaded");
    std::string id = jstringToStdString(env, uuid);
    std::vector<uint8_t> jid = jbyteArrayToVec(env, jidBytes);
    return consumeCString(
        env,
        g_api.PutPinned(id.c_str(), jid.empty() ? nullptr : jid.data(), static_cast<int>(jid.size()), pinned == JNI_TRUE)
    );
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativePutArchived(
    JNIEnv* env,
    jobject /*thiz*/,
    jstring uuid,
    jbyteArray jidBytes,
    jboolean archived
) {
    if (!ensureApiLoaded() || !g_api.PutArchived) return utf8ToJString(env, "libneonize.so not loaded");
    std::string id = jstringToStdString(env, uuid);
    std::vector<uint8_t> jid = jbyteArrayToVec(env, jidBytes);
    return consumeCString(
        env,
        g_api.PutArchived(id.c_str(), jid.empty() ? nullptr : jid.data(), static_cast<int>(jid.size()), archived == JNI_TRUE)
    );
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativePutMutedUntil(
    JNIEnv* env,
    jobject /*thiz*/,
    jstring uuid,
    jbyteArray jidBytes,
    jfloat untilSeconds
) {
    if (!ensureApiLoaded() || !g_api.PutMutedUntil) return utf8ToJString(env, "libneonize.so not loaded");
    std::string id = jstringToStdString(env, uuid);
    std::vector<uint8_t> jid = jbyteArrayToVec(env, jidBytes);
    return consumeCString(
        env,
        g_api.PutMutedUntil(id.c_str(), jid.empty() ? nullptr : jid.data(), static_cast<int>(jid.size()), static_cast<float>(untilSeconds))
    );
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeCallListActive(
    JNIEnv* env,
    jobject /*thiz*/,
    jstring uuid
) {
    if (!ensureApiLoaded() || !g_api.CallListActive) return utf8ToJString(env, "{\"ok\":false,\"error\":\"not loaded\"}");
    std::string id = jstringToStdString(env, uuid);
    return consumeCString(env, g_api.CallListActive(id.c_str()));
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeBuildReaction(
    JNIEnv* env,
    jobject /*thiz*/,
    jstring uuid,
    jbyteArray chatJidBytes,
    jbyteArray senderJidBytes,
    jstring messageId,
    jstring reaction
) {
    if (!ensureApiLoaded() || !g_api.BuildReaction) return nullptr;
    std::string id = jstringToStdString(env, uuid);
    std::vector<uint8_t> chat = jbyteArrayToVec(env, chatJidBytes);
    std::vector<uint8_t> sender = jbyteArrayToVec(env, senderJidBytes);
    std::string mid = jstringToStdString(env, messageId);
    std::string rx = jstringToStdString(env, reaction);
    return consumeBytesReturn(
        env,
        g_api.BuildReaction(
            id.c_str(),
            chat.empty() ? nullptr : chat.data(),
            static_cast<int>(chat.size()),
            sender.empty() ? nullptr : sender.data(),
            static_cast<int>(sender.size()),
            mid.c_str(),
            rx.c_str()
        )
    );
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeIsOnWhatsApp(
    JNIEnv* env,
    jobject /*thiz*/,
    jstring uuid,
    jstring numbersSpaceSeparated
) {
    if (!ensureApiLoaded() || !g_api.IsOnWhatsApp) return nullptr;
    std::string id = jstringToStdString(env, uuid);
    std::string nums = jstringToStdString(env, numbersSpaceSeparated);
    return consumeBytesReturn(env, g_api.IsOnWhatsApp(id.c_str(), nums.c_str()));
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeGetProfilePicture(
    JNIEnv* env,
    jobject /*thiz*/,
    jstring uuid,
    jbyteArray jidBytes,
    jbyteArray paramsBytes
) {
    if (!ensureApiLoaded() || !g_api.GetProfilePicture) return nullptr;
    std::string id = jstringToStdString(env, uuid);
    std::vector<uint8_t> jid = jbyteArrayToVec(env, jidBytes);
    std::vector<uint8_t> params = jbyteArrayToVec(env, paramsBytes);
    return consumeBytesReturn(
        env,
        g_api.GetProfilePicture(
            id.c_str(),
            jid.empty() ? nullptr : jid.data(),
            static_cast<int>(jid.size()),
            params.empty() ? nullptr : params.data(),
            static_cast<int>(params.size())
        )
    );
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeUpload(
    JNIEnv* env,
    jobject /*thiz*/,
    jstring uuid,
    jbyteArray mediaBytes,
    jint mediaType
) {
    if (!ensureApiLoaded() || !g_api.Upload) return nullptr;
    std::string id = jstringToStdString(env, uuid);
    std::vector<uint8_t> media = jbyteArrayToVec(env, mediaBytes);
    return consumeBytesReturn(
        env,
        g_api.Upload(
            id.c_str(),
            media.empty() ? nullptr : media.data(),
            static_cast<int>(media.size()),
            static_cast<int>(mediaType)
        )
    );
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeCallPlace(
    JNIEnv* env,
    jobject /*thiz*/,
    jstring uuid,
    jstring target,
    jint isVideo
) {
    if (!ensureApiLoaded() || !g_api.CallPlace) return utf8ToJString(env, "{\"ok\":false,\"error\":\"not loaded\"}");
    std::string id = jstringToStdString(env, uuid);
    std::string tgt = jstringToStdString(env, target);
    return consumeCString(env, g_api.CallPlace(id.c_str(), tgt.c_str(), static_cast<int>(isVideo)));
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeCallAnswer(JNIEnv* env, jobject, jstring uuid, jstring callId) {
    if (!ensureApiLoaded() || !g_api.CallAnswer) return utf8ToJString(env, "{\"ok\":false,\"error\":\"not loaded\"}");
    std::string id = jstringToStdString(env, uuid);
    std::string cid = jstringToStdString(env, callId);
    return consumeCString(env, g_api.CallAnswer(id.c_str(), cid.c_str()));
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeCallDecline(JNIEnv* env, jobject, jstring uuid, jstring callId) {
    if (!ensureApiLoaded() || !g_api.CallDecline) return utf8ToJString(env, "{\"ok\":false,\"error\":\"not loaded\"}");
    std::string id = jstringToStdString(env, uuid);
    std::string cid = jstringToStdString(env, callId);
    return consumeCString(env, g_api.CallDecline(id.c_str(), cid.c_str()));
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeCallHangup(JNIEnv* env, jobject, jstring uuid, jstring callId) {
    if (!ensureApiLoaded() || !g_api.CallHangup) return utf8ToJString(env, "{\"ok\":false,\"error\":\"not loaded\"}");
    std::string id = jstringToStdString(env, uuid);
    std::string cid = jstringToStdString(env, callId);
    return consumeCString(env, g_api.CallHangup(id.c_str(), cid.c_str()));
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeCallPlayAudio(
    JNIEnv* env, jobject, jstring uuid, jstring callId, jstring path, jint loop
) {
    if (!ensureApiLoaded() || !g_api.CallPlayAudio) return utf8ToJString(env, "{\"ok\":false,\"error\":\"not loaded\"}");
    std::string id = jstringToStdString(env, uuid);
    std::string cid = jstringToStdString(env, callId);
    std::string p = jstringToStdString(env, path);
    return consumeCString(env, g_api.CallPlayAudio(id.c_str(), cid.c_str(), p.c_str(), static_cast<int>(loop)));
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeCallPlayPCMStream(
    JNIEnv* env, jobject, jstring uuid, jstring callId, jstring label, jint prebufFrames
) {
    if (!ensureApiLoaded() || !g_api.CallPlayPCMStream) return utf8ToJString(env, "{\"ok\":false,\"error\":\"not loaded\"}");
    std::string id = jstringToStdString(env, uuid);
    std::string cid = jstringToStdString(env, callId);
    std::string lbl = jstringToStdString(env, label);
    return consumeCString(env, g_api.CallPlayPCMStream(id.c_str(), cid.c_str(), lbl.c_str(), static_cast<int>(prebufFrames)));
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeCallPauseAudio(JNIEnv* env, jobject, jstring uuid, jstring callId) {
    if (!ensureApiLoaded() || !g_api.CallPauseAudio) return utf8ToJString(env, "{\"ok\":false,\"error\":\"not loaded\"}");
    std::string id = jstringToStdString(env, uuid);
    std::string cid = jstringToStdString(env, callId);
    return consumeCString(env, g_api.CallPauseAudio(id.c_str(), cid.c_str()));
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeCallResumeAudio(JNIEnv* env, jobject, jstring uuid, jstring callId) {
    if (!ensureApiLoaded() || !g_api.CallResumeAudio) return utf8ToJString(env, "{\"ok\":false,\"error\":\"not loaded\"}");
    std::string id = jstringToStdString(env, uuid);
    std::string cid = jstringToStdString(env, callId);
    return consumeCString(env, g_api.CallResumeAudio(id.c_str(), cid.c_str()));
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeCallStopAudio(JNIEnv* env, jobject, jstring uuid, jstring callId) {
    if (!ensureApiLoaded() || !g_api.CallStopAudio) return utf8ToJString(env, "{\"ok\":false,\"error\":\"not loaded\"}");
    std::string id = jstringToStdString(env, uuid);
    std::string cid = jstringToStdString(env, callId);
    return consumeCString(env, g_api.CallStopAudio(id.c_str(), cid.c_str()));
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeCallPlayAV(
    JNIEnv* env, jobject, jstring uuid, jstring callId, jstring h264Path, jstring audioPath, jint fps, jint loop
) {
    if (!ensureApiLoaded() || !g_api.CallPlayAV) return utf8ToJString(env, "{\"ok\":false,\"error\":\"not loaded\"}");
    std::string id = jstringToStdString(env, uuid);
    std::string cid = jstringToStdString(env, callId);
    std::string vp = jstringToStdString(env, h264Path);
    std::string ap = jstringToStdString(env, audioPath);
    return consumeCString(
        env,
        g_api.CallPlayAV(
            id.c_str(),
            cid.c_str(),
            vp.c_str(),
            ap.empty() ? nullptr : ap.c_str(),
            static_cast<int>(fps),
            static_cast<int>(loop)
        )
    );
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeCallPlayAVStream(
    JNIEnv* env, jobject, jstring uuid, jstring callId, jstring label, jint fps, jint prebufFrames
) {
    if (!ensureApiLoaded() || !g_api.CallPlayAVStream) return utf8ToJString(env, "{\"ok\":false,\"error\":\"not loaded\"}");
    std::string id = jstringToStdString(env, uuid);
    std::string cid = jstringToStdString(env, callId);
    std::string lbl = jstringToStdString(env, label);
    return consumeCString(
        env,
        g_api.CallPlayAVStream(id.c_str(), cid.c_str(), lbl.c_str(), static_cast<int>(fps), static_cast<int>(prebufFrames))
    );
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeCallStopVideoStream(JNIEnv* env, jobject, jstring uuid, jstring callId) {
    if (!ensureApiLoaded() || !g_api.CallStopVideoStream) return utf8ToJString(env, "{\"ok\":false,\"error\":\"not loaded\"}");
    std::string id = jstringToStdString(env, uuid);
    std::string cid = jstringToStdString(env, callId);
    return consumeCString(env, g_api.CallStopVideoStream(id.c_str(), cid.c_str()));
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeCallStartVideo(JNIEnv* env, jobject, jstring uuid, jstring callId) {
    if (!ensureApiLoaded() || !g_api.CallStartVideo) return utf8ToJString(env, "{\"ok\":false,\"error\":\"not loaded\"}");
    std::string id = jstringToStdString(env, uuid);
    std::string cid = jstringToStdString(env, callId);
    return consumeCString(env, g_api.CallStartVideo(id.c_str(), cid.c_str()));
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeCallAcceptVideo(JNIEnv* env, jobject, jstring uuid, jstring callId) {
    if (!ensureApiLoaded() || !g_api.CallAcceptVideo) return utf8ToJString(env, "{\"ok\":false,\"error\":\"not loaded\"}");
    std::string id = jstringToStdString(env, uuid);
    std::string cid = jstringToStdString(env, callId);
    return consumeCString(env, g_api.CallAcceptVideo(id.c_str(), cid.c_str()));
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeCallStopVideo(JNIEnv* env, jobject, jstring uuid, jstring callId) {
    if (!ensureApiLoaded() || !g_api.CallStopVideo) return utf8ToJString(env, "{\"ok\":false,\"error\":\"not loaded\"}");
    std::string id = jstringToStdString(env, uuid);
    std::string cid = jstringToStdString(env, callId);
    return consumeCString(env, g_api.CallStopVideo(id.c_str(), cid.c_str()));
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeCallRecordAudio(
    JNIEnv* env, jobject, jstring uuid, jstring callId, jstring path
) {
    if (!ensureApiLoaded() || !g_api.CallRecordAudio) return utf8ToJString(env, "{\"ok\":false,\"error\":\"not loaded\"}");
    std::string id = jstringToStdString(env, uuid);
    std::string cid = jstringToStdString(env, callId);
    std::string p = jstringToStdString(env, path);
    return consumeCString(env, g_api.CallRecordAudio(id.c_str(), cid.c_str(), p.c_str()));
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeCallRecordVideo(
    JNIEnv* env, jobject, jstring uuid, jstring callId, jstring path
) {
    if (!ensureApiLoaded() || !g_api.CallRecordVideo) return utf8ToJString(env, "{\"ok\":false,\"error\":\"not loaded\"}");
    std::string id = jstringToStdString(env, uuid);
    std::string cid = jstringToStdString(env, callId);
    std::string p = jstringToStdString(env, path);
    return consumeCString(env, g_api.CallRecordVideo(id.c_str(), cid.c_str(), p.c_str()));
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeCallSendReaction(
    JNIEnv* env, jobject, jstring uuid, jstring callId, jstring reaction
) {
    if (!ensureApiLoaded() || !g_api.CallSendReaction) return utf8ToJString(env, "{\"ok\":false,\"error\":\"not loaded\"}");
    std::string id = jstringToStdString(env, uuid);
    std::string cid = jstringToStdString(env, callId);
    std::string rx = jstringToStdString(env, reaction);
    return consumeCString(env, g_api.CallSendReaction(id.c_str(), cid.c_str(), rx.c_str()));
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeCallStartMicStream(JNIEnv* env, jobject, jstring uuid, jstring callId) {
    if (!ensureApiLoaded() || !g_api.CallStartMicStream) return utf8ToJString(env, "{\"ok\":false,\"error\":\"not loaded\"}");
    std::string id = jstringToStdString(env, uuid);
    std::string cid = jstringToStdString(env, callId);
    return consumeCString(env, g_api.CallStartMicStream(id.c_str(), cid.c_str()));
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeCallStopMicStream(JNIEnv* env, jobject, jstring uuid, jstring callId) {
    if (!ensureApiLoaded() || !g_api.CallStopMicStream) return utf8ToJString(env, "{\"ok\":false,\"error\":\"not loaded\"}");
    std::string id = jstringToStdString(env, uuid);
    std::string cid = jstringToStdString(env, callId);
    return consumeCString(env, g_api.CallStopMicStream(id.c_str(), cid.c_str()));
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeCallSetAudioMix(
    JNIEnv* env, jobject, jstring uuid, jstring callId, jstring mode, jint micGainPct, jint mediaGainPct, jint micMuted
) {
    if (!ensureApiLoaded() || !g_api.CallSetAudioMix) return utf8ToJString(env, "{\"ok\":false,\"error\":\"not loaded\"}");
    std::string id = jstringToStdString(env, uuid);
    std::string cid = jstringToStdString(env, callId);
    std::string m = jstringToStdString(env, mode);
    return consumeCString(
        env,
        g_api.CallSetAudioMix(
            id.c_str(),
            cid.c_str(),
            m.c_str(),
            static_cast<int>(micGainPct),
            static_cast<int>(mediaGainPct),
            static_cast<int>(micMuted)
        )
    );
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeCallStartRemoteAudioStream(JNIEnv* env, jobject, jstring uuid, jstring callId) {
    if (!ensureApiLoaded() || !g_api.CallStartRemoteAudioStream) return utf8ToJString(env, "{\"ok\":false,\"error\":\"not loaded\"}");
    std::string id = jstringToStdString(env, uuid);
    std::string cid = jstringToStdString(env, callId);
    return consumeCString(env, g_api.CallStartRemoteAudioStream(id.c_str(), cid.c_str()));
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeCallStartRemoteVideoStream(JNIEnv* env, jobject, jstring uuid, jstring callId) {
    if (!ensureApiLoaded() || !g_api.CallStartRemoteVideoStream) return utf8ToJString(env, "{\"ok\":false,\"error\":\"not loaded\"}");
    std::string id = jstringToStdString(env, uuid);
    std::string cid = jstringToStdString(env, callId);
    return consumeCString(env, g_api.CallStartRemoteVideoStream(id.c_str(), cid.c_str()));
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeCallStartCameraVideoStream(
    JNIEnv* env, jobject, jstring uuid, jstring callId, jint fps
) {
    if (!ensureApiLoaded() || !g_api.CallStartCameraVideoStream) return utf8ToJString(env, "{\"ok\":false,\"error\":\"not loaded\"}");
    std::string id = jstringToStdString(env, uuid);
    std::string cid = jstringToStdString(env, callId);
    return consumeCString(env, g_api.CallStartCameraVideoStream(id.c_str(), cid.c_str(), static_cast<int>(fps)));
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeCallStopCameraVideoStream(JNIEnv* env, jobject, jstring uuid, jstring callId) {
    if (!ensureApiLoaded() || !g_api.CallStopCameraVideoStream) return utf8ToJString(env, "{\"ok\":false,\"error\":\"not loaded\"}");
    std::string id = jstringToStdString(env, uuid);
    std::string cid = jstringToStdString(env, callId);
    return consumeCString(env, g_api.CallStopCameraVideoStream(id.c_str(), cid.c_str()));
}

// ---- Extended Messaging, Profile, Privacy, Group, Community & Newsletter JNI ----

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeBuildEdit(
    JNIEnv* env, jobject, jstring uuid, jbyteArray chatJidBytes, jstring msgId, jbyteArray newContentBytes
) {
    if (!ensureApiLoaded() || !g_api.BuildEdit) return nullptr;
    std::string id = jstringToStdString(env, uuid);
    std::vector<uint8_t> chat = jbyteArrayToVec(env, chatJidBytes);
    std::string mid = jstringToStdString(env, msgId);
    std::vector<uint8_t> msg = jbyteArrayToVec(env, newContentBytes);
    return consumeBytesReturn(
        env,
        g_api.BuildEdit(
            id.c_str(),
            chat.empty() ? nullptr : chat.data(),
            static_cast<int>(chat.size()),
            mid.c_str(),
            msg.empty() ? nullptr : msg.data(),
            static_cast<int>(msg.size())
        )
    );
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeBuildRevoke(
    JNIEnv* env, jobject, jstring uuid, jbyteArray chatJidBytes, jbyteArray senderJidBytes, jstring msgId
) {
    if (!ensureApiLoaded() || !g_api.BuildRevoke) return nullptr;
    std::string id = jstringToStdString(env, uuid);
    std::vector<uint8_t> chat = jbyteArrayToVec(env, chatJidBytes);
    std::vector<uint8_t> sender = jbyteArrayToVec(env, senderJidBytes);
    std::string mid = jstringToStdString(env, msgId);
    return consumeBytesReturn(
        env,
        g_api.BuildRevoke(
            id.c_str(),
            chat.empty() ? nullptr : chat.data(),
            static_cast<int>(chat.size()),
            sender.empty() ? nullptr : sender.data(),
            static_cast<int>(sender.size()),
            mid.c_str()
        )
    );
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativePinMessage(
    JNIEnv* env, jobject, jstring uuid, jbyteArray chatJidBytes, jbyteArray senderJidBytes, jstring msgId, jint seconds
) {
    if (!ensureApiLoaded() || !g_api.PinMessage) return nullptr;
    std::string id = jstringToStdString(env, uuid);
    std::vector<uint8_t> chat = jbyteArrayToVec(env, chatJidBytes);
    std::vector<uint8_t> sender = jbyteArrayToVec(env, senderJidBytes);
    std::string mid = jstringToStdString(env, msgId);
    return consumeBytesReturn(
        env,
        g_api.PinMessage(
            id.c_str(),
            chat.empty() ? nullptr : chat.data(),
            static_cast<int>(chat.size()),
            sender.empty() ? nullptr : sender.data(),
            static_cast<int>(sender.size()),
            mid.c_str(),
            static_cast<int>(seconds)
        )
    );
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeSetDefaultDisappearingTimer(
    JNIEnv* env, jobject, jstring uuid, jlong timerNanos
) {
    if (!ensureApiLoaded() || !g_api.SetDefaultDisappearingTimer) return utf8ToJString(env, "symbol unavailable");
    std::string id = jstringToStdString(env, uuid);
    return consumeCString(env, g_api.SetDefaultDisappearingTimer(id.c_str(), static_cast<int64_t>(timerNanos)));
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeSetDisappearingTimer(
    JNIEnv* env, jobject, jstring uuid, jbyteArray jidBytes, jlong timerNanos, jlong settingTsMillis
) {
    if (!ensureApiLoaded() || !g_api.SetDisappearingTimer) return utf8ToJString(env, "symbol unavailable");
    std::string id = jstringToStdString(env, uuid);
    std::vector<uint8_t> jid = jbyteArrayToVec(env, jidBytes);
    return consumeCString(
        env,
        g_api.SetDisappearingTimer(
            id.c_str(),
            jid.empty() ? nullptr : jid.data(),
            static_cast<int>(jid.size()),
            static_cast<int64_t>(timerNanos),
            static_cast<int64_t>(settingTsMillis)
        )
    );
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeGetUserInfo(JNIEnv* env, jobject, jstring uuid, jbyteArray jidArrayBytes) {
    return callIdBufBytes(env, g_api.GetUserInfo, uuid, jidArrayBytes);
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeSetProfilePhoto(JNIEnv* env, jobject, jstring uuid, jbyteArray photoBytes) {
    return callIdBufBytes(env, g_api.SetProfilePhoto, uuid, photoBytes);
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeSetPushName(JNIEnv* env, jobject, jstring uuid, jstring name) {
    if (!ensureApiLoaded() || !g_api.SetPushName) return utf8ToJString(env, "symbol unavailable");
    std::string id = jstringToStdString(env, uuid);
    std::string nm = jstringToStdString(env, name);
    return consumeCString(env, g_api.SetPushName(id.c_str(), nm.c_str()));
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeSetStatusMessage(
    JNIEnv* env, jobject, jstring uuid, jstring msg, jstring emoji, jint seconds
) {
    if (!ensureApiLoaded() || !g_api.SetStatusMessage) return utf8ToJString(env, "symbol unavailable");
    std::string id = jstringToStdString(env, uuid);
    std::string m = jstringToStdString(env, msg);
    std::string e = jstringToStdString(env, emoji);
    return consumeCString(env, g_api.SetStatusMessage(id.c_str(), m.c_str(), e.c_str(), static_cast<int>(seconds)));
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeGetContactQRLink(JNIEnv* env, jobject, jstring uuid, jboolean revoke) {
    return callIdBoolBytes(env, g_api.GetContactQRLink, uuid, revoke);
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeResolveContactQRLink(JNIEnv* env, jobject, jstring uuid, jstring code) {
    return callIdStrBytes(env, g_api.ResolveContactQRLink, uuid, code);
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeGetPrivacySettings(JNIEnv* env, jobject, jstring uuid) {
    return callIdOnlyBytes(env, g_api.GetPrivacySettings, uuid);
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeTryFetchPrivacySettings(JNIEnv* env, jobject, jstring uuid, jboolean ignoreCache) {
    return callIdBoolBytes(env, g_api.TryFetchPrivacySettings, uuid, ignoreCache);
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeSetPrivacySetting(JNIEnv* env, jobject, jstring uuid, jstring name, jstring value) {
    if (!ensureApiLoaded() || !g_api.SetPrivacySetting) return nullptr;
    std::string id = jstringToStdString(env, uuid);
    std::string k = jstringToStdString(env, name);
    std::string v = jstringToStdString(env, value);
    return consumeBytesReturn(env, g_api.SetPrivacySetting(id.c_str(), k.c_str(), v.c_str()));
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeGetStatusPrivacy(JNIEnv* env, jobject, jstring uuid) {
    return callIdOnlyBytes(env, g_api.GetStatusPrivacy, uuid);
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeGetBlocklist(JNIEnv* env, jobject, jstring uuid, jstring dhash) {
    return callIdStrBytes(env, g_api.GetBlocklist, uuid, dhash);
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeUpdateBlocklist(
    JNIEnv* env, jobject, jstring uuid, jbyteArray jidBytes, jstring action, jstring dhash
) {
    if (!ensureApiLoaded() || !g_api.UpdateBlocklist) return nullptr;
    std::string id = jstringToStdString(env, uuid);
    std::vector<uint8_t> jid = jbyteArrayToVec(env, jidBytes);
    std::string act = jstringToStdString(env, action);
    std::string dh = jstringToStdString(env, dhash);
    return consumeBytesReturn(
        env,
        g_api.UpdateBlocklist(id.c_str(), jid.empty() ? nullptr : jid.data(), static_cast<int>(jid.size()), act.c_str(), dh.c_str())
    );
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeGetGroupInfo(JNIEnv* env, jobject, jstring uuid, jbyteArray jidBytes) {
    return callIdBufBytes(env, g_api.GetGroupInfo, uuid, jidBytes);
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeGetGroupInfoFromLink(JNIEnv* env, jobject, jstring uuid, jstring code) {
    return callIdStrBytes(env, g_api.GetGroupInfoFromLink, uuid, code);
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeCreateGroup(JNIEnv* env, jobject, jstring uuid, jbyteArray reqCreateGroupBytes) {
    return callIdBufBytes(env, g_api.CreateGroup, uuid, reqCreateGroupBytes);
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeLeaveGroup(JNIEnv* env, jobject, jstring uuid, jbyteArray jidBytes) {
    return callIdBufStr(env, g_api.LeaveGroup, uuid, jidBytes);
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeGetGroupInviteLink(
    JNIEnv* env, jobject, jstring uuid, jbyteArray jidBytes, jboolean revoke
) {
    if (!ensureApiLoaded() || !g_api.GetGroupInviteLink) return nullptr;
    std::string id = jstringToStdString(env, uuid);
    std::vector<uint8_t> jid = jbyteArrayToVec(env, jidBytes);
    return consumeBytesReturn(
        env,
        g_api.GetGroupInviteLink(id.c_str(), jid.empty() ? nullptr : jid.data(), static_cast<int>(jid.size()), revoke == JNI_TRUE)
    );
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeJoinGroupWithLink(JNIEnv* env, jobject, jstring uuid, jstring code) {
    return callIdStrBytes(env, g_api.JoinGroupWithLink, uuid, code);
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeUpdateGroupParticipants(
    JNIEnv* env, jobject, jstring uuid, jbyteArray jidBytes, jbyteArray participantsJidsBytes, jstring action
) {
    if (!ensureApiLoaded() || !g_api.UpdateGroupParticipants) return nullptr;
    std::string id = jstringToStdString(env, uuid);
    std::vector<uint8_t> jid = jbyteArrayToVec(env, jidBytes);
    std::vector<uint8_t> parts = jbyteArrayToVec(env, participantsJidsBytes);
    std::string act = jstringToStdString(env, action);
    return consumeBytesReturn(
        env,
        g_api.UpdateGroupParticipants(
            id.c_str(),
            jid.empty() ? nullptr : jid.data(),
            static_cast<int>(jid.size()),
            parts.empty() ? nullptr : parts.data(),
            static_cast<int>(parts.size()),
            act.c_str()
        )
    );
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeSetGroupName(JNIEnv* env, jobject, jstring uuid, jbyteArray jidBytes, jstring name) {
    return callIdBufCStrStr(env, g_api.SetGroupName, uuid, jidBytes, name);
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeSetGroupPhoto(
    JNIEnv* env, jobject, jstring uuid, jbyteArray jidBytes, jbyteArray photoBytes
) {
    if (!ensureApiLoaded() || !g_api.SetGroupPhoto) return nullptr;
    std::string id = jstringToStdString(env, uuid);
    std::vector<uint8_t> jid = jbyteArrayToVec(env, jidBytes);
    std::vector<uint8_t> photo = jbyteArrayToVec(env, photoBytes);
    return consumeBytesReturn(
        env,
        g_api.SetGroupPhoto(
            id.c_str(),
            jid.empty() ? nullptr : jid.data(),
            static_cast<int>(jid.size()),
            photo.empty() ? nullptr : photo.data(),
            static_cast<int>(photo.size())
        )
    );
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeSetGroupTopic(
    JNIEnv* env, jobject, jstring uuid, jbyteArray jidBytes, jstring prevId, jstring newId, jstring topic
) {
    if (!ensureApiLoaded() || !g_api.SetGroupTopic) return utf8ToJString(env, "symbol unavailable");
    std::string id = jstringToStdString(env, uuid);
    std::vector<uint8_t> jid = jbyteArrayToVec(env, jidBytes);
    std::string p = jstringToStdString(env, prevId);
    std::string n = jstringToStdString(env, newId);
    std::string t = jstringToStdString(env, topic);
    return consumeCString(
        env,
        g_api.SetGroupTopic(id.c_str(), jid.empty() ? nullptr : jid.data(), static_cast<int>(jid.size()), p.c_str(), n.c_str(), t.c_str())
    );
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeSetGroupAnnounce(
    JNIEnv* env, jobject, jstring uuid, jbyteArray jidBytes, jboolean announce
) {
    return callIdBufBoolStr(env, g_api.SetGroupAnnounce, uuid, jidBytes, announce);
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeSetGroupLocked(
    JNIEnv* env, jobject, jstring uuid, jbyteArray jidBytes, jboolean locked
) {
    return callIdBufBoolStr(env, g_api.SetGroupLocked, uuid, jidBytes, locked);
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeSetGroupJoinApprovalMode(
    JNIEnv* env, jobject, jstring uuid, jbyteArray jidBytes, jboolean mode
) {
    return callIdBufBoolStr(env, g_api.SetGroupJoinApprovalMode, uuid, jidBytes, mode);
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeSetGroupMemberAddMode(
    JNIEnv* env, jobject, jstring uuid, jbyteArray jidBytes, jstring mode
) {
    return callIdBufCStrStr(env, g_api.SetGroupMemberAddMode, uuid, jidBytes, mode);
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeGetSubGroups(JNIEnv* env, jobject, jstring uuid, jbyteArray jidBytes) {
    return callIdBufBytes(env, g_api.GetSubGroups, uuid, jidBytes);
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeGetLinkedGroupsParticipants(
    JNIEnv* env, jobject, jstring uuid, jbyteArray jidBytes
) {
    return callIdBufBytes(env, g_api.GetLinkedGroupsParticipants, uuid, jidBytes);
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeLinkGroup(
    JNIEnv* env, jobject, jstring uuid, jbyteArray parentJidBytes, jbyteArray childJidBytes
) {
    return callIdTwoBufStr(env, g_api.LinkGroup, uuid, parentJidBytes, childJidBytes);
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeUnlinkGroup(
    JNIEnv* env, jobject, jstring uuid, jbyteArray parentJidBytes, jbyteArray childJidBytes
) {
    return callIdTwoBufStr(env, g_api.UnlinkGroup, uuid, parentJidBytes, childJidBytes);
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeGetSubscribedNewsletters(JNIEnv* env, jobject, jstring uuid) {
    return callIdOnlyBytes(env, g_api.GetSubscribedNewsletters, uuid);
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeCreateNewsletter(JNIEnv* env, jobject, jstring uuid, jbyteArray paramsBytes) {
    return callIdBufBytes(env, g_api.CreateNewsletter, uuid, paramsBytes);
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeGetNewsletterInfo(JNIEnv* env, jobject, jstring uuid, jbyteArray jidBytes) {
    return callIdBufBytes(env, g_api.GetNewsletterInfo, uuid, jidBytes);
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeGetNewsletterInfoWithInvite(JNIEnv* env, jobject, jstring uuid, jstring key) {
    return callIdStrBytes(env, g_api.GetNewsletterInfoWithInvite, uuid, key);
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeGetNewsletterMessages(
    JNIEnv* env, jobject, jstring uuid, jbyteArray jidBytes, jint count, jint before
) {
    if (!ensureApiLoaded() || !g_api.GetNewsletterMessages) return nullptr;
    std::string id = jstringToStdString(env, uuid);
    std::vector<uint8_t> jid = jbyteArrayToVec(env, jidBytes);
    return consumeBytesReturn(
        env,
        g_api.GetNewsletterMessages(
            id.c_str(),
            jid.empty() ? nullptr : jid.data(),
            static_cast<int>(jid.size()),
            static_cast<int>(count),
            static_cast<int>(before)
        )
    );
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeGetNewsletterMessageUpdate(
    JNIEnv* env, jobject, jstring uuid, jbyteArray jidBytes, jint count, jint since, jint after
) {
    if (!ensureApiLoaded() || !g_api.GetNewsletterMessageUpdate) return nullptr;
    std::string id = jstringToStdString(env, uuid);
    std::vector<uint8_t> jid = jbyteArrayToVec(env, jidBytes);
    return consumeBytesReturn(
        env,
        g_api.GetNewsletterMessageUpdate(
            id.c_str(),
            jid.empty() ? nullptr : jid.data(),
            static_cast<int>(jid.size()),
            static_cast<int>(count),
            static_cast<int>(since),
            static_cast<int>(after)
        )
    );
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeFollowNewsletter(JNIEnv* env, jobject, jstring uuid, jbyteArray jidBytes) {
    return callIdBufStr(env, g_api.FollowNewsletter, uuid, jidBytes);
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeUnfollowNewsletter(JNIEnv* env, jobject, jstring uuid, jbyteArray jidBytes) {
    return callIdBufStr(env, g_api.UnfollowNewsletter, uuid, jidBytes);
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeNewsletterToggleMute(
    JNIEnv* env, jobject, jstring uuid, jbyteArray jidBytes, jboolean mute
) {
    return callIdBufBoolStr(env, g_api.NewsletterToggleMute, uuid, jidBytes, mute);
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeNewsletterSubscribeLiveUpdates(
    JNIEnv* env, jobject, jstring uuid, jbyteArray jidBytes
) {
    return callIdBufBytes(env, g_api.NewsletterSubscribeLiveUpdates, uuid, jidBytes);
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeNewsletterMarkViewed(
    JNIEnv* env, jobject, jstring uuid, jbyteArray jidBytes, jbyteArray serverIdsByteArray
) {
    return callIdTwoBufStr(env, g_api.NewsletterMarkViewed, uuid, jidBytes, serverIdsByteArray);
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeNewsletterSendReaction(
    JNIEnv* env, jobject, jstring uuid, jbyteArray jidBytes, jint serverId, jstring reaction, jstring msgId
) {
    if (!ensureApiLoaded() || !g_api.NewsletterSendReaction) return utf8ToJString(env, "symbol unavailable");
    std::string id = jstringToStdString(env, uuid);
    std::vector<uint8_t> jid = jbyteArrayToVec(env, jidBytes);
    std::string rx = jstringToStdString(env, reaction);
    std::string mid = jstringToStdString(env, msgId);
    return consumeCString(
        env,
        g_api.NewsletterSendReaction(
            id.c_str(),
            jid.empty() ? nullptr : jid.data(),
            static_cast<int>(jid.size()),
            static_cast<int>(serverId),
            rx.c_str(),
            mid.c_str()
        )
    );
}

extern "C" JNIEXPORT jbyteArray JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeUploadNewsletter(
    JNIEnv* env, jobject, jstring uuid, jbyteArray dataBytes, jint appInfo
) {
    if (!ensureApiLoaded() || !g_api.UploadNewsletter) return nullptr;
    std::string id = jstringToStdString(env, uuid);
    std::vector<uint8_t> data = jbyteArrayToVec(env, dataBytes);
    return consumeBytesReturn(
        env,
        g_api.UploadNewsletter(id.c_str(), data.empty() ? nullptr : data.data(), static_cast<int>(data.size()), static_cast<int>(appInfo))
    );
}

extern "C" JNIEXPORT jstring JNICALL
Java_kt_sanatani_wapower_jni_NeonizeBridge_nativeRejectCall(
    JNIEnv* env, jobject, jstring uuid, jbyteArray jidBytes, jstring callId
) {
    return callIdBufCStrStr(env, g_api.RejectCall, uuid, jidBytes, callId);
}
