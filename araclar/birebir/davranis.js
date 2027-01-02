const { chromium } = require('playwright');
const veri=JSON.parse(require('fs').readFileSync(process.argv[2]+'/veri.json'));
const B='http://127.0.0.1:8765';
const ctxOpt={viewport:{width:393,height:851},deviceScaleFactor:1,isMobile:true,hasTouch:true,colorScheme:'light',reducedMotion:'reduce'};
const sonuc=[];const ok=(ad,v,ek='')=>{sonuc.push([ad,!!v,ek]);};
async function ac(br,bk,n,state={}){
 const ctx=await br.newContext(ctxOpt);const p=await ctx.newPage();
 await p.addInitScript(([veri,bk,n,state])=>{window.LOG=[];
  window.mehaz={postMessage(s){const m=JSON.parse(s);LOG.push(m);const r=o=>setTimeout(()=>window.mehaz.onmessage({data:JSON.stringify(o)}),1);
   if(m.t==='init')r({id:m.id,ok:true,meta:veri.meta,state:Object.assign({prefs:{},marks:[],hls:[],pos:{},last:null},state),open:{bk,n},sa:{top:24,bottom:16},features:{search:false}});
   else if(m.t==='page')r({id:m.id,ok:true,page:veri.pages[m.bk][m.pi]});
   /* Tercüme: kırık mana; window.TELEFON açıksa sayfa telefondaki modelden paragraf paragraf gelir. */
   else if(m.t==='tr'){const kir=t=>{const k=t.split(' '),l=[];for(let i=0;i<k.length;i+=2)l.push([k.slice(i,i+2).join(' '),'mana '+(i/2+1),null]);return l};
    if(m.yb!=null)setTimeout(()=>r({id:m.id,ok:true,tr:[[m.yb,'Telefonun manası '+m.yb]]}),60);else if(window.TELEFON&&!m.pick)r({id:m.id,ok:true,yerel:[]});else r({id:m.id,ok:true,tr:m.ps.map(x=>[x[0],kir(x[1])])})}}};
 },[veri,bk,n,state]);
 await p.goto(B+'/okuyucu/index.html');await p.waitForTimeout(900);return p;
}
const log=p=>p.evaluate(()=>LOG);
const nav=async p=>{await p.evaluate(()=>window.mehaz.onmessage({data:JSON.stringify({t:'navBack'})}));await p.waitForTimeout(350)};
async function swipe(p,dx){const y=500;await p.evaluate(([dx,y])=>{const el=document.querySelector('#rScroll');const T=(x)=>new Touch({identifier:1,target:el,clientX:x,clientY:y});
 el.dispatchEvent(new TouchEvent('touchstart',{touches:[T(200)],changedTouches:[T(200)],bubbles:true,cancelable:true}));
 for(let i=1;i<=6;i++)el.dispatchEvent(new TouchEvent('touchmove',{touches:[T(200+dx*i/6)],changedTouches:[T(200+dx*i/6)],bubbles:true,cancelable:true}));
 el.dispatchEvent(new TouchEvent('touchend',{touches:[],changedTouches:[T(200+dx)],bubbles:true,cancelable:true}))},[dx,y]);await p.waitForTimeout(600)}
