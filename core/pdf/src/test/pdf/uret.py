"""Uydurma PDF deneme seti (Paket A2, K74). Kitap metni yoktur; cümleler bu dosya için yazılmıştır.

Her örnek farklı bir PDF üretim biçimini taklit eder (mantıksal sıra + ayrı hareke glifleri, görsel sıra + sunum
biçimleri, Latin yuvalarına gömülmüş eski Arapça kodlamaları, bilinmeyen yazı tipi düzeni, iki sütun, sahte kalın,
sayfa etiketleri ve yer imleri). Her PDF'in yanında beklenen metin (.txt) durur; test, çıkan metni ona göre ölçer.

Yeniden üretmek için (depoya girmeyen) yazı tipleri klasörü gerekir:
  MEHAZ_YAZI_TIPLERI=/yol python3 uret.py
İstenenler: Amiri-Regular.ttf, NotoNaskhArabic.ttf (Google Fonts, OFL), sistemde DejaVuSerif.ttf; Python: reportlab,
arabic-reshaper, python-bidi, pypdf; Chromium için Node + Playwright.
"""
import os, random, subprocess, json, tempfile
from reportlab.pdfgen import canvas
from reportlab.lib.pagesizes import A5
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.pdfbase.pdfmetrics import Font

BURA = os.path.dirname(os.path.abspath(__file__))
YT = os.environ["MEHAZ_YAZI_TIPLERI"]
pdfmetrics.registerFont(TTFont("Amiri", os.path.join(YT, "Amiri-Regular.ttf")))
pdfmetrics.registerFont(TTFont("Naskh", os.path.join(YT, "NotoNaskhArabic.ttf")))
pdfmetrics.registerFont(TTFont("TrSerif", "/usr/share/fonts/truetype/dejavu/DejaVuSerif.ttf"))
pdfmetrics.registerFont(TTFont("TrSerifB", "/usr/share/fonts/truetype/dejavu/DejaVuSerif-Bold.ttf"))

AR = [
    "قال المصنف رحمه الله تعالى: باب المياه، لا يجوز رفع الحدث إلا بالماء المطلق.",
    "وهو ما يقع عليه اسم ماء بلا قيد، فإن تغير بشيء طاهر فهو طاهر غير مطهر.",
    "والصلاة والسلام على سيدنا محمد وعلى آله وصحبه أجمعين في كل وقت وحين.",
    "ثم قال: وإذا كان الماء قلتين لم يحمل الخبث، وهذا قول الشافعي في الجديد.",
    "فإن قيل: ما الدليل على ذلك؟ قلنا: الحديث الذي رواه أبو داود والترمذي عنه.",
    "وفي المسألة قولان، والأصح أنه لا ينجس إلا بالتغير، والله أعلم بالصواب.",
]
AR_HAREKE = [
    "قَالَ الْمُصَنِّفُ رَحِمَهُ اللَّهُ: لَا يَجُوزُ رَفْعُ الْحَدَثِ إِلَّا بِالْمَاءِ الْمُطْلَقِ.",
    "وَهُوَ مَا يَقَعُ عَلَيْهِ اسْمُ مَاءٍ بِلَا قَيْدٍ، وَالصَّلَاةُ وَالسَّلَامُ عَلَى سَيِّدِنَا مُحَمَّدٍ.",
    "فَإِنْ قِيلَ: مَا الدَّلِيلُ عَلَى ذَلِكَ؟ قُلْنَا: الْحَدِيثُ الَّذِي رَوَاهُ أَبُو دَاوُدَ عَنْهُ.",
    "وَفِي الْمَسْأَلَةِ قَوْلَانِ، وَالْأَصَحُّ أَنَّهُ لَا يَنْجُسُ إِلَّا بِالتَّغَيُّرِ، وَاللَّهُ أَعْلَمُ.",
]
TR = [
    "Yağmur namazı, bayram namazı gibi iki rekât olarak kılınır ve cemaatle eda edilir.",
    "Namazdan sonra iki hutbe okunur; birinci hutbede tekbir yerine istiğfar edilir.",
    "Bu bölümde temizlik, abdest ve gusül konuları sırasıyla ele alınacaktır.",
    "Müellif, eserinin girişinde kaynaklarını açıkça zikretmiş ve görüşleri karşılaştırmıştır.",
    "İmam şu duayı okur, cemaat de âmin diyerek ona katılır; dua gizli ya da açık yapılabilir.",
    "Öğle namazının farzı dört rekâttır; yolculukta ise iki rekât olarak kısaltılır.",
]


