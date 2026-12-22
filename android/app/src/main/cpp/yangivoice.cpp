// JNI bridge between uz.yangialifbo.keyboard.voice.NativeTinyAsr and tinyasr's C API.
// Handles are raw pointers passed as jlong. Strings returned by tinyasr are owned by the
// object they came from, so they are copied into a Java string immediately.
#ifndef _GNU_SOURCE
#define _GNU_SOURCE
#endif
#include <jni.h>
#include <sched.h>
#include <stdio.h>
#include <stdlib.h>
#include <string>
#include <android/log.h>
#include "tinyasr.h"

#define TAG "YangiVoice"

namespace {
jstring json(JNIEnv *env, const char *s) { return s ? env->NewStringUTF(s) : nullptr; }
std::string str(JNIEnv *env, jstring j) {
    if (!j) return "";
    const char *c = env->GetStringUTFChars(j, nullptr);
    std::string s(c ? c : "");
    if (c) env->ReleaseStringUTFChars(j, c);
    return s;
}
void throwIllegalState(JNIEnv *env, const char *msg) {
    jclass c = env->FindClass("java/lang/IllegalStateException");
    if (c) env->ThrowNew(c, msg);
}
}  // namespace

extern "C" {

#define FN(name) JNIEXPORT JNICALL Java_uz_yangialifbo_keyboard_voice_NativeTinyAsr_##name

JNIEXPORT jint FN(nativeVersion)(JNIEnv *, jclass) { return (jint)tinyasr_version(); }

JNIEXPORT jlong FN(nativeLoad)(JNIEnv *env, jclass, jstring asrPath, jstring vadPath) {
    char err[512] = {0};
    std::string a = str(env, asrPath), v = str(env, vadPath);
    tinyasr_models *m = tinyasr_load_file(a.c_str(), v.c_str(), err, sizeof err);
    if (!m) { throwIllegalState(env, err[0] ? err : "tinyasr_load_file failed"); return 0; }
    return (jlong)(intptr_t)m;
}

JNIEXPORT void FN(nativeFree)(JNIEnv *, jclass, jlong m) { tinyasr_free((tinyasr_models *)(intptr_t)m); }

JNIEXPORT void FN(nativeSetThreads)(JNIEnv *, jclass, jlong m, jint n) {
    tinyasr_set_threads((tinyasr_models *)(intptr_t)m, (uint32_t)n);
}

JNIEXPORT jstring FN(nativeLangs)(JNIEnv *env, jclass, jlong m) {
    auto *mm = (const tinyasr_models *)(intptr_t)m;
    std::string out;
    for (uint32_t i = 0, n = tinyasr_lang_count(mm); i < n; i++) {
        if (i) out += ",";
        const char *l = tinyasr_lang(mm, i);
        if (l) out += l;
    }
    return env->NewStringUTF(out.c_str());
}

// Pins the calling thread to the fastest cores (tinyasr.h recommends it) and returns how many.
JNIEXPORT jint FN(nativePinBigCores)(JNIEnv *, jclass) {
    int cap[CPU_SETSIZE], n = 0, max = 0, big = 0;
    for (; n < CPU_SETSIZE; n++) {
        char path[64];
        snprintf(path, sizeof path, "/sys/devices/system/cpu/cpu%d/cpu_capacity", n);
        FILE *f = fopen(path, "r");
        if (f == nullptr) break;
        if (fscanf(f, "%d", &cap[n]) != 1) cap[n] = 0;
        fclose(f);
        if (cap[n] > max) max = cap[n];
    }
    cpu_set_t set;
    CPU_ZERO(&set);
    for (int i = 0; i < n; i++) if (max > 0 && cap[i] * 10 >= max * 9) { CPU_SET(i, &set); big++; }
    if (big > 0) sched_setaffinity(0, sizeof set, &set);
    return big;
}

JNIEXPORT jlong FN(nativeSessionNew)(JNIEnv *env, jclass, jlong m, jstring langs, jint beam, jboolean lowCpu) {
    std::string l = str(env, langs);
    return (jlong)(intptr_t)tinyasr_session_new((const tinyasr_models *)(intptr_t)m,
                                                l.empty() ? nullptr : l.c_str(), nullptr, nullptr,
                                                (uint32_t)beam, lowCpu ? 1 : 0);
}

JNIEXPORT jstring FN(nativeSessionPush)(JNIEnv *env, jclass, jlong s, jfloatArray pcm, jint n) {
    jfloat *p = env->GetFloatArrayElements(pcm, nullptr);
    const char *r = tinyasr_session_push((tinyasr_session *)(intptr_t)s, p, (size_t)n);
    jstring out = json(env, r);
    env->ReleaseFloatArrayElements(pcm, p, JNI_ABORT);
    return out;
}

JNIEXPORT jstring FN(nativeSessionFinish)(JNIEnv *env, jclass, jlong s) {
    return json(env, tinyasr_session_finish((tinyasr_session *)(intptr_t)s));
}

JNIEXPORT void FN(nativeSessionFree)(JNIEnv *, jclass, jlong s) { tinyasr_session_free((tinyasr_session *)(intptr_t)s); }

JNIEXPORT jlong FN(nativeFileNew)(JNIEnv *env, jclass, jlong m, jstring langs, jint beam) {
    std::string l = str(env, langs);
    return (jlong)(intptr_t)tinyasr_file_new((const tinyasr_models *)(intptr_t)m, l.empty() ? nullptr : l.c_str(), (uint32_t)beam);
}

JNIEXPORT void FN(nativeFilePush)(JNIEnv *env, jclass, jlong f, jfloatArray pcm, jint n) {
    jfloat *p = env->GetFloatArrayElements(pcm, nullptr);
    tinyasr_file_push((tinyasr_file *)(intptr_t)f, p, (size_t)n);
    env->ReleaseFloatArrayElements(pcm, p, JNI_ABORT);
}

JNIEXPORT void FN(nativeFileFinish)(JNIEnv *, jclass, jlong f) { tinyasr_file_finish((tinyasr_file *)(intptr_t)f); }

JNIEXPORT jstring FN(nativeFileNext)(JNIEnv *env, jclass, jlong f) {
    return json(env, tinyasr_file_next((tinyasr_file *)(intptr_t)f));
}

JNIEXPORT void FN(nativeFileFree)(JNIEnv *, jclass, jlong f) { tinyasr_file_free((tinyasr_file *)(intptr_t)f); }

}  // extern "C"
