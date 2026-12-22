# Referans okuyucu kodunu (referans/okuyucu/reader.js) uygulamaya uyarlar; yalnız ANDROID_UYARLAMA maddeleri.
# Kullanım: python3 araclar/okuyucu_uyarla.py referans/okuyucu/reader.js app/src/main/assets/okuyucu/reader.js
import sys
src=open(sys.argv[1]).read()
out=src
def rep(a,b,count=1):
    global out
    n=out.count(a)
    if n!=count: raise SystemExit(f"beklenen {count}, bulunan {n}: {a[:90]!r}")
    out=out.replace(a,b)
def cut(start,end):
    """start dahil, end hariç bölümü sil."""
    global out
    i=out.index(start); j=out.index(end,i)
    out=out[:i]+out[j:]

HDR="/* Me'haz uyarlaması: referans/okuyucu/reader.js; yalnız docs/03_OKUYUCU/ANDROID_UYARLAMA.md maddeleri değişti (yorumlarda \"M<n>\"). */\n"
out=HDR+out

# M3: localStorage kalkar; durum uygulamada saklanır. Köprü (M2): addWebMessageListener nesnesi window.mehaz.
rep("""const KEY='fk.v1';let S={prefs:{...DEF},pos:{},last:null,marks:[],hls:[]};
try{const j=localStorage.getItem(KEY);if(j){const o=JSON.parse(j);S={...S,...o,prefs:{...DEF,...(o.prefs||{})}}}}catch(e){}
let svT;const save=()=>{clearTimeout(svT);svT=setTimeout(()=>{try{localStorage.setItem(KEY,JSON.stringify(S))}catch(e){}},250)};
const META=JSON.parse($('#meta').textContent);
const BOOKS=META.map((m,i)=>({...m,i,rtl:m.lang==='ar'}));
const BY=Object.fromEntries(BOOKS.map(b=>[b.id,b]));""",
"""let S={prefs:{...DEF},pos:{},last:null,marks:[],hls:[]};
/* M2/M3: uygulama köprüsü. Durum (ayar, konum, yer imi, vurgu) uygulamada saklanır; localStorage yok. */
const BR=window.mehaz;let rid=0,READY=false,FEAT={};const PEND=new Map();
const send=o=>{try{BR.postMessage(JSON.stringify(o))}catch(e){}};
const ask=o=>new Promise((res,rej)=>{const id=++rid;PEND.set(id,{res,rej});send({...o,id})});
let svT;const flush=()=>{if(!READY)return;clearTimeout(svT);send({t:'save',state:{prefs:S.prefs,pos:S.pos,last:S.last,marks:S.marks,hls:S.hls}})};
const save=()=>{if(!READY)return;clearTimeout(svT);svT=setTimeout(flush,250)};
/* Çıkarken bekleyen kayıt önce gönderilir, sonra uygulamaya "geri" denir. */
const leave=()=>{flush();send({t:'back'})};
/* Uygulama arka plana geçerken veya ekran dönerken bekleyen kayıt gönderilir. */
document.addEventListener('visibilitychange',()=>{if(document.hidden)flush()});addEventListener('pagehide',flush);
/* Yakalanmamış hata uygulamaya bildirilir ve ekranda gösterilir (telefonda tanı için). */
const hataBildir=m=>{m=String(m||'bilinmeyen hata').slice(0,300);send({t:'error',msg:m});try{toast('Hata: '+m,6000)}catch(x){}};
addEventListener('error',e=>hataBildir(e.message));addEventListener('unhandledrejection',e=>hataBildir(e.reason&&e.reason.message||e.reason));
let META=[],BOOKS=[],BY={};""")

# M2/M12: veri köprüden sayfa sayfa; açma (zlib) Kotlin'de. Komşu sayfalar önbellekte.
rep("""async function inflate(b64){const bin=atob(b64),u=new Uint8Array(bin.length);for(let i=0;i<bin.length;i++)u[i]=bin.charCodeAt(i);return await new Response(new Blob([u]).stream().pipeThrough(new DecompressionStream('deflate'))).text()}
const raw=async(b,ci)=>JSON.parse(await inflate(document.getElementById('d-'+b.id+'-'+ci).textContent));
const CACHE=new Map();
function chunk(b,ci){const k=b.id+':'+ci;if(CACHE.has(k)){const v=CACHE.get(k);CACHE.delete(k);CACHE.set(k,v);return v}const p=raw(b,ci);CACHE.set(k,p);if(CACHE.size>10)CACHE.delete(CACHE.keys().next().value);return p}
async function getPage(b,pi){const ci=Math.floor(pi/b.ch);return (await chunk(b,ci))[pi-ci*b.ch]}""",
"""/* M2/M12: sayfa başına istek; açma işlemi Kotlin'de. Son 12 sayfa önbellekte. */
const CACHE=new Map();
function fetchPage(b,pi){const k=b.id+':'+pi;if(CACHE.has(k)){const v=CACHE.get(k);CACHE.delete(k);CACHE.set(k,v);return v}const p=ask({t:'page',bk:b.id,pi}).then(m=>m.page);p.catch(()=>{if(CACHE.get(k)===p)CACHE.delete(k)});CACHE.set(k,p);if(CACHE.size>12)CACHE.delete(CACHE.keys().next().value);return p}
async function getPage(b,pi){try{return await fetchPage(b,pi)}catch(e){return null}}""")

# M13: sistem çubukları okuyucu temasına uyar (theme-color yerine uygulamaya bildirilir).
rep("""const bg=getComputedStyle(r).getPropertyValue('--bg').trim();let m=$('meta[name=theme-color]');if(!m){m=document.createElement('meta');m.name='theme-color';document.head.appendChild(m)}m.content=bg;save()}""",
"""send({t:'theme',dark:th==='night'||th==='oled'});save()}""")

# M1/M4: yalnız okuyucu görünümü; history/popstate kalkar, geri tuşu uygulamada.
cut("function show(v,push=true)","function toast(")
rep("let view='lib',cur=null,hist=0;","const view='reader';let cur=null;")
cut("/* ---------- library ---------- */","/* ---------- reader ---------- */")

# M8: sayfa veya kitap değişince seçim çubuğu kapanır. Sayfa gelmezse bildirim.
rep("""async function renderPage(){const b=cur.b,pi=cur.pi;const pg=await getPage(b,pi);if(!pg||cur.pi!==pi)return;""",
"""async function renderPage(){const b=cur.b,pi=cur.pi;selbar.classList.remove('on');try{getSelection().removeAllRanges()}catch(e){}const pg=await getPage(b,pi);if(cur.pi!==pi||cur.b!==b)return;if(!pg){toast('Sayfa açılamadı');if(!cur.n)showHome();return}""")
rep("""if(pi<b.nums.length-1&&(pi+1)%b.ch===b.ch-1)chunk(b,Math.floor((pi+1)/b.ch)+0);const nc=Math.floor((pi+b.ch/2)/b.ch);if(nc*b.ch<b.nums.length)chunk(b,nc)}""",
"""if(pi+1<b.nums.length)fetchPage(b,pi+1).catch(()=>{});if(pi>0)fetchPage(b,pi-1).catch(()=>{})}""")
rep("""$('#v-reader').classList.remove('hide');show('reader');renderPage();wake()}""",
"""barsHidden=false;$('#v-reader').classList.remove('hide');renderPage();wake()}""")

