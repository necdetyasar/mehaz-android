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
   else if(m.t==='page')r({id:m.id,ok:true,page:veri.pages[m.bk][m.pi]});}};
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
 await sec();ok('Seçim çubuğu: sarı, yeşil, pembe, not, kopyala',(await p.$$eval('#selbar button',b=>b.map(x=>x.dataset.a).join(',')))==='h1,h2,h3,note,copy');
 await p.tap('#selbar [data-a="copy"]');await p.waitForTimeout(300);
 const kopya=(await log(p)).filter(m=>m.t==='copy').pop();ok('Kaynaklı kopya (— Kitap adı, s. N)',kopya&&/— Örnek Türkçe Kitap, s\. 1/.test(kopya.text),kopya&&JSON.stringify(kopya.text));
 await sec();await p.tap('#selbar [data-a="note"]');await p.waitForTimeout(500);
 ok('Not: sarı vurgu oluşturup not panelini açar',(await p.$('.hl.h1'))&&(await p.$eval('#sheet',e=>e.classList.contains('on')))&&(await p.$('#hn')));
 await p.tap('#bd');await p.waitForTimeout(400);ok('Panel dışına dokununca kapanır',!(await p.$eval('#sheet',e=>e.classList.contains('on'))));
 await p.tap('.hl');await p.waitForTimeout(400);ok('Vurguya dokununca: alıntı, renk, not, Sil, Kaydet',(await p.$('#sheet .pv'))&&(await p.$$('#sheet [data-c]')).length===3&&(await p.$('#hn'))&&(await p.$('#hd'))&&(await p.$('#hs')));
 await p.tap('#sheet [data-close]');await p.waitForTimeout(400);ok('Panel ✕ ile kapanır',!(await p.$eval('#sheet',e=>e.classList.contains('on'))));
 await sec();await p.tap('#nxt');await p.waitForTimeout(500);ok('Sayfa değişince seçim çubuğu kapanır (M8)',!(await p.$eval('#selbar',e=>e.classList.contains('on'))));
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
 await p.context().close();
 for(const [a,v,e] of sonuc)console.log((v?'✔':'✘')+' '+a+(e&&!v?'  ['+e+']':''));
 await br.close();
})();
