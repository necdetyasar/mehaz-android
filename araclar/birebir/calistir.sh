#!/bin/bash
# Görev 2.5 birebirlik denetimi: referans okuyucu (referans/okuyucu/demo.html) ile Me'haz okuyucusu
# (app/src/main/assets/okuyucu) aynı uydurma kitaplarla tarayıcıda (Playwright/Chromium) açılır.
#  - karsilastir.js: 10 ekranın görüntüsü, ikisi için ayrı ayrı (çıktı: $CIKTI/out/*_ref.png, *_mehaz.png)
#  - davranis.js: OKUYUCU.md "Davranışlar" maddelerinin otomatik denemesi (✔/✘ listesi)
# Kullanım: araclar/birebir/calistir.sh [çıktı klasörü]. Gerekenler: node, playwright, python3 (+Pillow, isteğe bağlı).
set -e
R=$(cd "$(dirname "$0")/../.." && pwd)
CIKTI=${1:-$(mktemp -d)}
S=$CIKTI/site; mkdir -p $S/okuyucu $S/yazi $S/ref $CIKTI/out
cp $R/app/src/main/assets/okuyucu/* $S/okuyucu/
F=$R/core/designsystem/src/main/res/font
cp $F/google_sans_flex.ttf $S/yazi/GSF.ttf; cp $F/amiri_quran.ttf $S/yazi/AmiriQ.ttf; cp $F/amiri_regular.ttf $S/yazi/AmiriR.ttf
cp -r $R/referans/okuyucu/* $S/ref/
(cd $S && exec python3 -m http.server 8765 >/dev/null 2>&1) & SUNUCU=$!
trap "kill $SUNUCU 2>/dev/null || true" EXIT
sleep 1
kill -0 $SUNUCU || { echo "8765 numaralı kapı dolu"; exit 1; }
node $R/araclar/birebir/karsilastir.js $CIKTI
node $R/araclar/birebir/davranis.js $CIKTI
echo "Görüntüler: $CIKTI/out"