# M4: geri ve "kitapta ara" uygulamaya mesaj yollar.
rep("""$('#back').onclick=()=>{try{history.back()}catch(e){show('lib',false)}setTimeout(()=>{if(view==='reader')show(S.fromSearch?'search':'lib',false)},120)};""",
"""$('#back').onclick=leave;""")
rep("""$('#rsearch').onclick=()=>{SC=new Set([cur.b.id]);renderScope();show('search')};""",
"""$('#rsearch').onclick=()=>send({t:'search',bk:cur.b.id});""")
# M5: ekran açık kalsın, uygulamada FLAG_KEEP_SCREEN_ON.
rep("""let wl=null;async function wake(){try{if(S.prefs.wake&&navigator.wakeLock){wl=await navigator.wakeLock.request('screen')}else if(wl){wl.release();wl=null}}catch(e){}}
document.addEventListener('visibilitychange',()=>{if(!document.hidden&&view==='reader')wake()});""",
"""function wake(){send({t:'wake',on:!!S.prefs.wake})}""")

# M4: panel açık/kapalı uygulamaya bildirilir (geri tuşu önce paneli kapatır); geçmişe kayıt yok.
rep("""if(cb)cb();try{history.pushState({v:'sheet'},'')}catch(e){}}
function closeSheet(){$('#sheet').className='glass';$('#bd').className='';}""",
"""if(cb)cb();send({t:'sheet',open:true})}
function closeSheet(){$('#sheet').className='glass';$('#bd').className='';send({t:'sheet',open:false})}""")

# M6: sıfırlama onayı uygulama penceresiyle.
rep("""$('#rst').onclick=()=>{if(confirm('Yer imleri, vurgular, notlar ve ayarlar silinsin mi?')){S={prefs:{...DEF},pos:{},last:null,marks:[],hls:[]};save();applyPrefs();closeSheet();if(view==='lib')renderLib();if(view==='reader')renderPage()}}})}""",
"""$('#rst').onclick=()=>send({t:'confirmReset'})})}
function doReset(){S={prefs:{...DEF},pos:{},last:null,marks:[],hls:[]};save();applyPrefs();closeSheet();if(cur)cur.home?showHome():renderPage();wake()}""")

# M7: dokunma hatası düzeltmesi.
rep("""selbar.addEventListener('mousedown',e=>e.preventDefault());selbar.addEventListener('touchstart',e=>e.preventDefault(),{passive:false});""",
"""selbar.addEventListener('mousedown',e=>e.preventDefault());selbar.addEventListener('touchstart',e=>e.preventDefault(),{passive:false});
/* M7: touchstart engellendiği için dokunmatikte click gelmiyordu. */
selbar.addEventListener('touchend',e=>{e.preventDefault();e.target.closest('button')?.click()},{passive:false});""")

# M6: kopyalama uygulama panosuyla.
rep("""try{await navigator.clipboard.writeText(t)}catch(e){const ta=document.createElement('textarea');ta.value=t;document.body.appendChild(ta);ta.select();document.execCommand('copy');ta.remove()}""",
"""send({t:'copy',text:t});""")

# M1: İşaretler görünümü yok (Defterim'de).
rep("""if(view==='reader'&&cur.b.id===h.bk)renderPage().then(()=>{});else renderMarks()};""","""if(cur&&cur.b.id===h.bk)renderPage()};""")
rep("""$('#hd').onclick=()=>{S.hls=S.hls.filter(x=>x.id!==id);save();closeSheet();if(view==='reader')renderPage();else renderMarks()}})}""",
"""$('#hd').onclick=()=>{S.hls=S.hls.filter(x=>x.id!==id);save();closeSheet();if(cur)renderPage()}})}""")
cut("/* ---------- marks view ---------- */","/* ---------- init ---------- */")

# M1/M2/M10/M12: açılış köprüden; sekmeler, arama ekranı ve DecompressionStream denetimi yok.
rep("""$$('#tabs button').forEach(b=>b.onclick=()=>{const v=b.dataset.v;if(v==='set'){settingsSheet(false);return}if(v==='search'){SC=new Set(BOOKS.map(x=>x.id));renderScope()}show(v)});
$('#ico-s').innerHTML=ic('search');$('#ico-bk').innerHTML=ic('book');$('#ico-n').innerHTML=ic('notes');$('#ico-sl').innerHTML=ic('sl');
$('#back').innerHTML=ic('back');$('#tocb').innerHTML=ic('list');$('#rsearch').innerHTML=ic('search');$('#aab').innerHTML='<span class="aa">aA</span>';$('#qgo').innerHTML=ic('search');""",
"""$('#back').innerHTML=ic('back');$('#tocb').innerHTML=ic('list');$('#rsearch').innerHTML=ic('search');$('#aab').innerHTML='<span class="aa">aA</span>';""")
rep("""if(typeof DecompressionStream==='undefined')document.body.insertAdjacentHTML('afterbegin','<p style="padding:20px;position:relative;z-index:99">Bu tarayıcı sıkıştırılmış veriyi açamıyor. Lütfen güncel Chrome, Safari veya Edge kullanın.</p>');
applyPrefs();renderScope();show('lib',false);
window.__fk={S,BOOKS,openBook,show};""",
"""/* M10: üst/alt boşluk uygulamadan gelir. */
function setSa(m){const r=document.documentElement.style;if(Number.isFinite(m.top))r.setProperty('--sa-t',m.top+'px');if(Number.isFinite(m.bottom))r.setProperty('--sa-b',m.bottom+'px')}
const isObj=v=>v!==null&&typeof v==='object'&&!Array.isArray(v);
/* Uygulamadan gelen her mesaj doğrulanır. */
BR.onmessage=e=>{let m;try{m=JSON.parse(e.data)}catch(x){return}if(!isObj(m))return;
 if(typeof m.id==='number'){const p=PEND.get(m.id);if(p){PEND.delete(m.id);m.ok===true?p.res(m):p.rej(m)}return}
 if(m.t==='closeSheet')closeSheet();else if(m.t==='reset')doReset();else if(m.t==='sa')setSa(m);else if(m.t==='close')leave()};
function fail(){document.body.insertAdjacentHTML('afterbegin','<p style="padding:20px;position:relative;z-index:99">Okuyucu açılamadı.</p>')}
ask({t:'init'}).then(m=>{if(!Array.isArray(m.meta)){fail();return}META=m.meta;BOOKS=META.map((x,i)=>({...x,i,rtl:x.lang==='ar'}));BY=Object.fromEntries(BOOKS.map(b=>[b.id,b]));
 FEAT=isObj(m.features)?m.features:{};$('#rsearch').style.display=FEAT.search===true?'':'none';
 const st=m.state;if(isObj(st))S={prefs:{...DEF,...(isObj(st.prefs)?st.prefs:{})},pos:isObj(st.pos)?st.pos:{},last:typeof st.last==='string'?st.last:null,marks:Array.isArray(st.marks)?st.marks:[],hls:Array.isArray(st.hls)?st.hls:[]};
 if(isObj(m.sa))setSa(m.sa);READY=true;applyPrefs();
 const o=isObj(m.open)?m.open:{},b=BY[o.bk];if(b)openBook(b,Number.isFinite(o.n)?o.n:null);else fail()}).catch(fail);""")

