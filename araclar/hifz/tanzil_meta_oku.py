# Tanzil quran-data.js dosyasını ÇALIŞTIRMADAN metin olarak okur, sure/cüz/sayfa tablolarını JSON yazar.
# Kullanım: python3 -I tanzil_meta_oku.py quran-data.js > meta.json
import re,sys,json
t=open(sys.argv[1],encoding='utf-8').read()
def blk(name):
    m=re.search(r'QuranData\.'+name+r'\s*=\s*\[(.*?)\n\s*\];',t,re.S); return m.group(1)
def rows(name):
    return [r for r in re.findall(r'\[([^\[\]]*)\]',blk(name)) if r.strip()]
sura=[]
for r in rows('Sura'):
    p=[x.strip().strip("'\"") for x in re.findall(r"'[^']*'|\"[^\"]*\"|[^,]+",r)]
    if not p[0].isdigit() or len(p)<8: continue
    sura.append([int(p[1]),p[4],p[5],p[7]])
def nums(name): return [[int(x) for x in r.split(',')] for r in rows(name) if re.fullmatch(r'[\d,\s]+',r)]
print(json.dumps({'sura':sura,'juz':nums('Juz'),'page':nums('Page')},ensure_ascii=False))
