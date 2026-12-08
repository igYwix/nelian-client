# Nelian Client 1.21: obfuscate only Nelian's own code. Minecraft, Mojang and library classes keep
# their names (1.21 looks some of them up by name: Log4j plugins, codecs, Brigadier, JNA callbacks).
# Paths (-injars/-outjars/-libraryjars/-printmapping) are added by tools/build-client-1.21.sh.

-dontshrink
-dontoptimize
-dontwarn !client.Nelian.**
-dontnote

# keep everything that is not Nelian
-keep class !client.Nelian.** { *; }
-keep interface !client.Nelian.** { *; }
-keep enum !client.Nelian.** { *; }

-keepclassmembers enum client.Nelian.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Cosmetics adapted from Hyperium Client (LGPL, see NOTICE): not obfuscated. Nelian's own cosmetics files still are.
-keep class client.Nelian.cosmetics.CosmeticDraw,client.Nelian.cosmetics.CosmeticDraw$*,client.Nelian.cosmetics.NelianCosmeticLayer,client.Nelian.cosmetics.NelianCosmeticLayer$* { *; }

# crash reports: keep line numbers (the mapping file turns names back with retrace)
-keepattributes Signature,InnerClasses,EnclosingMethod,Record,*Annotation*,SourceFile,LineNumberTable,MethodParameters
-renamesourcefileattribute SourceFile
