// SladkiyVpnCore.java: вызовы туда и обратно.
#include <jni.h>
#include <stdint.h>
#include <stdlib.h>

extern char *sgStart(int fd, char *config, int wireguard);
extern void sgStop(void);
extern void sgTraffic(int64_t *rx, int64_t *tx);
extern char *sgProbe(char *config, int wireguard, char *addresses, char *url, char *pageIP, int timeoutMs, int64_t *ms);

static JavaVM *vm;
static jclass core;
static jmethodID protect;

JNIEXPORT jint JNI_OnLoad(JavaVM *v, void *reserved) {
    JNIEnv *env;
    vm = v;
    if ((*v)->GetEnv(v, (void **) &env, JNI_VERSION_1_6) != JNI_OK) return JNI_ERR;
    jclass c = (*env)->FindClass(env, "org/telegram/messenger/SladkiyVpnCore");
    if (!c) return JNI_ERR;
    core = (*env)->NewGlobalRef(env, c);
    protect = (*env)->GetStaticMethodID(env, core, "protect", "(I)Z");
    return core && protect ? JNI_VERSION_1_6 : JNI_ERR;
}

// Зовут потоки Go: их надо подключить к Java и отключить обратно.
int sg_protect(int fd) {
    JNIEnv *env = NULL;
    int attached = 0;
    if (!vm) return 0;
    if ((*vm)->GetEnv(vm, (void **) &env, JNI_VERSION_1_6) != JNI_OK) {
        if ((*vm)->AttachCurrentThread(vm, &env, NULL) != JNI_OK) return 0;
        attached = 1;
    }
    jboolean ok = (*env)->CallStaticBooleanMethod(env, core, protect, (jint) fd);
    if ((*env)->ExceptionCheck(env)) {
        (*env)->ExceptionClear(env);
        ok = JNI_FALSE;
    }
    if (attached) (*vm)->DetachCurrentThread(vm);
    return ok ? 1 : 0;
}

static jstring take(JNIEnv *env, char *s) {
    if (!s) return NULL;
    jstring r = (*env)->NewStringUTF(env, s);
    free(s);
    return r;
}

JNIEXPORT jstring JNICALL Java_org_telegram_messenger_SladkiyVpnCore_start(JNIEnv *env, jclass c, jint fd, jstring config, jboolean wireguard) {
    const char *s = (*env)->GetStringUTFChars(env, config, NULL);
    char *e = sgStart(fd, (char *) s, wireguard);
    (*env)->ReleaseStringUTFChars(env, config, s);
    return take(env, e);
}

JNIEXPORT void JNICALL Java_org_telegram_messenger_SladkiyVpnCore_stop(JNIEnv *env, jclass c) {
    sgStop();
}

JNIEXPORT jlongArray JNICALL Java_org_telegram_messenger_SladkiyVpnCore_traffic(JNIEnv *env, jclass c) {
    int64_t rx = 0, tx = 0;
    sgTraffic(&rx, &tx);
    jlong v[2] = {rx, tx};
    jlongArray a = (*env)->NewLongArray(env, 2);
    if (a) (*env)->SetLongArrayRegion(env, a, 0, 2, v);
    return a;
}

JNIEXPORT jlong JNICALL Java_org_telegram_messenger_SladkiyVpnCore_probe(JNIEnv *env, jclass c, jstring config, jboolean wireguard,
                                                                        jstring addresses, jstring url, jstring pageIP, jint timeoutMs) {
    const char *s = (*env)->GetStringUTFChars(env, config, NULL);
    const char *a = (*env)->GetStringUTFChars(env, addresses, NULL);
    const char *u = (*env)->GetStringUTFChars(env, url, NULL);
    const char *p = (*env)->GetStringUTFChars(env, pageIP, NULL);
    int64_t ms = 0;
    char *e = sgProbe((char *) s, wireguard, (char *) a, (char *) u, (char *) p, timeoutMs, &ms);
    (*env)->ReleaseStringUTFChars(env, config, s);
    (*env)->ReleaseStringUTFChars(env, addresses, a);
    (*env)->ReleaseStringUTFChars(env, url, u);
    (*env)->ReleaseStringUTFChars(env, pageIP, p);
    if (e) {
        free(e);
        return -1;
    }
    return ms;
}
