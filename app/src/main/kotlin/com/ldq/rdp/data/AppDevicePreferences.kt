package com.ldq.rdp.data

import android.content.Context
import android.os.Build
import com.ldq.rdp.model.AndroidDeviceNameResolver

/**
 * 控制端本机显示名称偏好。保留原 SharedPreferences 文件名与键名，
 * 以便升级后继续沿用用户此前保存的设备名。
 */
object AppDevicePreferences {
  private const val PREFS_NAME = "ldq_android_host_prefs"
  private const val KEY_DEVICE_NAME = "device_name"
  private const val KEY_DEVICE_NAME_CUSTOM = "device_name_custom"

  internal fun resolveLoadedDeviceName(
    savedRaw: String?,
    explicitCustomFlag: Boolean?,
    resolvedDefault: String,
    rawModel: String,
    rawDevice: String = "",
    rawBrand: String = "",
    rawManufacturer: String = "",
  ): String {
    val cleanSaved = AndroidDeviceNameResolver.cleanDeviceDisplayName(savedRaw)
    if (cleanSaved.isEmpty()) return resolvedDefault
    if (explicitCustomFlag == true) return cleanSaved
    if (explicitCustomFlag == false) return resolvedDefault
    return if (
      AndroidDeviceNameResolver.looksLikeInternalModelCode(
        candidate = cleanSaved,
        rawModel = rawModel,
        rawDevice = rawDevice,
        brand = rawBrand,
        manufacturer = rawManufacturer,
      )
    ) {
      resolvedDefault
    } else {
      cleanSaved
    }
  }

  internal fun resolveSavedDeviceName(
    rawInput: String,
    resolvedDefault: String,
  ): Pair<String, Boolean> {
    val trimmed = AndroidDeviceNameResolver.cleanDeviceDisplayName(rawInput)
    if (trimmed.isEmpty() || trimmed == resolvedDefault || trimmed == AndroidDeviceNameResolver.FALLBACK_DEVICE_NAME) {
      return resolvedDefault to false
    }
    return trimmed to true
  }

  fun loadDeviceName(context: Context): String {
    val appCtx = context.applicationContext
    val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    val resolvedDefault = AndroidDeviceNameResolver.resolve(appCtx)
    val rawSavedName = prefs.getString(KEY_DEVICE_NAME, null)
    val explicitCustom = if (prefs.contains(KEY_DEVICE_NAME_CUSTOM)) {
      prefs.getBoolean(KEY_DEVICE_NAME_CUSTOM, false)
    } else {
      null
    }
    val devName = resolveLoadedDeviceName(
      savedRaw = rawSavedName,
      explicitCustomFlag = explicitCustom,
      resolvedDefault = resolvedDefault,
      rawModel = runCatching { Build.MODEL }.getOrNull().orEmpty(),
      rawDevice = runCatching { Build.DEVICE }.getOrNull().orEmpty(),
      rawBrand = runCatching { Build.BRAND }.getOrNull().orEmpty(),
      rawManufacturer = runCatching { Build.MANUFACTURER }.getOrNull().orEmpty(),
    )
    if (explicitCustom == null && rawSavedName != null && devName == resolvedDefault) {
      prefs.edit()
        .putString(KEY_DEVICE_NAME, devName)
        .putBoolean(KEY_DEVICE_NAME_CUSTOM, false)
        .apply()
    }
    return devName
  }
}