# ---------------------------------------------------------------------------
# Me'haz kararları (docs/08_KARARLAR.md K28–K30): kullanıcının telefon denemesinden sonra istediği,
# referansta olmayan davranışlar. ANDROID_UYARLAMA ve OKUYUCU.md bu kararlara göre güncellendi.
# ---------------------------------------------------------------------------

# K28: sayfa geçişleri "İçindekiler'den atlandı" bilgisini sıfırlar; kapak açıkken eski sayfa çizilmez.
rep("""async function turn(d,fromSwipe){const b=cur.b,ni=cur.pi+d;""",
"""async function turn(d,fromSwipe){if(cur.home)return;cur.jumped=false;const b=cur.b,ni=cur.pi+d;""")
rep("""if(cur.pi!==pi||cur.b!==b)return;""","""if(cur.pi!==pi||cur.b!==b||cur.home)return;""")
rep("""function gotoPage(n){cur.pi=pidx(cur.b,n);CTX={rx:null};renderPage()}""",
"""function gotoPage(n){leaveHome();cur.pi=pidx(cur.b,n);CTX={rx:null};renderPage()}""")
rep("""function openBook(b,n,ctx){S.fromSearch=!!(ctx&&ctx.rx);""","""function openBook(b,n,ctx){$('#v-reader').classList.remove('home');S.fromSearch=!!(ctx&&ctx.rx);""")
rep("""rS.addEventListener('touchstart',e=>{if(e.touches.length!==1||!S.prefs.swipe){""","""rS.addEventListener('touchstart',e=>{if(e.touches.length!==1||!S.prefs.swipe||cur.home){""")
rep("""addEventListener('keydown',e=>{if(view!=='reader'||e.target.matches('input,textarea'))return;""",
"""addEventListener('keydown',e=>{if(view!=='reader'||cur.home||e.target.matches('input,textarea'))return;""")
rep("""$$('[data-g]',L).forEach(e=>e.onclick=()=>{closeSheet();gotoPage(+e.dataset.g)});""",
"""$$('[data-g]',L).forEach(e=>e.onclick=()=>{closeSheet();gotoPage(+e.dataset.g);cur.jumped=true});""")

# K29: alttan açılan paneller dört yolla kapanır: geri, dışına dokunma, aşağı kaydırma, sol üstte ✕.
rep("""function openSheet(html,o={},cb){const sh=$('#sheet');sh.innerHTML=html;""",
"""function openSheet(html,o={},cb){const sh=$('#sheet');sh.innerHTML=html;sh.style.translate='';const hd=$('.sh',sh);if(hd){const x=$('[data-close]',hd);if(x)hd.prepend(x)}sh.insertAdjacentHTML('afterbegin','<div class="grip"></div>');""")

# K30: okuma ayarlarını varsayılanlara döndür (yer imleri, vurgular, notlar silinmez).
rep(""" <button class="danger" id="rst">""",""" <button class="btn2" id="dflt" style="width:100%;margin:14px 0 4px">Okuma ayarlarını varsayılanlara döndür</button>
 <button class="danger" id="rst">""")
rep("""$('#rst').onclick=()=>send({t:'confirmReset'})})}""",
"""$('#rst').onclick=()=>send({t:'confirmReset'});$('#dflt').onclick=()=>{S.prefs={...DEF};applyPrefs();wake();settingsSheet(inReader);toast('Okuma ayarları varsayılana döndü')}})}""")

# K28: açılışta kayıtlı sayfa yoksa kitap kapağı.
rep("""const o=isObj(m.open)?m.open:{},b=BY[o.bk];if(b)openBook(b,Number.isFinite(o.n)?o.n:null);else fail()}).catch(fail);""",
"""const o=isObj(m.open)?m.open:{},b=BY[o.bk];if(b){openBook(b,Number.isFinite(o.n)?o.n:null);if(Number.isFinite(o.n))cur.jumped=true;else if(!S.pos[b.id])showHome()}else fail()}).catch(fail);""")