def yaz(ad, metin):
    with open(os.path.join(BURA, ad + ".txt"), "w", encoding="utf-8") as f:
        f.write(metin.strip() + "\n")


# 1) Chromium: mantıksal sıra, harekeler ayrı glif, başlıklar yer imi, Türkçe içinde Arapça.
def chromium():
    html = """<html><head><meta charset="utf-8"><style>
    @font-face{font-family:A;src:url(file://%s/Amiri-Regular.ttf)}
    @font-face{font-family:N;src:url(file://%s/NotoNaskhArabic.ttf)}
    body{font-size:15pt;margin:0} .ar{font-family:A;direction:rtl;text-align:justify}
    .n{font-family:N;direction:rtl;text-align:justify} .tr{font-family:'DejaVu Serif';text-align:justify}
    h1,h2{font-weight:bold} .k{page-break-before:always}
    </style></head><body>
    <h1 class="ar">بَابُ الْمِيَاهِ</h1>
    %s
    <h2 class="k tr">Yağmur namazı</h2>
    <p class="tr">%s <span class="ar">%s</span> %s</p>
    <p class="tr">%s</p>
    <h2 class="n">فَصْلٌ فِي النَّجَاسَةِ</h2>
    <p class="n">%s</p>
    </body></html>""" % (YT, YT, "".join('<p class="ar">%s</p>' % s for s in AR_HAREKE[:3]),
                          TR[4], "اللَّهُمَّ اسْقِنَا غَيْثًا مُغِيثًا", TR[0], TR[1], AR_HAREKE[3])
    d = tempfile.mkdtemp()
    open(os.path.join(d, "s.html"), "w", encoding="utf-8").write(html)
    js = """const {chromium}=require('playwright');(async()=>{const b=await chromium.launch();const p=await b.newPage();
    await p.goto('file://%s/s.html');await p.waitForTimeout(400);await p.pdf({path:'%s',format:'A5',outline:true,tagged:true,margin:{top:'15mm',bottom:'15mm',left:'12mm',right:'12mm'}});await b.close();})();""" % (d, os.path.join(BURA, "chromium_harekeli.pdf"))
    open(os.path.join(d, "u.js"), "w").write(js)
    subprocess.run(["node", os.path.join(d, "u.js")], check=True, cwd=d)
    yaz("chromium_harekeli", "\n".join(["بَابُ الْمِيَاهِ"] + AR_HAREKE[:3] + ["Yağmur namazı",
        TR[4] + " اللَّهُمَّ اسْقِنَا غَيْثًا مُغِيثًا " + TR[0], TR[1], "فَصْلٌ فِي النَّجَاسَةِ", AR_HAREKE[3]]))


# 2) Chromium: iki sütun Türkçe.
def iki_sutun():
    metin = " ".join(TR * 3)
    html = """<html><head><meta charset="utf-8"><style>body{font-family:'DejaVu Serif';font-size:10pt}
    .c{column-count:2;column-gap:12mm;text-align:justify}</style></head><body><h2>İki sütunlu sayfa</h2><div class="c">%s</div></body></html>""" % (
        "".join("<p>%s</p>" % s for s in (TR * 3)))
    d = tempfile.mkdtemp()
    open(os.path.join(d, "s.html"), "w", encoding="utf-8").write(html)
    js = """const {chromium}=require('playwright');(async()=>{const b=await chromium.launch();const p=await b.newPage();
    await p.goto('file://%s/s.html');await p.pdf({path:'%s',format:'A5',margin:{top:'12mm',bottom:'12mm',left:'10mm',right:'10mm'}});await b.close();})();""" % (d, os.path.join(BURA, "iki_sutun.pdf"))
    open(os.path.join(d, "u.js"), "w").write(js)
    subprocess.run(["node", os.path.join(d, "u.js")], check=True, cwd=d)
    yaz("iki_sutun", "İki sütunlu sayfa\n" + "\n".join(TR * 3))


