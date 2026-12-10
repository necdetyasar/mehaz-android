---
description: PLAN.md içindeki bir görevi uygular (örnek: /gorev 2.1)
argument-hint: <görev numarası, örn. 2.1>
---

PLAN.md içindeki **Görev $ARGUMENTS** kartını uygula.

1. `CLAUDE.md`, `STATUS.md` ve PLAN.md'de yalnız Görev $ARGUMENTS kartını oku. Kartın `Oku:` satırındaki dosyaları oku; başkasını gerekmedikçe okuma.
2. STATUS.md'ye göre önceki görev onaylanmamışsa dur ve kullanıcıya sor.
3. Kart "Parçalı" ise parçaları sırayla yap; her parça derlenip testten geçsin. Bağlam yetmezse tamamlanan parçada dur, sıradakini STATUS.md'ye yaz.
4. Derle, testleri ve lint'i çalıştır. Çalışmayan veya çalıştırılamayan testleri açıkça yaz.
5. Kartta `Zor` yazıyorsa `denetci` alt ajanını çalıştır ve bulduğu sorunları düzelt.
6. STATUS.md'yi güncelle, değişiklikleri anlamlı bir commit mesajıyla kaydet ve gönder (push).
7. Kullanıcıya Türkçe, kısa yaz: ne yapıldı, APK'yı nereden indireceği, telefonda bakacağı 3–6 madde, varsa açık kalan risk.
