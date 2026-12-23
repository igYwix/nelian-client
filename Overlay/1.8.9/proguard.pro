# Nelian Client 1.8.9: gives the Minecraft classes Mojang's own names back (-applymapping, made by McpMapping)
# and obfuscates Nelian's. Same options as the config that was saved from the ProGuard GUI; paths and mapping
# files are added by make-overlay.sh.

-dontskipnonpubliclibraryclassmembers
-dontshrink
-dontoptimize
# Mojang's names repeat a lot: methods that differ only in the return type, fields that differ only in the type
-overloadaggressively
# Inner classes taken from vanilla name their outer class; the patched outer class has to list them too, or Java 8
# refuses to start ("lt and lt$a disagree on InnerClasses attribute"). Verify checks this.
-keepattributes InnerClasses,EnclosingMethod
# "is not being kept as": the cosmetics below override vanilla methods, those get vanilla's name.
# make-overlay.sh stops on any other warning.
-ignorewarnings
-dontwarn com.mojang.realmsclient.**,net.minecraft.realms.**,io.netty.**,org.apache.logging.log4j.**,net.optifine.**,shadersmod.**,javax.crypto.**,net.minecraft.entity.EntityList,net.minecraft.stats.StatisticsFile,net.minecraft.world.SpawnerAnimals,net.minecraft.world.storage.MapStorage

# Cosmetics adapted from Hyperium Client (LGPL, see NOTICE): not obfuscated. Nelian's own cosmetics files still are.
-keep class client.Nelian.cosmetics.CosmeticDraw,client.Nelian.cosmetics.CosmeticDraw$*,client.Nelian.cosmetics.NelianCosmeticLayer,client.Nelian.cosmetics.NelianCosmeticLayer$*,client.Nelian.cosmetics.CosmeticDragonHeadModel,client.Nelian.cosmetics.CosmeticDragonHeadModel$*,client.Nelian.cosmetics.hats.** {
    *;
}
-keepclasseswithmembers public class * {
    public static void main(java.lang.String[]);
}
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keep class * extends java.sql.Driver
-keep class * extends javax.swing.plaf.ComponentUI {
    public static javax.swing.plaf.ComponentUI createUI(javax.swing.JComponent);
}
-keepclasseswithmembers,includedescriptorclasses,allowshrinking class * {
    native <methods>;
}
