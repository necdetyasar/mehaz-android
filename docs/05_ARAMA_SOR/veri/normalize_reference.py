"""Arama normalizasyonu başvuru uygulaması (okuyucu referansındaki davranış + NFKC).
Çalıştır: python3 normalize_reference.py"""
import json, pathlib, re, unicodedata

APOSTROPHES = re.compile("[\u2019\u2018\u00b4`'\u02bc\u02bf\u02be\\x01\\x02]")
MARKS = re.compile("[\u0300-\u036f\u0640\u064b-\u065f\u0670\u06d6-\u06ed]")
FOLD = str.maketrans("أإآٱىئیؤةۃک٠١٢٣٤٥٦٧٨٩۰۱۲۳۴۵۶۷۸۹",
                     "ااااييي" "و" "هه" "ك" "01234567890123456789")


def normalize(text):
    # Kesme işaretleri NFKC'den ÖNCE silinir: NFKC "´" işaretini boşluğa çevirir.
    text = unicodedata.normalize("NFKC", APOSTROPHES.sub("", text))
    text = re.sub("[Iİı]", "i", text).lower()
    text = MARKS.sub("", unicodedata.normalize("NFD", text))
    text = unicodedata.normalize("NFC", text).translate(FOLD)
    text = "".join(c if unicodedata.category(c)[0] in "LN" else " " for c in text)
    return " ".join(text.split())


def matches(page, query, mode="phrase"):
    """phrase: ifade alt dizi olarak geçer. all: her kelime sayfada bir yerde geçer."""
    p, q = normalize(page), normalize(query)
    if len(q) < 2:
        return False
    return q in p if mode == "phrase" else all(w in p for w in q.split())


if __name__ == "__main__":
    data = json.loads(pathlib.Path(__file__).with_name("normalization-tests.json").read_text("utf-8"))
    for case in data["cases"]:
        got = matches(case["indexed"], case["query"], case.get("mode", "phrase"))
        assert got == case["match"], (case, normalize(case["indexed"]), normalize(case["query"]))
    print(len(data["cases"]), "örnek geçti")
