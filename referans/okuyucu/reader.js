
(()=>{'use strict';
const $=(s,r=document)=>r.querySelector(s),$$=(s,r=document)=>[...r.querySelectorAll(s)];
const esc=s=>s.replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;').replace(/"/g,'&quot;');
const IC={back:'<path d="M15 18l-6-6 6-6"/>',fwd:'<path d="M9 18l6-6-6-6"/>',list:'<path d="M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01"/>',search:'<circle cx="11" cy="11" r="7"/><path d="M21 21l-4.3-4.3"/>',bm:'<path d="M6 3h12a1 1 0 0 1 1 1v17l-7-4-7 4V4a1 1 0 0 1 1-1z"/>',x:'<path d="M18 6L6 18M6 6l12 12"/>',book:'<path d="M4 19.5V5a2 2 0 0 1 2-2h13v16H6a2 2 0 0 0-2 2.5z"/><path d="M4 19.5A2.5 2.5 0 0 1 6.5 17H19"/>',sl:'<path d="M4 21v-7M4 10V3M12 21v-9M12 8V3M20 21v-5M20 12V3M1 14h6M9 8h6M17 16h6"/>',pen:'<path d="M12 20h9M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4z"/>',copy:'<rect x="9" y="9" width="13" height="13" rx="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/>',trash:'<path d="M3 6h18M8 6V4h8v2M19 6l-1 14H6L5 6"/>',notes:'<path d="M14 3H6a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V9z"/><path d="M14 3v6h6M8 13h8M8 17h5"/>',up:'<path d="M18 15l-6-6-6 6"/>',down:'<path d="M6 9l6 6 6-6"/>'};
const ic=(n,c='')=>`<svg class="ic ${c}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${IC[n]}</svg>`;
/* ---------- state ---------- */
const DEF={theme:'auto',fsTr:18,fsAr:28,lh:1.75,mx:'m',al:'start',wt:400,swipe:true,swap:false,cite:true,wake:false};
const KEY='fk.v1';let S={prefs:{...DEF},pos:{},last:null,marks:[],hls:[]};
try{const j=localStorage.getItem(KEY);if(j){const o=JSON.parse(j);S={...S,...o,prefs:{...DEF,...(o.prefs||{})}}}}catch(e){}
let svT;const save=()=>{clearTimeout(svT);svT=setTimeout(()=>{try{localStorage.setItem(KEY,JSON.stringify(S))}catch(e){}},250)};
const META=JSON.parse($('#meta').textContent);
const BOOKS=META.map((m,i)=>({...m,i,rtl:m.lang==='ar'}));
const BY=Object.fromEntries(BOOKS.map(b=>[b.id,b]));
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
async function inflate(b64){const bin=atob(b64),u=new Uint8Array(bin.length);for(let i=0;i<bin.length;i++)u[i]=bin.charCodeAt(i);return await new Response(new Blob([u]).stream().pipeThrough(new DecompressionStream('deflate'))).text()}
const raw=async(b,ci)=>JSON.parse(await inflate(document.getElementById('d-'+b.id+'-'+ci).textContent));
const CACHE=new Map();
function chunk(b,ci){const k=b.id+':'+ci;if(CACHE.has(k)){const v=CACHE.get(k);CACHE.delete(k);CACHE.set(k,v);return v}const p=raw(b,ci);CACHE.set(k,p);if(CACHE.size>10)CACHE.delete(CACHE.keys().next().value);return p}
async function getPage(b,pi){const ci=Math.floor(pi/b.ch);return (await chunk(b,ci))[pi-ci*b.ch]}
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
function mkRx(words){const pats=words.map(w=>{let o='';for(const ch of w){if(ch===' '){o+='[^\\p{L}\\p{N}]+';continue}const c=AC[ch]||TC[ch]||null;const e=c?'['+c+']':ch.replace(/[.*+?^${}()|[\]\\\/-]/g,'\\$&');o+=e+OPT}return o});return new RegExp(pats.join('|'),'giu')}
/* ---------- prefs ---------- */
const mq=matchMedia('(prefers-color-scheme: dark)');
function applyPrefs(){const p=S.prefs,r=document.documentElement,th=p.theme==='auto'?(mq.matches?'night':'paper'):p.theme;r.dataset.theme=th;const st=r.style;st.setProperty('--fs-tr',p.fsTr+'px');st.setProperty('--fs-ar',p.fsAr+'px');st.setProperty('--lh',p.lh);st.setProperty('--wt',p.wt);st.setProperty('--mx',{s:'14px',m:'24px',l:'38px'}[p.mx]);st.setProperty('--al',p.al);const bg=getComputedStyle(r).getPropertyValue('--bg').trim();let m=$('meta[name=theme-color]');if(!m){m=document.createElement('meta');m.name='theme-color';document.head.appendChild(m)}m.content=bg;save()}
mq.addEventListener?.('change',applyPrefs);
/* ---------- views ---------- */
let view='lib',cur=null,hist=0;
function show(v,push=true){view=v;$$('.view').forEach(e=>e.classList.toggle('on',e.id==='v-'+v));document.body.classList.toggle('in-reader',v==='reader');$$('#tabs button').forEach(b=>b.classList.toggle('on',b.dataset.v===(v==='reader'?'':v)));if(push&&v!=='lib'){try{history.pushState({v},'')}catch(e){}hist++}
 if(v==='lib')renderLib();if(v==='marks')renderMarks();if(v==='search')setTimeout(()=>{if(!$('#q').value)$('#q').focus()},60)}
addEventListener('popstate',()=>{if($('#sheet').classList.contains('on')){closeSheet();return}if(view==='reader'||view==='search'||view==='marks'){hist=Math.max(0,hist-1);show(view==='reader'&&S.fromSearch?'search':'lib',false);S.fromSearch=false}});
function toast(t,ms=1800){const e=$('#toast');e.textContent=t;e.classList.add('on');clearTimeout(toast.t);toast.t=setTimeout(()=>e.classList.remove('on'),ms)}
/* ---------- library ---------- */
function cover(b){const h=b.hue;const bg=`linear-gradient(160deg,hsl(${h} 70% 44%),hsl(${h-16} 78% 58%))`;return `<div class="cover" style="background:${bg}">${b.rtl?`<span class="ar">${esc(b.ar)}</span>`:`<span class="tr">${esc(b.title)}</span>`}</div>`}
function renderLib(){
 const last=S.last&&BY[S.last];let h=`<h1 class="t">Kütüphane</h1><p class="sub">${BOOKS.length} kitap · çevrimdışı okunur ve aranır</p><button class="sbox glass" id="gsearch">${ic('search')}<span>Tüm kitaplarda ara</span></button>`;
 if(last){const n=S.pos[last.id]||last.nums[0];h+=`<button class="cont" data-open="${last.id}" data-p="${n}"><div><small>Kaldığın yerden devam et</small><b>${esc(last.title)}</b><small>${PG(last)} ${n}${secOf(last,n)?' · '+esc(secOf(last,n).slice(0,40)):''}</small></div>${ic('fwd')}</button>`}
 for(const b of BOOKS){const n=S.pos[b.id],pc=n?Math.round((pidx(b,n)+1)/b.nums.length*100):0;
  h+=`<button class="bk" data-open="${b.id}" data-p="${n||''}">${cover(b)}<div class="m"><h2>${esc(b.title)}</h2>${b.rtl?`<div class="ar2">${esc(b.ar)}</div>`:''}<div class="a">${esc(b.author)}</div><div class="pg">${b.nums.length.toLocaleString('tr')} ${b.unit||'sayfa'}${n?` · ${PG(b)} ${n} · %${pc}`:''}</div><div class="prog"><i style="width:${pc}%"></i></div></div></button>`}
 $('#libc').innerHTML=h;
 $('#gsearch').onclick=()=>{SC=new Set(BOOKS.map(b=>b.id));renderScope();show('search')};
 $$('[data-open]',$('#libc')).forEach(e=>e.onclick=()=>openBook(BY[e.dataset.open],+e.dataset.p||null))}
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
async function renderPage(){const b=cur.b,pi=cur.pi;const pg=await getPage(b,pi);if(!pg||cur.pi!==pi)return;const[n,rawBlocks]=pg;const blocks=expand(rawBlocks);cur.n=n;
 const hls=S.hls.filter(h=>h.bk===b.id&&h.n===n);
 let html=blocks.map((bl,i)=>blockHTML(bl,i,hls,CTX.rx)).join('');
 const prev=pi>0,next=pi<b.nums.length-1,ar=b.rtl;
 html+=`<div class="pnav"><button id="pp" ${prev?'':'disabled'}>${ar?'الصفحة السابقة':(b.unit?'‹ Önceki '+b.unit:'‹ Önceki sayfa')}</button><button id="pn2" ${next?'':'disabled'}>${ar?'الصفحة التالية':(b.unit?'Sonraki '+b.unit+' ›':'Sonraki sayfa ›')}</button></div><div class="pno">— ${n} —</div>`;
 pageEl.className=b.rtl?'ar':'';pageEl.dir=b.rtl?'rtl':'ltr';pageEl.innerHTML=html;$$('[data-hx]',pageEl).forEach(el=>decorateH(el,hls,CTX.rx));
 $('#pp').onclick=()=>turn(-1);$('#pn2').onclick=()=>turn(1);
 S.pos[b.id]=n;S.last=b.id;save();updBars();
 const sm=$$('.sm',pageEl);setPill(sm);
 if(CTX.rx&&sm.length){CTX.k=0;sm[0].classList.add('cur');rS.scrollTop=Math.max(0,sm[0].offsetTop-180)}else rS.scrollTop=0;
 if(pi<b.nums.length-1&&(pi+1)%b.ch===b.ch-1)chunk(b,Math.floor((pi+1)/b.ch)+0);const nc=Math.floor((pi+b.ch/2)/b.ch);if(nc*b.ch<b.nums.length)chunk(b,nc)}
function setPill(sm){const p=$('#pill');if(!sm||!sm.length){p.classList.remove('on');return}p.classList.add('on');p.dataset.n=sm.length;$('#pc').textContent=`${(CTX.k||0)+1} / ${sm.length}`}
function stepMatch(d){const sm=$$('.sm',pageEl);if(!sm.length)return;sm[CTX.k||0].classList.remove('cur');CTX.k=((CTX.k||0)+d+sm.length)%sm.length;const e=sm[CTX.k];e.classList.add('cur');rS.scrollTo({top:Math.max(0,e.offsetTop-180),behavior:'smooth'});$('#pc').textContent=`${CTX.k+1} / ${sm.length}`}
function updBars(){const b=cur.b,n=cur.n;$('#rTitle').innerHTML=`<b>${esc(b.title)}</b><small class="${b.rtl?'ar':''}">${esc(secOf(b,n)||('s. '+n))}</small>`;
 const sl=$('#slider');sl.max=b.nums.length-1;sl.value=cur.pi;$('#pn').innerHTML=`${n}<small>/ ${b.nums[b.nums.length-1]}</small>`;
 $('#bmb').classList.toggle('on',S.marks.some(m=>m.bk===b.id&&m.n===n));$('#bmb').innerHTML=ic('bm')}
function openBook(b,n,ctx){S.fromSearch=!!(ctx&&ctx.rx);CTX=ctx||{rx:null};cur={b,pi:pidx(b,n||S.pos[b.id]||b.nums[0]),n:0};
 const bot=$('#rBot');bot.dir=b.rtl?'rtl':'ltr';$('#slider').style.direction=b.rtl?'rtl':'ltr';$('#prv').innerHTML=ic(b.rtl?'fwd':'back');$('#nxt').innerHTML=ic(b.rtl?'back':'fwd');
 $('#v-reader').classList.remove('hide');show('reader');renderPage();wake()}
async function turn(d,fromSwipe){const b=cur.b,ni=cur.pi+d;if(ni<0||ni>=b.nums.length){pageEl.animate([{transform:'translateX(0)'},{transform:`translateX(${d*-14}px)`},{transform:'translateX(0)'}],{duration:200});return}
 CTX={rx:CTX.rx&&null};cur.pi=ni;const sg=(b.rtl?1:-1)*(S.prefs.swap?-1:1)*d;
 const rm=matchMedia('(prefers-reduced-motion: reduce)').matches;let oa=null;
 if(!rm){oa=pageEl.animate([{transform:`translateX(${fromSwipe||0}px)`,opacity:1},{transform:`translateX(${sg*46}px)`,opacity:0}],{duration:130,fill:'forwards'});await oa.finished.catch(()=>{})}
 await renderPage();if(oa)oa.cancel();if(!rm)pageEl.animate([{transform:`translateX(${-sg*46}px)`,opacity:0},{transform:'translateX(0)',opacity:1}],{duration:190,easing:'cubic-bezier(.2,.8,.2,1)'})}
function gotoPage(n){cur.pi=pidx(cur.b,n);CTX={rx:null};renderPage()}
/* Halis: iç bağlantılar ve dipnotlar */
pageEl.addEventListener('click',e=>{const a=e.target.closest('a[data-hz]');if(a){e.preventDefault();e.stopPropagation();openBook(cur.b,+a.dataset.hz);return}
 const sp=e.target.closest('sup.fn');if(sp){e.stopPropagation();const n=sp.dataset.n,li=pageEl.querySelector(`.fns li[data-n="${n}"]`);if(li)openSheet(`<div class="sh"><h3>Dipnot ${esc(n)}</h3><button class="ib" data-close>${ic('x')}</button></div><div class="sb"><p style="line-height:1.6;margin:0">${li.querySelector('.ft')?li.querySelector('.ft').innerHTML:esc(li.lastChild.textContent)}</p></div>`)}});

/* swipe */
{let sx=0,sy=0,dx=0,lock=null,t0=0,on=false;
 rS.addEventListener('touchstart',e=>{if(e.touches.length!==1||!S.prefs.swipe){on=false;return}on=true;sx=e.touches[0].clientX;sy=e.touches[0].clientY;dx=0;lock=null;t0=Date.now()},{passive:true});
 rS.addEventListener('touchmove',e=>{if(!on)return;const x=e.touches[0].clientX-sx,y=e.touches[0].clientY-sy;if(!lock&&(Math.abs(x)>12||Math.abs(y)>12))lock=Math.abs(x)>Math.abs(y)*1.5?'h':'v';if(lock==='h'){dx=x;pageEl.style.transform=`translateX(${x*.5}px)`;pageEl.style.opacity=1-Math.min(.5,Math.abs(x)/500)}},{passive:true});
 rS.addEventListener('touchend',()=>{if(!on)return;on=false;pageEl.style.transform='';pageEl.style.opacity='';if(lock!=='h')return;const fast=Math.abs(dx)/(Date.now()-t0)>.5;if(Math.abs(dx)>70||(fast&&Math.abs(dx)>35)){const nextDir=((dx<0)!==(cur.b.rtl))?1:-1;turn((S.prefs.swap?-1:1)*nextDir,dx*.5)}},{passive:true})}
addEventListener('keydown',e=>{if(view!=='reader'||e.target.matches('input,textarea'))return;if(e.key==='ArrowLeft')turn(cur.b.rtl?1:-1);if(e.key==='ArrowRight')turn(cur.b.rtl?-1:1)});
rS.addEventListener('click',e=>{if(e.target.closest('button'))return;const h=e.target.closest('.hl');if(h){hlSheet(h.dataset.h);return}const s=getSelection();if(s&&!s.isCollapsed)return;barsHidden=!barsHidden;$('#v-reader').classList.toggle('hide',barsHidden)});
$('#slider').addEventListener('input',e=>{const b=cur.b,i=+e.target.value;$('#pn').innerHTML=`${b.nums[i]}<small>/ ${b.nums[b.nums.length-1]}</small>`});
$('#slider').addEventListener('change',e=>{cur.pi=+e.target.value;CTX={rx:null};renderPage()});
$('#prv').onclick=()=>turn(cur.b.rtl?1:-1);$('#nxt').onclick=()=>turn(cur.b.rtl?-1:1);
$('#back').onclick=()=>{try{history.back()}catch(e){show('lib',false)}setTimeout(()=>{if(view==='reader')show(S.fromSearch?'search':'lib',false)},120)};
$('#pn').onclick=()=>openSheet(`<div class="sh"><h3>Sayfaya git</h3><button class="ib" data-close>${ic('x')}</button></div><div class="sb"><input class="fi" id="gp" type="number" inputmode="numeric" placeholder="Sayfa no (${cur.b.nums[0]}–${cur.b.nums[cur.b.nums.length-1]})"><button class="btn" id="gpb" style="width:100%">Git</button></div>`,{},()=>{const go=()=>{const n=+$('#gp').value;if(n){closeSheet();gotoPage(n)}};$('#gpb').onclick=go;$('#gp').onkeydown=e=>{if(e.key==='Enter')go()};setTimeout(()=>$('#gp').focus(),80)});
$('#pm').onclick=()=>stepMatch(1);$('#pm2').onclick=()=>stepMatch(-1);
$('#bmb').onclick=()=>{const b=cur.b,n=cur.n,i=S.marks.findIndex(m=>m.bk===b.id&&m.n===n);if(i>=0){S.marks.splice(i,1);toast('Yer imi kaldırıldı')}else{S.marks.push({id:Date.now(),bk:b.id,n,ts:Date.now()});toast('Yer imi eklendi')}save();updBars()};
$('#tocb').onclick=()=>tocSheet();
$('#aab').onclick=()=>settingsSheet(true);
$('#rsearch').onclick=()=>{SC=new Set([cur.b.id]);renderScope();show('search')};
let wl=null;async function wake(){try{if(S.prefs.wake&&navigator.wakeLock){wl=await navigator.wakeLock.request('screen')}else if(wl){wl.release();wl=null}}catch(e){}}
document.addEventListener('visibilitychange',()=>{if(!document.hidden&&view==='reader')wake()});
/* ---------- sheets ---------- */
function openSheet(html,o={},cb){const sh=$('#sheet');sh.innerHTML=html;sh.className='glass on'+(o.full?' full':'');$('#bd').className='on'+(o.clear?' clear':'');$$('[data-close]',sh).forEach(e=>e.onclick=closeSheet);if(cb)cb();try{history.pushState({v:'sheet'},'')}catch(e){}}
function closeSheet(){$('#sheet').className='glass';$('#bd').className='';}
$('#bd').onclick=closeSheet;
/* TOC */
function tocSheet(){const b=cur.b,t=b.toc;if(!t.length){toast('Bu kitapta içindekiler yok');return}
 let ci=-1;{let lo=0,hi=t.length-1;while(lo<=hi){const m=(lo+hi)>>1;if(t[m][2]<=cur.n){ci=m;lo=m+1}else hi=m-1}}
 const par=t.map(()=>-1),stk=[];t.forEach((e,i)=>{while(stk.length&&t[stk[stk.length-1]][0]>=e[0])stk.pop();par[i]=stk.length?stk[stk.length-1]:-1;stk.push(i)});
 const kids=t.map((e,i)=>i+1<t.length&&t[i+1][0]>e[0]);
 const open=new Set();for(let i=ci;i>=0;i=par[i])open.add(i);t.forEach((e,i)=>{if(e[0]===1&&!b.rtl)open.add(i)});
 openSheet(`<div class="sh"><h3>İçindekiler</h3><button class="ib" data-close>${ic('x')}</button></div><div class="tfw"><input class="fi" id="tf" placeholder="Başlıklarda ara…" ${b.rtl?'dir="rtl"':''}></div><div class="sb" style="padding-top:0"><div id="tl"></div></div>`,{full:true},()=>{
  const L=$('#tl');
  const row=(i,flat)=>{const e=t[i];return `<div class="tr l${flat?1:Math.min(e[0],5)}${i===ci?' cur':''}" data-i="${i}"><span class="cv ${open.has(i)?'o':''}" data-c="${i}">${!flat&&kids[i]?ic('fwd'):''}</span><button class="tt ${b.rtl?'ar':''}" style="text-align:start;flex:1" data-g="${e[2]}">${esc(e[1])}</button><span class="pp">${e[2]}</span></div>`};
  const draw=()=>{const q=normQ($('#tf').value);let h='';if(q){const f=[];for(let i=0;i<t.length&&f.length<250;i++)if((b.rtl?normAr:normTr)(t[i][1]).includes(q))f.push(i);h=f.map(i=>row(i,true)).join('')||'<div class="hint">Eşleşen başlık yok.</div>'}else{for(let i=0;i<t.length;i++){let ok=true;for(let p=par[i];p>=0;p=par[p])if(!open.has(p)){ok=false;break}if(ok)h+=row(i)}}L.innerHTML=h;
   $$('[data-g]',L).forEach(e=>e.onclick=()=>{closeSheet();gotoPage(+e.dataset.g)});
   $$('[data-c]',L).forEach(e=>e.onclick=ev=>{ev.stopPropagation();const i=+e.dataset.c;if(!kids[i])return;open.has(i)?open.delete(i):open.add(i);const st=L.scrollTop,sb=$('.sb',$('#sheet')).scrollTop;draw();$('.sb',$('#sheet')).scrollTop=sb})};
  draw();$('#tf').oninput=draw;const c=$('.cur',L);if(c)setTimeout(()=>c.scrollIntoView({block:'center'}),30)})}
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
 <button class="danger" id="rst">Tüm verileri sıfırla (yer imleri, notlar, ayarlar)</button></div>`,{clear:inReader},()=>{const sh=$('#sheet');
  $$('[data-th]',sh).forEach(e=>e.onclick=()=>{p.theme=e.dataset.th;$$('[data-th]',sh).forEach(x=>x.classList.toggle('on',x===e));applyPrefs()});
  $$('[data-r]',sh).forEach(e=>e.oninput=()=>{p[e.dataset.r]=+e.value;$('[data-v='+e.dataset.r+']',sh).textContent=({fsTr:v=>v+' px',fsAr:v=>v+' px',lh:v=>(+v).toFixed(2),wt:v=>v})[e.dataset.r](p[e.dataset.r]);applyPrefs()});
  $$('[data-s]',sh).forEach(e=>e.onclick=()=>{p[e.dataset.s]=e.dataset.val;$$(`[data-s=${e.dataset.s}]`,sh).forEach(x=>x.classList.toggle('on',x===e));applyPrefs()});
  $$('[data-t]',sh).forEach(e=>e.onclick=()=>{p[e.dataset.t]=!p[e.dataset.t];e.classList.toggle('on',p[e.dataset.t]);e.setAttribute('aria-checked',p[e.dataset.t]);applyPrefs();if(e.dataset.t==='wake')wake()});
  $('#rst').onclick=()=>{if(confirm('Yer imleri, vurgular, notlar ve ayarlar silinsin mi?')){S={prefs:{...DEF},pos:{},last:null,marks:[],hls:[]};save();applyPrefs();closeSheet();if(view==='lib')renderLib();if(view==='reader')renderPage()}}})}
/* ---------- selection / highlights ---------- */
const selbar=$('#selbar');let selT;
function selInfo(){const s=getSelection();if(!s||s.isCollapsed||!s.rangeCount)return null;const r=s.getRangeAt(0);if(!pageEl.contains(r.commonAncestorContainer))return null;const blk=n=>{n=n.nodeType===3?n.parentElement:n;return n.closest('[data-b]')};const a=blk(r.startContainer),z=blk(r.endContainer);return{r,a,z,text:s.toString()}}
function offs(el,node,off){const rg=document.createRange();rg.selectNodeContents(el);rg.setEnd(node,off);return rg.toString().length}
document.addEventListener('selectionchange',()=>{clearTimeout(selT);selT=setTimeout(()=>{if(view!=='reader'){selbar.classList.remove('on');return}const i=selInfo();if(!i||!i.text.trim()){selbar.classList.remove('on');return}const rc=i.r.getBoundingClientRect();selbar.innerHTML=`<button data-a="h1" aria-label="Sarı vurgu"><span class="dot d1"></span></button><button data-a="h2" aria-label="Yeşil vurgu"><span class="dot d2"></span></button><button data-a="h3" aria-label="Pembe vurgu"><span class="dot d3"></span></button><button data-a="note" aria-label="Not ekle">${ic('pen')}</button><button data-a="copy" aria-label="Kopyala">${ic('copy')}</button>`;selbar.classList.add('on');const w=selbar.offsetWidth;let top=rc.top-62;if(top<80)top=rc.bottom+14;top=Math.max(80,Math.min(innerHeight-150,top));selbar.style.top=top+'px';selbar.style.left=Math.max(8,Math.min(innerWidth-w-8,rc.left+rc.width/2-w/2))+'px'},200)});
selbar.addEventListener('mousedown',e=>e.preventDefault());selbar.addEventListener('touchstart',e=>e.preventDefault(),{passive:false});
selbar.addEventListener('click',e=>{const bt=e.target.closest('button');if(!bt)return;const a=bt.dataset.a,i=selInfo();if(!i)return;
 if(a==='copy'){copyText(i.text);return}
 if(i.a!==i.z||!i.a){toast('Vurgu için tek paragraf içinde seçim yapın');return}
 const el=i.a,s=offs(el,i.r.startContainer,i.r.startOffset),en=offs(el,i.r.endContainer,i.r.endOffset);if(en<=s)return;
 const h={id:'h'+Date.now(),bk:cur.b.id,n:cur.n,b:+el.dataset.b,s,e:en,c:a==='note'?1:+a[1],t:el.textContent.slice(s,en).slice(0,400),note:'',ts:Date.now()};S.hls.push(h);save();getSelection().removeAllRanges();selbar.classList.remove('on');const st=rS.scrollTop;renderPage().then(()=>{rS.scrollTop=st;if(a==='note')hlSheet(h.id)})});
function cite(){return cur.b.at?`— ${cur.b.title}, ${cur.b.at[cur.n-1]}`:`— ${cur.b.title}, s. ${cur.n}`}
async function copyText(t){t=t.trim();if(S.prefs.cite)t+='\n'+cite();try{await navigator.clipboard.writeText(t)}catch(e){const ta=document.createElement('textarea');ta.value=t;document.body.appendChild(ta);ta.select();document.execCommand('copy');ta.remove()}toast('Kopyalandı'+(S.prefs.cite?' (kaynakla)':''));selbar.classList.remove('on')}
document.addEventListener('copy',e=>{if(view!=='reader'||!S.prefs.cite)return;const i=selInfo();if(!i)return;e.clipboardData.setData('text/plain',i.text.trim()+'\n'+cite());e.preventDefault()});
function hlSheet(id){const h=S.hls.find(x=>x.id===id);if(!h)return;const b=BY[h.bk];
 openSheet(`<div class="sh"><h3>Vurgu</h3><button class="ib" data-close>${ic('x')}</button></div><div class="sb"><div class="pv"><div class="${b.rtl?'t2':'t1'}" style="max-height:120px;overflow:auto;font-size:${b.rtl?'22px':'15px'}">${esc(h.t)}</div></div><div class="chips" style="gap:12px">${[1,2,3].map(c=>`<button class="chip ${h.c===c?'on':''}" data-c="${c}"><span class="dot d${c}" style="margin:0 6px 0 0"></span>${['Sarı','Yeşil','Pembe'][c-1]}</button>`).join('')}</div><textarea class="fi" id="hn" placeholder="Not ekle…">${esc(h.note||'')}</textarea><div style="display:flex;gap:10px"><button class="btn2" id="hd" style="flex:1">Sil</button><button class="btn" id="hs" style="flex:2">Kaydet</button></div></div>`,{},()=>{let col=h.c;$$('[data-c]',$('#sheet')).forEach(e=>e.onclick=()=>{col=+e.dataset.c;$$('[data-c]',$('#sheet')).forEach(x=>x.classList.toggle('on',x===e))});
  $('#hs').onclick=()=>{h.c=col;h.note=$('#hn').value.trim();save();closeSheet();if(view==='reader'&&cur.b.id===h.bk)renderPage().then(()=>{});else renderMarks()};
  $('#hd').onclick=()=>{S.hls=S.hls.filter(x=>x.id!==id);save();closeSheet();if(view==='reader')renderPage();else renderMarks()}})}
/* ---------- marks view ---------- */
let mtab='bm';
function renderMarks(){const items=mtab==='bm'?S.marks.slice().sort((a,b)=>b.ts-a.ts):S.hls.slice().sort((a,b)=>b.ts-a.ts);
 let h=`<h1 class="t">İşaretler</h1><p class="sub">Yer imleri, vurgular ve notlar</p><div class="seg" style="margin-bottom:12px"><button data-mt="bm" class="${mtab==='bm'?'on':''}">Yer imleri (${S.marks.length})</button><button data-mt="hl" class="${mtab==='hl'?'on':''}">Vurgular (${S.hls.length})</button></div>`;
 if(!items.length)h+=`<p class="hint">${mtab==='bm'?'Okurken üstteki yer imi simgesine dokunarak sayfayı işaretleyebilirsin.':'Metni seçip çıkan çubuktan renkli vurgu ya da not ekleyebilirsin.'}</p>`;
 for(const m of items){const b=BY[m.bk];if(!b)continue;h+=`<div class="mi"><button class="tx" data-go="${m.bk}" data-p="${m.n}"><div class="mt">${m.c?`<span class="dot d${m.c}"></span>`:''}${esc(b.title)} · ${PG(b)} ${m.n}${secOf(b,m.n)?' · '+esc(secOf(b,m.n).slice(0,30)):''}</div>${m.t?`<div class="mb ${b.rtl?'ar':''}">${esc(m.t)}</div>`:''}${m.note?`<div class="nt">${esc(m.note)}</div>`:''}</button><button class="del" data-del="${m.id}" aria-label="Sil">${ic('trash')}</button></div>`}
 $('#marksc').innerHTML=h;$$('[data-mt]',$('#marksc')).forEach(e=>e.onclick=()=>{mtab=e.dataset.mt;renderMarks()});
 $$('[data-go]',$('#marksc')).forEach(e=>e.onclick=()=>openBook(BY[e.dataset.go],+e.dataset.p));
 $$('[data-del]',$('#marksc')).forEach(e=>e.onclick=()=>{const id=e.dataset.del;S.marks=S.marks.filter(m=>String(m.id)!==id);S.hls=S.hls.filter(m=>m.id!==id);save();renderMarks()})}
/* ---------- search ---------- */
let SC=new Set(BOOKS.map(b=>b.id)),mode='phrase';const IDX={};
function renderScope(){$('#scope').innerHTML=`<button class="chip ${SC.size===BOOKS.length?'on':''}" data-sc="*">Tümü</button>`+BOOKS.map(b=>`<button class="chip ${SC.has(b.id)&&SC.size<BOOKS.length?'on':''}" data-sc="${b.id}">${esc(b.title.replace('el-Mecmû‘ Şerhu’l-Mühezzeb','Mecmû‘'))}</button>`).join('');
 $$('[data-sc]',$('#scope')).forEach(e=>e.onclick=()=>{const k=e.dataset.sc;if(k==='*')SC=new Set(BOOKS.map(b=>b.id));else{if(SC.size===BOOKS.length)SC=new Set([k]);else{SC.has(k)?SC.delete(k):SC.add(k);if(!SC.size)SC=new Set(BOOKS.map(b=>b.id))}}renderScope();if($('#q').value.trim())runSearch()})}
async function buildIdx(b,cb){if(IDX[b.id])return IDX[b.id];const P=(async()=>{const nf=b.rtl?normAr:normTr,pages=[];const nc=Math.ceil(b.nums.length/b.ch);for(let ci=0;ci<nc;ci++){const arr=await raw(b,ci);for(const[n,bl]of arr)pages.push(b.ns&&b.ns.includes(n)?'':nf(bl.filter(x=>!SKIP.has(x[0])).map(x=>x[0]==='H'?h2t(x[1]):x[1]).join(' ')));cb&&cb((ci+1)/nc);await new Promise(r=>setTimeout(r))}return pages})();IDX[b.id]=P;return P}
$('#qform').onsubmit=e=>{e.preventDefault();runSearch();$('#q').blur()};
$$('[data-mode]').forEach(e=>e.onclick=()=>{mode=e.dataset.mode;$$('[data-mode]').forEach(x=>x.classList.toggle('on',x===e));if($('#q').value.trim())runSearch()});
let runId=0;
async function runSearch(){const id=++runId,q=$('#q').value.trim(),out=$('#sres');if(!q){out.innerHTML='';return}
 const nq=normQ(q);if(nq.length<2){out.innerHTML='<p class="hint">En az 2 harf yazın.</p>';return}
 const words=mode==='all'?[...new Set(nq.split(' ').filter(w=>w.length>0))]:[nq],rx=mkRx(words);
 const bks=BOOKS.filter(b=>SC.has(b.id));const prog=$('#sprog');const first=bks.some(b=>!IDX[b.id]);if(first){out.innerHTML='<p class="hint">Arama dizini ilk kez hazırlanıyor. Bu işlem bir defaya mahsus birkaç saniye sürebilir…</p>';prog.style.display='block'}
 const res=[];let done=0;
 for(const b of bks){const pages=await buildIdx(b,f=>{if(id===runId)$('i',prog).style.width=((done+f)/bks.length*100)+'%'});if(id!==runId)return;done++;
  const hits=[];let tot=0;for(let i=0;i<pages.length;i++){const t=pages[i];let c=0,p=-1;if(mode==='all'){let ok=true;for(const w of words){if(t.indexOf(w)<0){ok=false;break}}if(ok){c=1;p=0}}else{let k=t.indexOf(nq);while(k>=0&&c<30){c++;k=t.indexOf(nq,k+nq.length)}}if(c){hits.push([i,c]);tot+=c}}
  res.push({b,hits,tot})}
 prog.style.display='none';$('i',prog).style.width='0';if(id!==runId)return;
 const all=res.reduce((a,r)=>a+r.hits.length,0);
 let h=`<p class="hint" style="padding:4px 2px 0">“${esc(q)}” için ${all.toLocaleString('tr')} sayfada sonuç bulundu.</p>`;
 res.sort((x,y)=>(y.hits.length>0)-(x.hits.length>0));res.forEach((r,ri)=>{h+=`<section class="grp${r.hits.length?'':' empty'}" data-ri="${ri}"><div class="gh"><span>${esc(r.b.title)}</span><small>${r.hits.length.toLocaleString('tr')} ${r.b.unit||'sayfa'}${mode==='phrase'?' · '+r.tot.toLocaleString('tr')+(r.tot>=30*r.hits.length?'+':'')+' geçiş':''}</small></div><div class="gl"></div></section>`});
 out.innerHTML=h;
 res.forEach((r,ri)=>{const g=$(`[data-ri="${ri}"] .gl`,out);let shown=0;const more=()=>{const sl=r.hits.slice(shown,shown+20);shown+=sl.length;for(const[pi,c]of sl){const b=r.b,n=b.nums[pi];const el=document.createElement('button');el.className='ri';el.innerHTML=`<div class="rm">${PG(b)} ${n}${secOf(b,n)?' · '+esc(secOf(b,n).slice(0,36)):''}${c>1?' · '+c+' geçiş':''}</div><div class="rs ${b.rtl?'ar':''}">…</div>`;el.onclick=()=>openBook(b,n,{rx:mkRx(words)});g.appendChild(el);snippet(b,pi,rx,$('.rs',el))}
  const old=$('.more',g.parentElement);if(old)old.remove();if(shown<r.hits.length){const m=document.createElement('button');m.className='more';m.textContent=`Daha fazla göster (${(r.hits.length-shown).toLocaleString('tr')})`;m.onclick=more;g.parentElement.appendChild(m)}};
  if(r.hits.length)more()})}
async function snippet(b,pi,rx,el){try{const[n,bl]=await getPage(b,pi);for(const[ty,raw]of bl){if(SKIP.has(ty))continue;const t=ty==='H'?h2t(raw):plainOf(raw).t;rx.lastIndex=0;const m=rx.exec(t);if(m){const a=Math.max(0,m.index-(b.rtl?55:75)),z=Math.min(t.length,m.index+m[0].length+(b.rtl?70:90));let s=t.slice(a,z);const rr=[];const r2=new RegExp(rx.source,'giu');let k;while((k=r2.exec(s))&&rr.length<6){if(!k[0].length){r2.lastIndex++;continue}rr.push({s:k.index,e:k.index+k[0].length,c:'sm'})}el.innerHTML=(a>0?'…':'')+spans(s,rr)+(z<t.length?'…':'');return}}el.textContent=''}catch(e){el.textContent=''}}
/* ---------- init ---------- */
$$('#tabs button').forEach(b=>b.onclick=()=>{const v=b.dataset.v;if(v==='set'){settingsSheet(false);return}if(v==='search'){SC=new Set(BOOKS.map(x=>x.id));renderScope()}show(v)});
$('#ico-s').innerHTML=ic('search');$('#ico-bk').innerHTML=ic('book');$('#ico-n').innerHTML=ic('notes');$('#ico-sl').innerHTML=ic('sl');
$('#back').innerHTML=ic('back');$('#tocb').innerHTML=ic('list');$('#rsearch').innerHTML=ic('search');$('#aab').innerHTML='<span class="aa">aA</span>';$('#qgo').innerHTML=ic('search');
$('#pm').innerHTML=ic('down');$('#pm2').innerHTML=ic('up');
if(typeof DecompressionStream==='undefined')document.body.insertAdjacentHTML('afterbegin','<p style="padding:20px;position:relative;z-index:99">Bu tarayıcı sıkıştırılmış veriyi açamıyor. Lütfen güncel Chrome, Safari veya Edge kullanın.</p>');
applyPrefs();renderScope();show('lib',false);
window.__fk={S,BOOKS,openBook,show};
})();

