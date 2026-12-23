/*
 * libldqstatshim —— 只为修复一个 JNI 符号名拼写错误而存在的转发层。
 *
 * 背景（2026-12-13 定位）：
 *   Java 侧声明  LibFreeRDP.freerdp_get_connection_stats(long)
 *   规范 mangled 名应为  Java_com_freerdp_freerdpcore_services_LibFreeRDP_freerdp_1get_1connection_1stats
 *   但 libfreerdp-android.so 里导出的是
 *                        Java_com_freerdp_freerdpcore_services_LibFreeRDP_freerdp_1get_1connection_stats
 *   （android_freerdp.c 第 1516 行把 "_1connection_1stats" 写成了 "_1connection_stats"）
 *
 *   名字对不上，ART 在**任何设备**（真机同样）都绑不上这个 native 方法，
 *   于是 HUD 的帧率/码率/RTT 永远是空的、或报 UnsatisfiedLinkError。
 *
 *   已确认 ELF 符号表本身是完好的：27 个导出符号在 .gnu.hash 里全部可达。
 *   所以这里不改 .so，也不重编 FreeRDP，而是：
 *     - 本转发库在 FreeRDP 库加载后 dlsym 拿到那个「错名」函数指针；
 *     - 用正确的 JNI 名字对外暴露，转发调用。
 *   参数表 (JNIEnv*, jclass, jlong) -> jlongArray 与目标函数完全一致，可直接转调。
 */
#include <jni.h>
#include <dlfcn.h>
#include <android/log.h>

#define TAG "LdqStatsShim"

/* .so 里实际导出的（拼错的那个）符号名 */
#define TARGET_SYM \
    "Java_com_freerdp_freerdpcore_services_LibFreeRDP_freerdp_1get_1connection_stats"

typedef jlongArray (*ldq_stats_fn)(JNIEnv *, jclass, jlong);

static ldq_stats_fn g_fn = NULL;
static int g_state = 0; /* 0 = 还没找过, 1 = 已找到, -1 = 找过但失败 */

static ldq_stats_fn ldq_resolve(void)
{
    if (g_state == 1) {
        return g_fn;
    }
    if (g_state == -1) {
        return NULL;
    }

    /* RTLD_NOLOAD：只要已加载就直接拿句柄，绝不重复加载一份 */
    void *h = dlopen("libfreerdp-android.so", RTLD_NOW | RTLD_NOLOAD);
    if (h == NULL) {
        __android_log_print(ANDROID_LOG_WARN, TAG,
                            "RTLD_NOLOAD 未命中，改为常规 dlopen：%s",
                            dlerror() ? dlerror() : "?");
        h = dlopen("libfreerdp-android.so", RTLD_NOW);
    }
    if (h != NULL) {
        g_fn = (ldq_stats_fn) dlsym(h, TARGET_SYM);
    }
    if (g_fn == NULL) {
        /* 最后兜底：全命名空间查一次 */
        g_fn = (ldq_stats_fn) dlsym(RTLD_DEFAULT, TARGET_SYM);
    }

    if (g_fn != NULL) {
        g_state = 1;
        __android_log_print(ANDROID_LOG_INFO, TAG,
                            "已绑定统计函数 @%p", (void *) g_fn);
        return g_fn;
    }

    g_state = -1;
    __android_log_print(ANDROID_LOG_ERROR, TAG, "dlsym 失败：%s：%s",
                        TARGET_SYM, dlerror() ? dlerror() : "?");
    return NULL;
}

JNIEXPORT jlongArray JNICALL
Java_com_ldq_rdp_rdp_NativeStatsShim_getConnectionStats(JNIEnv *env, jclass cls,
                                                        jlong instance)
{
    ldq_stats_fn fn = ldq_resolve();
    if (fn == NULL) {
        jclass ex = (*env)->FindClass(env, "java/lang/UnsatisfiedLinkError");
        if (ex != NULL) {
            (*env)->ThrowNew(env, ex,
                             "ldqstatshim: libfreerdp-android.so 里找不到统计函数符号");
        }
        return NULL;
    }
    /* 目标函数签名 (JNIEnv*, jclass, jlong) 与本方法一致，直接转调 */
    return fn(env, cls, instance);
}
