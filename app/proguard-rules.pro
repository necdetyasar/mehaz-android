# Yerel kod (mehaz_model.cpp) bu yöntemi adıyla çağırır.
-keep class * implements tr.mehaz.app.motor.Akis { boolean parca(byte[]); }
-keep interface tr.mehaz.app.motor.Akis { *; }
-keep class * implements tr.mehaz.app.motor.Acilis { boolean ilerledi(float); }
-keep interface tr.mehaz.app.motor.Acilis { *; }