# 3) Görsel sıra + sunum biçimleri (eski rapor araçları: reshaper + bidi, satır soldan sağa yazılır).
def gorsel():
    import arabic_reshaper
    from bidi.algorithm import get_display
    c = canvas.Canvas(os.path.join(BURA, "gorsel_sira.pdf"), pagesize=A5)
    y = 540
    c.setFont("Amiri", 14)
    for s in AR + ["وفي سنة ٩٧٧ هـ (أي ١٥٦٩م) توفي المصنف."]:
        c.drawRightString(390, y, get_display(arabic_reshaper.reshape(s)))
        y -= 30
    c.setFont("TrSerif", 11)
    c.drawString(30, y, TR[2])
    c.save()
    yaz("gorsel_sira", "\n".join(AR + ["وفي سنة ٩٧٧ هـ (أي ١٥٦٩م) توفي المصنف.", TR[2]]))


# 3b) Osmanlıca (Unicode Arapça harfli Türkçe): Arapça edat listesi tutmaz, yine de düzgün metindir.
OSM = [
    "بو كتابده طهارت ونماز بحثلری مفصل صورتده بیان اولنمشدر",
    "مؤلف حضرتلری هر مسئله یی دلیللریله برابر ذكر ایدوب",
    "اختلاف اولان یرلرده مذهبلرك قوللرینی آیری آیری كوستورمشدر",
    "اوقویانلر ایچون كوزل بر رهبر اولسون دیو بو اثری یازمشدر",
    "عبادتك شرطلری وركنلری بو فصلده تفصیل اوزره بیان اولنور",
    "صو ایله آبدست آلمق وغسل ایتمك احكامی دخی بوراده كچر",
    "هر بابك صوكنده خلاصه ومهم نقطه لر ایری اولارق یازلمشدر",
]


def osmanlica():
    import arabic_reshaper
    from bidi.algorithm import get_display
    c = canvas.Canvas(os.path.join(BURA, "osmanlica.pdf"), pagesize=A5)
    y = 540
    c.setFont("Amiri", 14)
    for s in OSM:
        c.drawRightString(390, y, get_display(arabic_reshaper.reshape(s)))
        y -= 30
    c.save()
    yaz("osmanlica", "\n".join(OSM))


# 4-6) Eski kodlamalar: Türkçe gövde + Latin yuvalarına gömülmüş Arapça. Eski dizgi programları gibi PDF elle
# yazılır: tek yazı tipi, ham baytlar, ToUnicode yok. Türkçe harfler /Differences ile glif adından gelir.
TR_FARK = {"Ş": 0x80, "ş": 0x81, "Ğ": 0x82, "ğ": 0x83, "ı": 0x84, "İ": 0x85}


def ham_pdf(yol, satirlar, olcekli=False):
    """satirlar: (yazı tipi 'T' ya da 'A', bayt dizisi, x, y, boyut) listesi. olcekli: yayınevi programları gibi
    "/F 1 Tf" + boyu metin matrisinde (Tm) verir."""
    def esc(b):
        return b.replace(b"\\", b"\\\\").replace(b"(", b"\\(").replace(b")", b"\\)")
    akis = b"BT\n"
    for yt, b, x, y, boy in satirlar:
        if olcekli:
            akis += b"/%s 1 Tf %d 0 0 %d %.1f %.1f Tm (" % (yt.encode(), boy, boy, x, y) + esc(b) + b") Tj\n"
        else:
            akis += b"/%s %d Tf 1 0 0 1 %.1f %.1f Tm (" % (yt.encode(), boy, x, y) + esc(b) + b") Tj\n"
    akis += b"ET\n"
    fark = b"[128 /Scedilla /scedilla /Gbreve /gbreve /dotlessi /Idotaccent]"
    nesneler = [
        b"<< /Type /Catalog /Pages 2 0 R >>",
        b"<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
        b"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 420 595] /Contents 4 0 R /Resources << /Font << /T 5 0 R /A 6 0 R >> >> >>",
        b"<< /Length %d >>\nstream\n" % len(akis) + akis + b"endstream",
        b"<< /Type /Font /Subtype /Type1 /BaseFont /Times-Roman /Encoding << /Type /Encoding /BaseEncoding /WinAnsiEncoding /Differences " + fark + b" >> >>",
        None,
    ]
    return nesneler


