package com.ldq.rdp.rdp;

/**
 * 统计接口的 JNI 转发层。
 *
 * <p>为什么需要它：{@code LibFreeRDP.freerdp_get_connection_stats(long)} 在
 * {@code libfreerdp-android.so} 里的导出符号名拼错了（少一个 {@code _1}，
 * 见 android_freerdp.c 第 1516 行），ART 在任何设备上都绑不上，
 * 表现为 HUD 的帧率/码率/RTT 恒空或 UnsatisfiedLinkError。
 *
 * <p>这里用 {@code libldqstatshim.so}（tools/native/stats_shim.c，NDK 编译）
 * 去 dlsym 拿那个错名函数的指针，再以正确的 JNI 名字转发调用。
 * 原生库本身不做任何修改。
 */
public final class NativeStatsShim {

    private NativeStatsShim() {
    }

    static {
        System.loadLibrary("ldqstatshim");
    }

    /**
     * 读取 FreeRDP 连接统计。须在 {@code LibFreeRDP} 已加载
     * {@code libfreerdp-android.so} 之后再调用。
     *
     * @param instance native FreeRDP 实例指针（{@code LibFreeRDP.newInstance()} 的返回值）
     * @return 统计槽位数组；实例无效时返回 {@code null}
     */
    public static native long[] getConnectionStats(long instance);
}
