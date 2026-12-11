const { chromium } = require('playwright');
const D=process.argv[2];
const B='http://127.0.0.1:8765';
const ctxOpt={viewport:{width:393,height:851},deviceScaleFactor:1,isMobile:true,hasTouch:true,colorScheme:'light',reducedMotion:'reduce'};
const SCENES=[
 ['01_okuyucu_turkce','ornektr',{} ,null],
 ['02_ayarlar_ust','ornektr',{},'aa'],
 ['03_ayarlar_alt','ornektr',{},'aaAlt'],
 ['04_icindekiler','ornektr',{},'toc'],
 ['05_secim_cubugu','ornektr',{},'sel'],
 ['06_arapca','ornekar',{},null],
 ['07_zengin','ornekzengin',{},null],
 ['08_tema_night','ornektr',{theme:'night'},null],
 ['08_tema_oled','ornektr',{theme:'oled'},null],
 ['08_tema_sepia','ornektr',{theme:'sepia'},null],
];
async function act(p,a){
 if(a==='aa'||a==='aaAlt'){await p.click('#aab');await p.waitForTimeout(500);
   if(a==='aaAlt'){await p.evaluate(()=>{const s=document.querySelector('#sheet .sb');s.scrollTop=s.scrollHeight});await p.waitForTimeout(300)}}
 if(a==='toc'){await p.click('#tocb');await p.waitForTimeout(500)}
 if(a==='sel'){await p.evaluate(()=>{const el=document.querySelector('#page p');const w=document.createTreeWalker(el,NodeFilter.SHOW_TEXT);const t=w.nextNode();const r=document.createRange();r.setStart(t,0);r.setEnd(t,20);const s=getSelection();s.removeAllRanges();s.addRange(r);document.dispatchEvent(new Event('selectionchange'))});await p.waitForTimeout(600)}
}
(async()=>{
 const br=await chromium.launch();
 // 1) referans: sayfaları çıkar
 let ctx=await br.newContext(ctxOpt);let p=await ctx.newPage();
 await p.goto(B+'/ref/demo.html');await p.waitForTimeout(800);
 const veri=await p.evaluate(async()=>{const meta=JSON.parse(document.getElementById('meta').textContent);const pages={};
   for(const b of meta){pages[b.id]=[];const nc=Math.ceil(b.nums.length/b.ch);for(let ci=0;ci<nc;ci++){const e=document.getElementById('d-'+b.id+'-'+ci);const bin=atob(e.textContent),u=new Uint8Array(bin.length);for(let i=0;i<bin.length;i++)u[i]=bin.charCodeAt(i);
   const t=await new Response(new Blob([u]).stream().pipeThrough(new DecompressionStream('deflate'))).text();pages[b.id].push(...JSON.parse(t))}}return {meta,pages}});
 await ctx.close();
 require('fs').writeFileSync(D+'/veri.json',JSON.stringify(veri));
 for(const [ad,bk,prefs,a] of SCENES){
  // referans
  ctx=await br.newContext(ctxOpt);p=await ctx.newPage();
  await p.addInitScript(([prefs])=>{localStorage.setItem('fk.v1',JSON.stringify({prefs}))},[prefs]);
  await p.goto(B+'/ref/demo.html');await p.waitForTimeout(600);
  await p.evaluate(bk=>{const f=window.__fk;f.openBook(f.BOOKS.find(b=>b.id===bk),1)},bk);
  await p.waitForTimeout(700);await act(p,a);
  await p.screenshot({path:`${D}/out/${ad}_ref.png`});await ctx.close();
  // Me'haz
  ctx=await br.newContext(ctxOpt);p=await ctx.newPage();
  const hatalar=[];p.on('pageerror',e=>hatalar.push(e.message));
  await p.addInitScript(([veri,bk,prefs])=>{
   window.mehaz={postMessage(s){const m=JSON.parse(s);const r=o=>setTimeout(()=>window.mehaz.onmessage({data:JSON.stringify(o)}),1);
    if(m.t==='init')r({id:m.id,ok:true,meta:veri.meta,state:{prefs,marks:[],hls:[],pos:{},last:null},open:{bk,n:1},sa:{top:0,bottom:0},features:{search:true}});
    else if(m.t==='page')r({id:m.id,ok:true,page:veri.pages[m.bk][m.pi]});}};
  },[veri,bk,prefs]);
  await p.goto(B+'/okuyucu/index.html');await p.waitForTimeout(1200);await act(p,a);
  await p.screenshot({path:`${D}/out/${ad}_mehaz.png`});await ctx.close();
  if(hatalar.length)console.log(ad,'HATA',hatalar);
 }
 await br.close();
})();
