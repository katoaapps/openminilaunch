# Project-specific R8 rules belong here. Android Gradle Plugin and the app's
# dependencies already provide the rules needed by Compose, AndroidX, and ZXing.
# Keep this file intentionally small so release builds can remove unused code.

# Preserve the Magic Box class rule from the 4.0.4 build tested with R8 9.3.38.
# The member selector does not match the current Kotlin-mangled entry point; keep the
# tested configuration intact until removal can be verified on the Q25 and Titan 2.
-keep,allowshrinking,allowobfuscation class com.katoaapps.openminilaunch.ui.magic.MagicBoxKt {
    public static void MagicBoxContent*2(...);
}
