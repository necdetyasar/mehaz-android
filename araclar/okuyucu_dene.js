// Okuyucuyu masaüstü Chromium'da köprü taklidiyle dener (Playwright). Kullanım: node araclar/okuyucu_dene.js <depo kökü> <çıktı klasörü>; BK=ornekar ile Arapça kitap.
const { chromium } = require('playwright');
const fs = require('fs'), path = require('path'), zlib = require('zlib');
const R = process.argv[2], OUT = process.argv[3];
const html = fs.readFileSync(path.join(R, 'app/src/main/assets/okuyucu-ornek/ornek-kutuphane.html'), 'utf8');
const meta = html.match(/id="meta">([\s\S]*?)<\/script>/)[1].trim();
const M = JSON.parse(meta); const parts = {};
for (const m of html.matchAll(/id="d-([^"]+?)-(\d+)">([\s\S]*?)<\/script>/g)) parts[m[1] + '-' + m[2]] = m[3];
const page = (bk, pi) => { const b = M.find(x => x.id === bk); const ci = Math.floor(pi / b.ch); const arr = JSON.parse(zlib.inflateSync(Buffer.from(parts[bk + '-' + ci], 'base64')).toString()); return JSON.stringify(arr[pi - ci * b.ch]); };
const fonts = { 'GSF.ttf': 'google_sans_flex.ttf', 'AmiriQ.ttf': 'amiri_quran.ttf', 'AmiriR.ttf': 'amiri_regular.ttf' };
const CSP = "default-src 'none'; script-src 'self'; style-src 'self' 'unsafe-inline'; font-src 'self'; img-src data:; connect-src 'none'";
(async () => {
  const br = await chromium.launch(); const ctx = await br.newContext({ viewport: { width: 393, height: 851 }, hasTouch: true, isMobile: true, deviceScaleFactor: 1 });
  const p = await ctx.newPage(); const log = []; let state = null; const sent = [];
  p.on('console', m => log.push('console ' + m.type() + ': ' + m.text())); p.on('pageerror', e => log.push('PAGEERROR ' + e.message));
  await ctx.route('**/*', r => {
    const u = new URL(r.request().url());
    if (u.origin !== 'https://appassets.androidplatform.net') { log.push('ENGEL ' + u); return r.fulfill({ status: 404, body: '' }); }
    if (u.pathname.startsWith('/okuyucu/')) { const f = u.pathname.slice(9); const t = { 'index.html': 'text/html', 'reader.css': 'text/css', 'reader.js': 'text/javascript' }[f]; if (!t) return r.fulfill({ status: 404, body: '' });
      return r.fulfill({ status: 200, contentType: t, headers: f === 'index.html' ? { 'Content-Security-Policy': CSP } : {}, body: fs.readFileSync(path.join(R, 'app/src/main/assets/okuyucu', f)) }); }
    if (u.pathname.startsWith('/yazi/')) { const f = fonts[u.pathname.slice(6)]; if (!f) return r.fulfill({ status: 404, body: '' }); return r.fulfill({ status: 200, contentType: 'font/ttf', body: fs.readFileSync(path.join(R, 'core/designsystem/src/main/res/font', f)) }); }
    return r.fulfill({ status: 404, body: '' });
  });
  const BK = process.env.BK || 'ornektr';
  await p.exposeFunction('__kopru', raw => {
    const m = JSON.parse(raw); sent.push(m.t); let rep = null;
    if (m.t === 'init') rep = `{"id":${m.id},"ok":true,"meta":${meta},"state":${state ? JSON.stringify(state) : 'null'},"open":{"bk":"${BK}","n":null},"sa":{"top":24,"bottom":16},"features":{"search":false}}`;
    else if (m.t === 'page') rep = `{"id":${m.id},"ok":true,"page":${page(m.bk, m.pi)}}`;
    else if (m.t === 'save') state = m.state;
    else log.push('mesaj ' + raw.slice(0, 120));
    return rep;
  });
  await p.addInitScript(() => { window.mehaz = { onmessage: null, postMessage(s) { window.__kopru(s).then(r => { if (r && window.mehaz.onmessage) window.mehaz.onmessage({ data: r }) }) } }; window.__app = s => window.mehaz.onmessage({ data: s }); });
  await p.goto('https://appassets.androidplatform.net/okuyucu/index.html'); await p.waitForTimeout(800);
  await p.screenshot({ path: OUT + '/1_acilis.png' });
  log.push('baslik: ' + await p.textContent('#rTitle') + ' | sayfa: ' + await p.textContent('#pn') + ' | ara düğmesi: ' + await p.$eval('#rsearch', e => getComputedStyle(e).display));
  await p.click('#nxt'); await p.waitForTimeout(600); log.push('ileri sonrası: ' + await p.textContent('#pn'));
  await p.click('#aab'); await p.waitForTimeout(400); await p.screenshot({ path: OUT + '/2_ayarlar.png' });
  await p.click('[data-th=sepia]'); await p.waitForTimeout(400);
  await p.evaluate(() => window.__app('{"t":"closeSheet"}')); await p.waitForTimeout(300);
  log.push('panel açık mı: ' + await p.$eval('#sheet', e => e.classList.contains('on')));
  await p.click('#tocb'); await p.waitForTimeout(400); await p.screenshot({ path: OUT + '/3_icindekiler.png' });
  await p.evaluate(() => window.__app('{"t":"closeSheet"}'));
  // seçim + seçim çubuğu (dokunmatik)
  await p.evaluate(() => { const t = document.querySelector('#page p').firstChild; const r = document.createRange(); r.setStart(t, 0); r.setEnd(t, Math.min(12, t.length)); const s = getSelection(); s.removeAllRanges(); s.addRange(r); });
  await p.waitForTimeout(500); log.push('seçim çubuğu: ' + await p.$eval('#selbar', e => e.classList.contains('on')));
  const bb = await p.$eval('#selbar button[data-a=h2]', e => { const r = e.getBoundingClientRect(); return { x: r.x + r.width / 2, y: r.y + r.height / 2 } });
  await p.touchscreen.tap(bb.x, bb.y); await p.waitForTimeout(600);
  log.push('vurgu sayısı (dokunmayla): ' + await p.$$eval('#page .hl', e => e.length));
  await p.screenshot({ path: OUT + '/4_vurgu.png' });
  await p.click('#bmb'); await p.waitForTimeout(400);
  await p.click('#back'); await p.waitForTimeout(400);
  log.push('gönderilenler: ' + sent.join(','));
  log.push('kayıtlı durum: ' + JSON.stringify(state));
  fs.writeFileSync(OUT + '/log.txt', log.join('\n')); console.log(log.join('\n')); await br.close();
})().catch(e => { console.error(e); process.exit(1) });
