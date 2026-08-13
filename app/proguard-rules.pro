# AppsFlyer
-keep class com.appsflyer.** { *; }
-keep class com.android.installreferrer.** { *; }
-dontwarn com.appsflyer.**
-dontwarn com.appsflyer.internal.**

# Firebase
-keep class com.google.firebase.** { *; }
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**

# Manifest-referenced gray shell
-keep class com.treasureflow.treasureflowgame.drift.DriftKernel { *; }
-keep class com.treasureflow.treasureflowgame.drift.span.DriftChimeService { *; }
-keep class com.treasureflow.treasureflowgame.drift.DriftHubActivity { *; }
-keep class com.treasureflow.treasureflowgame.drift.DriftPaneActivity { *; }
-keep class com.treasureflow.treasureflowgame.drift.DriftPingActivity { *; }
-keep class com.treasureflow.treasureflowgame.drift.DriftHushActivity { *; }

-keepattributes JavascriptInterface
-dontwarn android.webkit.**