def yaz_ham(yol, nesneler):
    out = b"%PDF-1.4\n"
    konum = []
    for i, n in enumerate(nesneler):
        konum.append(len(out))
        out += b"%d 0 obj\n" % (i + 1) + n + b"\nendobj\n"
    xref = len(out)
    out += b"xref\n0 %d\n0000000000 65535 f \n" % (len(nesneler) + 1)
    for k in konum:
        out += b"%010d 00000 n \n" % k
    out += b"trailer\n<< /Size %d /Root 1 0 R >>\nstartxref\n%d\n%%%%EOF\n" % (len(nesneler) + 1, xref)
    open(yol, "wb").write(out)


def eski(ad, kodlama, encoding_adi, ters=False, bilinmeyen=False, olcekli=False):
    rnd = random.Random(7)
    sifre = list(range(0xA1, 0x100))
    rnd.shuffle(sifre)
    tablo = {}
    y = 540
    beklenen = []
    satirlar = []
    arapca = iter(AR)
    for s in [TR[4], None, TR[1], None, TR[3], None, TR[5]]:
        if s is not None:
            b = bytes(TR_FARK.get(ch, None) or ord(ch.encode("cp1252")) for ch in s)
            satirlar.append(("T", b, 30, y, 10))
            beklenen.append(s)
            y -= 26
            continue
        for _ in range(2):
            a = next(arapca)
            b = a.encode(kodlama, errors="replace")
            if bilinmeyen:
                # Bilinmeyen yazı tipi düzeni: harf baytları rastgele yerlere taşınmış (çözülemez; OCR gerekir).
                b = bytes(tablo.setdefault(x, sifre[len(tablo) % len(sifre)]) if x >= 0x80 else (0x61 + x % 26 if x > 0x40 else x) for x in b)
            if ters:
                b = b[::-1]
            satirlar.append(("A", b, 30, y, 12))
            beklenen.append("<okunamadi>" if bilinmeyen else a)
            y -= 26
    nes = ham_pdf(None, satirlar, olcekli)
    # Arapça yazı tipi gömülü Type3: her yuvada mürekkepli bir glif vardır (eski yazı tiplerinde olduğu gibi boşluk
    # yuvaları dahil); glif adları kaynak kod sayfasının Latin karşılığıdır, yani PDF Arapçayı Latin harf diye bildirir.
    kaynak = {"WinAnsiEncoding": "cp1252", "MacRomanEncoding": "mac_roman"}[encoding_adi]
    adlar, islemler = [], {}
    for b in range(0x21, 0x100):
        try:
            u = bytes([b]).decode(kaynak)
        except UnicodeDecodeError:
            continue
        adlar.append(b"%d /uni%04X" % (b, ord(u)))
        islemler[b] = b"500 0 40 0 460 620 d1 40 0 420 620 re f"
    ilk = len(nes) + 1
    procs = b" ".join(b"/uni%04X %d 0 R" % (ord(bytes([b]).decode(kaynak)), ilk + i) for i, b in enumerate(islemler))
    genislik = b" ".join(b"500" if b in islemler else b"250" for b in range(0x20, 0x100))
    nes[5] = (b"<< /Type /Font /Subtype /Type3 /FontBBox [0 0 500 700] /FontMatrix [0.001 0 0 0.001 0 0] "
              b"/CharProcs << /space %d 0 R " % (ilk + len(islemler)) + procs + b" >> "
              b"/Encoding << /Type /Encoding /Differences [32 /space " + b" ".join(adlar) + b"] >> "
              b"/FirstChar 32 /LastChar 255 /Widths [" + genislik + b"] /Resources << >> >>")
    for b, isl in islemler.items():
        nes.append(b"<< /Length %d >>\nstream\n" % len(isl) + isl + b"\nendstream")
    nes.append(b"<< /Length 8 >>\nstream\n250 0 d0\nendstream")
    yaz_ham(os.path.join(BURA, ad + ".pdf"), nes)
    yaz(ad, "\n".join(beklenen))


