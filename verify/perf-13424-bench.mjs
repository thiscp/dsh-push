// perf-13424-bench.mjs
// Headless Edge CDP benchmark for dsh-push injected JS (baseline 1.34.23 / 183).
// Read-only wrt repo code; writes measurement JSON (+ optional CPU profile).
// Usage: node perf-13424-bench.mjs <token> [--jsdir dir] [--out file] [--idle-ms 20000] [--label baseline] [--activity 1]
import { spawn, execFileSync } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';
import os from 'node:os';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const argv = process.argv.slice(2);
function arg(name, def){ const i = argv.indexOf('--' + name); return i >= 0 && i + 1 < argv.length ? argv[i + 1] : def; }
const token = argv[0];
if (!token || token.indexOf('--') === 0) { console.error('usage: node perf-13424-bench.mjs <token> [--jsdir dir] [--out file] [--idle-ms 20000] [--label baseline] [--activity 1]'); process.exit(2); }
const idleMs = Number(arg('idle-ms', '20000'));
const label = arg('label', 'baseline');
const outPath = arg('out', path.join(__dirname, 'perf-13424-' + label + '.json'));
const doActivity = arg('activity', '1') !== '0';
const jsdir = arg('jsdir', __dirname);
const EDGE = process.env.PERF_EDGE || 'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe';
const PORT = Number(process.env.PERF_CDP_PORT || 9344);
const profileDir = path.join(os.tmpdir(), 'dsh-perf-13424-edge-profile');
fs.mkdirSync(profileDir, { recursive: true });
const sleep = (ms) => new Promise(r => setTimeout(r, ms));

let js2Path = path.join(jsdir, 'inject.2.js');
let js5Path = path.join(jsdir, 'inject.5.js');
if (!fs.existsSync(js2Path) || !fs.existsSync(js5Path)) {
  const extractPath = [path.join(__dirname, 'extract-injected-js.mjs'), path.join(__dirname, '..', 'extract-injected-js.mjs')].find(function(p){ return fs.existsSync(p); });
  if (!extractPath) throw new Error('extract-injected-js.mjs not found (pass --jsdir)');
  const tmpPrefix = path.join(os.tmpdir(), 'dsh-perf-13424-inject-' + process.pid);
  execFileSync(process.execPath, [extractPath, '--all', tmpPrefix], { cwd: path.dirname(extractPath), stdio: 'inherit' });
  js2Path = tmpPrefix + '.2.js'; js5Path = tmpPrefix + '.5.js';
}
const shimPath = fs.existsSync(path.join(__dirname, 'perf-13424-shim.js')) ? path.join(__dirname, 'perf-13424-shim.js') : path.join(__dirname, 'perf-shim.js');
const shimSrc = fs.readFileSync(shimPath, 'utf8');
const js2 = fs.readFileSync(js2Path, 'utf8');
const js5 = fs.readFileSync(js5Path, 'utf8');

