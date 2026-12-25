# Yerel kod (mehaz_model.cpp) bu yöntemi adıyla çağırır.
-keep class * implements tr.mehaz.app.motor.Akis { boolean parca(byte[]); }
-keep interface tr.mehaz.app.motor.Akis { *; }
-keep class * implements tr.mehaz.app.motor.Acilis { boolean ilerledi(float); }
-keep interface tr.mehaz.app.motor.Acilis { *; }
# Ses motoru (sherpa-onnx, 3.4.0): yerel kod ayar sınıflarının alanlarını adıyla okur, sonuç sınıflarını adıyla kurar.
-keep class com.k2fsa.sherpa.onnx.** { *; }
-keep class tr.mehaz.app.motor.SesParcasi { *; }
# Dil motoru (LiteRT-LM, 3.7.0): yerel kod sınıfları ve yöntemleri adıyla çağırır; paket kendi kuralını getirmiyor.
-keep class com.google.ai.edge.litertlm.** { *; }
