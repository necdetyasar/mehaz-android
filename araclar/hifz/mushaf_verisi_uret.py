# meta.json (tanzil_meta_oku.py çıktısı) → domain/hifz/.../MushafVerisi.kt. Kullanım: python3 -I mushaf_verisi_uret.py meta.json MushafVerisi.kt
import json,sys
o=json.load(open(sys.argv[1]))
tr="Fâtiha|Bakara|Âl-i İmrân|Nisâ|Mâide|En'âm|A'râf|Enfâl|Tevbe|Yûnus|Hûd|Yûsuf|Ra'd|İbrâhîm|Hicr|Nahl|İsrâ|Kehf|Meryem|Tâhâ|Enbiyâ|Hac|Mü'minûn|Nûr|Furkân|Şuarâ|Neml|Kasas|Ankebût|Rûm|Lokmân|Secde|Ahzâb|Sebe'|Fâtır|Yâsîn|Sâffât|Sâd|Zümer|Mü'min|Fussilet|Şûrâ|Zuhruf|Duhân|Câsiye|Ahkâf|Muhammed|Fetih|Hucurât|Kâf|Zâriyât|Tûr|Necm|Kamer|Rahmân|Vâkıa|Hadîd|Mücâdele|Haşr|Mümtehine|Saf|Cuma|Münâfikûn|Teğâbün|Talâk|Tahrîm|Mülk|Kalem|Hâkka|Meâric|Nûh|Cin|Müzzemmil|Müddessir|Kıyâme|İnsân|Mürselât|Nebe'|Nâziât|Abese|Tekvîr|İnfitâr|Mutaffifîn|İnşikâk|Bürûc|Târık|A'lâ|Gâşiye|Fecr|Beled|Şems|Leyl|Duhâ|İnşirâh|Tîn|Alak|Kadr|Beyyine|Zilzâl|Âdiyât|Kâria|Tekâsür|Asr|Hümeze|Fîl|Kureyş|Mâûn|Kevser|Kâfirûn|Nasr|Tebbet|İhlâs|Felak|Nâs".split("|")
assert len(tr)==114 and len(o['sura'])==114 and len(o['juz'])==31 and len(o['page'])==605
assert o['juz'][30]==[115,1] and o['page'][604]==[115,1]
def chunks(pairs,n=10):
    out=[]
    for i in range(0,len(pairs),n):
        out.append("        "+", ".join(f"{a}, {b}" for a,b in pairs[i:i+n])+",")
    return "\n".join(out)
k=lambda s: '"'+s.replace('"','\\"')+'"'
src='''package tr.mehaz.app.domain.hifz

// Bu dosya araçla üretildi (Görev 5.1): Tanzil Quran Metadata 1.0 (quran-data.js; Copyright (C) 2008-2009
// Tanzil.info; CC BY 3.0). İki bağımsız kopya karşılaştırıldı, sayılar birebir aynı. Türkçe adlar elle yazıldı.
// Elle değiştirme; MushafBilgisiTest toplamları ve bilinen başlangıçları denetler.

internal object MushafVerisi {{
    /** Her surenin ayet sayısı (1..114). */
    val AYET_SAYILARI = intArrayOf(
{chunks_flat}
    )

    /** Arapça sure adları (Tanzil). */
    val ARAPCA_ADLAR = arrayOf(
{ar}
    )

    /** Türkçe sure adları. */
    val TURKCE_ADLAR = arrayOf(
{trn}
    )

    /** Medenî sureler (geri kalanı Mekkî), Tanzil sınıflaması. */
    val MEDENI = setOf({medeni})

    /** 30 cüzün başladığı yer: sure, ayet çiftleri. */
    val CUZ_BASLARI = intArrayOf(
{juz}
    )

    /** Medine Mushafı (604 sayfa) sayfa başları: sure, ayet çiftleri. */
    val SAYFA_BASLARI = intArrayOf(
{page}
    )
}}
'''
counts=[s[0] for s in o['sura']]
chunks_flat="\n".join("        "+", ".join(map(str,counts[i:i+20]))+"," for i in range(0,114,20))
ar="\n".join("        "+", ".join(k(s[1]) for s in o['sura'][i:i+6])+"," for i in range(0,114,6))
trn="\n".join("        "+", ".join(k(t) for t in tr[i:i+8])+"," for i in range(0,114,8))
medeni=", ".join(str(i+1) for i,s in enumerate(o['sura']) if s[3]=='Medinan')
src=src.format(chunks_flat=chunks_flat,ar=ar,trn=trn,medeni=medeni,juz=chunks(o['juz'][:30]),page=chunks(o['page'][:604]))
open(sys.argv[2],'w').write(src)