rep("""/* M10: üst/alt boşluk uygulamadan gelir. */""",
r"""/* K28: kitap kapağı (kitabın ana sayfası) ve geri tuşu. Geri: panel açıksa kapanır; İçindekiler'den
   atlandıysa veya ilk sayfadaysa kapağa; diğer sayfalarda önceki sayfaya; kapakta 2 sn içinde ikinci geri çıkar. */
let exitT=0;
function coverHTML(b){const h=Number(b.hue)||210;return `<div class="cover" style="background:linear-gradient(160deg,hsl(${h} 70% 44%),hsl(${h-16} 78% 58%))">${b.rtl?`<span class="ar">${esc(b.ar||b.title||'')}</span>`:`<span class="tr">${esc(b.title||'')}</span>`}</div>`}
function leaveHome(){exitT=0;if(cur&&cur.home){cur.home=false;$('#v-reader').classList.remove('home')}}
function showHome(){const b=cur.b;cur.home=true;cur.jumped=false;exitT=0;selbar.classList.remove('on');try{getSelection().removeAllRanges()}catch(e){}
 barsHidden=false;const v=$('#v-reader');v.classList.remove('hide');v.classList.add('home');setPill(null);
 const n=S.pos[b.id],t=b.toc,rows=[];for(let i=0;i<t.length&&rows.length<300;i++)if(t[i][0]<=2)rows.push(i);
 $('#rTitle').innerHTML=`<b>${esc(b.title||'')}</b><small>Kitap kapağı</small>`;
 pageEl.className='home';pageEl.dir='ltr';
 pageEl.innerHTML=`<div class="kapak">${coverHTML(b)}<h1>${esc(b.title||'')}</h1>${b.ar?`<div class="ar2" dir="rtl">${esc(b.ar)}</div>`:''}${b.author?`<div class="a">${esc(b.author)}</div>`:''}<div class="pg">${b.nums.length.toLocaleString('tr')} ${esc(b.unit||'sayfa')}</div></div>`+
  (n?`<button class="cont" id="hDevam"><div><small>Kaldığın yerden devam et</small><b>${esc(PG(b))} ${n}</b>${secOf(b,n)?`<small class="${b.rtl?'ar':''}">${esc(secOf(b,n).slice(0,48))}</small>`:''}</div>${ic('fwd')}</button>`:'')+
  `<button class="btn" id="hBas">Baştan oku</button>`+
  (rows.length?`<h2 class="kt">İçindekiler</h2><div class="ktl" dir="${b.rtl?'rtl':'ltr'}">${rows.map(i=>`<div class="tr l${t[i][0]}"><button class="tt ${b.rtl?'ar':''}" style="text-align:start;flex:1" data-hg="${t[i][2]}">${esc(t[i][1])}</button><span class="pp">${t[i][2]}</span></div>`).join('')}</div>`:'');
 const dv=$('#hDevam');if(dv)dv.onclick=()=>gotoPage(n);$('#hBas').onclick=()=>gotoPage(b.nums[0]);
 $$('[data-hg]',pageEl).forEach(e=>e.onclick=()=>{gotoPage(+e.dataset.hg);cur.jumped=true});rS.scrollTop=0}
function navBack(){try{
 if($('#sheet').classList.contains('on')){closeSheet();return}
 if(!cur){leave();return}
 if(cur.home){if(Date.now()-exitT<2000){leave();return}exitT=Date.now();toast('Çıkmak için tekrar geri',2000);return}
 if(cur.jumped||cur.pi===0){showHome();return}
 turn(-1)}finally{send({t:'ack'})}}
/* K29: panel başlığından veya tutamaçtan aşağı kaydırınca panel kapanır. */
{const sh=$('#sheet');let y0=null,dy=0,t0=0;
 sh.addEventListener('touchstart',e=>{const t=e.target;if(e.touches.length!==1||!t.closest('.grip,.sh')||t.closest('button,input')){y0=null;return}y0=e.touches[0].clientY;dy=0;t0=Date.now()},{passive:true});
 sh.addEventListener('touchmove',e=>{if(y0===null)return;dy=Math.max(0,e.touches[0].clientY-y0);sh.style.translate=`0 ${dy}px`},{passive:true});
 const end=()=>{if(y0===null)return;y0=null;const fast=dy/(Date.now()-t0)>.6&&dy>30;sh.style.translate='';if(dy>90||fast)closeSheet()};
 sh.addEventListener('touchend',end,{passive:true});sh.addEventListener('touchcancel',()=>{y0=null;sh.style.translate=''},{passive:true})}
/* M10: üst/alt boşluk uygulamadan gelir. */""")
rep("""else if(m.t==='close')leave()};""","""else if(m.t==='close')leave();else if(m.t==='navBack')navBack()};""")

# ---------------------------------------------------------------------------
# Görev 3.2 (docs/08_KARARLAR.md K31): Araştır'dan açılış ve kitapta ara.
# ---------------------------------------------------------------------------

# K31: "Kitapta ara" uygulamanın Araştır ekranında açılır; bekleyen kayıt önce gönderilir.
rep("""$('#rsearch').onclick=()=>send({t:'search',bk:cur.b.id});""",
"""/* Görev 3.2: kitapta ara uygulamanın Araştır ekranında, kapsam bu kitap. Bekleyen kayıt önce gönderilir. */
$('#rsearch').onclick=()=>{flush();send({t:'search',bk:cur.b.id})};""")

# K31: Araştır sonucundan açıldıysa geri önce bulunan sayfaya (boyalı), o sayfada sonuçlara döner.
rep(""" if(cur.jumped||cur.pi===0){showHome();return}""",
""" /* Görev 3.2 (K31): Araştır sonucundan açıldıysa ilk geri sonuç sayfasına (boyalı) döner, o sayfada geri sonuçlara çıkar. */
 if(cur.arama!=null){if(cur.pi===cur.arama){leave();return}leaveHome();cur.pi=cur.arama;CTX={rx:cur.araRx};renderPage();return}
 if(cur.jumped||cur.pi===0){showHome();return}""")

# K31: açılışta o.q (normalize arama terimleri, uygulamada denetlenir) varsa eşleşmeler boyanır (k / n).
rep("""const o=isObj(m.open)?m.open:{},b=BY[o.bk];if(b){openBook(b,Number.isFinite(o.n)?o.n:null);""",
"""const o=isObj(m.open)?m.open:{},b=BY[o.bk];
 /* Görev 3.2: Araştır sonucundan açılış; o.q normalize arama terimleri, eşleşmeler boyanır (k / n). */
 const q=Array.isArray(o.q)&&o.q.length&&o.q.length<=20&&o.q.every(x=>typeof x==='string'&&x.length>0&&x.length<=200)?o.q:null;
 if(b){if(q&&Number.isFinite(o.n)){const rx=mkRx(q);openBook(b,o.n,{rx});cur.arama=cur.pi;cur.araRx=rx;return}
  openBook(b,Number.isFinite(o.n)?o.n:null);""")

# Görev 3.2: 0 numaralı sayfa da açılabilsin (numara 1'den başlamak zorunda değil, KITAP_BICIMI).
rep("""pidx(b,n||S.pos[b.id]||b.nums[0])""","""pidx(b,n!=null?n:(S.pos[b.id]||b.nums[0]))""")

# Görev 3.2: boyama uygulamanın normalizasyonu kadar geniş: aksanlı Latin harfleri (ḥ ṣ ā î …),
# her birleşik işaret ve Arap/Farsça rakamlar da eşleşir (aramanın bulduğu sayfa boyasız açılmasın).
rep(r"""function mkRx(words){const pats=words.map(w=>{let o='';for(const ch of w){if(ch===' '){o+='[^\\p{L}\\p{N}]+';continue}const c=AC[ch]||TC[ch]||null;const e=c?'['+c+']':ch.replace(/[.*+?^${}()|[\]\\\/-]/g,'\\$&');o+=e+OPT}return o});return new RegExp(pats.join('|'),'giu')}""",
r"""/* Görev 3.2: aksanlı Latin harfleri, bütün birleşik işaretler ve Arap/Farsça rakamlar da eşleşir. */
const XC=(()=>{const m={...TC},add=(k,c)=>{if(!(m[k]||'').includes(c))m[k]=(m[k]||k)+c};
 for(const[a,z]of[[0xC0,0x24F],[0x1E00,0x1EFF]])for(let cp=a;cp<=z;cp++){const ch=String.fromCodePoint(cp),d=ch.normalize('NFD')[0].toLowerCase();if(d>='a'&&d<='z'&&d!==ch)add(d,ch)}
 for(let i=0;i<10;i++){add(String(i),String.fromCharCode(0x660+i));add(String(i),String.fromCharCode(0x6F0+i))}return m})();
const OPT2='[\\p{M}\\u0640\'’‘´ʼʿʾ]*';
function mkRx(words){const pats=words.map(w=>{let o='';for(const ch of w){if(ch===' '){o+='[^\\p{L}\\p{N}]+';continue}const c=AC[ch]||XC[ch]||null;const e=c?'['+c+']':ch.replace(/[.*+?^${}()|[\]\\\/-]/g,'\\$&');o+=e+OPT2}return o});return new RegExp(pats.join('|'),'giu')}""")

