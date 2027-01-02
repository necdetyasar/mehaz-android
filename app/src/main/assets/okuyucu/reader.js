/* Me'haz uyarlaması: referans/okuyucu/reader.js; yalnız docs/03_OKUYUCU/ANDROID_UYARLAMA.md maddeleri değişti (yorumlarda "M<n>"). */

(()=>{'use strict';
const $=(s,r=document)=>r.querySelector(s),$$=(s,r=document)=>[...r.querySelectorAll(s)];
const esc=s=>s.replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;').replace(/"/g,'&quot;');
const IC={back:'<path d="M15 18l-6-6 6-6"/>',fwd:'<path d="M9 18l6-6-6-6"/>',list:'<path d="M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01"/>',search:'<circle cx="11" cy="11" r="7"/><path d="M21 21l-4.3-4.3"/>',bm:'<path d="M6 3h12a1 1 0 0 1 1 1v17l-7-4-7 4V4a1 1 0 0 1 1-1z"/>',x:'<path d="M18 6L6 18M6 6l12 12"/>',book:'<path d="M4 19.5V5a2 2 0 0 1 2-2h13v16H6a2 2 0 0 0-2 2.5z"/><path d="M4 19.5A2.5 2.5 0 0 1 6.5 17H19"/>',sl:'<path d="M4 21v-7M4 10V3M12 21v-9M12 8V3M20 21v-5M20 12V3M1 14h6M9 8h6M17 16h6"/>',pen:'<path d="M12 20h9M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4z"/>',share:'<circle cx="18" cy="5" r="3"/><circle cx="6" cy="12" r="3"/><circle cx="18" cy="19" r="3"/><path d="M8.6 13.5l6.8 4M15.4 6.5l-6.8 4"/>',copy:'<rect x="9" y="9" width="13" height="13" rx="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/>',trash:'<path d="M3 6h18M8 6V4h8v2M19 6l-1 14H6L5 6"/>',notes:'<path d="M14 3H6a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V9z"/><path d="M14 3v6h6M8 13h8M8 17h5"/>',up:'<path d="M18 15l-6-6-6 6"/>',yenile:'<path d="M20 11a8 8 0 1 0-2.3 6.3M20 4v7h-7"/>',down:'<path d="M6 9l6 6 6-6"/>',iki:'<rect x="4" y="3" width="16" height="18" rx="2.5"/><path d="M4 12h16M8 7.5h8M8 16.5h8"/>',ayni:'<path d="M12 3v13M7 11.5l5 5 5-5M5 21h14"/>'};
const ic=(n,c='')=>`<svg class="ic ${c}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${IC[n]}</svg>`;
/* ---------- state ---------- */
const DEF={theme:'auto',fsTr:18,fsAr:28,lh:1.75,mx:'m',al:'start',wt:400,swipe:true,swap:false,cite:true,wake:false};
let S={prefs:{...DEF},pos:{},last:null,marks:[],hls:[]};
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
let META=[],BOOKS=[],BY={},KAPAK={};
/* ---------- Halis ECE Arşivi desteği ---------- */
const SKIP=new Set(['x','r','F','M','R']);
const PG=b=>b.unit||'s.';
const secOf=(b,n)=>b.at?b.at[n-1]:secAt(b,n);
const ENT={amp:'&',lt:'<',gt:'>',quot:'"',apos:"'",nbsp:' '};
function h2t(h){return h.replace(/<sup[^>]*>.*?<\/sup>/gs,'').replace(/<\/?(?:p|div|br|li|ul|ol|h[1-6]|aside|blockquote|tr|td|th|table|section)\b[^>]*>/gi,' ').replace(/<[^>]+>/g,'').replace(/&(#x?[0-9a-f]+|[a-z]+);/gi,(m,e)=>{if(e[0]==='#'){const c=e[1]==='x'||e[1]==='X'?parseInt(e.slice(2),16):parseInt(e.slice(1),10);return c?String.fromCodePoint(c):m}return ENT[e.toLowerCase()]??m}).replace(/\s+/g,' ').trim()}
const BLKT=new Set(['P','DIV','H1','H2','H3','H4','H5','H6','ASIDE','BLOCKQUOTE','UL','OL','TABLE','SECTION','HR','DETAILS','PRE','FIGURE']);
function expand(bls){const out=[];for(const bl of bls){if(bl[0]!=='H'){out.push(bl);continue}const t=document.createElement('template');t.innerHTML=bl[1];let run='',has=false;
 const flush=()=>{if(has)out.push(['H','<div class="tn">'+run+'</div>']);run='';has=false};
 for(const nd of t.content.childNodes){if(nd.nodeType===1&&BLKT.has(nd.tagName)){flush();out.push(['H',nd.outerHTML])}
  else if(nd.nodeType===1){run+=nd.outerHTML;if(nd.tagName!=='BR'||nd.textContent.trim())has=true}
  else if(nd.nodeType===3){run+=esc(nd.nodeValue);if(nd.nodeValue.trim())has=true}}
 flush()}return out}
function wrapRanges(el,rs){const w=document.createTreeWalker(el,NodeFilter.SHOW_TEXT),nodes=[];let o=0,n;while((n=w.nextNode())){nodes.push([n,o]);o+=n.nodeValue.length}
 for(const[nd,st]of nodes){const en=st+nd.nodeValue.length,P=new Set([st,en]);let any=false;rs.forEach(r=>{if(r.e>st&&r.s<en){any=true;P.add(Math.max(r.s,st));P.add(Math.min(r.e,en))}});if(!any)continue;
  const pts=[...P].sort((a,b)=>a-b),fr=document.createDocumentFragment();
  for(let i=0;i<pts.length-1;i++){const a=pts[i],b=pts[i+1];if(a===b)continue;const txt=nd.nodeValue.slice(a-st,b-st),cl=[];let id=null;for(const r of rs)if(r.s<=a&&r.e>=b){cl.push(r.c);if(r.id)id=r.id}
   if(cl.length){const sp=document.createElement('span');sp.className=cl.join(' ');if(id)sp.dataset.h=id;sp.textContent=txt;fr.appendChild(sp)}else fr.appendChild(document.createTextNode(txt))}
  nd.parentNode.replaceChild(fr,nd)}}
function decorateH(el,hls,rx){const bi=+el.dataset.b,t=el.textContent,rs=[];
 if(rx){rx.lastIndex=0;let m,k=0;while((m=rx.exec(t))&&k<80){if(!m[0].length){rx.lastIndex++;continue}rs.push({s:m.index,e:m.index+m[0].length,c:'sm'});k++}}
 for(const h of hls)if(h.b===bi)rs.push({s:Math.min(h.s,t.length),e:Math.min(h.e,t.length),c:'hl h'+h.c,id:h.id});
 if(rs.length)wrapRanges(el,rs)}
function relHTML(raw){const b=cur.b;return `<section class="rel"><div class="rl">İlgili yazılar</div>${raw.split(',').map(n=>`<a href="#" data-hz="${n}">${esc(b.at[n-1])}</a>`).join('')}</section>`}

/* ---------- data ---------- */
/* M2/M12: sayfa başına istek; açma işlemi Kotlin'de. Son 12 sayfa önbellekte. */
const CACHE=new Map();
function fetchPage(b,pi){const k=b.id+':'+pi;if(CACHE.has(k)){const v=CACHE.get(k);CACHE.delete(k);CACHE.set(k,v);return v}const p=ask({t:'page',bk:b.id,pi}).then(m=>m.page);p.catch(()=>{if(CACHE.get(k)===p)CACHE.delete(k)});CACHE.set(k,p);if(CACHE.size>12)CACHE.delete(CACHE.keys().next().value);return p}
async function getPage(b,pi){try{return await fetchPage(b,pi)}catch(e){return null}}
function pidx(b,n){let lo=0,hi=b.nums.length-1;while(lo<hi){const m=(lo+hi)>>1;if(b.nums[m]<n)lo=m+1;else hi=m}return lo}
function secAt(b,n,maxL=2){const t=b.toc;let lo=0,hi=t.length-1,r=-1;while(lo<=hi){const m=(lo+hi)>>1;if(t[m][2]<=n){r=m;lo=m+1}else hi=m-1}for(let i=r;i>=0&&i>r-60;i--)if(t[i][0]<=maxL)return t[i][1];return ''}
/* ---------- normalize / search ---------- */
const MK=/[\u0640\u064B-\u065F\u0670\u06D6-\u06ED]/g,ARX=/[\u0600-\u06FF]/;
const dig=s=>s.replace(/[\u0660-\u0669]/g,d=>d.charCodeAt(0)-0x660).replace(/[\u06F0-\u06F9]/g,d=>d.charCodeAt(0)-0x6F0);
function normAr(s){return dig(s.replace(MK,'').replace(/[\u0623\u0625\u0622\u0671]/g,'\u0627').replace(/[\u0649\u0626\u06CC]/g,'\u064A').replace(/\u0624/g,'\u0648').replace(/[\u0629\u06C3]/g,'\u0647').replace(/\u06A9/g,'\u0643')).replace(/[^\p{L}\p{N}\s]/gu,' ').replace(/\s+/g,' ').trim()}
function normTr(s){return dig(s.replace(/[\x01\x02]/g,'').replace(/[’‘´`'ʼʿʾ]/g,'').replace(/[Iİı]/g,'i').toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g,'')).replace(/[^\p{L}\p{N}\s]/gu,' ').replace(/\s+/g,' ').trim()}
const normQ=q=>ARX.test(q)?normAr(q):normTr(q);
const AC={'\u0627':'\u0627\u0623\u0625\u0622\u0671','\u064A':'\u064A\u0649\u0626\u06CC','\u0647':'\u0647\u0629','\u0648':'\u0648\u0624','\u0643':'\u0643\u06A9'};
const TC={a:'aâáàäÂ',c:'cçÇ',e:'eéêèëÊ',g:'gğĞ',i:'iıİIîïÎ',o:'oöôóÖÔ',s:'sşŞ',u:'uüûúÜÛ'};
const OPT='[\\u0640\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0300-\\u036f\'’‘´ʼʿʾ]*';
/* Görev 3.2: aksanlı Latin harfleri, bütün birleşik işaretler ve Arap/Farsça rakamlar da eşleşir. */
const XC=(()=>{const m={...TC},add=(k,c)=>{if(!(m[k]||'').includes(c))m[k]=(m[k]||k)+c};
 for(const[a,z]of[[0xC0,0x24F],[0x1E00,0x1EFF]])for(let cp=a;cp<=z;cp++){const ch=String.fromCodePoint(cp),d=ch.normalize('NFD')[0].toLowerCase();if(d>='a'&&d<='z'&&d!==ch)add(d,ch)}
 for(let i=0;i<10;i++){add(String(i),String.fromCharCode(0x660+i));add(String(i),String.fromCharCode(0x6F0+i))}return m})();
const OPT2='[\\p{M}\\u0640\'’‘´ʼʿʾ]*';
function mkRx(words){const pats=words.map(w=>{let o='';for(const ch of w){if(ch===' '){o+='[^\\p{L}\\p{N}]+';continue}const c=AC[ch]||XC[ch]||null;const e=c?'['+c+']':ch.replace(/[.*+?^${}()|[\]\\\/-]/g,'\\$&');o+=e+OPT2}return o});return new RegExp(pats.join('|'),'giu')}
/* ---------- prefs ---------- */
const mq=matchMedia('(prefers-color-scheme: dark)');
function applyPrefs(){const p=S.prefs,r=document.documentElement,th=p.theme==='auto'?(mq.matches?'night':'paper'):p.theme;r.dataset.theme=th;const st=r.style;st.setProperty('--fs-tr',p.fsTr+'px');st.setProperty('--fs-ar',p.fsAr+'px');st.setProperty('--lh',p.lh);st.setProperty('--wt',p.wt);st.setProperty('--mx',{s:'14px',m:'24px',l:'38px'}[p.mx]);st.setProperty('--al',p.al);send({t:'theme',dark:th==='night'||th==='oled',name:th});save()}
mq.addEventListener?.('change',applyPrefs);
/* ---------- views ---------- */
const view='reader';let cur=null;
function toast(t,ms=1800){const e=$('#toast');e.textContent=t;e.classList.add('on');clearTimeout(toast.t);toast.t=setTimeout(()=>e.classList.remove('on'),ms)}
/* ---------- reader ---------- */
const rS=$('#rScroll'),pageEl=$('#page');
let CTX={rx:null},barsHidden=false;
function plainOf(r){if(r.indexOf('\x01')<0&&r.indexOf('\x02')<0)return{t:r,b:[]};let t='',b=[],st=-1;for(const ch of r){if(ch==='\x01')st=t.length;else if(ch==='\x02'){if(st>=0){b.push({s:st,e:t.length,c:'b'});st=-1}}else t+=ch}if(st>=0)b.push({s:st,e:t.length,c:'b'});return{t,b}}
function spans(t,rs){if(!rs.length)return esc(t);const ps=new Set([0,t.length]);rs.forEach(r=>{ps.add(r.s);ps.add(r.e)});const P=[...ps].sort((a,b)=>a-b);let o='';for(let i=0;i<P.length-1;i++){const a=P[i],b=P[i+1];if(a===b)continue;const cl=[];let id=null;for(const r of rs)if(r.s<=a&&r.e>=b){cl.push(r.c);if(r.id)id=r.id}const sg=esc(t.slice(a,b));o+=cl.length?`<span class="${cl.join(' ')}"${id?` data-h="${id}"`:''}>${sg}</span>`:sg}return o}
function blockHTML(bl,bi,hls,rx){const[ty,raw]=bl;if(ty==='H')return raw.replace(/^<([a-zA-Z0-9]+)/,`<$1 data-b="${bi}" data-hx="1"`);if(ty==='M')return`<div class="ameta">${esc(raw)}</div>`;if(ty==='F')return raw;if(ty==='R')return relHTML(raw);if(ty==='r')return'<hr class="r">';if(ty==='x')return'<div class="x">﴿ Arapça metin — kaynak PDF’te okunamıyor ﴾</div>';
 const pl=plainOf(raw),rs=[...pl.b];if(rx){rx.lastIndex=0;let m,k=0;while((m=rx.exec(pl.t))&&k<80){if(!m[0].length){rx.lastIndex++;continue}rs.push({s:m.index,e:m.index+m[0].length,c:'sm'});k++}}
 for(const h of hls)if(h.b===bi)rs.push({s:Math.min(h.s,pl.t.length),e:Math.min(h.e,pl.t.length),c:'hl h'+h.c,id:h.id});
 const inner=spans(pl.t,rs),a=`data-b="${bi}"`;
 if(ty==='p')return`<p ${a}>${inner}</p>`;if(ty==='q')return`<p class="q" ${a}>${inner}</p>`;
 return`<h3 class="h ${ty==='h'?'h2':ty}" ${a}>${inner}</h3>`}
async function renderPage(){const b=cur.b,pi=cur.pi;selbar.classList.remove('on','hb');try{getSelection().removeAllRanges()}catch(e){}const pg=await getPage(b,pi);if(cur.pi!==pi||cur.b!==b||cur.home)return;if(!pg){toast('Sayfa açılamadı');if(!cur.n)showHome();return}const[n,rawBlocks,ex]=pg;const blocks=expand(rawBlocks);cur.n=n;cur.ex=ex;
 const hls=S.hls.filter(h=>h.bk===b.id&&h.n===n);
 let html=ocrBanner(ex)+blocks.map((bl,i)=>blockHTML(bl,i,hls,CTX.rx)).join('');
 const prev=pi>0,next=pi<b.nums.length-1,ar=b.rtl;
 html+=`<div class="pnav"><button id="pp" ${prev?'':'disabled'}>${ar?'الصفحة السابقة':(b.unit?'‹ Önceki '+b.unit:'‹ Önceki sayfa')}</button><button id="pn2" ${next?'':'disabled'}>${ar?'الصفحة التالية':(b.unit?'Sonraki '+b.unit+' ›':'Sonraki sayfa ›')}</button></div><div class="pno">— ${n} —${FEAT.orig===true&&!(isObj(ex)&&ex.o)?' · <button class="orl" data-orig>Özgün sayfa</button>':''}</div>`;
 pageEl.className=b.rtl?'ar':'';pageEl.dir=b.rtl?'rtl':'ltr';pageEl.innerHTML=html;$$('[data-hx]',pageEl).forEach(el=>decorateH(el,hls,CTX.rx));
 $('#pp').onclick=()=>turn(-1);$('#pn2').onclick=()=>turn(1);
 $$('[data-orig]',pageEl).forEach(e=>e.onclick=()=>send({t:'orig',bk:b.id,n}));$$('[data-fix]',pageEl).forEach(e=>e.onclick=()=>send({t:'fix',bk:b.id,n}));
 S.pos[b.id]=n;S.last=b.id;save();updBars();
 if(CTX.rx&&CTX.rx.parca)smBirlestir();const sm=$$('.sm',pageEl);setPill(sm);
 if(CTX.rx&&sm.length){CTX.k=0;sm[0].classList.add('cur');rS.scrollTop=Math.max(0,sm[0].offsetTop-180)}else rS.scrollTop=0;
 if(CTX.hl){const id=CTX.hl;CTX.hl=null;goHl(id)}
 trCiz();if(pi+1<b.nums.length)fetchPage(b,pi+1).catch(()=>{});if(pi>0)fetchPage(b,pi-1).catch(()=>{})}
/* Tercüme (K99, K101): yalnız kitabın paragrafları gider. Kitabın yazısı yerinde kalır; her ibarenin manası altına CSS ile (data-m) yazılır,
   metne girmez: vurgu, seçim ve kopya yalnız kitabın yazısını görür. */
let TR={on:false,no:0};const TRC=new Map(),TRX=/[\u0621-\u064A\u066E-\u06D3][^]*[\u0621-\u064A\u066E-\u06D3]/;
function trText(bl){const[ty,raw]=bl;let t='';if(ty==='H'){const e=document.createElement('template');e.innerHTML=raw;$$('sup',e.content).forEach(x=>x.remove());t=e.content.textContent}else if(ty==='p'||ty==='q'||/^h\d?$/.test(ty))t=plainOf(raw).t;return t.replace(/\s+/g,' ').trim()}
const trParas=bls=>expand(bls).map((bl,i)=>[i,trText(bl)]).filter(x=>TRX.test(x[1]));
async function trIste(b,pi,pre,fresh){const k=b.id+':'+pi;if(!fresh&&TRC.has(k))return TRC.get(k);
 const pg=await getPage(b,pi);if(!pg)throw 0;const ps=trParas(pg[1]);if(!ps.length)return{tr:[]};
 let prev='';if(pi>0){const o=await getPage(b,pi-1),q=o?trParas(o[1]):[];if(q.length)prev=q[q.length-1][1].slice(-500)}
 const m=await ask({t:'tr',bk:b.id,n:pg[0],ps,prev,sec:secOf(b,pg[0])||'',pre:!!pre,fresh:!!fresh});
 if(Array.isArray(m.tr)){TRC.set(k,m);if(TRC.size>12)TRC.delete(TRC.keys().next().value)}return m}
/* İbareler kitabın kelimeleridir, sırası aynıdır: harfler sayılarak yazıdaki yerleri bulunur. */
function trHarf(e){const w=document.createTreeWalker(e,NodeFilter.SHOW_TEXT,{acceptNode:n=>n.parentElement.closest('sup')?NodeFilter.FILTER_REJECT:NodeFilter.FILTER_ACCEPT}),C=[];let bos=true,son=null;
 for(let n;n=w.nextNode();){const p=n.parentElement.closest('p,div,li,td,th,h1,h2,h3,h4,h5,h6,blockquote')||e;for(let i=0;i<n.data.length;i++)if(/\s/.test(n.data[i]))bos=true;else{C.push([n,i,p,bos||p!==son]);bos=false;son=p}}return C}
function trYerler(e,rows,c=0){const C=trHarf(e),R=[];for(const r of rows){const h=String(r[0]).replace(/\s+/g,'');if(c+h.length>C.length)return null;for(let i=0;i<h.length;i++)if(C[c+i][0].data[C[c+i][1]]!==h[i])return null;
  let a=c;for(let i=c;i<c+h.length;i++)if(i+1===c+h.length||C[i+1][2]!==C[i][2]){R.push([C[a],C[i],a===c?r:null]);a=i+1}c+=h.length}return R}
function trSatir(o){if(!Array.isArray(o)||!Number.isInteger(o[0]))return;const e=pageEl.querySelector(`[data-b="${o[0]}"]`);if(!e)return;
 if(typeof o[1]==='string'){e.insertAdjacentHTML('afterend',`<div class="trm tam" dir="ltr">${esc(o[1])}</div>`);return}
 const Y=Array.isArray(o[1])?trYerler(e,o[1],o[2]||0):null;if(!Y){e.insertAdjacentHTML('afterend','<div class="trm" dir="ltr">Bu paragraf tercüme edilemedi <button data-ty>Yeniden dene</button></div>');return}
 e.classList.add('trp');$$('.sm',e).forEach((x,i)=>x.dataset.s=i);
 for(let i=Y.length-1;i>=0;i--){const[a,z,r]=Y[i];if(!r)continue;const g=document.createRange();g.setStart(a[0],a[1]);g.setEnd(z[0],z[1]+1);const s=document.createElement('span');s.className='kr'+(r[2]?' uy':'');s.dataset.m=typeof r[1]==='string'?r[1]:'—';if(r[2])s.dataset.uy=String(r[2]);s.append(g.extractContents());g.insertNode(s)}
 /* Boyalı yer iki ibareye bölündüyse tek eşleşme sayılır; bölünmeden kalan boş kabuklar atılır. */
 const g=new Set;$$('.sm',e).forEach(x=>{if(!x.textContent)x.remove();else if(g.has(x.dataset.s))x.classList.add('dv');else g.add(x.dataset.s)});$$('.hl,.b',e).forEach(x=>{if(!x.textContent)x.remove()})}
/* Mana ibareden uzunsa satır az genişler, kalanı alt satıra iner. */
function trEn(){const l=$$('.kr',pageEl).map(e=>[e,e.offsetWidth,e.dataset.m.length]);if(!l.length)return;const f=parseFloat(getComputedStyle(l[0][0],'::after').fontSize)||13;l.forEach(([e,w,n])=>{const t=n*f*.54;if(t>w)e.style.minWidth=Math.round(Math.min(t,Math.max(w*1.35,f*5.5)))+'px'})}
function trSil(){$$('.trm',pageEl).forEach(e=>e.remove());$$('.kr',pageEl).forEach(e=>e.replaceWith(...e.childNodes));$$('.trp',pageEl).forEach(e=>{e.classList.remove('trp');e.normalize()})}
/* Yazı uzayıp kısalırken okunan yer ekranda kalır. */
function trYerinde(is){const y=rS.scrollTop,a=y>4||$('.sm.cur',pageEl)?$('.sm.cur',pageEl)||$$('[data-b]',pageEl).find(e=>e.getBoundingClientRect().bottom>120):null,o=a&&a.getBoundingClientRect().top;is();if(a&&a.isConnected)rS.scrollTop+=a.getBoundingClientRect().top-o}
async function trCiz(fresh){const no=++TR.no,b=cur.b,pi=cur.pi,bt=$('#trk');bt.style.display=b.rtl?'':'none';bt.classList.toggle('on',TR.on);bt.setAttribute('aria-pressed',TR.on);
 if($('.kr,.trm',pageEl))trYerinde(trSil);if(!b.rtl||cur.home)return;if(!TR.on){trSecCiz();return}
 const say=(t,ayar)=>{$$('.trm.ust',pageEl).forEach(e=>e.remove());if(!t)return;pageEl.insertAdjacentHTML('afterbegin',`<div class="trm ust" dir="ltr">${esc(t)}${ayar?' <button data-ta>Ayarla</button>':''}</div>`);const a=$('[data-ta]',pageEl);if(a)a.onclick=()=>{flush();send({t:'trset'})}};
 const eski=()=>no!==TR.no||cur.b!==b||cur.pi!==pi||cur.home;let m=fresh?null:TRC.get(b.id+':'+pi);
 /* Sayfalar hızlı geçilirken her sayfa istenmez. */
 if(!m){say('Tercüme ediliyor…');await new Promise(r=>setTimeout(r,350));if(eski())return;try{m=await trIste(b,pi,false,fresh)}catch(e){m={warn:'Tercüme alınamadı.'}}}
 if(eski())return;if(Array.isArray(m.yerel)){trTelefon(b,pi,m.yerel,eski,say);return}
 if(!Array.isArray(m.tr)){say(typeof m.warn==='string'?m.warn:'Tercüme alınamadı.',m.set===true);return}
 trYerinde(()=>{say('');m.tr.forEach(trSatir);trEn()});trUyari();$$('[data-ty]',pageEl).forEach(e=>e.onclick=()=>trCiz(true));
 if(pi+1<b.nums.length)trIste(b,pi+1,true).catch(()=>{})}
function trUyari(){$$('.kr.uy',pageEl).forEach(e=>e.onclick=x=>{x.stopPropagation();toast(e.dataset.uy,3000)})}
/* Yapay zekâya ulaşılamadı (K103): telefondaki model paragrafları sırayla çevirir; biten hemen altına yazılır, sayfa değişince durur. */
async function trTelefon(b,pi,var_,eski,say){trYerinde(()=>var_.forEach(trSatir));const pg=await getPage(b,pi),ps=trParas(pg[1]),v=new Set(var_.map(x=>x[0])),kalan=ps.filter(x=>!v.has(x[0]));
 for(let i=0;i<kalan.length;i++){if(eski())return;say(`Telefon çeviriyor… ${ps.length-kalan.length+i+1} / ${ps.length}`);let m;try{m=await ask({t:'tr',bk:b.id,n:pg[0],ps,yb:kalan[i][0]})}catch(e){m={}}
  if(eski())return;if(!Array.isArray(m.tr)){say(m.warn||'Tercüme alınamadı.');return}trYerinde(()=>m.tr.forEach(trSatir))}
 if(!eski())say('Telefondaki model çevirdi')}
/* Mana (K103): yalnız seçilen yerin kırık manası altına yazılır. Kitap açık kaldıkça durur; aynı yer yeniden seçilip Mana'ya basılınca kalkar. */
const TRS=new Map();
function trSecim(r){const l=[];for(const e of $$('[data-b]',pageEl)){if(!r.intersectsNode(e))continue;const C=trHarf(e);let a=-1,z=-1;C.forEach((x,i)=>{if(r.comparePoint(x[0],x[1])<=0&&r.comparePoint(x[0],x[1]+1)>=0&&!(r.comparePoint(x[0],x[1]+1)===0&&r.startContainer===x[0]&&r.startOffset===x[1]+1)&&!(r.endContainer===x[0]&&r.endOffset===x[1])){if(a<0)a=i;z=i}});
  if(a<0)continue;while(a>0&&!C[a][3])a--;while(z+1<C.length&&!C[z+1][3])z++;const yaz=(s,f)=>C.slice(s,f+1).map((x,i)=>(x[3]&&i?' ':'')+x[0].data[x[1]]).join(''),t=yaz(a,z);if(TRX.test(t))l.push({b:+e.dataset.b,a,z,t,p:yaz(0,C.length-1)})}return l}
function trSecCiz(){const l=TRS.get(cur.b.id+':'+cur.pi);if(!l||!l.length)return;trYerinde(()=>{
  /* Aynı paragrafta sondan başa: öndeki yerin harf sırası değişmez. */
  [...l].sort((x,y)=>y.b-x.b||y.a-x.a).forEach(x=>trSatir([x.b,x.r,x.a]));trEn()});trUyari()}
async function trSec(r){const b=cur.b,pi=cur.pi,k=b.id+':'+pi,l=trSecim(r);getSelection().removeAllRanges();selbar.classList.remove('on');if(!l.length)return;
 const eskiler=TRS.get(k)||[],kalan=eskiler.filter(x=>!l.some(y=>y.b===x.b&&y.a<=x.z&&y.z>=x.a));
 if(l.every(y=>eskiler.some(x=>x.b===y.b&&x.a<=y.a&&x.z>=y.z))){TRS.set(k,kalan);trYerinde(trSil);trSecCiz();return}
 toast('Mana yazılıyor…',60000);let m;const pg=await getPage(b,pi);
 try{m=await ask({t:'tr',bk:b.id,n:pg[0],ps:l.map(x=>[x.b,x.t]),ctx:l.map(x=>x.p).join(' ').slice(0,3000),sec:secOf(b,pg[0])||'',pick:true})}catch(e){m={}}
 const g=Array.isArray(m.tr)?m.tr.filter(o=>o[1]):[];if(!g.length){toast(m.warn||'Tercüme alınamadı.',3000);return}$('#toast').classList.remove('on');
 TRS.set(k,kalan.concat(g.map(o=>({...l.find(x=>x.b===o[0]),r:o[1]}))));if(cur.b===b&&cur.pi===pi&&!cur.home&&!TR.on){trYerinde(trSil);trSecCiz()}}
/* Görev 4.1: Defterim'den açılınca vurguya kaydırılır, kısa süre çerçevelenir (hareket azaltmada çerçevesiz). */
function goHl(id){const es=$$('.hl',pageEl).filter(e=>e.dataset.h===id);if(!es.length){toast('Vurgu bu sayfada bulunamadı (konum belirsiz).',3000);return}
 rS.scrollTop=Math.max(0,es[0].offsetTop-180);if(matchMedia('(prefers-reduced-motion: reduce)').matches)return;
 es.forEach(e=>e.animate([{boxShadow:'0 0 0 3px var(--a1)'},{boxShadow:'0 0 0 3px var(--a1)',offset:.6},{boxShadow:'0 0 0 3px transparent'}],{duration:2200,easing:'ease-out'}))}
function smBirlestir(){let on=null;for(const e of $$('.sm',pageEl)){const t=on&&on.nextSibling;if(t&&t.nodeType===3&&!/[\p{L}\p{N}]/u.test(t.data)&&t.nextSibling===e){on.append(t);on.append(...e.childNodes);on.classList.add('uzun');e.replaceWith()}else on=e}}
function setPill(sm){const p=$('#pill');if(!sm||!sm.length){p.classList.remove('on');return}p.classList.add('on');p.dataset.n=sm.length;$('#pc').textContent=`${(CTX.k||0)+1} / ${sm.length}`}
function stepMatch(d){const sm=$$('.sm:not(.dv)',pageEl);if(!sm.length)return;sm[CTX.k||0].classList.remove('cur');CTX.k=((CTX.k||0)+d+sm.length)%sm.length;const e=sm[CTX.k];e.classList.add('cur');rS.scrollTo({top:Math.max(0,e.offsetTop-180),behavior:'smooth'});$('#pc').textContent=`${CTX.k+1} / ${sm.length}`}
function updBars(){const b=cur.b,n=cur.n;$('#rTitle').innerHTML=`<b>${esc(b.title)}</b><small class="${b.rtl?'ar':''}">${esc(secOf(b,n)||('s. '+n))}</small>`;
 const sl=$('#slider');sl.max=b.nums.length-1;sl.value=cur.pi;$('#pn').innerHTML=`${n}<small>/ ${b.nums[b.nums.length-1]}</small>`;
 $('#bmb').classList.toggle('on',S.marks.some(m=>m.bk===b.id&&m.n===n));$('#bmb').innerHTML=ic('bm')}
function openBook(b,n,ctx){$('#v-reader').classList.remove('home');S.fromSearch=!!(ctx&&ctx.rx);CTX=ctx||{rx:null};cur={b,pi:pidx(b,n!=null?n:(S.pos[b.id]||b.nums[0])),n:0};
 const bot=$('#rBot');bot.dir=b.rtl?'rtl':'ltr';$('#slider').style.direction=b.rtl?'rtl':'ltr';$('#prv').innerHTML=ic(b.rtl?'fwd':'back');$('#nxt').innerHTML=ic(b.rtl?'back':'fwd');
 barsHidden=false;$('#v-reader').classList.remove('hide');renderPage();wake()}
async function turn(d,fromSwipe){if(cur.home)return;cur.jumped=false;const b=cur.b,ni=cur.pi+d;if(ni<0||ni>=b.nums.length){pageEl.animate([{transform:'translateX(0)'},{transform:`translateX(${d*-14}px)`},{transform:'translateX(0)'}],{duration:200});return}
 CTX={rx:CTX.rx&&null};cur.pi=ni;const sg=(b.rtl?1:-1)*(S.prefs.swap?-1:1)*d;
 const rm=matchMedia('(prefers-reduced-motion: reduce)').matches;let oa=null;
 if(!rm){oa=pageEl.animate([{transform:`translateX(${fromSwipe||0}px)`,opacity:1},{transform:`translateX(${sg*46}px)`,opacity:0}],{duration:130,fill:'forwards'});await oa.finished.catch(()=>{})}
 await renderPage();if(oa)oa.cancel();if(!rm)pageEl.animate([{transform:`translateX(${-sg*46}px)`,opacity:0},{transform:'translateX(0)',opacity:1}],{duration:190,easing:'cubic-bezier(.2,.8,.2,1)'})}
function gotoPage(n){leaveHome();cur.bulTan=false;cur.pi=pidx(cur.b,n);CTX={rx:null};renderPage()}
/* Halis: iç bağlantılar ve dipnotlar */
pageEl.addEventListener('click',e=>{const a=e.target.closest('a[data-hz]');if(a){e.preventDefault();e.stopPropagation();openBook(cur.b,+a.dataset.hz);return}
 const sp=e.target.closest('sup.fn');if(sp){e.stopPropagation();const n=sp.dataset.n,li=pageEl.querySelector(`.fns li[data-n="${n}"]`);if(li)openSheet(`<div class="sh"><h3>Dipnot ${esc(n)}</h3><button class="ib" data-close>${ic('x')}</button></div><div class="sb"><p style="line-height:1.6;margin:0">${li.querySelector('.ft')?li.querySelector('.ft').innerHTML:esc(li.lastChild.textContent)}</p></div>`)}});

/* swipe */
{let sx=0,sy=0,dx=0,lock=null,t0=0,on=false;
 rS.addEventListener('touchstart',e=>{if(e.touches.length!==1||!S.prefs.swipe||cur.home){on=false;return}on=true;sx=e.touches[0].clientX;sy=e.touches[0].clientY;dx=0;lock=null;t0=Date.now()},{passive:true});
 rS.addEventListener('touchmove',e=>{if(!on)return;const x=e.touches[0].clientX-sx,y=e.touches[0].clientY-sy;if(!lock&&(Math.abs(x)>12||Math.abs(y)>12))lock=Math.abs(x)>Math.abs(y)*1.5?'h':'v';if(lock==='h'){dx=x;pageEl.style.transform=`translateX(${x*.5}px)`;pageEl.style.opacity=1-Math.min(.5,Math.abs(x)/500)}},{passive:true});
 rS.addEventListener('touchend',()=>{if(!on)return;on=false;pageEl.style.transform='';pageEl.style.opacity='';if(lock!=='h')return;const fast=Math.abs(dx)/(Date.now()-t0)>.5;if(Math.abs(dx)>70||(fast&&Math.abs(dx)>35)){const nextDir=((dx<0)!==(cur.b.rtl))?1:-1;turn((S.prefs.swap?-1:1)*nextDir,dx*.5)}},{passive:true})}
addEventListener('keydown',e=>{if(view!=='reader'||cur.home||e.target.matches('input,textarea'))return;if(e.key==='ArrowLeft')turn(cur.b.rtl?1:-1);if(e.key==='ArrowRight')turn(cur.b.rtl?-1:1)});
rS.addEventListener('click',e=>{if(e.target.closest('button'))return;const h=FEAT.second===true?null:e.target.closest('.hl');if(h){hlBar(h);return}if(selbar.classList.contains('hb')){selbar.classList.remove('on','hb');return}const s=getSelection();if(s&&!s.isCollapsed)return;barsHidden=!barsHidden;$('#v-reader').classList.toggle('hide',barsHidden)});
$('#slider').addEventListener('input',e=>{const b=cur.b,i=+e.target.value;$('#pn').innerHTML=`${b.nums[i]}<small>/ ${b.nums[b.nums.length-1]}</small>`});
$('#slider').addEventListener('change',e=>{cur.pi=+e.target.value;CTX={rx:null};renderPage()});
$('#prv').onclick=()=>turn(cur.b.rtl?1:-1);$('#nxt').onclick=()=>turn(cur.b.rtl?-1:1);
$('#back').onclick=leave;
$('#pn').onclick=()=>openSheet(`<div class="sh"><h3>Sayfaya git</h3><button class="ib" data-close>${ic('x')}</button></div><div class="sb"><input class="fi" id="gp" type="number" inputmode="numeric" placeholder="Sayfa no (${cur.b.nums[0]}–${cur.b.nums[cur.b.nums.length-1]})"><button class="btn" id="gpb" style="width:100%">Git</button></div>`,{},()=>{const go=()=>{const n=+$('#gp').value;if(n){closeSheet();gotoPage(n)}};$('#gpb').onclick=go;$('#gp').onkeydown=e=>{if(e.key==='Enter')go()};setTimeout(()=>$('#gp').focus(),80)});
$('#pm').onclick=()=>stepMatch(1);$('#pm2').onclick=()=>stepMatch(-1);
$('#bmb').onclick=()=>{const b=cur.b,n=cur.n,i=S.marks.findIndex(m=>m.bk===b.id&&m.n===n);if(i>=0){S.marks.splice(i,1);toast('Yer imi kaldırıldı')}else{S.marks.push({id:Date.now(),bk:b.id,n,ts:Date.now()});toast('Yer imi eklendi')}save();updBars()};
$('#tocb').onclick=()=>tocSheet();
$('#trk').onclick=()=>{TR.on=!TR.on;trCiz()};
$('#aab').onclick=()=>settingsSheet(true);
/* İki kitap birlikte (3.8.0, K95): ikinci kitabı uygulama altta açar; alttaki okuyucuda FEAT.second doğrudur. */
$('#iki').onclick=()=>{flush();send({t:'second'})};$('#ayni').onclick=()=>send({t:'same'});
function ikili(on){if(!cur||cur.home)return;barsHidden=on;$('#v-reader').classList.toggle('hide',on)}
/* Görev 3.2: kitapta ara uygulamanın Araştır ekranında, kapsam bu kitap. Bekleyen kayıt önce gönderilir. */
/* 1.7.0: kitapta ara okuyucunun içinde (panel); arama uygulamanın dizininde, yalnız bu kitapta, 30'ar sonuç. */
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
$('#rsearch').onclick=()=>bulSheet();
function wake(){send({t:'wake',on:!!S.prefs.wake})}
/* ---------- sheets ---------- */
function openSheet(html,o={},cb){const sh=$('#sheet');sh.innerHTML=html;if(cur)sh.style.setProperty('--cv',kapakRengi(cur.b));sh.style.translate='';const hd=$('.sh',sh);if(hd){const x=$('[data-close]',hd);if(x)hd.prepend(x)}sh.insertAdjacentHTML('afterbegin','<div class="grip"></div>');sh.className='glass on'+(o.full?' full':'');$('#bd').className='on'+(o.clear?' clear':'');$$('[data-close]',sh).forEach(e=>e.onclick=closeSheet);if(cb)cb();send({t:'sheet',open:true})}
function closeSheet(){$('#sheet').className='glass';$('#bd').className='';send({t:'sheet',open:false})}
$('#bd').onclick=closeSheet;
/* TOC */
let TOCED=false;
function tocSheet(){const b=cur.b,t=b.toc;
 let ci=-1;{let lo=0,hi=t.length-1;while(lo<=hi){const m=(lo+hi)>>1;if(t[m][2]<=cur.n){ci=m;lo=m+1}else hi=m-1}}
 const par=t.map(()=>-1),stk=[];t.forEach((e,i)=>{while(stk.length&&t[stk[stk.length-1]][0]>=e[0])stk.pop();par[i]=stk.length?stk[stk.length-1]:-1;stk.push(i)});
 const kids=t.map((e,i)=>i+1<t.length&&t[i+1][0]>e[0]);
 const open=new Set();for(let i=ci;i>=0;i=par[i])open.add(i);t.forEach((e,i)=>{if(e[0]===1&&!b.rtl)open.add(i)});
 openSheet(`<div class="sh"><h3>İçindekiler</h3>${FEAT.second===true?'':`<button class="btn2 tced" id="tced">${TOCED?'Bitti':'Düzenle'}</button>`}<button class="ib" data-close>${ic('x')}</button></div><div class="tfw"><input class="fi" id="tf" placeholder="Başlıklarda ara…" ${b.rtl?'dir="rtl"':''}></div><div class="sb" style="padding-top:0"><div id="tl"></div></div>`,{full:true},()=>{
  const L=$('#tl');
  const row=(i,flat)=>{const e=t[i];return `<div class="tr l${flat?1:Math.min(e[0],5)}${i===ci?' cur':''}" data-i="${i}"><span class="cv ${open.has(i)?'o':''}" data-c="${i}">${!flat&&kids[i]?ic('fwd'):''}</span><button class="tt ${b.rtl?'ar':''}" style="text-align:start;flex:1" data-g="${e[2]}">${esc(e[1])}</button><span class="pp">${e[2]}</span>${TOCED?tocEdBtns(i,e):''}</div>`};
  const draw=()=>{const q=normQ($('#tf').value);let h='';if(q){const f=[];for(let i=0;i<t.length&&f.length<250;i++)if((b.rtl?normAr:normTr)(t[i][1]).includes(q))f.push(i);h=f.map(i=>row(i,true)).join('')||'<div class="hint">Eşleşen başlık yok.</div>'}else{for(let i=0;i<t.length;i++){let ok=true;for(let p=par[i];p>=0;p=par[p])if(!open.has(p)){ok=false;break}if(ok)h+=row(i)}}if(!t.length)h=`<div class="hint">Bu kitapta içindekiler yok. Okurken bir satırı seçip ${ic('list')} ile başlık ekleyebilirsiniz.</div>`;if(TOCED)h+='<button class="btn2" id="tcun" style="width:100%;margin:12px 0 4px">Gizlenen başlıkları geri getir</button>';L.innerHTML=h;tocEdBind(L);
   $$('[data-g]',L).forEach(e=>e.onclick=()=>{closeSheet();gotoPage(+e.dataset.g);cur.jumped=true});
   /* 3.7.0 (K94): kullanıcının eklediği başlığa uzun basınca silme düğmesi çıkar; kitap değişmez. */
   if(!TOCED&&FEAT.second!==true)$$('.tr',L).forEach(r=>r.oncontextmenu=ev=>{ev.preventDefault();const i=+r.dataset.i,e=t[i];if(!e||!e[3]||$('.tce',r))return;r.insertAdjacentHTML('beforeend',tocEdBtns(i,e));tocEdBind(r)});
   $$('[data-c]',L).forEach(e=>e.onclick=ev=>{ev.stopPropagation();const i=+e.dataset.c;if(!kids[i])return;open.has(i)?open.delete(i):open.add(i);const st=L.scrollTop,sb=$('.sb',$('#sheet')).scrollTop;draw();$('.sb',$('#sheet')).scrollTop=sb})};
  draw();$('#tf').oninput=draw;const td=$('#tced');if(td)td.onclick=()=>{TOCED=!TOCED;tocSheet()};const c=$('.cur',L);if(c)setTimeout(()=>c.scrollIntoView({block:'center'}),30)})}
function tocEdBtns(i,e){return`<span class="tce">${e[3]?`<button class="ib" data-tren="${i}" aria-label="Yeniden adlandır">${ic('pen')}</button>`:''}<button class="ib" data-tdel="${i}" aria-label="${e[3]?'Sil':'Gizle'}">${ic('trash')}</button></span>`}
function tocEdBind(L){const b=cur.b,t=b.toc;
 $$('[data-tdel]',L).forEach(x=>x.onclick=ev=>{ev.stopPropagation();const e=t[+x.dataset.tdel];if(!e)return;tocOp(e[3]?{op:'del',k:e[3]}:{op:'hide',n:e[2],title:e[1]})});
 $$('[data-tren]',L).forEach(x=>x.onclick=ev=>{ev.stopPropagation();const e=t[+x.dataset.tren];if(!e)return;const r=x.closest('.tr'),tt=$('.tt',r);if(!tt)return;
  tt.outerHTML=`<input class="fi tri" value="${esc(e[1])}" maxlength="200" ${b.rtl?'dir="rtl"':''}>`;const inp=$('.tri',r);inp.focus();
  const bit=()=>{inp.onblur=null;const v=inp.value.trim();if(v&&v!==e[1])tocOp({op:'ren',k:e[3],title:v});else tocSheet()};
  inp.onkeydown=k=>{if(k.key==='Enter'){k.preventDefault();bit()}};inp.onblur=bit});
 const u=$('#tcun');if(u)u.onclick=()=>tocOp({op:'unhide'})}
function setToc(t){if(Array.isArray(t))cur.b.toc=t.filter(e=>Array.isArray(e)&&Number.isFinite(e[0])&&typeof e[1]==='string'&&Number.isFinite(e[2]))}
function tocOp(o){ask({t:'toc',bk:cur.b.id,...o}).then(m=>{setToc(m.toc);tocSheet()}).catch(()=>toast('İçindekiler değiştirilemedi'))}
function tocAdd(txt){const title=txt.replace(/\s+/g,' ').trim().slice(0,200);try{getSelection().removeAllRanges()}catch(e){}selbar.classList.remove('on');if(!title)return;
 ask({t:'toc',op:'add',bk:cur.b.id,n:cur.n,title}).then(m=>{setToc(m.toc);toast("İçindekiler'e eklendi")}).catch(()=>toast('Başlık eklenemedi'))}
/* settings */
function settingsSheet(inReader){const p=S.prefs;
 const th=[['auto','Otomatik','linear-gradient(135deg,#F6F2E9 50%,#121826 50%)','#888'],['paper','Kâğıt','#F6F2E9','#2A2823'],['sepia','Sepya','#EADDBF','#46382A'],['night','Gece','#121826','#D5DBE6'],['oled','Siyah','#000','#BFC5CF']];
 const sl=(k,min,max,step,lab,fmt)=>`<div class="row"><label>${lab}</label><input type="range" min="${min}" max="${max}" step="${step}" value="${p[k]}" data-r="${k}"><span class="v" data-v="${k}">${fmt(p[k])}</span></div>`;
 const sg=(k,opts,lab)=>`<div class="row"><label>${lab}</label><div class="seg">${opts.map(([v,l])=>`<button data-s="${k}" data-val="${v}" class="${p[k]===v?'on':''}">${l}</button>`).join('')}</div></div>`;
 const tg=(k,lab)=>`<div class="row"><label>${lab}</label><button class="tg ${p[k]?'on':''}" data-t="${k}" role="switch" aria-checked="${!!p[k]}"></button></div>`;
 openSheet(`<div class="sh"><h3>Okuma ayarları</h3><button class="ib" data-close>${ic('x')}</button></div><div class="sb"><div class="pv"><div class="t1">Namaz, imanın ikinci rüknüdür.</div><div class="t2">بِسْمِ اللَّهِ الرَّحْمَنِ الرَّحِيمِ</div></div>
 <div class="sw">${th.map(([v,l,bg,fg])=>`<button data-th="${v}" class="${p.theme===v?'on':''}"><i style="background:${bg};color:${fg}">Aa</i>${l}</button>`).join('')}</div>
 ${sl('fsTr',14,30,1,'Türkçe yazı boyutu',v=>v+' px')}${sl('fsAr',20,48,1,'Arapça yazı boyutu',v=>v+' px')}${sl('lh',1.3,2.4,.05,'Satır aralığı',v=>(+v).toFixed(2))}${sl('wt',300,600,25,'Yazı kalınlığı',v=>v)}
 ${sg('mx',[['s','Dar'],['m','Orta'],['l','Geniş']],'Kenar boşluğu')}${sg('al',[['justify','İki yana'],['start','Sola/Sağa']],'Hizalama')}
 ${tg('swipe','Kaydırarak sayfa geç')}${tg('swap','Kaydırma yönünü ters çevir')}${tg('cite','Kopyalarken kaynak ekle')}${tg('wake','Ekran açık kalsın')}
 <button class="btn2" id="dflt" style="width:100%;margin:14px 0 4px">Okuma ayarlarını varsayılanlara döndür</button>
 <button class="danger" id="rst">Tüm verileri sıfırla (yer imleri, notlar, ayarlar)</button></div>`,{clear:inReader},()=>{const sh=$('#sheet');
  $$('[data-th]',sh).forEach(e=>e.onclick=()=>{p.theme=e.dataset.th;$$('[data-th]',sh).forEach(x=>x.classList.toggle('on',x===e));applyPrefs()});
  $$('[data-r]',sh).forEach(e=>e.oninput=()=>{p[e.dataset.r]=+e.value;$('[data-v='+e.dataset.r+']',sh).textContent=({fsTr:v=>v+' px',fsAr:v=>v+' px',lh:v=>(+v).toFixed(2),wt:v=>v})[e.dataset.r](p[e.dataset.r]);applyPrefs()});
  $$('[data-s]',sh).forEach(e=>e.onclick=()=>{p[e.dataset.s]=e.dataset.val;$$(`[data-s=${e.dataset.s}]`,sh).forEach(x=>x.classList.toggle('on',x===e));applyPrefs()});
  $$('[data-t]',sh).forEach(e=>e.onclick=()=>{p[e.dataset.t]=!p[e.dataset.t];e.classList.toggle('on',p[e.dataset.t]);e.setAttribute('aria-checked',p[e.dataset.t]);applyPrefs();if(e.dataset.t==='wake')wake()});
  $('#rst').onclick=()=>send({t:'confirmReset'});$('#dflt').onclick=()=>{S.prefs={...DEF};applyPrefs();wake();settingsSheet(inReader);toast('Okuma ayarları varsayılana döndü')}})}
function doReset(){S={prefs:{...DEF},pos:{},last:null,marks:[],hls:[]};save();applyPrefs();closeSheet();if(cur)cur.home?showHome():renderPage();wake()}
/* ---------- selection / highlights ---------- */
const selbar=$('#selbar');let selT;
function selInfo(){const s=getSelection();if(!s||s.isCollapsed||!s.rangeCount)return null;const r=s.getRangeAt(0);if(!pageEl.contains(r.commonAncestorContainer))return null;const blk=n=>{n=n.nodeType===3?n.parentElement:n;return n.closest('[data-b]')};const a=blk(r.startContainer),z=blk(r.endContainer);return{r,a,z,text:s.toString()}}
function offs(el,node,off){const rg=document.createRange();rg.selectNodeContents(el);rg.setEnd(node,off);return rg.toString().length}
document.addEventListener('selectionchange',()=>{clearTimeout(selT);selT=setTimeout(()=>{if(view!=='reader'){selbar.classList.remove('on');return}const i=selInfo();if(!i||!i.text.trim()){if(!selbar.classList.contains('hb'))selbar.classList.remove('on');return}selbar.classList.remove('hb');const rc=i.r.getBoundingClientRect();selbar.innerHTML=`${hlSecili(i)?`<button data-a="sil" aria-label="Vurguyu kaldır">${ic('trash')}</button>`:''}${FEAT.second===true?'':`<button data-a="h1" aria-label="Sarı vurgu"><span class="dot d1"></span></button><button data-a="h2" aria-label="Yeşil vurgu"><span class="dot d2"></span></button><button data-a="h3" aria-label="Pembe vurgu"><span class="dot d3"></span></button><button data-a="note" aria-label="Not ekle">${ic('pen')}</button><button data-a="toc" aria-label="Başlık olarak ekle">${ic('list')}</button>`}<button data-a="copy" aria-label="Kopyala">${ic('copy')}</button><button data-a="share" aria-label="Kaynağıyla paylaş">${ic('share')}</button>`+(cur.b.rtl&&!TR.on&&TRX.test(i.text)?'<button class="tx" data-a="mana">Mana</button>':'');barYeri(rc)},200)});
selbar.addEventListener('mousedown',e=>e.preventDefault());selbar.addEventListener('touchstart',e=>e.preventDefault(),{passive:false});
/* M7: touchstart engellendiği için dokunmatikte click gelmiyordu. */
selbar.addEventListener('touchend',e=>{e.preventDefault();e.target.closest('button')?.click()},{passive:false});
selbar.addEventListener('click',e=>{const bt=e.target.closest('button');if(!bt)return;if(bt.dataset.v){hlSec(bt.dataset.v);return}const a=bt.dataset.a,i=selInfo();if(!i)return;
 if(a==='copy'){copyText(i.text);return}
 if(a==='share'){if(!i.text.trim())return;send({t:'share',text:i.text.trim()+'\n'+cite()});selbar.classList.remove('on');return}
 if(a==='mana'){trSec(i.r.cloneRange());return}
 if(a==='toc'){tocAdd(i.text);return}
 if(i.a!==i.z||!i.a){toast('Vurgu için tek paragraf içinde seçim yapın');return}
 const[b,s,en]=hlAralik(i);if(en<=s)return;
 if(a==='sil'){hlKes(b,s,en,null,true);hlYenile();toast('Vurgu kaldırıldı');return}
 const h=a==='note'?hlYer(b,s,en).find(x=>x.s<=s&&x.e>=en)||hlBoya(b,s,en,1):hlBoya(b,s,en,+a[1]);save();getSelection().removeAllRanges();selbar.classList.remove('on');const st=rS.scrollTop;renderPage().then(()=>{rS.scrollTop=st;if(a==='note')hlSheet(h.id)})});
const OCRK='OCR – kontrol edilmedi',ocrK=()=>isObj(cur.ex)&&cur.ex.o===1;
function cite(){return(cur.b.at?`— ${cur.b.title}, ${cur.b.at[cur.n-1]}`:`— ${cur.b.title}, s. ${cur.n}`)+(ocrK()?' · '+OCRK:'')}
function kuyruk(){return S.prefs.cite?'\n'+cite():(ocrK()?`\n(${OCRK})`:'')}
async function copyText(t){t=t.trim()+kuyruk();send({t:'copy',text:t});toast('Kopyalandı'+(S.prefs.cite?' (kaynakla)':''));selbar.classList.remove('on')}
document.addEventListener('copy',e=>{if(view!=='reader'||!(S.prefs.cite||ocrK()))return;const i=selInfo();if(!i)return;e.clipboardData.setData('text/plain',i.text.trim()+kuyruk());e.preventDefault()});
rS.addEventListener('scroll',()=>{if(selbar.classList.contains('hb'))selbar.classList.remove('on','hb')},{passive:true});
/* 4.3.2 (K108): bir yer tek vurgu taşır, üst üste yığılmaz. Aynı renk birleşir, başka renk eskisini keser; notlar korunur. */
let hlNo=0;
const hlYer=(b,s,e)=>S.hls.filter(h=>h.bk===cur.b.id&&h.n===cur.n&&h.b===b&&h.s<e&&h.e>s);
const hlAralik=i=>[+i.a.dataset.b,offs(i.a,i.r.startContainer,i.r.startOffset),offs(i.a,i.r.endContainer,i.r.endOffset)];
const hlSecili=i=>FEAT.second!==true&&!!i.a&&i.a===i.z&&hlYer(...hlAralik(i)).length>0;
const hlMetin=b=>{const e=pageEl.querySelector(`[data-b="${b}"]`);return e?e.textContent:''};
/* [s,e) arasının boyasını kaldırır; taşan kısım kalır. Notlu vurgu bütünüyle kapanıyorsa yalnız hepsi doğruysa silinir. x'e dokunulmaz. */
function hlKes(b,s,e,x,hepsi){const t=hlMetin(b),ic=hlYer(b,s,e),L=[];for(const h of S.hls){if(h===x||!ic.includes(h)){L.push(h);continue}
  const son=h.e,on=h.s<s&&t.slice(h.s,s).trim(),ar=son>e&&t.slice(e,son).trim();
  if(!on&&!ar){if(h.note&&!hepsi)L.push(h);continue}
  if(on){h.e=s;h.t=t.slice(h.s,s).slice(0,400);L.push(h)}
  if(ar){const y=on?{...h,id:'h'+Date.now()+'_'+(++hlNo),note:''}:h;y.s=e;y.e=son;y.t=t.slice(e,son).slice(0,400);L.push(y)}}
 S.hls=L}
function hlBoya(b,s,e,c){for(let k=1;k;){k=0;for(const h of hlYer(b,s,e))if(h.c===c&&(h.s<s||h.e>e)){s=Math.min(s,h.s);e=Math.max(e,h.e);k=1}}
 const ic=hlYer(b,s,e).filter(h=>h.s>=s&&h.e<=e),t=hlMetin(b).slice(s,e).slice(0,400);let h=ic.find(x=>x.note)||ic[0];
 if(h){const note=[...new Set(ic.map(x=>x.note).filter(Boolean))].join('\n');S.hls=S.hls.filter(x=>x===h||!ic.includes(x));Object.assign(h,{s,e,c,t,note})}
 else{h={id:'h'+Date.now()+'_'+(++hlNo),bk:cur.b.id,n:cur.n,b,s,e,c,t,note:'',ts:Date.now()};S.hls.push(h)}
 hlKes(b,s,e,h);return h}
/* Vurguyu ve altında kalmış eski boyaları kaldırır. */
function hlSil(h){S.hls=S.hls.filter(x=>x!==h);if(cur&&h.bk===cur.b.id&&h.n===cur.n&&hlMetin(h.b))hlKes(h.b,h.s,h.e)}
/* 3.7.0 (K94): vurguya dokununca küçük çubuk: çöp kutusu tek dokunuşla kaldırır, renk değiştirir, kalem nota gider. */
function barYeri(rc){selbar.classList.add('on');const w=selbar.offsetWidth;let top=rc.top-62;if(top<80)top=rc.bottom+14;top=Math.max(80,Math.min(innerHeight-150,top));selbar.style.top=top+'px';selbar.style.left=Math.max(8,Math.min(innerWidth-w-8,rc.left+rc.width/2-w/2))+'px'}
function hlYenile(){save();const st=rS.scrollTop;renderPage().then(()=>{rS.scrollTop=st})}
function hlBar(el){const id=el.dataset.h,h=S.hls.find(x=>x.id===id);if(!h)return;
 selbar.innerHTML=`<button data-v="sil" aria-label="Vurguyu kaldır">${ic('trash')}</button>${[1,2,3].map(c=>`<button data-v="${c}" aria-label="${['Sarı','Yeşil','Pembe'][c-1]} vurgu"><span class="dot d${c}"></span></button>`).join('')}<button data-v="not" aria-label="Not">${ic('pen')}</button>`;
 selbar.classList.add('hb');selbar.dataset.h=id;barYeri(el.getBoundingClientRect())}
function hlSec(v){const id=selbar.dataset.h,h=S.hls.find(x=>x.id===id);selbar.classList.remove('on','hb');if(!h)return;
 if(v==='not'){hlSheet(id);return}
 if(v==='sil'){hlSil(h);hlYenile();toast('Vurgu kaldırıldı');return}
 hlBoya(h.b,h.s,h.e,+v);hlYenile()}
function hlSheet(id){const h=S.hls.find(x=>x.id===id);if(!h)return;const b=BY[h.bk];
 openSheet(`<div class="sh"><h3>Vurgu</h3><button class="ib" data-close>${ic('x')}</button></div><div class="sb"><div class="pv"><div class="${b.rtl?'t2':'t1'}" style="max-height:120px;overflow:auto;font-size:${b.rtl?'22px':'15px'}">${esc(h.t)}</div></div><div class="chips" style="gap:12px">${[1,2,3].map(c=>`<button class="chip ${h.c===c?'on':''}" data-c="${c}"><span class="dot d${c}" style="margin:0 6px 0 0"></span>${['Sarı','Yeşil','Pembe'][c-1]}</button>`).join('')}</div><textarea class="fi" id="hn" placeholder="Not ekle…">${esc(h.note||'')}</textarea><div style="display:flex;gap:10px"><button class="btn2" id="hd" style="flex:1">Sil</button><button class="btn" id="hs" style="flex:2">Kaydet</button></div></div>`,{},()=>{let col=h.c;$$('[data-c]',$('#sheet')).forEach(e=>e.onclick=()=>{col=+e.dataset.c;$$('[data-c]',$('#sheet')).forEach(x=>x.classList.toggle('on',x===e))});
  $('#hs').onclick=()=>{h.note=$('#hn').value.trim();if(col!==h.c)hlBoya(h.b,h.s,h.e,col);save();closeSheet();if(cur&&cur.b.id===h.bk)renderPage()};
  $('#hd').onclick=()=>{hlSil(h);closeSheet();if(cur)hlYenile();else save()}})}
/* ---------- init ---------- */
$('#back').innerHTML=ic('back');$('#tocb').innerHTML=ic('list');$('#rsearch').innerHTML=ic('search');$('#aab').innerHTML='<span class="aa">aA</span>';
$('#iki').innerHTML=ic('iki');$('#ayni').innerHTML=ic('ayni');$('#pm').innerHTML=ic('down');$('#pm2').innerHTML=ic('up');
/* K28: kitap kapağı (kitabın ana sayfası) ve geri tuşu. Geri: panel açıksa kapanır; İçindekiler'den
   atlandıysa veya ilk sayfadaysa kapağa; diğer sayfalarda önceki sayfaya; kapakta 2 sn içinde ikinci geri çıkar. */
let exitT=0;
/* 1.7.0: kapak Kütüphane'deki gibi: dal renginde cilt, altın çift çerçeve ve süs; bilgiler kapağın içinde. */
const kapakRengi=b=>/^#[0-9a-fA-F]{6}$/.test(KAPAK.bg||'')?KAPAK.bg:`hsl(${Number(b.hue)||210} 42% 30%)`;
function coverHTML(b){const ad=b.rtl?(b.ar||b.title||''):(b.title||''),ar2=!b.rtl&&b.ar&&b.ar!==b.title?b.ar:'',vol=typeof KAPAK.vol==='string'?KAPAK.vol:'';
 return `<div class="kc" style="--cv:${kapakRengi(b)}"><i class="kf"></i><i class="kd u"></i><i class="kd a"></i><div class="ks"><span></span><b></b><span></span></div>`+
 `<div class="ki"><div class="kt1 ${b.rtl?'ar':''}" dir="${b.rtl?'rtl':'auto'}">${esc(ad)}</div>${ar2?`<div class="kt2" dir="rtl">${esc(ar2)}</div>`:''}<i class="kr"></i>`+
 `${b.author?`<div class="ka">${esc(b.author)}</div>`:''}${vol?`<div class="kv">${esc(vol)}</div>`:''}</div>`+
 `<div class="kp">${b.nums.length.toLocaleString('tr')} ${esc(b.unit||'sayfa')}</div></div>`}
function leaveHome(){exitT=0;if(cur&&cur.home){cur.home=false;$('#v-reader').classList.remove('home')}}
/* Kapaktaki içindekiler: önce ana bölümler; ok, altındaki başlıkları açar. */
function homeToc(b){const t=b.toc,L=$('#hToc'),en=t.reduce((a,e)=>Math.min(a,e[0]),9),acik=new Set(),ilk=t.findIndex(e=>e[0]===en);
 /* Ana bölümden önceki başlıklar (mukaddime gibi) da en üstte görünür. */
 const ust=t.map((e,i)=>i).filter(i=>i<ilk||t[i][0]===en);
 const son=i=>{let j=i+1;while(j<t.length&&t[j][0]>t[i][0])j++;return j},alt=i=>{const r=[],s=son(i);let d=9;for(let j=i+1;j<s;j++){d=Math.min(d,t[j][0]);if(t[j][0]<=d)r.push(j)}return r};
 const row=(i,l)=>{const k=i>=ilk&&son(i)>i+1;return`<div class="tr l${Math.min(l,5)}"><span class="cv ${acik.has(i)?'o':''}" ${k?`data-hc="${i}"`:''}>${k?ic('fwd'):''}</span><button class="tt ${b.rtl?'ar':''}" style="text-align:start;flex:1" data-hg="${t[i][2]}">${esc(t[i][1])}</button><span class="pp">${t[i][2]}</span></div>`+(k&&acik.has(i)?alt(i).map(j=>row(j,l+1)).join(''):'')};
 if(ust.length===1)acik.add(ust[0]);
 const draw=()=>{L.innerHTML=ust.slice(0,400).map(i=>row(i,1)).join('');$$('[data-hc]',L).forEach(x=>x.onclick=()=>{const i=+x.dataset.hc;if(!acik.delete(i))acik.add(i);draw()});$$('[data-hg]',L).forEach(x=>x.onclick=()=>{gotoPage(+x.dataset.hg);cur.jumped=true})};draw()}
function showHome(){const b=cur.b;cur.home=true;cur.jumped=false;exitT=0;selbar.classList.remove('on');try{getSelection().removeAllRanges()}catch(e){}
 barsHidden=false;const v=$('#v-reader');v.classList.remove('hide');v.classList.add('home');setPill(null);
 const n=S.pos[b.id],t=b.toc;
 $('#rTitle').innerHTML=`<b>${esc(b.title||'')}</b><small>Kitap kapağı</small>`;
 pageEl.className='home';pageEl.dir='ltr';
 pageEl.style.setProperty('--cv',kapakRengi(b));
 pageEl.innerHTML=`<div class="kapak">${coverHTML(b)}</div>`+
  (n?`<button class="kb p" id="hDevam"><span class="kbm"><small>Kaldığın yerden devam et</small><b>${esc(PG(b))} ${n}${secOf(b,n)?` · <span class="${b.rtl?'ar':''}">${esc(secOf(b,n).slice(0,40))}</span>`:''}</b></span><span class="kbo">${ic('fwd')}</span></button>`:'')+
  `<button class="kb ${n?'s':'p'}" id="hBas">${n?'Baştan oku':`<span class="kbm"><b>Okumaya başla</b></span><span class="kbo">${ic('fwd')}</span>`}</button>`+
  (t.length?`<h2 class="kt">İçindekiler</h2><div class="ktl" id="hToc" dir="${b.rtl?'rtl':'ltr'}"></div>`:'');if(t.length)homeToc(b);
 const dv=$('#hDevam');if(dv)dv.onclick=()=>gotoPage(n);$('#hBas').onclick=()=>gotoPage(b.nums[0]);
 rS.scrollTop=0}
function navBack(){try{
 if($('#sheet').classList.contains('on')){closeSheet();return}
 if(!cur){leave();return}
 if(cur.home){if(Date.now()-exitT<2000){leave();return}exitT=Date.now();toast('Çıkmak için tekrar geri',2000);return}
 if(cur.bulTan&&!cur.home){cur.bulTan=false;bulSheet();return}
 /* Görev 3.2 (K31): Araştır sonucundan açıldıysa ilk geri sonuç sayfasına (boyalı) döner, o sayfada geri sonuçlara çıkar. */
 if(cur.arama!=null){if(cur.pi===cur.arama){leave();return}leaveHome();cur.pi=cur.arama;CTX={rx:cur.araRx,hl:cur.araHl};renderPage();return}
 if(cur.jumped||cur.pi===0){showHome();return}
 turn(-1)}finally{send({t:'ack'})}}
/* K29: panel başlığından veya tutamaçtan aşağı kaydırınca panel kapanır. */
{const sh=$('#sheet');let y0=null,dy=0,t0=0;
 sh.addEventListener('touchstart',e=>{const t=e.target;if(e.touches.length!==1||!t.closest('.grip,.sh')||t.closest('button,input')){y0=null;return}y0=e.touches[0].clientY;dy=0;t0=Date.now()},{passive:true});
 sh.addEventListener('touchmove',e=>{if(y0===null)return;dy=Math.max(0,e.touches[0].clientY-y0);sh.style.translate=`0 ${dy}px`},{passive:true});
 const end=()=>{if(y0===null)return;y0=null;const fast=dy/(Date.now()-t0)>.6&&dy>30;sh.style.translate='';if(dy>90||fast)closeSheet()};
 sh.addEventListener('touchend',end,{passive:true});sh.addEventListener('touchcancel',()=>{y0=null;sh.style.translate=''},{passive:true})}
/* M10: üst/alt boşluk uygulamadan gelir. */
function setSa(m){const r=document.documentElement.style;if(Number.isFinite(m.top))r.setProperty('--sa-t',m.top+'px');if(Number.isFinite(m.bottom))r.setProperty('--sa-b',m.bottom+'px')}
const isObj=v=>v!==null&&typeof v==='object'&&!Array.isArray(v);
/* Uygulamadan gelen her mesaj doğrulanır. */
BR.onmessage=e=>{let m;try{m=JSON.parse(e.data)}catch(x){return}if(!isObj(m))return;
 if(typeof m.id==='number'){const p=PEND.get(m.id);if(p){PEND.delete(m.id);m.ok===true?p.res(m):p.rej(m)}return}
 if(m.t==='closeSheet')closeSheet();else if(m.t==='reset')doReset();else if(m.t==='sa')setSa(m);else if(m.t==='close')leave();else if(m.t==='navBack')navBack();else if(m.t==='reload')reloadPage();
 else if(m.t==='goto'&&Number.isInteger(m.n)&&cur)gotoPage(m.n);else if(m.t==='prefs'&&isObj(m.prefs)){S.prefs={...DEF,...m.prefs};applyPrefs()}else if(m.t==='split')ikili(m.on===true)};
/* Paket B (K75): OCR ile okunan sayfanın etiketi; düzeltme sonrası sayfa yeniden okunur. */
function ocrBanner(ex){if(!isObj(ex)||(ex.o!==1&&ex.o!==2))return'';const ok=ex.o===2,g=typeof ex.g==='number'?` · güven %${Math.round(ex.g)}`:'';return`<div class="ocrb${ok?' ok':''}" dir="ltr"><span class="ocrt">${ok?'OCR · kontrol edildi':'OCR – kontrol edilmedi'}${g}</span><span class="ocrd">${FEAT.orig===true?'<button data-orig>Özgün sayfa</button>':FEAT.origNone===true?'<span class="ocrn">Özgün dosya yok · aynı dosya yeniden eklenince bağlanır</span>':''}<button data-fix>${ok?'Düzelt':'Kontrol et'}</button></span></div>`}
function reloadPage(){CACHE.clear();TRC.clear();if(cur&&cur.b&&!cur.home)renderPage()}
function fail(){document.body.insertAdjacentHTML('afterbegin','<p style="padding:20px;position:relative;z-index:99">Okuyucu açılamadı.</p>')}
ask({t:'init'}).then(m=>{if(!Array.isArray(m.meta)){fail();return}META=m.meta;BOOKS=META.map((x,i)=>({...x,i,rtl:x.lang==='ar'}));BY=Object.fromEntries(BOOKS.map(b=>[b.id,b]));
 FEAT=isObj(m.features)?m.features:{};KAPAK=isObj(m.cover)?m.cover:{};$('#rsearch').style.display=FEAT.search===true?'':'none';$('#v-reader').classList.toggle('ikinci',FEAT.second===true);if(FEAT.second===true){$('#back').innerHTML=ic('x');$('#back').setAttribute('aria-label','İkinci kitabı kapat')}
 const st=m.state;if(isObj(st))S={prefs:{...DEF,...(isObj(st.prefs)?st.prefs:{})},pos:isObj(st.pos)?st.pos:{},last:typeof st.last==='string'?st.last:null,marks:Array.isArray(st.marks)?st.marks:[],hls:Array.isArray(st.hls)?st.hls:[]};
 if(isObj(m.sa))setSa(m.sa);READY=true;applyPrefs();
 const o=isObj(m.open)?m.open:{},b=BY[o.bk];
 /* Görev 3.2: Araştır sonucundan açılış; o.q normalize arama terimleri, eşleşmeler boyanır (k / n). */
 const q=Array.isArray(o.q)&&o.q.length&&o.q.length<=20&&o.q.every(x=>typeof x==='string'&&x.length>0&&x.length<=200)?o.q:null;
 /* Görev 4.1: Defterim'den açılış (df); hl vurgu kimliği. Geri o sayfada Defterim'e döner. */
 const hl=typeof o.hl==='string'&&/^[A-Za-z0-9_-]{1,64}$/.test(o.hl)?o.hl:null;
 if(b){if(q&&Number.isFinite(o.n)){const rx=mkRx(q);rx.parca=q.length>1&&q.every(x=>x.includes(' '));openBook(b,o.n,{rx});cur.arama=cur.pi;cur.araRx=rx;return}
  if(o.df===true&&Number.isFinite(o.n)){openBook(b,o.n,{rx:null,hl});cur.arama=cur.pi;cur.araRx=null;cur.araHl=hl;return}
  openBook(b,Number.isFinite(o.n)?o.n:null);if(FEAT.second===true)return;if(Number.isFinite(o.n))cur.jumped=true;else if(!S.pos[b.id])showHome()}else fail()}).catch(fail);
})();

