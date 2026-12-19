# Me'haz Türkçe→Arapça arama sözlüğü — ortak biçim

Amaç: Kullanıcı yalnız Türkçe soru yazar ("Şafii mezhebine göre nikah nasıl kıyılır?", "Mesh müddeti ne kadardır?").
Uygulama sorudaki Türkçe terimleri bu sözlükle Arapça karşılıklarına çevirip klasik Arapça kitaplarda
(Şâfiî fıkıh başta: Minhâcü't-Tâlibîn, Muğni'l-Muhtâc, Tuhfe, Nihâye; ayrıca akaid, tasavvuf, hadis, tefsir) arar.
Sözlük KAYNAK DEĞİLDİR; yalnız aramaya yön verir. Yanlış terim = yanlış pasaj getirir; bu yüzden doğruluk sayıdan önemlidir.

## Dosya biçimi: UTF-8, sekmeyle ayrılmış (TSV), 5 sütun, başlık satırı yazma
kategori<TAB>bab<TAB>tr<TAB>ar<TAB>not

- kategori: dosyanın kategorisi (ör. ibadet, aile, muamelat, ukubat, usul, akaid, tasavvuf, hadis, tefsir, soru).
- bab: klasik kitapta geçtiği bölüm, Türkçe kısa ad (ör. tahâret, namaz, nikâh, bey'). Yoksa "-".
- tr: Türkçe yazılışlar, ";" ile ayrılmış. Yaygın Türkçe + ilmî/Osmanlıca yazılış + yaygın çekimli kök hâli.
  Ör: "abdest;vudû;vudu;abdest almak". Şapkalı ve şapkasız yazılış ayrı yazılmaz gerekmez (uygulama düzeltir) ama ilmî biçim farklıysa yaz (gusül;gusl).
- ar: Arapça karşılıklar, HAREKESİZ, ";" ile ayrılmış. Kitapta gerçekten geçen biçimler: masdar, isim, fiil (mazi/muzari), çoğul,
  ve ayırt edici kalıp ifadeler. Ör: "الوضوء;وضوء;توضأ;يتوضأ;المتوضئ". Uzun anlamsız cümle yazma; 1–4 kelimelik ifadeler.
- not: kısa açıklama veya belirsizlik ("emin değilim", "Hanefîde farklı terim: …"). Boş bırakılabilir.

## Kurallar
1. Yalnız emin olduğun karşılıkları yaz. Emin değilsen not sütununa "?" koy.
2. Çok genel, her sayfada geçen kelimeleri (في، من، قال، هو) yazma. "Mâ" gibi edatlar yok.
3. Bir Türkçe terimin birden çok anlamı varsa (ör. "şart" hem şart hem koşul) ayrı satırlar aç, notta ayır.
4. DÖRT MEZHEP: Kütüphanede Hanefî, Mâlikî, Şâfiî ve Hanbelî fıkıh kitaplarının hepsi olacak (ör. Hidâye, Bedâi', İbn Âbidîn/Reddü'l-Muhtâr; Muhtasar-ı Halîl, Şerhu'd-Derdîr, Mudevvene; Minhâc, Muğni'l-Muhtâc, Tuhfe; Muğnî (İbn Kudâme), Keşşâfü'l-Kınâ', el-İnsâf). Her mezhebin bab adlarını, kendine has terimlerini ve tercih ıstılahlarını AYRI SATIR olarak yaz (ör. Hanefî: vâcip, tahrîmen mekruh, zâhirü'r-rivâye, el-fetvâ alâ; Mâlikî: el-meşhûr, el-mu'temed, müdevvene ıstılahı; Hanbelî: el-mezheb, alâ'r-rivâyeteyn, el-musahhah). Hangi mezhebe has olduğunu not sütununa yaz ("Hanefî", "Mâlikî", "Şâfiî", "Hanbelî", ortak ise boş). Mezheplerde farklı adla anılan aynı meseleyi (ör. Hanefî 'vâcip' / Şâfiî 'farz'la eş değil) ayrı satırlarla göster.
8. KAPSAM: Olabildiğince geniş ve derin; bir kategoride 600–1200 satır hedeftir. Alt meseleleri, sık geçen kalıp ifadeleri ve eş anlamlıları ekle.
5. Kopyalama: telifli bir sözlüğü toptan kopyalama; terimleri kendi bilgin ve açık kaynaklarla (Wikipedia/Wikidata, klasik metinlerin bab başlıkları) derle.
6. Hedef: kategorinde klasik bir fıkıh/ilim kitabının bütün bab ve fasıllarını, o bablarda sık sorulacak alt meseleleri
   (şartlar, rükünler, sünnetler, mekruhlar, bozanlar, süreler, miktarlar, kişiler, nesneler) kapsamak. Genelde 250–600 satır.
7. Dosyanın sonuna değil, ayrı bir NOTLAR dosyasına (aynı ad + .notlar.md) kapsamı, atladıklarını ve kuşkulu satırları yaz.
