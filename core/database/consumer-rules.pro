# JNI: yerel kod bu sınıfı adıyla ve (int, String) yapıcısıyla oluşturur; yerel işlevler adlarıyla bağlanır.
-keep class tr.mehaz.app.core.database.SqliteHatasi { <init>(int, java.lang.String); }
-keepclasseswithmembernames class tr.mehaz.app.core.database.YerelSqlite { native <methods>; }