# 7) Sahte kalın: başlık 0,3 pt kaydırılarak iki kez çizilir.
def sahte_kalin():
    c = canvas.Canvas(os.path.join(BURA, "sahte_kalin.pdf"), pagesize=A5)
    c.setFont("TrSerif", 16)
    c.drawString(30, 540, "Abdestin Farzları")
    c.drawString(30.3, 540, "Abdestin Farzları")
    c.setFont("TrSerif", 11)
    y = 510
    for s in TR[:4]:
        c.drawString(30, y, s[:60]); y -= 16
    c.save()
    yaz("sahte_kalin", "Abdestin Farzları\n" + "\n".join(s[:60] for s in TR[:4]))


# 8) Sayfa etiketleri (i, ii, 1, 2, 3) ve iç içe yer imleri.
def etiketli():
    from pypdf import PdfReader, PdfWriter
    from pypdf.generic import DictionaryObject, NameObject, NumberObject, ArrayObject, TextStringObject
    gecici = os.path.join(tempfile.mkdtemp(), "e.pdf")
    c = canvas.Canvas(gecici, pagesize=A5)
    for i, s in enumerate(["Önsöz", "İçindekiler", "Birinci Bölüm", "Abdest", "İkinci Bölüm"]):
        c.setFont("TrSerifB", 15); c.drawString(30, 540, s)
        c.setFont("TrSerif", 11); c.drawString(30, 510, TR[i % len(TR)][:60])
        c.showPage()
    c.save()
    r = PdfReader(gecici); w = PdfWriter()
    for p in r.pages: w.add_page(p)
    w.add_outline_item("Önsöz", 0)
    b1 = w.add_outline_item("Birinci Bölüm", 2)
    w.add_outline_item("Abdest", 3, parent=b1)
    w.add_outline_item("İkinci Bölüm", 4)
    nums = ArrayObject([NumberObject(0), DictionaryObject({NameObject("/S"): NameObject("/r")}),
                        NumberObject(2), DictionaryObject({NameObject("/S"): NameObject("/D")})])
    w._root_object[NameObject("/PageLabels")] = DictionaryObject({NameObject("/Nums"): nums})
    w.write(os.path.join(BURA, "etiketli.pdf"))
    yaz("etiketli", "\n".join(["Önsöz", TR[0][:60], "İçindekiler", TR[1][:60], "Birinci Bölüm", TR[2][:60], "Abdest", TR[3][:60], "İkinci Bölüm", TR[4][:60]]))


# 9) Düz Türkçe (gerileme denetimi): paragraflar, tire ile bölünmüş kelime.
def turkce():
    c = canvas.Canvas(os.path.join(BURA, "turkce_duz.pdf"), pagesize=A5)
    c.setFont("TrSerif", 11)
    y = 540
    satirlar = ["Temizlik bahsinde önce suyun kısımları anlatılır. Mutlak su, hiçbir kay-",
                "dı olmaksızın su denilen sudur ve onunla abdest alınır.", "",
                "Müellif bu konuda farklı görüşleri karşılaştırmış, delillerini tek tek",
                "zikretmiştir. Öğle ve ikindi namazları da ayrıca anlatılmıştır."]
    for s in satirlar:
        if s: c.drawString(30, y, s)
        y -= 16 if s else 14
    c.save()
    yaz("turkce_duz", "Temizlik bahsinde önce suyun kısımları anlatılır. Mutlak su, hiçbir kaydı olmaksızın su denilen sudur ve onunla abdest alınır.\nMüellif bu konuda farklı görüşleri karşılaştırmış, delillerini tek tek zikretmiştir. Öğle ve ikindi namazları da ayrıca anlatılmıştır.")


