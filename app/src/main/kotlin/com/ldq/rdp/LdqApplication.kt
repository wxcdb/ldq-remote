package com.ldq.rdp

import android.app.Application
import android.system.Os
import java.io.File

/**
 * 把 FreeRDP/WinPR 的日志落到应用私有目录，出问题时可以用 adb 拉出来看。
 *
 * WinPR 的日志后端在第一次 `WLog_GetLog` 时读环境变量，所以必须在任何 native 库被加载前
 * 设置好；`Application.onCreate` 早于 `LibFreeRDP` 的 `System.loadLibrary`，是合适的时机。
 *
 * 级别只开 WARN：DEBUG 会在每帧、每个 PDU 上写盘，长时间会话既费电又让日志失去重点。
 */
class LdqApplication : Application() {

  override fun onCreate() {
    super.onCreate()
    configureFreeRdpLogging(filesDir)
  }

  companion object {
    private const val LOG_DIR = "freerdp-logs"
    private const val LOG_NAME = "freerdp.log"

    private fun configureFreeRdpLogging(filesDir: File) {
      runCatching {
        val dir = File(filesDir, LOG_DIR).apply { mkdirs() }
        // 进程刚起来、native 还没加载，此刻删掉上一次进程的日志最干净：
        // 日志只保留「本次运行」，不会随着使用无限增长。
        File(dir, LOG_NAME).takeIf { it.exists() }?.delete()
        Os.setenv("WLOG_LEVEL", "WARN", true)
        Os.setenv("WLOG_APPENDER", "FILE", true)
        Os.setenv("WLOG_FILEAPPENDER_OUTPUT_FILE_PATH", dir.absolutePath, true)
        Os.setenv("WLOG_FILEAPPENDER_OUTPUT_FILE_NAME", LOG_NAME, true)
      }
    }
  }
}