# ---------------------------------------------------------------------------
# Görev 4.1 (Defterim): Defterim'den açılış. open.df (sayfa verilince) → geri o sayfada Defterim'e döner
# (K31'deki gibi: başka sayfaya geçildiyse önce o sayfaya). open.hl (vurgu kimliği, uygulamada denetlenir) →
# sayfa açılınca vurguya kaydırılır ve kısa süre belirginleşir; vurgu sayfada yoksa bildirilir.
# ---------------------------------------------------------------------------
rep(""" if(CTX.rx&&sm.length){CTX.k=0;sm[0].classList.add('cur');rS.scrollTop=Math.max(0,sm[0].offsetTop-180)}else rS.scrollTop=0;""",
""" if(CTX.rx&&sm.length){CTX.k=0;sm[0].classList.add('cur');rS.scrollTop=Math.max(0,sm[0].offsetTop-180)}else rS.scrollTop=0;
 if(CTX.hl){const id=CTX.hl;CTX.hl=null;goHl(id)}""")
rep("""function setPill(sm){""",
"""/* Görev 4.1: Defterim'den açılınca vurguya kaydırılır, kısa süre çerçevelenir (hareket azaltmada çerçevesiz). */
function goHl(id){const es=$$('.hl',pageEl).filter(e=>e.dataset.h===id);if(!es.length){toast('Vurgu bu sayfada bulunamadı (konum belirsiz).',3000);return}
 rS.scrollTop=Math.max(0,es[0].offsetTop-180);if(matchMedia('(prefers-reduced-motion: reduce)').matches)return;
 es.forEach(e=>e.animate([{boxShadow:'0 0 0 3px var(--a1)'},{boxShadow:'0 0 0 3px var(--a1)',offset:.6},{boxShadow:'0 0 0 3px transparent'}],{duration:2200,easing:'ease-out'}))}
function setPill(sm){""")
rep("""leaveHome();cur.pi=cur.arama;CTX={rx:cur.araRx};renderPage();return}""",
"""leaveHome();cur.pi=cur.arama;CTX={rx:cur.araRx,hl:cur.araHl};renderPage();return}""")
rep(""" if(b){if(q&&Number.isFinite(o.n)){const rx=mkRx(q);openBook(b,o.n,{rx});cur.arama=cur.pi;cur.araRx=rx;return}""",
""" /* Görev 4.1: Defterim'den açılış (df); hl vurgu kimliği. Geri o sayfada Defterim'e döner. */
 const hl=typeof o.hl==='string'&&/^[A-Za-z0-9_-]{1,64}$/.test(o.hl)?o.hl:null;
 if(b){if(q&&Number.isFinite(o.n)){const rx=mkRx(q);openBook(b,o.n,{rx});cur.arama=cur.pi;cur.araRx=rx;return}
  if(o.df===true&&Number.isFinite(o.n)){openBook(b,o.n,{rx:null,hl});cur.arama=cur.pi;cur.araRx=null;cur.araHl=hl;return}""")

# ---------------------------------------------------------------------------
# 1.7.0 (kullanıcı, telefon denemesi): kitap kapağı yeniden tasarlandı (Kütüphane kapağıyla aynı dil:
# ilim dalı renginde cilt, altın çift çerçeve; kitap bilgileri kapağın içinde), altında "Kaldığın yerden
# devam et" ve "Baştan oku". Kitapta ara artık okuyucunun içinde bir panel: arama uygulamanın dizininde,
# yalnız bu kitapta; sonuca dokununca sayfa eşleşmeleri boyalı açılır, geri sonuç listesine döner.
# ---------------------------------------------------------------------------
rep("""let META=[],BOOKS=[],BY={};""","""let META=[],BOOKS=[],BY={},KAPAK={};""")
rep("""FEAT=isObj(m.features)?m.features:{};""","""FEAT=isObj(m.features)?m.features:{};KAPAK=isObj(m.cover)?m.cover:{};""")
rep("""function gotoPage(n){leaveHome();""","""function gotoPage(n){leaveHome();cur.bulTan=false;""")
rep(r"""function coverHTML(b){const h=Number(b.hue)||210;return `<div class="cover" style="background:linear-gradient(160deg,hsl(${h} 70% 44%),hsl(${h-16} 78% 58%))">${b.rtl?`<span class="ar">${esc(b.ar||b.title||'')}</span>`:`<span class="tr">${esc(b.title||'')}</span>`}</div>`}""",
r"""/* 1.7.0: kapak Kütüphane'deki gibi: dal renginde cilt, altın çift çerçeve ve süs; bilgiler kapağın içinde. */
const kapakRengi=b=>/^#[0-9a-fA-F]{6}$/.test(KAPAK.bg||'')?KAPAK.bg:`hsl(${Number(b.hue)||210} 42% 30%)`;
function coverHTML(b){const ad=b.rtl?(b.ar||b.title||''):(b.title||''),ar2=!b.rtl&&b.ar&&b.ar!==b.title?b.ar:'',vol=typeof KAPAK.vol==='string'?KAPAK.vol:'';
 return `<div class="kc" style="--cv:${kapakRengi(b)}"><i class="kf"></i><i class="kd u"></i><i class="kd a"></i><div class="ks"><span></span><b></b><span></span></div>`+
 `<div class="ki"><div class="kt1 ${b.rtl?'ar':''}" dir="${b.rtl?'rtl':'auto'}">${esc(ad)}</div>${ar2?`<div class="kt2" dir="rtl">${esc(ar2)}</div>`:''}<i class="kr"></i>`+
 `${b.author?`<div class="ka">${esc(b.author)}</div>`:''}${vol?`<div class="kv">${esc(vol)}</div>`:''}</div>`+
 `<div class="kp">${b.nums.length.toLocaleString('tr')} ${esc(b.unit||'sayfa')}</div></div>`}""")
