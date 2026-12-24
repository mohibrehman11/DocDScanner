# PdfBox-Android & BouncyCastle rules for release minification
-keep class com.tom_roush.pdfbox.** { *; }
-keep class com.tom_roush.fontbox.** { *; }
-keep class com.tom_roush.harmony.** { *; }
-keep class org.bouncycastle.** { *; }
-dontwarn com.tom_roush.**
-dontwarn org.bouncycastle.**
-dontwarn java.awt.**
-dontwarn javax.imageio.**

# Google Mobile Ads & UMP Consent
-keep class com.google.android.gms.ads.** { *; }
-keep class com.google.android.ump.** { *; }
-dontwarn com.google.android.gms.ads.**
-dontwarn com.google.android.ump.**

# ML Kit Document Scanner & Text Recognition
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**

# Room & WorkManager
-keep class * extends androidx.room.RoomDatabase {
    <init>();
}
-keep class app.docscanner.idcard.ocr.data.local.db.** { *; }
-keep class androidx.work.impl.WorkDatabase_Impl { *; }

# Keep source file and line numbers for readable stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
