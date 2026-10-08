# ==============================================================
# قواعد R8/ProGuard — مضغوطة مع الحفاظ على Serialization/Media3/تشغيل القرآن
# ==============================================================

# ===== Kotlinx Serialization =====
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers @kotlinx.serialization.Serializable class com.josephlawyer.app.** {
    *** Companion;
    <fields>;
}
-keepclasseswithmembers class com.josephlawyer.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.josephlawyer.app.**$$serializer { *; }

# ===== إنتاج مضغوط =====
-allowaccessmodification
-adaptclassstrings
-repackageclasses 'o'
-renamesourcefileattribute SourceFile

-assumenosideeffects class android.util.Log {
    public static *** d(...);
    public static *** v(...);
    public static *** i(...);
    public static *** w(...);
    public static *** e(...);
    public static *** wtf(...);
}

# ===== Compose =====
-dontwarn androidx.compose.material.icons.**

# ===== Room Database =====
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keepclassmembers class * {
    @androidx.room.Insert *;
    @androidx.room.Update *;
    @androidx.room.Delete *;
    @androidx.room.Query *;
    @androidx.room.RawQuery *;
}
-keep class com.josephlawyer.app.core.data.** { *; }
-keep class com.josephlawyer.app.office.notes.data.model.** { *; }
-keep class com.josephlawyer.app.library.**.data.** { *; }

# ===== Media3 (انتقائي — إصلاح 7.5: بدل keep لكل androidx.media3.**) =====
# الإبقاء على حزم التشغيل/الجلسة المستخدمة فعليًا حتى لا ينهار superclass الخدمة.
-keep class androidx.media3.common.** { *; }
-keep class androidx.media3.exoplayer.** { *; }
-keep class androidx.media3.datasource.** { *; }
-keep class androidx.media3.extractor.** { *; }
-keep class androidx.media3.session.** { *; }
-keep class com.josephlawyer.app.library.quran.playback.** { *; }
-keep class * extends androidx.media3.session.MediaSessionService { *; }
-keep class * extends androidx.media3.session.MediaLibraryService { *; }
-keepclassmembers class * extends androidx.media3.session.MediaSessionService {
    public <init>(...);
}
-dontwarn androidx.media3.**

# ===== ListenableFuture فقط (بدون Guava الكامل — إصلاح 9.5) =====
-keep class com.google.common.util.concurrent.ListenableFuture { *; }
-dontwarn com.google.common.**

# ===== Coil 3 — تعتمد على consumer rules الخاصة بها =====
-dontwarn coil3.**
-dontwarn coil.**
