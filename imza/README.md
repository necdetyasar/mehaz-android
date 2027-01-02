# İmza

`sertifika-sha256.txt`: Me'haz release imza sertifikasının SHA-256 parmak izi. Gizli değildir.
CI, imzalı release APK'nın bu sertifikayla imzalandığını kontrol eder; farklıysa başarısız olur.

Anahtarın kendisi (`mehaz-imza.p12`) ve şifresi bu depoda **yoktur**; GitHub Secrets'ta
(`MEHAZ_KEYSTORE_BASE64`, `MEHAZ_KEYSTORE_PASSWORD`) ve kullanıcının iki ayrı yedeğindedir.
## Google geliştirici kaydı
Google, yandan yüklenen uygulamaların da kayıtlı bir geliştiriciye ait olmasını istemeye başlıyor. Kayıt için sitenin verdiği
kod parçası `app/src/main/assets/adi-registration.properties` dosyasına tek satır olarak yazılır, CI'nin imzalı APK'sı siteye
yüklenir; kayıttan sonra dosya silinebilir. Kod parçası gelmediği için dosya şu an yoktur. Paket adı `tr.mehaz.app`.

## Tarihçe
Anahtar 10.12.2026'da oluşturuldu (RSA 4096, PKCS12, takma ad `mehaz`, 30 yıl geçerli).
