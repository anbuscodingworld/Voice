# JEBML uses reflection
-keepclassmembers class * extends org.ebml.Element {
    <init>(...);
}

# Glance finds the widgets to update by the class name of their GlanceAppWidget. If R8 merges
# NowPlayingWidget and ShelfWidget into one class, updating one turns the other into it.
-keep class * extends androidx.glance.appwidget.GlanceAppWidget

# ProtonCore / Proton Drive SDK: without Signature, method.getGenericReturnType() returns the raw
# Class at runtime and the Retrofit interfaces crash with
# "Class cannot be cast to java.lang.reflect.ParameterizedType". ProtonCore also uses reflection
# for crypto key resolution and its Retrofit API interfaces.
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keepattributes SourceFile,LineNumberTable
-keepattributes Exceptions
-keep class me.proton.** { *; }
-keep interface me.proton.** { *; }
-dontwarn me.proton.**
-keep class com.proton.gopenpgp.** { *; }
-dontwarn com.proton.gopenpgp.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn okhttp3.internal.platform.**
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keepclassmembers @androidx.room.TypeConverter class * { *; }
