"""Şamile kitap listesini üretir (3.8.0, K95): app/src/main/assets/samile/liste.tsv

Kullanım: python3 -I araclar/samile_katalog.py book_metadata.parquet yollar.txt çıktı.tsv
 - book_metadata.parquet: AuthenticIlm/Shamela4_Full_DB `_meta/book_metadata.parquet`
 - yollar.txt: aynı sürümün `git ls-tree -r --name-only HEAD` çıktısı
Yalnız künye (ad, müellif, vefat, baskı kartı) ve dosya yolu yazılır; kitap metni yazılmaz.
Sütunlar: no, dal(1-40), ad, Türkçe ad, müellif, vefat(h), cilt, sayfa, tür, yol eki (addan çıkmıyorsa), kart
"""
import re
import sys

import pyarrow.parquet as pq

# (addaki asıl isim, müellifin vefatı ya da None) -> Türkçe bilinen ad
BILINEN = [
    ("مختصر القدوري", 428, "Muhtasaru'l-Kudûrî"), ("ملتقى الأبحر", 956, "Mülteka'l-Ebhur"),
    ("مجمع الأنهر في شرح ملتقى الأبحر", 1078, "Mecmau'l-Enhur"), ("الهداية في شرح بداية المبتدي", 593, "el-Hidâye"),
    ("بداية المبتدي", 593, "Bidâyetü'l-Mübtedî"),
    ("العناية شرح الهداية", 786, "el-İnâye"), ("البناية شرح الهداية", 855, "el-Binâye"), ("شرح الوقاية", 747, "Şerhu'l-Vikâye"),
    ("فتح القدير للكمال بن الهمام", 861, "Fethu'l-Kadîr (İbnü'l-Hümâm)"), ("فتح القدير للشوكاني", 1250, "Fethu'l-Kadîr (Şevkânî)"),
    ("نور الإيضاح ونجاة الأرواح في الفقه الحنفي", 1069, "Nûru'l-Îzâh"), ("مراقي الفلاح شرح نور الإيضاح", 1069, "Merâkı'l-Felâh"),
    ("حاشية الطحطاوي على مراقي الفلاح شرح نور الإيضاح", 1231, "Tahtâvî Hâşiyesi (Merâkı'l-Felâh)"),
    ("حاشية ابن عابدين", 1252, "Reddü'l-Muhtâr (İbn Âbidîn)"), ("تكملة حاشية ابن عابدين", 1306, "İbn Âbidîn Tekmilesi"),
    ("الدر المختار شرح تنوير الأبصار وجامع البحار", 1088, "ed-Dürrü'l-Muhtâr"), ("الاختيار لتعليل المختار", 683, "el-İhtiyâr"),
    ("كنز الدقائق", 710, "Kenzü'd-Dekâik"), ("البحر الرائق شرح كنز الدقائق ومنحة الخالق وتكملة الطوري", 970, "el-Bahru'r-Râik"),
    ("النهر الفائق شرح كنز الدقائق", 1005, "en-Nehru'l-Fâik"), ("تبيين الحقائق شرح كنز الدقائق وحاشية الشلبي", 743, "Tebyînü'l-Hakâik"),
    ("الجوهرة النيرة على مختصر القدوري", 800, "el-Cevheretü'n-Neyyire"), ("اللباب في شرح الكتاب", 1298, "el-Lübâb"),
    ("بدائع الصنائع في ترتيب الشرائع", 587, "Bedâiu's-Sanâi'"), ("المبسوط للسرخسي", 483, "el-Mebsût (Serahsî)"),
    ("تحفة الفقهاء", 540, "Tuhfetü'l-Fukahâ"),
    ("درر الحكام شرح غرر الأحكام", 885, "Dürerü'l-Hükkâm"), ("الأشباه والنظائر", 970, "el-Eşbâh ve'n-Nezâir (İbn Nüceym)"),
    ("الأشباه والنظائر", 911, "el-Eşbâh ve'n-Nezâir (Süyûtî)"), ("مجلة الأحكام العدلية", None, "Mecelle"),
    ("المحيط البرهاني", 616, "el-Muhîtu'l-Burhânî"),
    ("شرح معاني الآثار", 321, "Şerhu Meâni'l-Âsâr"), ("شرح مشكل الآثار", 321, "Şerhu Müşkili'l-Âsâr"),
    ("شرح العقيدة الطحاوية", 792, "Şerhu'l-Akîdeti't-Tahâviyye"),
    ("الفقه الأكبر", 150, "el-Fıkhu'l-Ekber"), ("التوحيد للماتريدي", 333, "Kitâbü't-Tevhîd (Mâtürîdî)"), ("تفسير الماتريدي", 333, "Te'vîlâtü'l-Kur'ân (Mâtürîdî)"),
    ("الرسالة للشافعي", 204, "er-Risâle (Şâfiî)"), ("الأم للشافعي", 204, "el-Ümm"), ("منهاج الطالبين وعمدة المفتين في الفقه", 676, "Minhâcü't-Tâlibîn"),
    ("المجموع شرح المهذب", 676, "el-Mecmû'"), ("روضة الطالبين وعمدة المفتين", 676, "Ravzatü't-Tâlibîn"), ("تحفة المحتاج في شرح المنهاج وحواشي الشرواني والعبادي", 974, "Tuhfetü'l-Muhtâc"),
    ("مغني المحتاج إلى معرفة معاني ألفاظ المنهاج", 977, "Muğni'l-Muhtâc"), ("نهاية المحتاج إلى شرح المنهاج", 1004, "Nihâyetü'l-Muhtâc"),
    ("المدونة", 179, "el-Müdevvene"), ("بداية المجتهد ونهاية المقتصد", 595, "Bidâyetü'l-Müctehid"), ("المغني لابن قدامة", 620, "el-Muğnî (İbn Kudâme)"),
    ("المحلى بالآثار", 456, "el-Muhallâ"), ("موطأ مالك", 179, "el-Muvatta"),
    ("صحيح البخاري", 256, "Sahîh-i Buhârî"), ("صحيح مسلم", 261, "Sahîh-i Müslim"), ("سنن أبي داود", 275, "Sünen-i Ebû Dâvûd"),
    ("سنن الترمذي", 279, "Sünen-i Tirmizî"), ("سنن النسائي", 303, "Sünen-i Nesâî"), ("سنن ابن ماجه", 273, "Sünen-i İbn Mâce"),
    ("مسند أحمد", 241, "Müsned-i Ahmed"), ("الأدب المفرد", 256, "el-Edebü'l-Müfred"), ("رياض الصالحين", 676, "Riyâzü's-Sâlihîn"),
    ("الأذكار للنووي", 676, "el-Ezkâr (Nevevî)"), ("الأربعون النووية", 676, "Kırk Hadis (Nevevî)"), ("بلوغ المرام من أدلة الأحكام", 852, "Bulûğu'l-Merâm"),
    ("مشكاة المصابيح", 741, "Mişkâtü'l-Mesâbîh"), ("فتح الباري بشرح البخاري", 852, "Fethu'l-Bârî"),
    ("عمدة القاري شرح صحيح البخاري", 855, "Umdetü'l-Kârî"), ("شرح النووي على مسلم", 676, "Nevevî'nin Müslim Şerhi"), ("مرقاة المفاتيح شرح مشكاة المصابيح", 1014, "Mirkâtü'l-Mefâtîh"),
    ("فيض القدير", 1031, "Feyzü'l-Kadîr"), ("الشمائل المحمدية للترمذي", 279, "Şemâil-i Şerîf (Tirmizî)"),
    ("تفسير الطبري جامع البيان", 310, "Taberî Tefsiri"), ("تفسير ابن كثير", 774, "İbn Kesîr Tefsiri"), ("تفسير القرطبي", 671, "Kurtubî Tefsiri"),
    ("تفسير الرازي", 606, "Tefsîr-i Kebîr (Fahreddîn Râzî)"), ("تفسير البيضاوي", 685, "Beyzâvî Tefsiri"), ("تفسير النسفي", 710, "Medârik (Nesefî)"),
    ("تفسير الكشاف", 538, "el-Keşşâf"), ("تفسير الجلالين", None, "Celâleyn Tefsiri"),
    ("تفسير الألوسي روح المعاني", 1270, "Rûhu'l-Meânî (Âlûsî)"), ("روح البيان", 1127, "Rûhu'l-Beyân (Bursevî)"), ("تفسير أبي السعود", 982, "Ebüssuûd Tefsiri"),
    ("أحكام القرآن للجصاص", 370, "Ahkâmü'l-Kur'ân (Cessâs)"), ("الإتقان في علوم القرآن", 911, "el-İtkân"), ("الدر المنثور في التفسير بالمأثور", 911, "ed-Dürrü'l-Mensûr"),
    ("إحياء علوم الدين", 505, "İhyâu Ulûmi'd-Dîn"), ("بداية الهداية", 505, "Bidâyetü'l-Hidâye"),
    ("المنقذ من الضلال", 505, "el-Münkız mine'd-Dalâl"), ("الرسالة القشيرية", 465, "Kuşeyrî Risâlesi"),
    ("قوت القلوب في معاملة المحبوب ووصف طريق المريد إلى مقام التوحيد", 386, "Kûtü'l-Kulûb"),
    ("تنبيه الغافلين بأحاديث سيد الأنبياء والمرسلين للسمرقندي", 373, "Tenbîhü'l-Gâfilîn"), ("الشفا بتعريف حقوق المصطفى", 544, "eş-Şifâ (Kādî İyâz)"),
    ("سيرة ابن هشام", 213, "Sîretü İbn Hişâm"), ("زاد المعاد في هدي خير العباد", 751, "Zâdü'l-Meâd"),
    ("البداية والنهاية", 774, "el-Bidâye ve'n-Nihâye"), ("الكامل في التاريخ", 630, "el-Kâmil fi't-Târîh"), ("سير أعلام النبلاء", 748, "Siyeru A'lâmi'n-Nübelâ"),
    ("الطبقات الكبرى", 230, "et-Tabakâtü'l-Kübrâ (İbn Sa'd)"), ("الإصابة في تمييز الصحابة", 852, "el-İsâbe"), ("أسد الغابة في معرفة الصحابة", 630, "Üsdü'l-Gâbe"),
    ("تاريخ ابن خلدون", 808, "Târîhu İbn Haldûn"),
    ("الآجرومية", 723, "el-Âcurrûmiyye"), ("ألفية ابن مالك", 672, "Elfiyye (İbn Mâlik)"), ("الكافية في علم النحو", 646, "el-Kâfiye"),
    ("الشافية في علم التصريف", 646, "eş-Şâfiye"), ("شرح قطر الندى وبل الصدى", 761, "Şerhu Katri'n-Nedâ"), ("مغني اللبيب عن كتب الأعاريب", 761, "Muğni'l-Lebîb"),
    ("لسان العرب", 711, "Lisânü'l-Arab"), ("القاموس المحيط", 817, "el-Kâmûsü'l-Muhît"), ("مختار الصحاح", 666, "Muhtâru's-Sıhâh"), ("المفردات في غريب القرآن", 502, "el-Müfredât (Râgıb)"),
    ("كشف الظنون عن أسامي الكتب والفنون", 1067, "Keşfü'z-Zunûn"), ("التعريفات", 816, "et-Ta'rîfât (Cürcânî)"),
]


