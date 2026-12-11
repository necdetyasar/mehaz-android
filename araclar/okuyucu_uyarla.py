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
"""async function renderPage(){const b=cur.b,pi=cur.pi;selbar.classList.remove('on');try{getSelection().removeAllRanges()}catch(e){}const pg=await getPage(b,pi);if(cur.pi!==pi||cur.b!==b)return;if(!pg){toast('Sayfa açılamadı');return}""")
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
function doReset(){S={prefs:{...DEF},pos:{},last:null,marks:[],hls:[]};save();applyPrefs();closeSheet();if(cur)renderPage();wake()}""")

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
open(sys.argv[2],'w').write(out)
