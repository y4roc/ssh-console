# The terminal view is inflated from code only, but keep the public API of the vendored
# emulator so reflection-free access from the app module survives R8 in release builds.
-keep class com.termux.terminal.** { *; }
-keep class com.termux.view.** { *; }