rep(r"""pageEl.innerHTML=`<div class="kapak">${coverHTML(b)}<h1>${esc(b.title||'')}</h1>${b.ar?`<div class="ar2" dir="rtl">${esc(b.ar)}</div>`:''}${b.author?`<div class="a">${esc(b.author)}</div>`:''}<div class="pg">${b.nums.length.toLocaleString('tr')} ${esc(b.unit||'sayfa')}</div></div>`+
  (n?`<button class="cont" id="hDevam"><div><small>Kaldığın yerden devam et</small><b>${esc(PG(b))} ${n}</b>${secOf(b,n)?`<small class="${b.rtl?'ar':''}">${esc(secOf(b,n).slice(0,48))}</small>`:''}</div>${ic('fwd')}</button>`:'')+
  `<button class="btn" id="hBas">Baştan oku</button>`+""",
r"""pageEl.style.setProperty('--cv',kapakRengi(b));
 pageEl.innerHTML=`<div class="kapak">${coverHTML(b)}</div>`+
  (n?`<button class="kb p" id="hDevam"><span class="kbm"><small>Kaldığın yerden devam et</small><b>${esc(PG(b))} ${n}${secOf(b,n)?` · <span class="${b.rtl?'ar':''}">${esc(secOf(b,n).slice(0,40))}</span>`:''}</b></span><span class="kbo">${ic('fwd')}</span></button>`:'')+
  `<button class="kb ${n?'s':'p'}" id="hBas">${n?'Baştan oku':`<span class="kbm"><b>Okumaya başla</b></span><span class="kbo">${ic('fwd')}</span>`}</button>`+""")

# Kitapta ara: okuyucunun içinde panel.
rep("""$('#rsearch').onclick=()=>{flush();send({t:'search',bk:cur.b.id})};""",
r"""/* 1.7.0: kitapta ara okuyucunun içinde (panel); arama uygulamanın dizininde, yalnız bu kitapta, 30'ar sonuç. */
let BUL={q:'',kip:'tam',hits:[],total:0,partial:false,terms:null,more:false,busy:false,msg:'',no:0};
function bulSatir(h,i){const b=cur.b,t=typeof h.txt==='string'?h.txt:'';let o='',p=0;
 for(const r of(Array.isArray(h.mk)?h.mk:[])){const s=+r[0],e=+r[1];if(!(s>=p&&e<=t.length&&s<e))continue;o+=esc(t.slice(p,s))+'<mark>'+esc(t.slice(s,e))+'</mark>';p=e}o+=esc(t.slice(p));
 const sec=typeof h.sec==='string'?h.sec:'';
 return `<button class="bul" data-bi="${i}"><span class="bn">${esc(PG(b))} ${+h.n}${sec?` · <span class="${b.rtl?'ar':''}">${esc(sec.slice(0,60))}</span>`:''}</span><span class="bt${b.rtl?' ar':''}" dir="${b.rtl?'rtl':'auto'}">${h.bk?'… ':''}${o}${h.ek?' …':''}</span></button>`}
function bulCiz(){const L=$('#bl');if(!L)return;let h='';
 if(BUL.msg)h+=`<div class="bm">${esc(BUL.msg)}</div>`;
 else if(BUL.terms)h+=`<div class="bm">${BUL.total?`${BUL.total.toLocaleString('tr')} sayfada geçiyor`:'Bu kitapta bulunamadı.'}${BUL.partial?' Arama dizini hazırlanıyor; sonuçlar eksik olabilir.':''}</div>`;
 h+=BUL.hits.map(bulSatir).join('');
 if(BUL.busy)h+='<div class="bm">Aranıyor…</div>';else if(BUL.more)h+=`<button class="btn2" id="bmore" style="width:100%;margin:8px 0 4px">Devamı</button>`;
 L.innerHTML=h;$$('[data-bi]',L).forEach(e=>e.onclick=()=>bulAc(BUL.hits[+e.dataset.bi]));const m=$('#bmore');if(m)m.onclick=()=>bulAra(true)}
async function bulAra(dev){if(dev&&(BUL.busy||!BUL.hits.length))return;
 if(!dev){const i=$('#bq'),q=(i?i.value:BUL.q).trim();if(!q)return;BUL={...BUL,q,hits:[],total:0,partial:false,terms:null,more:false,msg:''}}
 const after=dev?+BUL.hits[BUL.hits.length-1].si:-1,no=++BUL.no;BUL.busy=true;bulCiz();
 try{const m=await ask({t:'find',bk:cur.b.id,q:BUL.q,kip:BUL.kip,after});if(no!==BUL.no)return;
  if(typeof m.warn==='string')BUL.msg=m.warn;
  else{BUL.terms=Array.isArray(m.terms)?m.terms.filter(x=>typeof x==='string'):[];BUL.total=+m.total||0;BUL.partial=m.partial===true;BUL.more=m.more===true;BUL.hits=BUL.hits.concat(Array.isArray(m.hits)?m.hits.filter(x=>isObj(x)&&Number.isFinite(x.n)&&Number.isFinite(x.si)):[])}}
 catch(e){if(no===BUL.no)BUL.msg='Arama şimdi yapılamadı.'}
 finally{if(no===BUL.no){BUL.busy=false;bulCiz()}}}
function bulAc(h){if(!h)return;try{document.activeElement.blur()}catch(e){}closeSheet();leaveHome();cur.jumped=false;cur.bulTan=true;cur.pi=pidx(cur.b,+h.n);CTX={rx:BUL.terms&&BUL.terms.length?mkRx(BUL.terms):null};renderPage()}
function bulSheet(){const b=cur.b;
 openSheet(`<div class="sh"><h3>Kitapta ara</h3><button class="ib" data-close>${ic('x')}</button></div><div class="tfw"><form id="bf"><input class="fi" id="bq" type="search" enterkeyhint="search" autocomplete="off" maxlength="200" placeholder="Bu kitapta ara" value="${esc(BUL.q)}" ${b.rtl?'dir="auto"':''}></form><div class="seg" style="margin-top:10px"><button data-k="tam" class="${BUL.kip==='tam'?'on':''}">Tam ifade</button><button data-k="tum" class="${BUL.kip==='tum'?'on':''}">Tüm kelimeler</button></div></div><div class="sb" style="padding-top:4px"><div id="bl"></div></div>`,{full:true},()=>{
  $('#bf').onsubmit=e=>{e.preventDefault();$('#bq').blur();bulAra(false)};
  $$('[data-k]',$('#sheet')).forEach(e=>e.onclick=()=>{BUL.kip=e.dataset.k;$$('[data-k]',$('#sheet')).forEach(x=>x.classList.toggle('on',x===e));if($('#bq').value.trim())bulAra(false)});
  bulCiz();if(!BUL.hits.length&&!BUL.msg)$('#bq').focus()})}
$('#rsearch').onclick=()=>bulSheet();""")
# Geri: sonuçtan açılan sayfadan bir geri sonuç listesine döner.
rep(""" /* Görev 3.2 (K31): Araştır sonucundan açıldıysa""",""" if(cur.bulTan&&!cur.home){cur.bulTan=false;bulSheet();return}
 /* Görev 3.2 (K31): Araştır sonucundan açıldıysa""")

# M17 (Mana) K70 ile kaldırıldı.

