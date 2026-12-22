// perf-13424-helpers.mjs - measure docFrameJs + apngFixJs (onPageFinished helper injections)
import { spawn, execFileSync } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import os from 'node:os';
const __dirname = path.dirname(fileURLToPath(import.meta.url));
const sleep = (ms) => new Promise(r => setTimeout(r, ms));
const token = process.argv[2];
const EDGE = 'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe';
const PORT = 9345;
const profileDir = path.join(os.tmpdir(), 'dsh-perf-13424-edge-profile-helpers');
fs.mkdirSync(profileDir, { recursive: true });
const shimSrc = fs.readFileSync(path.join(__dirname, 'perf-13424-shim.js'), 'utf8');
let js2Path = path.join(__dirname, 'inject.2.js');
let js5Path = path.join(__dirname, 'inject.5.js');
if (!fs.existsSync(js2Path) || !fs.existsSync(js5Path)) {
  const extractPath = [path.join(__dirname, 'extract-injected-js.mjs'), path.join(__dirname, '..', 'extract-injected-js.mjs')].find(function(p){ return fs.existsSync(p); });
  if (!extractPath) throw new Error('extract-injected-js.mjs not found');
  const tmpPrefix = path.join(os.tmpdir(), 'dsh-perf-13424-inject-h-' + process.pid);
  execFileSync(process.execPath, [extractPath, '--all', tmpPrefix], { cwd: path.dirname(extractPath), stdio: 'inherit' });
  js2Path = tmpPrefix + '.2.js'; js5Path = tmpPrefix + '.5.js';
}
const js2 = fs.readFileSync(js2Path, 'utf8');
const js5 = fs.readFileSync(js5Path, 'utf8');
const docJs = fs.readFileSync(path.join(__dirname, 'perf-13424-helper-docFrame.js'), 'utf8');
const apngJs = fs.readFileSync(path.join(__dirname, 'perf-13424-helper-apngFix.js'), 'utf8');
function pageSynthBurst(count, gapMs){
  return new Promise(function(resolve){
    const host = document.body; let n = 0;
    function step(){ if (n >= count) { resolve({ appended: n }); return; }
      const d = document.createElement('div'); d.className = 'perf-synth-node'; d.style.cssText = 'width:120px;height:12px;'; d.textContent = 'perf-synth-' + n;
      host.appendChild(d); n++; setTimeout(step, gapMs); }
    step();
  });
}
let ws = null, child = null, seq = 0; const pending = new Map(); const runtimeErrors = [];
function send(method, params){ params = params || {}; return new Promise(function(resolve, reject){ const id = ++seq; pending.set(id, {resolve, reject}); ws.send(JSON.stringify({id, method, params})); }); }
async function ev(expression, awaitPromise){ if (awaitPromise === undefined) awaitPromise = true; const r = await send('Runtime.evaluate', {expression, returnByValue: true, awaitPromise}); if (r.exceptionDetails) { const d = r.exceptionDetails; throw new Error('eval exception: ' + ((d.exception && d.exception.description) || d.text || JSON.stringify(d)).slice(0, 800)); } return r.result.value; }
async function evJson(expression){ const s = await ev('JSON.stringify(' + expression + ')'); return s === undefined ? undefined : JSON.parse(s); }
async function metrics(){ const r = await send('Performance.getMetrics'); const o = {}; for (const m of r.metrics) o[m.name] = m.value; return o; }
function metricDelta(a, b){ const o = {}; for (const k of Object.keys(b)) { if (typeof b[k] === 'number' && typeof a[k] === 'number') { const d = b[k] - a[k]; if (d !== 0) o[k] = Math.round(d * 1000000) / 1000000; } } return o; }
function cleanup(){ try { if (ws) ws.close(); } catch(e){} try { if (child && child.pid) execFileSync('taskkill', ['/PID', String(child.pid), '/T', '/F'], {stdio:'ignore'}); } catch(e){} }
const R = { when: new Date().toISOString(), phases: {} };
try {
  child = spawn(EDGE, ['--headless=new', '--remote-debugging-port=' + PORT, '--user-data-dir=' + profileDir, '--no-first-run', '--disable-gpu', '--window-size=400,900', '--disable-background-timer-throttling', '--disable-renderer-backgrounding', '--disable-backgrounding-occluded-windows', 'about:blank'], {stdio:'ignore'});
  let list = null;
  for (let i = 0; i < 60; i++) { try { const r = await fetch('http://127.0.0.1:' + PORT + '/json/list'); list = await r.json(); if (list && list.length) break; } catch(e){} await sleep(500); }
  if (!list) throw new Error('no targets');
  const page = list.find(function(t){ return t.type === 'page'; });
  ws = new WebSocket(page.webSocketDebuggerUrl);
  await new Promise(function(res, rej){ ws.onopen = res; ws.onerror = rej; });
  ws.onmessage = function(e){ const m = JSON.parse(e.data); if (m.id && pending.has(m.id)) { const p = pending.get(m.id); pending.delete(m.id); m.error ? p.reject(new Error(JSON.stringify(m.error))) : p.resolve(m.result); } else if (m.method === 'Runtime.exceptionThrown') runtimeErrors.push(m.params.exceptionDetails); };
  await send('Page.enable'); await send('Runtime.enable'); await send('Performance.enable');
  await send('Emulation.setDeviceMetricsOverride', {width:360, height:720, deviceScaleFactor:4, mobile:true});
  await send('Page.navigate', {url:'http://127.0.0.1:3081/?token=' + token});
  let ready = '';
  for (let i = 0; i < 80; i++) { await sleep(500); try { ready = await ev('document.readyState + "|" + (document.querySelector("[class*=_sidebarCol]") ? 1 : 0)'); } catch(e) { ready=''; } if (ready === 'complete|1') break; }
  if (ready !== 'complete|1') throw new Error('not ready ' + ready);
  await sleep(4000);
  await ev(shimSrc);
  await ev('window.bwNative = { barShow: function(v){ window.__perf.native.barShow.push({t: Math.round((performance.now()-window.__perf.t0)*10)/10, v: !!v}); }, saveSess: function(v){ window.__perf.native.saveSess.push({t: Math.round((performance.now()-window.__perf.t0)*10)/10, v: String(v).slice(0,80)}); } }; 1');
  await ev('window.__perf.reset(); 1');
  const errs = {};
  for (const pair of [['js2', js2], ['js5', 'var dshDiagOn=false;\n' + js5], ['docFrameJs', docJs], ['apngFixJs', apngJs]]) {
    try { await ev(pair[1]); errs[pair[0]] = null; } catch(e) { errs[pair[0]] = String(e.message || e); }
  }
  await sleep(6000);
  await ev('window.__perf.reset(); 1');
  const m0 = await metrics(); const t0 = Date.now();
  await sleep(10000);
  const m1 = await metrics();
  R.phases.idle10s = { wallMs: Date.now() - t0, metrics: metricDelta(m0, m1), snap: await evJson('window.__perf.snap()'), state: await evJson('({nodes: document.querySelectorAll("*").length, abpGen: window.__abpGen || 0, diag: !!document.getElementById("dsh-diag")})') };
  await sleep(800);
  await ev('window.__perf.reset(); 1');
  const m2 = await metrics(); const g2 = await ev('window.__abpGen || 0'); const ts = Date.now();
  const burst = await ev('(async function(){ return JSON.stringify(await (' + pageSynthBurst.toString() + ')(8, 500)); })()');
  await sleep(1200);
  const m3 = await metrics();
  const snap = await evJson('window.__perf.snap()');
  const genEnd = await ev('window.__abpGen || 0');
  await ev('document.querySelectorAll(".perf-synth-node").forEach(function(e){ e.remove(); }); 1');
  await sleep(1500);
  R.phases.synth = { burst: JSON.parse(burst), wallMs: Date.now() - ts, metrics: metricDelta(m2, m3), genStart: g2, genEnd: genEnd, snap: snap, genAfterRemove: await ev('window.__abpGen || 0') };
  R.injectErrors = errs; R.runtimeErrors = runtimeErrors.map(function(d){ return { text: d.text, desc: d.exception && d.exception.description ? String(d.exception.description).slice(0,200) : null }; });
  fs.writeFileSync(path.join(__dirname, 'perf-13424-helpers.json'), JSON.stringify(R, null, 1));
  console.log(JSON.stringify({ injectErrors: errs, idleIntervals: R.phases.idle10s.snap.intervals.filter(function(x){return x.calls>0;}).map(function(x){return {delay:x.delay,name:x.name,calls:x.calls,totalMs:x.totalMs,maxMs:x.maxMs,api:x.api};}), idleObservers: R.phases.idle10s.snap.observers.filter(function(x){return x.calls>0;}).map(function(x){return {src:x.src.slice(0,60),calls:x.calls,totalMs:x.totalMs,maxMs:x.maxMs};}), idleTaskMs: Math.round(R.phases.idle10s.metrics.TaskDuration*1000), idleScriptMs: Math.round(R.phases.idle10s.metrics.ScriptDuration*1000), synthGen: genEnd-g2, synthObs: snap.observers.filter(function(x){return x.calls>0;}).map(function(x){return {src:x.src.slice(0,60),calls:x.calls,totalMs:x.totalMs,maxMs:x.maxMs};}), synthApplyTo: snap.timeouts.filter(function(x){return x.name==='apply' && x.calls>0;}).map(function(x){return {calls:x.calls,totalMs:x.totalMs,maxMs:x.maxMs};}) }, null, 1));
} catch(e) { console.error('HELPERS FAILED', e && e.stack || e); process.exitCode = 1; } finally { cleanup(); await sleep(300); process.exit(process.exitCode || 0); }
