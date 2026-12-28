# LiteRT-LM ka JNI surface R8 se hata na diya jaye (release build ke liye)
-keep class com.google.ai.edge.litertlm.** { *; }
-keepclassmembers class com.google.ai.edge.litertlm.** { *; }
-dontwarn com.google.ai.edge.litertlm.**

# 3D Character: JS bridge ke tareeke R8 se hata na diye jayen
-keepclassmembers class com.jarvis.app.Avatar3DActivity$Bridge { @android.webkit.JavascriptInterface <methods>; }

# Odia awaaz (ONNX)
-keep class ai.onnxruntime.** { *; }