def sade(ad):
    """Baskı ekini (" - ط …", " = …", "[…]") atar."""
    return re.split(r"\s+(?:-|=|–)\s*|\s+(?:ط|ت|ن)\s|\s*[\[(]", ad.strip())[0].strip()


def slug(ad):
    return re.sub(r"[^\w]+", "-", ad).strip("-")


RAKAM = str.maketrans("٠١٢٣٤٥٦٧٨٩", "0123456789")


def sayi(kart, etiket):
    m = re.search(etiket + r"\s*:\s*([٠-٩0-9]{1,5})", kart)
    return int(m.group(1).translate(RAKAM)) if m else 0


def main(meta, yollar, cikti):
    yol = {}
    for s in open(yollar, encoding="utf8"):
        s = s.strip()
        if s.endswith("/pages.jsonl"):
            yol[int(s.split("/")[1].split("__")[0])] = s
    bilinen = {(a, v): t for a, v, t in BILINEN}
    kullanilan, satirlar, dallar = set(), [], {}
    for k in sorted(pq.read_table(meta).to_pylist(), key=lambda x: x["book_id"]):
        no, y = k["book_id"], yol.get(k["book_id"])
        if y is None or k["is_hidden"]:
            continue
        dallar.setdefault(int(y[:2]), y.split("/")[0])
        ad = re.sub(r"\s+", " ", k["title_ar"]).strip()
        vefat = k["main_author_death_hijri"] or 0
        vefat = 0 if vefat >= 99999 else vefat
        tr = ""
        for anahtar in ((sade(ad), vefat), (sade(ad), None)):
            if anahtar in bilinen:
                tr, _ = bilinen[anahtar], kullanilan.add(anahtar)
                break
        kart = (k["betaka_text"] or "").replace("\t", " ").replace("\n", "\r").strip("\r")
        kart = "¦".join(x.strip() for x in kart.split("\r") if x.strip())
        ek = y.split("/")[1].split("__", 1)[1]
        satirlar.append("\t".join(map(str, (
            no, int(y[:2]), ad, tr, re.sub(r"\s+", " ", k["main_author_name_ar"] or "").strip(), vefat,
            max(k["volume_count_observed"] or 0, sayi(kart, "عدد الأجزاء")), sayi(kart, "عدد الصفحات"), k["book_type"] or 0,
            "" if ek == slug(ad) else ek, kart,
        ))))
    with open(cikti, "w", encoding="utf8", newline="\n") as f:
        f.write("\n".join(satirlar) + "\n")
    print(len(satirlar), "kitap;", sum(1 for s in satirlar if s.split("\t")[3]), "Türkçe adlı")
    print("tutmayan:", [a for a in bilinen if a not in kullanilan])
    print("dallar:", dallar)


main(*sys.argv[1:4])