// ---- page-side functions (stringified and evaluated in the page) ----
function pageState(){
  const q = (s) => document.querySelectorAll(s).length;
  const all = document.querySelectorAll('*');
  const root = document.querySelector("[class*='_sidebarCol'] > * > [class*='_root']");
  const sbEl = window.__bwSbEl || null;
  const ce = document.querySelector('[contenteditable=true]');
  const sc = window.__bwScroller || null;
  const bgEl = window.__bwBgEl || null;
  const frame = document.querySelector("[class*='_frame']");
  let glass1 = 0, inlineBg = 0, dshOv = 0;
  for (let i = 0; i < all.length; i++) { const e = all[i]; if (e.__dshGlass === 1) glass1++; if (e.style && e.style.backgroundColor) inlineBg++; if (e.classList && e.classList.contains('dshOv')) dshOv++; }
  return {
    title: document.title,
    href: location.href.replace(/token=[^&#]+/, 'token=<redacted>'),
    ready: document.readyState, visibility: document.visibilityState,
    vw: innerWidth, vh: innerHeight, dpr: devicePixelRatio,
    nodes: all.length,
    sidebarCol: q("[class*='_sidebarCol']"), rightbarCol: q("[class*='_rightbarCol']"), frame: q("[class*='_frame']"), centerCol: q("[class*='_centerCol']"),
    convSess: q('[data-conversation-session]'),
    convSessVal: (document.querySelector('[data-conversation-session]') || { getAttribute: function(){ return null; } }).getAttribute('data-conversation-session'),
    contenteditable: q('[contenteditable=true]'),
    ceMaxHeight: ce ? ce.style.maxHeight : null, ceOverflowY: ce ? ce.style.overflowY : null,
    applyType: typeof window.__dshApply, abpGen: window.__abpGen || 0, qaCb: (window.__qaCb || []).length,
    bwDbg: window.__bwDbg || null,
    bwBgEl: bgEl ? String(bgEl.className).slice(0, 60) + '@' + Math.round(bgEl.getBoundingClientRect().width) : null,
    bwSbEl: sbEl ? String(sbEl.className).slice(0, 80) + '@' + Math.round(sbEl.getBoundingClientRect().width) : null,
    bwW: window.__bwW ? 1 : 0, bwNarrow: window.__bwNarrow || 0,
    bwScroller: sc ? String(sc.className).slice(0, 60) + '@' + sc.clientHeight + '/' + sc.scrollHeight : null,
    root: root ? { cls: String(root.className).slice(0, 80), w: Math.round(root.getBoundingClientRect().width), bg: getComputedStyle(root).backgroundColor } : null,
    bodyBg: getComputedStyle(document.body).backgroundColor, htmlBg: getComputedStyle(document.documentElement).backgroundColor,
    veil: !!document.getElementById('dsh-theme-veil'), diag: !!document.getElementById('dsh-diag'), diagOn: (typeof dshDiagOn !== 'undefined') ? !!dshDiagOn : null,
    dshOv: dshOv, glass1: glass1, inlineBg: inlineBg,
    whyBg15: Array.from(all).filter(function(e){ return e.__dshWhy === 'bg15'; }).length,
    whyBg45: Array.from(all).filter(function(e){ return e.__dshWhy === 'bg45'; }).length,
    whyOv: Array.from(all).filter(function(e){ return e.__dshWhy === 'ov'; }).length,
    cbmDonePred: Array.from(document.querySelectorAll('[style]')).some(function(e){ var v = e.style.getPropertyValue('background-color') || ''; return v.indexOf(',0.15)') >= 0; }),
    inline015: Array.from(document.querySelectorAll('[style]')).filter(function(e){ var v = e.style.getPropertyValue('background-color') || ''; return v.indexOf(',0.15)') >= 0; }).length,
    inline020: Array.from(document.querySelectorAll('[style]')).filter(function(e){ var v = e.style.getPropertyValue('background-color') || ''; return v.indexOf(',0.2)') >= 0; }).length,
    bg15Style: (function(){ var e = Array.from(all).find(function(x){ return x.__dshWhy === 'bg15'; }); return e ? e.style.getPropertyValue('background-color') : null; })(),
    inlineBgSamples: Array.from(document.querySelectorAll('[style]')).map(function(e){ return e.style.getPropertyValue('background-color'); }).filter(Boolean).slice(0, 8),
    qaCbDetail: (window.__qaCb || []).map(function(r){ return { cls: String(r.cls || '').slice(0, 32), innerBig: r.innerBig, cbOk: r.cbOk, isCode: r.isCode, isCB: r.isCB }; }),
    fab: !!document.getElementById('bw-whale-fab'),
    frameAttrs: frame ? Array.from(frame.attributes).filter(function(a){ return a.name.indexOf('data-') === 0; }).map(function(a){ return a.name + '=' + a.value; }).join(',') : null,
    bwNative: typeof window.bwNative
  };
}
function pageDirectApply(){
  const P = window.__perf;
  P.direct = { api: {}, qsaSel: {} };
  const t0 = performance.now();
  P.cur = P.direct;
  try { window.__dshApply(); } finally { P.cur = null; }
  const dt = performance.now() - t0;
  return { dt: dt, api: P.direct.api, qsaSel: P.direct.qsaSel, gen: window.__abpGen || 0 };
}
async function pageScrollSteps(steps, gapMs){
  const sc = window.__benchScroller;
  if (!sc) return { error: 'no scroller' };
  for (let i = 0; i < steps.length; i++) {
    sc.scrollTop = steps[i];
    await new Promise(function(r){ setTimeout(r, gapMs); });
  }
  return { st: sc.scrollTop, barLog: window.__perf.native.barShow.slice(-4), scrollingUntil: window.__dshScrolling || 0 };
}
function pageFindScroller(){
  const sc = Array.from(document.querySelectorAll('*')).filter(function(e){ return e.clientHeight >= 400 && e.scrollHeight > e.clientHeight + 50; }).sort(function(a, b){ return b.clientHeight - a.clientHeight; })[0] || null;
  window.__benchScroller = sc;
  return { found: !!sc, cls: sc ? String(sc.className).slice(0, 60) : null, ch: sc ? sc.clientHeight : 0, sh: sc ? sc.scrollHeight : 0, st: sc ? sc.scrollTop : 0 };
}
function pageClickToggle(re){
  const rx = new RegExp(re);
  const bs = Array.from(document.querySelectorAll('button,[role=button],a'));
  const b = bs.find(function(e){ return rx.test((e.getAttribute('aria-label') || '') + ' ' + (e.title || '')); });
  if (!b) return { clicked: false, labels: bs.map(function(e){ return e.getAttribute('aria-label') || ''; }).filter(Boolean).slice(0, 40) };
  b.click();
  return { clicked: true, label: b.getAttribute('aria-label') || b.title || '' };
}
function pageSynthBurst(count, gapMs){
  return new Promise(function(resolve){
    const host = document.body;
    let n = 0;
    function step(){
      if (n >= count) { resolve({ appended: n }); return; }
      const d = document.createElement('div');
      d.className = 'perf-synth-node';
      d.style.cssText = 'width:120px;height:12px;';
      d.textContent = 'perf-synth-' + n;
      host.appendChild(d);
      n++;
      setTimeout(step, gapMs);
    }
    step();
  });
}

// ---- CDP plumbing ----
let ws = null, child = null;
let seq = 0;
const pending = new Map();
const runtimeErrors = [];
function send(method, params){
  params = params || {};
  return new Promise(function(resolve, reject){
    const id = ++seq;
    pending.set(id, { resolve: resolve, reject: reject });
    ws.send(JSON.stringify({ id: id, method: method, params: params }));
  });
}
async function ev(expression, awaitPromise){
  if (awaitPromise === undefined) awaitPromise = true;
  const r = await send('Runtime.evaluate', { expression: expression, returnByValue: true, awaitPromise: awaitPromise });
  if (r.exceptionDetails) {
    const d = r.exceptionDetails;
    const msg = (d.exception && d.exception.description) || d.text || JSON.stringify(d);
    throw new Error('evaluate exception: ' + String(msg).slice(0, 900));
  }
  return r.result.value;
}
async function evJson(expression){
  const s = await ev('JSON.stringify(' + expression + ')');
  return s === undefined ? undefined : JSON.parse(s);
}
async function callSync(fn, ...args){
  const argStr = args.map(function(a){ return JSON.stringify(a); }).join(',');
  return evJson('(' + fn.toString() + ')(' + argStr + ')');
}
async function callAsync(fn, ...args){
  const argStr = args.map(function(a){ return JSON.stringify(a); }).join(',');
  const s = await ev('(async function(){ return JSON.stringify(await (' + fn.toString() + ')(' + argStr + ')); })()', true);
  return JSON.parse(s);
}
async function state(){ return callSync(pageState); }
async function metrics(){ const r = await send('Performance.getMetrics'); const o = {}; for (const m of r.metrics) o[m.name] = m.value; return o; }
function metricDelta(a, b){ const o = {}; for (const k of Object.keys(b)) { if (typeof b[k] === 'number' && typeof a[k] === 'number') { const d = b[k] - a[k]; if (d !== 0) o[k] = Math.round(d * 1000000) / 1000000; } } return o; }
async function beginWindow(){
  await ev('window.__perf.reset(); 1');
  const m = await metrics();
  const g = await ev('window.__abpGen || 0');
  return { m: m, g: g, t: Date.now() };
}
async function endWindow(b){
  const m = await metrics();
  const g = await ev('window.__abpGen || 0');
  const snap = await evJson('window.__perf.snap()');
  return { metrics: metricDelta(b.m, m), genStart: b.g, genEnd: g, genDelta: g - b.g, snap: snap, wallMs: Date.now() - b.t };
}
function summarizeProfile(profile){
  const byId = new Map();
  for (const n of profile.nodes) byId.set(n.id, n);
  const self = new Map();
  let total = 0;
  for (let i = 0; i < profile.samples.length; i++) {
    const id = profile.samples[i];
    const dt = profile.timeDeltas[i] || 0;
    self.set(id, (self.get(id) || 0) + dt);
    total += dt;
  }
  const agg = new Map();
  for (const [id, us] of self) {
    const n = byId.get(id); if (!n) continue;
    const cf = n.callFrame;
    const url = (cf.url || '').split('/').pop();
    const key = (cf.functionName || '(anonymous)') + ' @ ' + url + ':' + (cf.lineNumber + 1);
    agg.set(key, (agg.get(key) || 0) + us);
  }
  const rows = Array.from(agg.entries()).map(function(e){ return { fn: e[0], ms: Math.round(e[1] / 100) / 10, pct: total ? Math.round(e[1] / total * 1000) / 10 : 0 }; }).sort(function(a, b){ return b.ms - a.ms; }).slice(0, 25);
  return { totalMs: Math.round(total / 100) / 10, samples: profile.samples.length, top: rows };
}
function cleanup(){
  try { if (ws) ws.close(); } catch (e) {}
  try { if (child && child.pid) execFileSync('taskkill', ['/PID', String(child.pid), '/T', '/F'], { stdio: 'ignore' }); } catch (e) {}
}

const R = { meta: { label: label, when: new Date().toISOString(), idleMs: idleMs, viewport: '360x720 dpr=4 mobile', js2Bytes: js2.length, js5Bytes: js5.length, js5Prefix: 'var dshDiagOn=false; (DiagPrefs default off)', node: process.version }, phases: {} };

try {
  child = spawn(EDGE, ['--headless=new', '--remote-debugging-port=' + PORT, '--user-data-dir=' + profileDir, '--no-first-run', '--disable-gpu', '--window-size=400,900', '--disable-background-timer-throttling', '--disable-renderer-backgrounding', '--disable-backgrounding-occluded-windows', 'about:blank'], { stdio: 'ignore' });
  let list = null;
  for (let i = 0; i < 60; i++) { try { const r = await fetch('http://127.0.0.1:' + PORT + '/json/list'); list = await r.json(); if (list && list.length) break; } catch (e) {} await sleep(500); }
  if (!list) throw new Error('no CDP targets');
  const page = list.find(function(t){ return t.type === 'page'; });
  ws = new WebSocket(page.webSocketDebuggerUrl);
  await new Promise(function(res, rej){ ws.onopen = res; ws.onerror = rej; });
  ws.onmessage = function(e){
    const m = JSON.parse(e.data);
    if (m.id && pending.has(m.id)) { const p = pending.get(m.id); pending.delete(m.id); if (m.error) p.reject(new Error(JSON.stringify(m.error))); else p.resolve(m.result); }
    else if (m.method === 'Runtime.exceptionThrown') runtimeErrors.push(m.params.exceptionDetails);
  };
  await send('Page.enable'); await send('Runtime.enable'); await send('Performance.enable'); await send('Profiler.enable');
  await send('Emulation.setDeviceMetricsOverride', { width: 360, height: 720, deviceScaleFactor: 4, mobile: true });
  await send('Page.navigate', { url: 'http://127.0.0.1:3081/?token=' + token });
  let ready = '';
  for (let i = 0; i < 80; i++) {
    await sleep(500);
    try { ready = await ev('document.readyState + "|" + (document.querySelector("[class*=_sidebarCol]") ? 1 : 0)'); } catch (e) { ready = ''; }
    if (ready === 'complete|1') break;
  }
  if (ready !== 'complete|1') throw new Error('page not ready: ' + ready);
  await sleep(4000);
  R.stateBase = await state();

  // Phase 0: page-only idle reference (no injection, no shim)
  await ev('window.__lt=[]; try{ new PerformanceObserver(function(l){ var es=l.getEntries(); for(var i=0;i<es.length;i++) window.__lt.push(Math.round(es[i].duration*10)/10); }).observe({entryTypes:["longtask"]}); }catch(e){} 1');
  const pm0 = await metrics(); const t0 = Date.now();
  await sleep(10000);
  const pm1 = await metrics();
  R.phases.preIdle = { wallMs: Date.now() - t0, metrics: metricDelta(pm0, pm1), longtasks: await evJson('window.__lt || []') };

  // Install shim + bwNative stub, then inject both segments
  await ev(shimSrc);
  await ev('window.bwNative = { barShow: function(v){ window.__perf.native.barShow.push({ t: Math.round((performance.now()-window.__perf.t0)*10)/10, v: !!v }); }, saveSess: function(v){ window.__perf.native.saveSess.push({ t: Math.round((performance.now()-window.__perf.t0)*10)/10, v: String(v).slice(0,80) }); } }; 1');
  await ev('window.__perf.reset(); 1');
  const pmCtl0 = await metrics(); const tCtl = Date.now();
  await sleep(10000);
  const pmCtl1 = await metrics();
  R.phases.shimIdle = { wallMs: Date.now() - tCtl, metrics: metricDelta(pmCtl0, pmCtl1) };
  await ev('window.__perf.reset(); 1');
  const pmI0 = await metrics();
  let injectErr = null;
  try { await ev(js2); await ev('var dshDiagOn=false;\n' + js5); } catch (e) { injectErr = String((e && e.message) || e); }
  await sleep(6500);
  const pmI1 = await metrics();
  R.phases.startup = { injectErr: injectErr, wallMs: 6500, metrics: metricDelta(pmI0, pmI1), snap: await evJson('window.__perf.snap()'), state: await state() };

  // Phase 1: stable idle window
  let b = await beginWindow();
  await sleep(idleMs);
  R.phases.idle = await endWindow(b);
  R.phases.idle.state = await state();

  // Phase 2: direct synchronous apply() calls
  const nodesNow = await ev("document.querySelectorAll('*').length");
  await ev('window.__perf.reset(); 1');
  const directCalls = [];
  for (let i = 0; i < 10; i++) { directCalls.push(await callSync(pageDirectApply)); await sleep(150); }
  const snapDirect = await evJson('window.__perf.snap()');
  R.phases.direct = { nodes: nodesNow, calls: directCalls, snap: snapDirect, state: await state() };

  // Phase 2b: CPU profile over 6 direct apply() calls
  await send('Profiler.setSamplingInterval', { interval: 200 });
  await send('Profiler.start');
  const loopRes = await evJson("(()=>{ const t0=performance.now(); for(let i=0;i<120;i++){ window.__dshApply(); } const dt=performance.now()-t0; return { n:120, totalMs:dt, avgMs:dt/120, gen: window.__abpGen||0 }; })()");
  const profRes = await send('Profiler.stop');
  await sleep(250);
  fs.writeFileSync(outPath.replace(/\.json$/, '') + '-cpu-direct.json', JSON.stringify(profRes.profile));
  R.phases.profileLoop = { loop: loopRes, profile: summarizeProfile(profRes.profile) };

  // Phase 3: diagnostics ON (default is OFF)
  await ev('window.__dshDiagSet(true); 1');
  await sleep(1500);
  b = await beginWindow();
  await sleep(8000);
  R.phases.diagOn = await endWindow(b);
  R.phases.diagOn.state = await state();
  await ev('window.__perf.reset(); 1');
  const gOff0 = await ev('window.__abpGen || 0');
  await ev('window.__dshDiagSet(false); 1');
  await sleep(2000);
  R.phases.diagOffAfter = { genStart: gOff0, genEnd: await ev('window.__abpGen || 0'), snap: await evJson('window.__perf.snap()'), state: await state() };

  // Phase 3b: bwCmpFix after first composer interaction (__bwCmpT becomes 1; maxHeight freed)
  const pdRes = await evJson("(()=>{const t=document.querySelector('[contenteditable=true]'); if(!t) return {ok:false}; const r=t.getBoundingClientRect(); t.dispatchEvent(new PointerEvent('pointerdown',{bubbles:true,cancelable:true,composed:true,clientX:r.left+5,clientY:r.top+5,pointerId:1,pointerType:'touch',isPrimary:true})); return {ok:true, maxH:t.style.maxHeight, ov:t.style.overflowY}; })()");
  await sleep(300);
  b = await beginWindow();
  await sleep(5000);
  R.phases.cmpAfterTouch = await endWindow(b);
  R.phases.cmpAfterTouch.pointerdown = pdRes;
  R.phases.cmpAfterTouch.state = await state();

  // Phase 4: bwQrChk expensive branch (bar hidden by scrolling down; cached scroller vs forced rescan)
  const scInfo = await callSync(pageFindScroller);
  R.phases.qrChk = { scroller: scInfo };
  if (scInfo.found) {
    const down = await callAsync(pageScrollSteps, [100, 120, 140, 160], 120);
    await sleep(900);
    await ev('window.__perf.reset(); 1');
    const gq0 = await ev('window.__abpGen || 0');
    await sleep(4500);
    R.phases.qrChk.hiddenFirst = { scroll: down, genStart: gq0, genEnd: await ev('window.__abpGen || 0'), snap: await evJson('window.__perf.snap()'), state: await state() };
    await ev('window.__bwScroller = null; 1');
    await ev('window.__perf.reset(); 1');
    const gq1 = await ev('window.__abpGen || 0');
    await sleep(3600);
    R.phases.qrChk.hiddenForced = { genStart: gq1, genEnd: await ev('window.__abpGen || 0'), snap: await evJson('window.__perf.snap()'), state: await state() };
    const up = await callAsync(pageScrollSteps, [140, 120, 100, 80, 60, 40, 20, 0], 120);
    await sleep(1000);
    R.phases.qrChk.restored = { scroll: up, state: await state() };
    await sleep(600);
  }

  if (doActivity) {
    // Phase 5: real UI toggle - expand sidebar (button click), then collapse
    await ev('window.__perf.reset(); 1');
    const ge0 = await ev('window.__abpGen || 0');
    const pmE0 = await metrics();
    const clickExpand = await callSync(pageClickToggle, '打开侧边栏|Open sidebar|展开侧边栏|Toggle sidebar');
    await sleep(5000);
    const pmE1 = await metrics();
    R.phases.expand = { click: clickExpand, metrics: metricDelta(pmE0, pmE1), genStart: ge0, genEnd: await ev('window.__abpGen || 0'), snap: await evJson('window.__perf.snap()'), state: await state() };

    await ev('window.__perf.reset(); 1');
    const gc0 = await ev('window.__abpGen || 0');
    const pmC0 = await metrics();
    const clickCollapse = await callSync(pageClickToggle, '收起侧边栏|Collapse sidebar');
    await sleep(5000);
    const pmC1 = await metrics();
    R.phases.collapse = { click: clickCollapse, metrics: metricDelta(pmC0, pmC1), genStart: gc0, genEnd: await ev('window.__abpGen || 0'), snap: await evJson('window.__perf.snap()'), state: await state() };

    // Phase 6: synthetic mutation burst (8 separate childList batches, 500ms apart) -> debounce -> apply each time
    await sleep(800);
    await ev('window.__perf.reset(); 1');
    const gs0 = await ev('window.__abpGen || 0');
    const pmS0 = await metrics();
    const tS0 = Date.now();
    const synth = await callAsync(pageSynthBurst, 8, 500);
    await sleep(1200);
    const pmS1 = await metrics();
    const snapSynth = await evJson('window.__perf.snap()');
    const genBeforeRemove = await ev('window.__abpGen || 0');
    const synthNodes = await ev("document.querySelectorAll('.perf-synth-node').length");
    await ev("document.querySelectorAll('.perf-synth-node').forEach(function(e){ e.remove(); }); 1");
    await sleep(2000);
    R.phases.synth = { burst: synth, wallMs: Date.now() - tS0, nodesBeforeRemove: synthNodes, metrics: metricDelta(pmS0, pmS1), genStart: gs0, genEndBeforeRemove: genBeforeRemove, genEndAfterRemove: await ev('window.__abpGen || 0'), snap: snapSynth, stateAfter: await state() };

    // Phase 7: synthetic scale check - inflate DOM by 3000 plain divs, time direct apply() calls, then remove
    const tScale0 = Date.now();
    const nodesInflated = await ev("(()=>{ const host=document.body; const frag=document.createDocumentFragment(); for(let i=0;i<3000;i++){ const d=document.createElement('div'); d.className='perf-scale-node'; d.textContent='x'+i; d.style.cssText='width:40px;height:10px'; frag.appendChild(d); } host.appendChild(frag); return document.querySelectorAll('*').length; })()");
    await sleep(1200);
    await ev('window.__perf.reset(); 1');
    const scaleCalls = [];
    for (let i = 0; i < 5; i++) { scaleCalls.push(await callSync(pageDirectApply)); await sleep(150); }
    const scaleNodesAfter = await ev("document.querySelectorAll('*').length");
    await ev("document.querySelectorAll('.perf-scale-node').forEach(function(e){ e.remove(); }); 1");
    await sleep(2000);
    R.phases.scale = { nodesInflated: nodesInflated, nodesAfter: scaleNodesAfter, calls: scaleCalls, wallMs: Date.now() - tScale0, stateAfter: await state() };
  }

  R.runtimeErrors = runtimeErrors.map(function(d){ return { text: d.text, desc: d.exception && d.exception.description ? String(d.exception.description).slice(0, 300) : null, url: d.url || null, line: d.lineNumber }; });
  R.finalState = await state();
  fs.writeFileSync(outPath, JSON.stringify(R, null, 1));

  // concise stdout summary
  const dts = directCalls.map(function(c){ return c.dt; }).sort(function(a, b){ return a - b; });
  const sum = { out: outPath, injectErr: injectErr, nodesBase: R.stateBase.nodes, directMs: { min: dts[0], median: dts[Math.floor(dts.length / 2)], max: dts[dts.length - 1], mean: Math.round(dts.reduce(function(a, c){ return a + c; }, 0) / dts.length * 100) / 100 }, directGenLog: snapDirect.genLog.length, idleGenDelta: R.phases.idle.genDelta, idleWallMs: R.phases.idle.wallMs, idleIntervals: R.phases.idle.snap.intervals.filter(function(x){ return x.calls > 0; }).map(function(x){ return { delay: x.delay, name: x.name, calls: x.calls, totalMs: x.totalMs, maxMs: x.maxMs, api: x.api }; }), idleObservers: R.phases.idle.snap.observers.filter(function(x){ return x.calls > 0; }).map(function(x){ return { name: x.name, src: x.src.slice(0, 50), calls: x.calls, totalMs: x.totalMs, maxMs: x.maxMs, records: x.records }; }), idleLongtasks: R.phases.idle.snap.longtasks.length, diagOnGenDelta: R.phases.diagOn.genDelta, diagOnIntervals: R.phases.diagOn.snap.intervals.filter(function(x){ return x.calls > 0 && x.delay === 1000; }).map(function(x){ return { calls: x.calls, totalMs: x.totalMs, maxMs: x.maxMs, api: x.api }; }) };
  console.log(JSON.stringify(sum, null, 1));
} catch (e) {
  console.error('BENCH FAILED:', e && e.stack || e);
  process.exitCode = 1;
} finally {
  cleanup();
  await sleep(300);
  process.exit(process.exitCode || 0);
}
