"""AramaNormuTest için rastgele karşılaştırma vakaları üretir (uydurma metin; gerçek kitap yok).
Çıktı: core/database/src/test/arama/normalizasyon-vakalari.json  [[girdi, normalize_reference çıktısı], ...]
Çalıştır (depo kökünden): python3 araclar/arama/normalizasyon_vakalari.py"""
import json, pathlib, random, sys

KOK = pathlib.Path(__file__).resolve().parents[2]
sys.path.insert(0, str(KOK / "docs/05_ARAMA_MIM/veri"))
from normalize_reference import normalize  # noqa: E402

random.seed(11)
havuz = list("abcçdefgğhıijklmnoöprsştuüvyzABCÇDEFGĞHIİJKLMNOÖPRSŞTUÜVYZâîûÂÎÛêô '’‘´`ʼʿʾ\u0001\u0002.,;:!?-()“”«»\n\t ")
havuz += [chr(c) for c in range(0x0600, 0x0700)] + [chr(c) for c in range(0xFE70, 0xFEFF)] + [chr(c) for c in range(0x0300, 0x0370)]
havuz += list("ﷲﷺ①½²ﬁǅßẞΣΣσςΑΩΆἈᾼÅÉàéñ中文한국ᵃ𝐀𝟙🙂‌‍ۭۖ­·ʹ˜")
vakalar = []
for _ in range(3000):
    s = "".join(random.choice(havuz) for _ in range(random.randint(0, 30)))
    vakalar.append([s, normalize(s)])
hedef = KOK / "core/database/src/test/arama/normalizasyon-vakalari.json"
hedef.write_text(json.dumps(vakalar, ensure_ascii=True), "utf-8")
print(len(vakalar), "vaka →", hedef)