# M18 (2.6.0, K75): OCR'lı sayfada "OCR – kontrol edilmedi" şeridi, "Özgün sayfa" ve "Kontrol et/Düzelt"
# ({t:'orig'|'fix',bk,n}); düzeltmeden sonra uygulamanın "reload" mesajı sayfayı yeniden okur. CSS: reader.css sonundaki "Paket B" bölümü.
rep("const[n,rawBlocks]=pg;const blocks=expand(rawBlocks);cur.n=n;",
    "const[n,rawBlocks,ex]=pg;const blocks=expand(rawBlocks);cur.n=n;")
rep(" let html=blocks.map((bl,i)=>blockHTML(bl,i,hls,CTX.rx)).join('');",
    " let html=ocrBanner(ex)+blocks.map((bl,i)=>blockHTML(bl,i,hls,CTX.rx)).join('');")
rep("<div class=\"pno\">— ${n} —</div>`;",
    "<div class=\"pno\">— ${n} —${FEAT.orig===true&&!(isObj(ex)&&ex.o)?' · <button class=\"orl\" data-orig>Özgün sayfa</button>':''}</div>`;")
rep(" $('#pp').onclick=()=>turn(-1);$('#pn2').onclick=()=>turn(1);",
    " $('#pp').onclick=()=>turn(-1);$('#pn2').onclick=()=>turn(1);\n"
    " $$('[data-orig]',pageEl).forEach(e=>e.onclick=()=>send({t:'orig',bk:b.id,n}));"
    "$$('[data-fix]',pageEl).forEach(e=>e.onclick=()=>send({t:'fix',bk:b.id,n}));")
rep("else if(m.t==='navBack')navBack()};",
    "else if(m.t==='navBack')navBack();else if(m.t==='reload')reloadPage()};\n"
    "/* Paket B (K75): OCR ile okunan sayfanın etiketi; düzeltme sonrası sayfa yeniden okunur. */\n"
    "function ocrBanner(ex){if(!isObj(ex)||(ex.o!==1&&ex.o!==2))return'';const ok=ex.o===2,"
    "g=typeof ex.g==='number'?` · güven %${Math.round(ex.g)}`:'';"
    "return`<div class=\"ocrb${ok?' ok':''}\" dir=\"ltr\"><span class=\"ocrt\">${ok?'OCR · kontrol edildi':'OCR – kontrol edilmedi'}${g}</span>"
    "<span class=\"ocrd\">${FEAT.orig===true?'<button data-orig>Özgün sayfa</button>':''}<button data-fix>${ok?'Düzelt':'Kontrol et'}</button></span></div>`}\n"
    "function reloadPage(){CACHE.clear();if(cur&&cur.b&&!cur.home)renderPage()}")

# M19 (3.0.0, K76): İçindekiler'de kullanıcı başlığı. Seçim çubuğunda "Başlık olarak ekle" ({t:'toc',op:'add',bk,n,title});
# İçindekiler panelinde "Düzenle": kullanıcı başlığı yeniden adlandırılır/silinir, otomatik başlık gizlenir, gizlenenler geri gelir.
# Yanıt güncel İçindekiler'dir (kullanıcı başlığının 4. öğesi "u:<kimlik>"). İçindekiler boşsa panel ipucuyla açılır.
# CSS: reader.css sonundaki "3.0.0 İçindekiler" bölümü.
rep("""<button data-a="copy" aria-label="Kopyala">${ic('copy')}</button>`;selbar.classList.add('on');""",
    """<button data-a="toc" aria-label="Başlık olarak ekle">${ic('list')}</button><button data-a="copy" aria-label="Kopyala">${ic('copy')}</button>`;selbar.classList.add('on');""")
rep(""" if(a==='copy'){copyText(i.text);return}""",""" if(a==='copy'){copyText(i.text);return}
 if(a==='toc'){tocAdd(i.text);return}""")
rep("""function tocSheet(){const b=cur.b,t=b.toc;if(!t.length){toast('Bu kitapta içindekiler yok');return}""",
    """let TOCED=false;
function tocSheet(){const b=cur.b,t=b.toc;""")
rep("""openSheet(`<div class="sh"><h3>İçindekiler</h3><button class="ib" data-close>${ic('x')}</button></div>""",
    """openSheet(`<div class="sh"><h3>İçindekiler</h3><button class="btn2 tced" id="tced">${TOCED?'Bitti':'Düzenle'}</button><button class="ib" data-close>${ic('x')}</button></div>""")
rep("""<span class="pp">${e[2]}</span></div>`};""","""<span class="pp">${e[2]}</span>${TOCED?tocEdBtns(i,e):''}</div>`};""")
rep("""if(ok)h+=row(i)}}L.innerHTML=h;""",
    """if(ok)h+=row(i)}}if(!t.length)h=`<div class="hint">Bu kitapta içindekiler yok. Okurken bir satırı seçip ${ic('list')} ile başlık ekleyebilirsiniz.</div>`;if(TOCED)h+='<button class="btn2" id="tcun" style="width:100%;margin:12px 0 4px">Gizlenen başlıkları geri getir</button>';L.innerHTML=h;tocEdBind(L);""")
rep("""draw();$('#tf').oninput=draw;""","""draw();$('#tf').oninput=draw;$('#tced').onclick=()=>{TOCED=!TOCED;tocSheet()};""")
rep("""/* settings */
function settingsSheet(""","""function tocEdBtns(i,e){return`<span class="tce">${e[3]?`<button class="ib" data-tren="${i}" aria-label="Yeniden adlandır">${ic('pen')}</button>`:''}<button class="ib" data-tdel="${i}" aria-label="${e[3]?'Sil':'Gizle'}">${ic('trash')}</button></span>`}
function tocEdBind(L){const b=cur.b,t=b.toc;
 $$('[data-tdel]',L).forEach(x=>x.onclick=ev=>{ev.stopPropagation();const e=t[+x.dataset.tdel];if(!e)return;tocOp(e[3]?{op:'del',k:e[3]}:{op:'hide',n:e[2],title:e[1]})});
 $$('[data-tren]',L).forEach(x=>x.onclick=ev=>{ev.stopPropagation();const e=t[+x.dataset.tren];if(!e)return;const r=x.closest('.tr'),tt=$('.tt',r);if(!tt)return;
  tt.outerHTML=`<input class="fi tri" value="${esc(e[1])}" maxlength="200" ${b.rtl?'dir="rtl"':''}>`;const inp=$('.tri',r);inp.focus();
  const bit=()=>{inp.onblur=null;const v=inp.value.trim();if(v&&v!==e[1])tocOp({op:'ren',k:e[3],title:v});else tocSheet()};
  inp.onkeydown=k=>{if(k.key==='Enter'){k.preventDefault();bit()}};inp.onblur=bit});
 const u=$('#tcun');if(u)u.onclick=()=>tocOp({op:'unhide'})}
function setToc(t){if(Array.isArray(t))cur.b.toc=t.filter(e=>Array.isArray(e)&&Number.isFinite(e[0])&&typeof e[1]==='string'&&Number.isFinite(e[2]))}
function tocOp(o){ask({t:'toc',bk:cur.b.id,...o}).then(m=>{setToc(m.toc);tocSheet()}).catch(()=>toast('İçindekiler değiştirilemedi'))}
function tocAdd(txt){const title=txt.replace(/\\s+/g,' ').trim().slice(0,200);try{getSelection().removeAllRanges()}catch(e){}selbar.classList.remove('on');if(!title)return;
 ask({t:'toc',op:'add',bk:cur.b.id,n:cur.n,title}).then(m=>{setToc(m.toc);toast("İçindekiler'e eklendi")}).catch(()=>toast('Başlık eklenemedi'))}
/* settings */
function settingsSheet(""")