const pn=p=>p.$eval('#pn',e=>e.textContent.trim());
(async()=>{
 const br=await chromium.launch();
 // Kapak (K28)
 let p=await ac(br,'ornektr',null);
 ok('Kayıtlı yeri olmayan kitap kapakla açılır',await p.$('#page.home .kapak'));
 ok('Kapakta "Baştan oku" ve İçindekiler',await p.$('#hBas')&&await p.$('.ktl'));
 await nav(p);ok('Kapakta ilk geri: "Çıkmak için tekrar geri"',(await p.$eval('#toast',e=>e.textContent)).includes('tekrar'));
 await nav(p);ok('Kapakta ikinci geri çıkar (back mesajı)',(await log(p)).some(m=>m.t==='back'));
 await p.context().close();
 // Sayfa davranışları
 p=await ac(br,'ornektr',1,{pos:{ornektr:1},last:'ornektr'});
 ok('Kaldığı yeri olan kitap sayfada açılır',!(await p.$('#page.home')) && (await pn(p)).startsWith('1'), await pn(p));
 await p.tap('#page p'); await p.waitForTimeout(300);
 ok('Boş yere dokununca çubuklar gizlenir',await p.$eval('#v-reader',e=>e.classList.contains('hide')));
 await p.tap('#page p'); await p.waitForTimeout(300);
 ok('Tekrar dokununca görünür',!(await p.$eval('#v-reader',e=>e.classList.contains('hide'))));
 await swipe(p,-120); ok('Sola kaydırma sonraki sayfa',(await pn(p)).startsWith('2'),await pn(p));
 await swipe(p,-20); ok('Kısa kaydırma (20px) sayfa çevirmez',(await pn(p)).startsWith('2'));
 await swipe(p,120); ok('Sağa kaydırma önceki sayfa',(await pn(p)).startsWith('1'));
 await p.tap('#nxt');await p.waitForTimeout(500);ok('Sonraki düğmesi',(await pn(p)).startsWith('2'));
 const kayit=(await log(p)).filter(m=>m.t==='save').pop();ok('Son okunan sayfa kaydedilir',kayit&&kayit.state.pos.ornektr===2,JSON.stringify(kayit&&kayit.state.pos));
 await nav(p);ok('Geri: önceki sayfa',(await pn(p)).startsWith('1'));
 await p.tap('#bmb');await p.waitForTimeout(400);ok('Yer imi eklenince bildirim',(await p.$eval('#toast',e=>e.textContent)).length>0,await p.$eval('#toast',e=>e.textContent));
 await p.tap('#bmb');await p.waitForTimeout(400);ok('Yer imi kaldırılınca bildirim',(await p.$eval('#toast',e=>e.textContent)).length>0,await p.$eval('#toast',e=>e.textContent));
 // Seçim çubuğu
 const sec=async()=>{await p.evaluate(()=>{const el=document.querySelector('#page p');const w=document.createTreeWalker(el,NodeFilter.SHOW_TEXT);const t=w.nextNode();const r=document.createRange();r.setStart(t,0);r.setEnd(t,10);getSelection().removeAllRanges();getSelection().addRange(r);document.dispatchEvent(new Event('selectionchange'))});await p.waitForTimeout(500)};
 await sec();ok('Seçim çubuğu: sarı, yeşil, pembe, not, başlık, kopyala, paylaş; Türkçe kitapta Mana yok',(await p.$$eval('#selbar button',b=>b.map(x=>x.dataset.a).join(',')))==='h1,h2,h3,note,toc,copy,share');
 await p.tap('#selbar [data-a="copy"]');await p.waitForTimeout(300);
 const kopya=(await log(p)).filter(m=>m.t==='copy').pop();ok('Kaynaklı kopya (— Kitap adı, s. N)',kopya&&/— Örnek Türkçe Kitap, s\. 1/.test(kopya.text),kopya&&JSON.stringify(kopya.text));
 await sec();await p.tap('#selbar [data-a="note"]');await p.waitForTimeout(500);
 ok('Not: sarı vurgu oluşturup not panelini açar',(await p.$('.hl.h1'))&&(await p.$eval('#sheet',e=>e.classList.contains('on')))&&(await p.$('#hn')));
 await p.tap('#bd');await p.waitForTimeout(400);ok('Panel dışına dokununca kapanır',!(await p.$eval('#sheet',e=>e.classList.contains('on'))));
 await p.tap('.hl');await p.waitForTimeout(400);await p.tap('#selbar [data-v=not]');await p.waitForTimeout(400);ok('Vurguya dokununca: alıntı, renk, not, Sil, Kaydet',(await p.$('#sheet .pv'))&&(await p.$$('#sheet [data-c]')).length===3&&(await p.$('#hn'))&&(await p.$('#hd'))&&(await p.$('#hs')));
 await p.tap('#sheet [data-close]');await p.waitForTimeout(400);ok('Panel ✕ ile kapanır',!(await p.$eval('#sheet',e=>e.classList.contains('on'))));
 await sec();await p.tap('#nxt');await p.waitForTimeout(500);ok('Sayfa değişince seçim çubuğu kapanır (M8)',!(await p.$eval('#selbar',e=>e.classList.contains('on'))));
 // Vurguyu geri alma (K108): bir yer tek vurgu taşır, Sil her yerde o yerin boyasını kaldırır, not kaybolmaz.
 {const v=await ac(br,'ornektr',1,{pos:{ornektr:1},last:'ornektr'}),blok=await v.$eval('#page p',e=>+e.dataset.b);
  const hls=()=>v.evaluate(()=>LOG.filter(m=>m.t==='save').pop().state.hls.map(h=>[h.s,h.e,h.c,h.note].join()).join(' | '));
  const sc=async(a,z)=>{await v.evaluate(([a,z])=>{const w=document.createTreeWalker(document.querySelector('#page p'),NodeFilter.SHOW_TEXT),r=document.createRange();let c=0,b=0;for(let n;n=w.nextNode();c+=n.data.length){if(!b&&c+n.data.length>a){r.setStart(n,a-c);b=1}if(c+n.data.length>=z){r.setEnd(n,z-c);break}}getSelection().removeAllRanges();getSelection().addRange(r);document.dispatchEvent(new Event('selectionchange'))},[a,z]);await v.waitForTimeout(350)};
  const bas=async x=>{await v.tap(x);await v.waitForTimeout(400)},renk=async(a,z,r)=>{await sc(a,z);await bas(`#selbar [data-a=${r}]`)};
  await renk(0,10,'h1');await renk(0,10,'h1');await renk(0,20,'h1');ok('Aynı renk üst üste yığılmaz, birleşir',await hls()==='0,20,1,',await hls());
  await renk(5,9,'h3');ok('Başka renk eskisini keser',await hls()==='0,5,1, | 9,20,1, | 5,9,3,',await hls());
  await sc(0,20);await bas('#selbar [data-a=sil]');ok('Boyalı yer seçilince çöp kutusu hepsini kaldırır',await hls()===''&&!(await v.$('#page .hl')),await hls());
  await renk(0,20,'h2');await bas('.hl');await bas('#selbar [data-v=not]');await v.fill('#hn','notum');await bas('#hs');await renk(0,20,'h3');ok('Yeniden boyanınca not kalır',await hls()==='0,20,3,notum',await hls());
  await bas('.hl');await bas('#selbar [data-v=not]');await bas('#hd');ok('Penceredeki Sil vurguyu kaldırır',await hls()===''&&!(await v.$('#page .hl')),await hls());
  await v.context().close();
  const y=await ac(br,'ornektr',1,{pos:{ornektr:1},last:'ornektr',hls:[[1,''],[1,''],[3,'']].map(([c,note],i)=>({id:'eski'+i,bk:'ornektr',n:1,b:blok,s:0,e:10,c,t:'x',note,ts:i}))});
  await y.tap('.hl');await y.waitForTimeout(350);await y.tap('#selbar [data-v=sil]');await y.waitForTimeout(350);ok('Eskiden üst üste binmiş vurgular tek Sil ile kalkar',!(await y.$('#page .hl')));
  await y.context().close()}
 // İçindekiler
 await p.tap('#tocb');await p.waitForTimeout(400);ok('İçindekiler: bulunulan başlık vurgulu',await p.$('#sheet .on, #sheet .cur'));
 await nav(p);ok('Geri: açık paneli kapatır',!(await p.$eval('#sheet',e=>e.classList.contains('on'))));
 await p.tap('#tocb');await p.waitForTimeout(400);await p.click('#sheet [data-g="3"]');await p.waitForTimeout(500);ok('İçindekiler\'den atla',(await pn(p)).startsWith('3'));
 await nav(p);ok('İçindekiler\'den atlandıysa geri kapağa döner',await p.$('#page.home'));
 // aA
 await p.tap('#hBas');await p.waitForTimeout(400);
 await p.tap('#aab');await p.waitForTimeout(400);await p.click('[data-th="night"], [data-theme="night"], button[data-v="night"]').catch(()=>{});
 await p.waitForTimeout(300);const tema=(await log(p)).filter(m=>m.t==='theme').pop();ok('Gece teması sistem çubuklarına bildirilir (M13)',tema&&tema.dark===true,JSON.stringify(tema));
 await p.click('#dflt');await p.waitForTimeout(300);ok('Varsayılanlara döndür (K30)',(await p.evaluate(()=>document.documentElement.dataset.theme||''))!=='night');
 await p.click('#rst');await p.waitForTimeout(200);ok('Sıfırla uygulama onayına gider (M6)',(await log(p)).some(m=>m.t==='confirmReset'));
 await p.context().close();
 // Zengin ve Arapça
 p=await ac(br,'ornekzengin',1);
 const fn=await p.$('#page sup.fn');if(fn){await fn.tap();await p.waitForTimeout(400)}
 ok('Dipnot numarasına dokununca dipnot paneli',fn&&await p.$eval('#sheet',e=>e.classList.contains('on')));
 if(fn){await p.tap('#bd');await p.waitForTimeout(300)}
 const hz=await p.$('#page a[data-hz]');if(hz){await hz.tap();await p.waitForTimeout(500)}
 ok('"İlgili yazılar" bağlantısı o yazıyı açar',hz&&(await pn(p)).startsWith('2'),hz?await pn(p):'bağlantı yok');
 await p.context().close();
 p=await ac(br,'ornekar',1);
 ok('Arapça kitapta alt çubuk sağdan sola',await p.$eval('#rBot',e=>getComputedStyle(e).direction==='rtl'||getComputedStyle(e).flexDirection.includes('reverse')),await p.$eval('#rBot',e=>getComputedStyle(e).direction+'/'+getComputedStyle(e).flexDirection));
 // Mana (K103): seçilen yerin kırık manası
 const govde=()=>p.$eval('#page',e=>e.textContent);const asil=await govde();
 const secAr=(a,z)=>p.evaluate(async([a,z])=>{const el=[...document.querySelectorAll('#page [data-b]')].find(e=>/[\u0621-\u064A]/.test(e.textContent)&&e.textContent.trim().split(/\s+/).length>7);const C=[],w=document.createTreeWalker(el,NodeFilter.SHOW_TEXT);for(let t;t=w.nextNode();)if(!t.parentElement.closest("sup"))for(let i=0;i<t.data.length;i++)if(/\S/.test(t.data[i]))C.push([t,i]);const r=document.createRange();r.setStart(C[a][0],C[a][1]);r.setEnd(C[z][0],C[z][1]+1);getSelection().removeAllRanges();getSelection().addRange(r);document.dispatchEvent(new Event('selectionchange'));await new Promise(x=>setTimeout(x,400))},[a,z]);
 await secAr(6,16);ok('Arapça seçimde Mana düğmesi',await p.$('#selbar [data-a="mana"]'));
 await p.tap('#selbar [data-a="mana"]');await p.waitForTimeout(500);
 const ist=(await log(p)).filter(m=>m.t==='tr').pop();
 ok('Yalnız seçilen yer, tam kelimelerle istenir',ist&&ist.pick===true&&ist.ps.length===1&&asil.replace(/\s+/g,' ').includes(ist.ps[0][1])&&ist.ctx.includes(ist.ps[0][1])&&ist.ctx.length>ist.ps[0][1].length,JSON.stringify(ist));
 const kr=()=>p.$$eval('.kr',l=>l.map(e=>e.textContent).join(' '));
 ok('Mana seçilen yerin altında',(await kr()).replace(/\s/g,'')===ist.ps[0][1].replace(/\s/g,''),await kr());
 ok('Kitabın yazısı değişmez',(await govde())===asil);
 await p.screenshot({path:process.argv[2]+'/out/mana.png'});
 await p.tap('#prv');await p.waitForTimeout(500);await p.tap('#nxt');await p.waitForTimeout(500);ok('Sayfaya dönünce mana durur',(await p.$$('.kr')).length>0);
 await secAr(6,16);await p.tap('#selbar [data-a="mana"]');await p.waitForTimeout(400);ok('Aynı yerde Mana kaldırır',!(await p.$('.kr')));
 // Telefondaki model (K103)
 await p.evaluate(()=>{window.TELEFON=true});await p.tap('#trk');await p.waitForTimeout(1500);
 const say=(await log(p)).filter(m=>m.t==='tr'&&!m.pick&&m.yb==null)[0].ps.length;
 ok('Telefondaki model: her paragrafın altında',(await p.$$('.trm.tam')).length===say,(await p.$$('.trm.tam')).length+'/'+say);
 ok('Telefondaki model bitince yazar',(await p.$eval('.trm.ust',e=>e.textContent))==='Telefondaki model çevirdi');
 await p.screenshot({path:process.argv[2]+'/out/telefon.png'});
 await p.tap('#trk');await p.waitForTimeout(300);ok('Tercüme kapanınca temizlenir',!(await p.$('.trm'))&&(await govde())===asil);
 await p.context().close();
 for(const [a,v,e] of sonuc)console.log((v?'✔':'✘')+' '+a+(e&&!v?'  ['+e+']':''));
 await br.close();
})();