def donuk_kaydirilmis():
    """3.0.0 (11.6): aynı Türkçe sayfa (a) içerik yan yatırılıp /Rotate 90 ile düz gösterilir, (b) kırpma kutusu
    kaydırılmıştır (sol alt köşe 0 değil). Görünen sayfa ve beklenen metin turkce_duz ile aynıdır."""
    from pypdf import PdfReader, PdfWriter, Transformation
    from pypdf.generic import RectangleObject
    kaynak = os.path.join(BURA, "turkce_duz.pdf")
    w = PdfWriter(clone_from=kaynak)
    s = w.pages[0]
    gen, yuk = float(s.mediabox.width), float(s.mediabox.height)
    # İçerik saat yönünün tersine 90° döner (sayfa uzayında yan yatar); /Rotate 90 (saat yönünde) görünümde düzeltir.
    s.add_transformation(Transformation(ctm=(0, 1, -1, 0, yuk, 0)))
    s.mediabox = RectangleObject([0, 0, yuk, gen])
    s.cropbox = RectangleObject([0, 0, yuk, gen])
    s.rotate(90)
    w.write(os.path.join(BURA, "donuk.pdf"))
    w = PdfWriter(clone_from=kaynak)
    s = w.pages[0]
    s.add_transformation(Transformation().translate(57, 83))
    s.mediabox = RectangleObject([57, 83, 57 + gen, 83 + yuk])
    s.cropbox = RectangleObject([57, 83, 57 + gen, 83 + yuk])
    w.write(os.path.join(BURA, "kaydirilmis.pdf"))
    for ad in ("donuk", "kaydirilmis"):
        with open(os.path.join(BURA, "turkce_duz.txt"), encoding="utf-8") as f:
            yaz(ad, f.read())


# 10) 3.0.1 (K78): kelime arası bazen boşluk karakteri, bazen yalnız kaydırma (Word); satır sonunda kelime bölen tire.
def karma_bosluk():
    c = canvas.Canvas(os.path.join(BURA, "karma_bosluk.pdf"), pagesize=A5)
    satirlar = ["Bu denemede| kelimelerin arası bazen| boşlukla, bazen de ar-",
                "kasından gelen| kaydırma ile açılır; ikisi de| aynı okunur.",
                "1)| Birinci madde kısa| yazıldı, ikincisi ondan| uzundur.",
                "B Ö L Ü M sözü| harfleri aralıklı| dizilmiş olsa da bozulmaz."]
    y = 540
    for s in satirlar:
        t = c.beginText(30, y); t.setFont("TrSerif", 11)
        for i, p in enumerate(s.split("|")):
            if i: # boşluk karakteri yerine kalem kaydırılır
                p = p[1:]; t.setTextOrigin(x + 0.27 * 11, y)
            t.textOut(p)
            x = t.getX()
        c.drawText(t); y -= 16
    c.save()
    yaz("karma_bosluk", "\n".join(satirlar).replace("|", "").replace("ar-\nkasından", "arkasından"))


if __name__ == "__main__":
    chromium(); iki_sutun(); gorsel()
    eski("eski_cp1256", "cp1256", "WinAnsiEncoding")
    eski("eski_cp1256_ters", "cp1256", "WinAnsiEncoding", ters=True)
    eski("eski_mac", "mac_arabic", "MacRomanEncoding")
    eski("eski_bilinmeyen", "cp1256", "WinAnsiEncoding", bilinmeyen=True)
    eski("eski_mac_olcekli", "mac_arabic", "MacRomanEncoding", olcekli=True)
    osmanlica()
    sahte_kalin(); etiketli(); turkce(); donuk_kaydirilmis(); karma_bosluk()
    print("tamam")