# M20 (3.0.0, K76): kontrol edilmemiş OCR sayfasından kopyalanan metin "OCR – kontrol edilmedi" notunu taşır
# (kaynak satırının sonunda; kaynak eklenmiyorsa ayrı satırda). Sayfa kontrol edilince not kalkar.
rep("""const[n,rawBlocks,ex]=pg;const blocks=expand(rawBlocks);cur.n=n;""","""const[n,rawBlocks,ex]=pg;const blocks=expand(rawBlocks);cur.n=n;cur.ex=ex;""")
rep("""function cite(){return cur.b.at?`— ${cur.b.title}, ${cur.b.at[cur.n-1]}`:`— ${cur.b.title}, s. ${cur.n}`}""",
    """const OCRK='OCR – kontrol edilmedi',ocrK=()=>isObj(cur.ex)&&cur.ex.o===1;
function cite(){return(cur.b.at?`— ${cur.b.title}, ${cur.b.at[cur.n-1]}`:`— ${cur.b.title}, s. ${cur.n}`)+(ocrK()?' · '+OCRK:'')}
function kuyruk(){return S.prefs.cite?'\\n'+cite():(ocrK()?`\\n(${OCRK})`:'')}""")
rep("""async function copyText(t){t=t.trim();if(S.prefs.cite)t+='\\n'+cite();""","""async function copyText(t){t=t.trim()+kuyruk();""")
rep("""document.addEventListener('copy',e=>{if(view!=='reader'||!S.prefs.cite)return;const i=selInfo();if(!i)return;e.clipboardData.setData('text/plain',i.text.trim()+'\\n'+cite());""",
    """document.addEventListener('copy',e=>{if(view!=='reader'||!(S.prefs.cite||ocrK()))return;const i=selInfo();if(!i)return;e.clipboardData.setData('text/plain',i.text.trim()+kuyruk());""")

# M20b: özgün PDF'i cihazda olmayan PDF kitabında (yedekten dönen kitap; FEAT.origNone) şeritte not çıkar.
rep("""<span class=\"ocrd\">${FEAT.orig===true?'<button data-orig>Özgün sayfa</button>':''}""",
    """<span class=\"ocrd\">${FEAT.orig===true?'<button data-orig>Özgün sayfa</button>':FEAT.origNone===true?'<span class=\"ocrn\">Özgün dosya yok · PDF yeniden eklenince bağlanır</span>':''}""")

# M21 (3.0.3, K80): seçim çubuğunda "Kaynağıyla paylaş" ({t:'share',text}); kaynak satırı her zaman eklenir.
rep("""aria-label="Kopyala">${ic('copy')}</button>`;selbar""","""aria-label="Kopyala">${ic('copy')}</button><button data-a="share" aria-label="Kaynağıyla paylaş">${ic('share')}</button>`;selbar""")
rep(""" if(a==='toc'){tocAdd(i.text);return}
""",""" if(a==='share'){if(!i.text.trim())return;send({t:'share',text:i.text.trim()+'\\n'+cite()});selbar.classList.remove('on');return}
 if(a==='toc'){tocAdd(i.text);return}
""")
rep("""copy:'<rect""","""share:'<circle cx="18" cy="5" r="3"/><circle cx="6" cy="12" r="3"/><circle cx="18" cy="19" r="3"/><path d="M8.6 13.5l6.8 4M15.4 6.5l-6.8 4"/>',copy:'<rect""")
rep("PDF yeniden eklenince bağlanır","aynı dosya yeniden eklenince bağlanır")

# M22 (3.2.0, K82): Arapça seçimde seçim çubuğunun başında "Mana"; seçim {t:'mana',bk,n,text} ile uygulamaya gider.
rep("""selbar.innerHTML=`<button data-a="h1\"""","""selbar.innerHTML=(/[\\u0621-\\u064A]/.test(i.text)?'<button data-a="mana" class="tx">Mana</button>':'')+`<button data-a="h1\"""")
rep(""" if(a==='toc'){tocAdd(i.text);return}
""",""" if(a==='mana'){const t=i.text.replace(/\\s+/g,' ').trim();if((t.match(/[\\u0621-\\u064A]/g)||[]).length>400){toast('Mana için daha kısa bir yer seç');return}send({t:'mana',bk:cur.b.id,n:cur.n,text:t});getSelection().removeAllRanges();selbar.classList.remove('on');return}
 if(a==='toc'){tocAdd(i.text);return}
""")

# M23 (3.2.1, K83): tema adı uygulamaya da gider (Mana kartı okuyucunun rengini alır); paneldeki asıl düğme ve seçili
# hap kitabın kapak renginde; Sor'dan açılan yerin beşer kelimelik parçaları tek boya olur.
rep("""send({t:'theme',dark:th==='night'||th==='oled'})""","""send({t:'theme',dark:th==='night'||th==='oled',name:th})""")
rep("""function openSheet(html,o={},cb){const sh=$('#sheet');sh.innerHTML=html;""","""function openSheet(html,o={},cb){const sh=$('#sheet');sh.innerHTML=html;if(cur)sh.style.setProperty('--cv',kapakRengi(cur.b));""")
rep(""" const sm=$$('.sm',pageEl);setPill(sm);""",""" if(CTX.rx&&CTX.rx.parca)smBirlestir();const sm=$$('.sm',pageEl);setPill(sm);""")
rep("""function setPill(sm){""","""function smBirlestir(){let on=null;for(const e of $$('.sm',pageEl)){const t=on&&on.nextSibling;if(t&&t.nodeType===3&&!/[\\p{L}\\p{N}]/u.test(t.data)&&t.nextSibling===e){on.append(t);on.append(...e.childNodes);on.classList.add('uzun');e.replaceWith()}else on=e}}
function setPill(sm){""")
rep("""const rx=mkRx(q);openBook(b,o.n,{rx});""","""const rx=mkRx(q);rx.parca=q.length>1&&q.every(x=>x.includes(' '));openBook(b,o.n,{rx});""")

open(sys.argv[2],'w').write(out)
