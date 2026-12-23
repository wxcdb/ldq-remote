# ---------------------------------------------------------------------------
# LDQ Remote release shrink / obfuscation rules
# ---------------------------------------------------------------------------

# FreeRDP Android JNI: libfreerdp-android.so looks up com/freerdp/freerdpcore/services/LibFreeRDP
# with FindClass and reads fields / invokes callbacks by name. Keep the whole package verbatim.
-keep class com.freerdp.** { *; }
-keep interface com.freerdp.** { *; }
-dontwarn com.freerdp.**

# LDQ tunnel + stats native bridges (gomobile / cgo exported JNI symbols)
-keep class com.ldq.rdp.tunnel.NativeTunnel { *; }
-keep class com.ldq.rdp.rdp.NativeStatsShim { *; }
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

# Persisted profile JSON stores enum constants by their Java name; valueOf() is reflective.
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
    public static ** getEntries();
}

# Component names persisted / compared against system IME & accessibility settings as strings.
-keep class com.ldq.rdp.input.RdpAccessibilityService { *; }
-keep class com.ldq.rdp.host.AndroidHostImeService { *; }

# Keep line numbers / source file names in native crash stack traces (cheap, ~0 size).
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
