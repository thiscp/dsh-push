// 窄屏注入的「宿主 x 收起/展开」四态几何矩阵（v1.32.18 之后成为发布第 10 项检查）。
// 为什么要有它：v1.32.17 那个 P1（聊天列被钉成 56px、正文一字一行）穿过了 9/9，
// 因为流水线里**一个列宽断言都没有**（只测卡片底色与壁纸红线）。见 GLASS-OVERLAY.md 11.14。
//
// 用法：node verify/geom-matrix.mjs [--hot] [--json] [--shots DIR] [--adb PATH] [--serial S] [--prefs FILE]
//        [--hosts auto|名,名] [--max-hosts N] [--host-map FILE] [--no-refresh] [--states 状态,状态] [--noshot]
// 宿主清单（2026-11-19 改，HANDOVER §7.65）：--hosts 默认 **auto** = 用 App prefs 里实际在册的宿主（最多 --max-hosts 台），
//   再加上 verify/geom-hosts.local.json 里"没在 App 注册但确实跑着 dsh web"的宿主。旧默认写死「笔电,测试VM1」，
//   而 prefs 里的名字实际是 laptop/工作VM ⇒ 找不到就抛 ⇒ 闸门里这项**静默 ENV、从没真跑过**（闸门调用不传 --hosts）。
// token：DSH 每次重启换 token，prefs 里那个会过期 ⇒ 过期时打开的是 authentication required 页（聊天列读 0，四态全假 FAIL）。
//   现在按 host:port 查 geom-hosts.local.json 里的 ssh 目标，从对端 ~/.dsh/web.log 现取最后一条 "dsh web:" 的 token 替换进 URL。
//   最快内环（改完注入段只想看一眼）：node verify/geom-matrix.mjs --hot --noshot --states collapsed  ≈8s
//   冷跑（默认）：force-stop + am start 打开宿主，测两态 —— 这是**真机口径**，发版用它。
//   热跑（--hot）：**只是烟雾测，不能当闸门**（2026-10-16 反向对照实测）。
//     做法：不重新打包，把当前源码里的注入 JS 抽出来，导航到宿主后在页面上再求值一遍。
//     为什么不能当闸门：已装 apk 的注入段**自带 MutationObserver 在持续纠页**，而且段内有
//     `if(window.__bwPanelClose)return;` 这类幂等闸门 ⇒ 第二次求值的**坏**代码会被已装的正确代码
//     当场修回去。反向对照：把 v1.32.18 的两道闸**全拆掉**（=D11 原样，正是那个把聊天列钉成 56px 的
//     版本），热跑仍读 304/PASS；同一天所有热跑数字与冷跑**逐格相同** ⇒ 它测的其实是已装包的行为。
//     结论：改注入段要判对错，**只有冷跑（重新打包装机）算数**；热跑只用来快速看「页面还在不在、
//     几何有没有明显异常」。
// 退出码：0 = PASS，1 = FAIL，2 = 环境/连接问题。
// v1.33.29（用户 m02568）：收起态不再保留 56px 轨道——侧栏列 0px + 侧栏根 display:none，
//   入口改为 body 级悬浮鲸鱼钮 #bw-whale-fab。toggle() 优先点 FAB 中心坐标；
//   collapsed 断言改为「FAB 存在 + 侧栏列 colW<8」（旧 alpha [0.4,0.5] 随隐藏作废），
//   expanded 断言不变（alpha [0.87,0.97]）。
import fs from 'node:fs';
import path from 'node:path';
import { execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
const here = path.dirname(fileURLToPath(import.meta.url));
const argv = process.argv.slice(2);
const flag = (n) => argv.indexOf(n) >= 0;
const opt = (n, d) => { const i = argv.indexOf(n); return i >= 0 && argv[i + 1] ? argv[i + 1] : d; };
const ADB = opt('--adb', 'G:/Android/Sdk/platform-tools/adb.exe');
const SER = opt('--serial', 'emulator-5554');
const SHOTS = opt('--shots', here);
const HOT = flag('--hot');
const JSONOUT = flag('--json');
const HOSTREQ = opt('--hosts', 'auto');
const MAXHOSTS = Math.max(1, Number(opt('--max-hosts', '3')) || 3);
const HOSTMAPFILE = opt('--host-map', path.join(here, 'geom-hosts.local.json'));
const NO_REFRESH = flag('--no-refresh');
// 开发内环用：--states collapsed 只测一个状态、--noshot 不截图（截图 4 张 ≈8s 是内环最大开销）
const STATES = (opt('--states', 'collapsed,expanded')).split(',');
const NOSHOT = flag('--noshot');
const PKG = 'xyz.cpyh.dshpush';
const PORT = 9223;
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
const adb = (a, enc) => execFileSync(ADB, ['-s', SER].concat(a), { encoding: enc === undefined ? 'utf8' : enc, maxBuffer: 64e6 });
const hostPortOf = (u) => { try { return new URL(u).host; } catch { return ''; } };
function loadMap() { try { return JSON.parse(fs.readFileSync(HOSTMAPFILE, 'utf8')); } catch { return {}; } }
function prefsHosts() {
  let f = opt('--prefs', '');
  if (!f) {
    try { adb(['root']); } catch {}
    f = (process.env.TEMP || '/tmp') + '/geom-prefs-' + SER + '.xml';
    adb(['pull', '/data/data/' + PKG + '/shared_prefs/dshpush.xml', f]);
  }
  let t = fs.readFileSync(f, 'utf8');
  t = t.split('&quot;').join(String.fromCharCode(34)).split('&apos;').join(String.fromCharCode(39)).split('&lt;').join('<').split('&gt;').join('>').split('&amp;').join('&');
  const m = t.match(new RegExp('name=' + String.fromCharCode(34) + 'hosts' + String.fromCharCode(34) + '[^>]*>([\\s\\S]*?)</string>'));
  if (!m) throw new Error('prefs 里没有 hosts');
  const arr = JSON.parse(m[1]);
  return arr.filter((x) => x.url || x.baseUrl).map((x) => {
    const url = x.url || x.baseUrl;
    return { name: String(x.name || ''), url, id: String(x.id || hostPortOf(url)) };
  });
}
// 在册宿主（prefs）+ 地图里额外声明的宿主（如 VM1 没在 App 注册）
function pickHosts() {
  const ph = prefsHosts();
  const map = loadMap();
  let list;
  if (HOSTREQ === 'auto') {
    list = ph.slice(0, MAXHOSTS);
    for (const [id, m] of Object.entries(map)) {
      if (list.length >= MAXHOSTS) break;
      if (!ph.some((h) => h.id === id) && m.url) list.push({ name: String(m.name || id), url: m.url, id });
    }
  } else {
    const want = HOSTREQ.split(',').map((x) => x.trim()).filter(Boolean);
    list = want.map((n) => {
      const h = ph.filter((x) => x.name.indexOf(n) >= 0 || x.id === n)[0] ||
        Object.entries(map).filter(([id, m]) => id === n || String(m.name || '') === n).map(([id, m]) => ({ name: String(m.name || id), url: m.url, id }))[0];
      if (!h || !h.url) throw new Error('宿主 ' + n + ' 找不到（prefs 现有：' + ph.map((x) => x.name + '|' + x.id).join('/') + '；地图现有：' + Object.keys(map).join('/') + '）');
      return h;
    });
  }
  const out = list.filter((h) => h.url).map((h) => ({ name: h.name || h.id, url: h.url, id: h.id, map: map[h.id] || map[h.name] || null }));
  // prefs 里第一条 = 用户日常那台 ⇒ 当基准宿主：只有它硬判侧栏 alpha（别的宿主跑的是别的 DSH 构建，
  // 底色本来就不同，拦在闸门上只会天天假红）
  if (out.length) out[0].primary = true;
  return out;
}
// token 每次 DSH 重启必换。真值来源优先级见 geom-first-token.sh 顶部注释（实测 2026-11-19：VM1 的
// ~/.dsh/web.log 落后一个重启周期，真 token 只在 /tmp/dsh-market-restart-*.out.log 里）。
// 注意别用 HTTP 探测判 token：非浏览器请求带着对的 token 也回 401，只有 WebView 里
// "dsh web authentication required" 这段文案能判 ⇒ 只能「先打开、看文案、再换下一个候选」。
const FIRST_SH = path.join(here, 'geom-first-token.sh');
function prefsTok(url) { const m = String(url).match(/[?&]token=([^&#]*)/); return m ? m[1] : ''; }
function maskUrl(url) { return String(url).replace(/token=[^&#]*/, 'token=…'); }
function discoverTokens(m) {
  if (!m) return [];
  let txt = '';
  try {
    if (m.ssh === 'local') {
      const files = [m.log];
      const home = process.env.USERPROFILE || process.env.HOME || '';
      if (home) files.push(path.join(home, '.dsh', 'web.log'));
      for (const f of files) if (f && fs.existsSync(f)) { txt = fs.readFileSync(f, 'utf8'); break; }
      const hits = [];
      for (const L of String(txt).split(/\r?\n/)) {
        if (!L.startsWith('dsh web:')) continue;
        const x = L.match(/[?&]token=([A-Za-z0-9_.\-]+)/);
        if (x && !hits.some((y) => y.tok === x[1])) hits.push({ tok: x[1], src: '本机 web.log' });
      }
      // 一个文件里从上往下是「旧 → 新」，必须倒过来：闸门实测踩过——prefs 里那条过期后,
      // 顺序取到的是两发更早的 token，最新那条反而排最后，白试两轮还是鉴权页。
      return hits.reverse();
    }
    txt = execFileSync('ssh', ['-o', 'BatchMode=yes', '-o', 'ConnectTimeout=8', m.ssh, 'sh -s'], { encoding: 'utf8', maxBuffer: 8e6, timeout: 30000, input: fs.readFileSync(FIRST_SH, 'utf8') });
  } catch { return []; }
  const out = [];
  for (const L of String(txt).split(/\r?\n/)) {
    const i = L.indexOf('|');
    if (i < 12) continue;
    const tok = L.slice(0, i);
    if (!/^[A-Za-z0-9_.\-]{16,}$/.test(tok)) continue;
    out.push({ tok, src: L.slice(i + 1).replace(/^\/home\/[^/]+/, '~') });
  }
  return out;
}
function setToken(url, tok) {
  if (!tok) return url;
  if (/[?&]token=/.test(url)) return url.replace(/([?&]token=)[^&#]*/, '$1' + tok);
  const hi = url.indexOf('#');
  const hash = hi >= 0 ? url.slice(hi) : '';
  let base = hi >= 0 ? url.slice(0, hi) : url;
  // 光 host:port 不带路径时补一个 /（http://h:3080?token=… 这种写法 dsh-net-proxy 不认）
  if (/^[a-z][a-z0-9+.-]*:\/\/[^/?#]+$/i.test(base)) base += '/';
  return base + (base.indexOf('?') >= 0 ? '&' : '?') + 'token=' + tok + hash;
}
const PROBE = "(" + "function(){var J=JSON.stringify;function R(n){if(!n)return null;var r=n.getBoundingClientRect();return {w:Math.round(r.width),h:Math.round(r.height),x:Math.round(r.left)}}function A(n){if(!n)return null;var cs=getComputedStyle(n);var m=(n.getAttribute('style')||'').match(/background-color:[^;]+/);return {bg:cs.backgroundColor,inline:m?m[0].slice(0,60):''}}var o={};o.vw=window.innerWidth;o.vh=window.innerHeight;o.host=location.host;o.pinned=!!window.__bwW;o.sbPub=!!window.__bwSbEl;var fc=document.querySelector('[class*=centerCol]');o.centerCol=R(fc);o.colW=(function(){var sc=document.querySelector('[class*=_sidebarCol]');o.colRect=R(sc);o.colVis=sc?getComputedStyle(sc).visibility:null;return sc?Math.round(sc.getBoundingClientRect().width):-1})();o.fab=!!document.getElementById('bw-whale-fab');o.convVar=fc?String(getComputedStyle(fc).getPropertyValue('--dsh-conversation-column-width')).trim():'';var sb=window.__bwSbEl||null;var list=document.querySelectorAll('div,section,aside');var best=null;for(var i=0;i<list.length;i++){var q=list[i];var cls=String(q.className);if(cls.indexOf('_root')<0)continue;var r=q.getBoundingClientRect();if(r.height<o.vh*0.6||r.left>2)continue;if(!best||r.width<best.getBoundingClientRect().width)best=q}sb=sb||best||document.querySelector('[class*=_root]');o.sbFromCls=!!window.__bwSbEl?'__bwSbEl':'fallback';o.sbCls=sb?String(sb.className).slice(0,60):null;o.sbRect=R(sb);o.sbBg=A(sb);var de=getComputedStyle(document.documentElement);o.docBg=de.backgroundColor;o.bodyBg=document.body?getComputedStyle(document.body).backgroundColor:null;return J(o)})()";
let ws = null, id = 0; const pend = new Map();
const send = (m, p) => new Promise((res, rej) => { const i = ++id; pend.set(i, { res, rej }); ws.send(JSON.stringify({ id: i, method: m, params: p || {} })); setTimeout(() => { if (pend.delete(i)) rej(new Error('CDP 超时 ' + m)); }, 30000); });
const ev = async (x) => { const r = await send('Runtime.evaluate', { expression: x, returnByValue: true, awaitPromise: true }); if (r.exceptionDetails) throw new Error('JS:' + JSON.stringify(r.exceptionDetails).slice(0, 200)); return r.result && r.result.value; };
async function connect() {
  let pid = '';
  for (let a = 1; a <= 15; a++) {
    try { pid = String(adb(['shell', 'pidof', PKG])).trim().split(/\s+/)[0]; } catch {}
    if (/^\d+$/.test(pid)) break;
    await sleep(1500);
  }
  if (!/^\d+$/.test(pid)) throw new Error('拿不到 App pid');
  try { adb(['forward', '--remove-all']); } catch {}
  adb(['forward', 'tcp:' + PORT, 'localabstract:webview_devtools_remote_' + pid]);
  let page = null;
  for (let a = 1; a <= 10 && !page; a++) {
    try { const l = await (await fetch('http://127.0.0.1:' + PORT + '/json/list')).json(); page = l.filter((t) => t.type === 'page').pop(); } catch {}
    if (!page) await sleep(1500);
  }
  if (!page) throw new Error('没有 page target');
  if (ws) { try { ws.close(); } catch {} }
  ws = new WebSocket(page.webSocketDebuggerUrl);
  await new Promise((res, rej) => { ws.addEventListener('open', res, { once: true }); ws.addEventListener('error', rej, { once: true }); });
  id = 0; pend.clear();
  ws.addEventListener('message', (e) => { const m = JSON.parse(e.data); if (m.id && pend.has(m.id)) { const p = pend.get(m.id); pend.delete(m.id); m.error ? p.rej(new Error('cdp')) : p.res(m.result); } });
}
// 就绪判据（替掉今天那种 16s + 9s 的固定 sleep：实测第一次尝试就连上、页面远早于 16s 就绪）
async function waitReady(capMs) {
  const t0 = Date.now();
  while (Date.now() - t0 < capMs) {
    let ok = false;
    try { ok = await ev("(function(){var c=document.querySelector('[class*=centerCol]');return !!(c&&c.getBoundingClientRect().width>0&&document.body&&document.body.innerText.length>20)})()"); } catch {}
    if (ok) { await sleep(1500); return Math.round(Date.now() - t0); }
    await sleep(1000);
  }
  return -1;
}
async function openCold(url) {
  try { adb(['shell', 'am', 'force-stop', PKG]); } catch {}
  await sleep(1000);
  adb(['shell', 'am', 'start', '-n', PKG + '/.WebActivity', '--es', 'url', url]);
  await sleep(2500);
  await connect();
  return waitReady(30000);
}
async function openHot(url) {
  await connect();
  await send('Page.enable');
  await send('Page.navigate', { url });
  await sleep(2000);
  return waitReady(30000);
}
async function toggle() {
  // 先关右面板（若在开）：右面板是 absolute 满屏透明浮层，会吞掉左栏开关的点击
  // （2026-10-18 VM1 实测：右面板开着时点 "Open sidebar" 落在浮层上，左栏永远展不开，expanded 格恒读 56/0.45）
  const rp = await ev("(function(){var b=document.querySelectorAll('button,[role=button]');for(var i=0;i<b.length;i++){var a=(b[i].getAttribute('aria-label')||'')+' '+(b[i].title||'');if(a.indexOf('Collapse right sidebar')>=0||a.indexOf('收起右侧边栏')>=0){var r=b[i].getBoundingClientRect();if(r.width>0)return JSON.stringify([Math.round(r.left+r.width/2),Math.round(r.top+r.height/2)])}}return null})()");
  if (rp) {
    const p = JSON.parse(rp);
    await send('Input.dispatchMouseEvent', { type: 'mousePressed', x: p[0], y: p[1], button: 'left', clickCount: 1 });
    await send('Input.dispatchMouseEvent', { type: 'mouseReleased', x: p[0], y: p[1], button: 'left', clickCount: 1 });
    await sleep(1200);
  }
  // v1.33.29：收起态 56px 轨道已取消（侧栏列 0px + 侧栏根 display:none），
  // 旧「坐标点轨道钮」路径找不到 width>0 的钮了。入口现在是悬浮鲸鱼钮——
  // 优先点 FAB 中心（真事件，走用户路径）；找不到 FAB 再退回旧路径（兼容旧包热跑）。
  // v1.33.31：吸附态钮露出不足一半，中心点可能落在屏外（左吸附 left=-29 时 cx=-7），
  //   坐标点屏外无效。点「可见区内的点」：cx 钳进 [4, vw-4]（真用户也是点露出的那条带）。
  // v1.33.42：露出比例改 1/2（左吸附 left=-22、右吸附 vw-22），可见带 22px 宽；
  //   钮几何中心 cx 仍恰在屏边（左=0 / 右=vw），照样要夹到带内，钳位放宽到 [4, vw-4] 仍适用。
  const fp = await ev("(function(){var f=document.getElementById('bw-whale-fab');if(!f)return null;var r=f.getBoundingClientRect();if(r.width<=0)return null;return JSON.stringify([Math.round(r.left+r.width/2),Math.round(r.top+r.height/2),Math.round(r.left),Math.round(r.right)])})()");
  if (fp) {
    const q = JSON.parse(fp);
    const vw = await ev("window.innerWidth");
    let x = q[0];
    if (q[2] < 0 || q[3] > vw) x = Math.min(Math.max(q[2] + 4, 4), vw - 4); // 露出的带内取一点
    await send('Input.dispatchMouseEvent', { type: 'mousePressed', x, y: q[1], button: 'left', clickCount: 1 });
    await send('Input.dispatchMouseEvent', { type: 'mouseReleased', x, y: q[1], button: 'left', clickCount: 1 });
    await sleep(1800);
    return true;
  }
  const pos = await ev("(function(){var b=document.querySelectorAll('button,[role=button]');for(var i=0;i<b.length;i++){var a=(b[i].getAttribute('aria-label')||'')+' '+(b[i].title||'');if(a.indexOf('Open sidebar')>=0||a.indexOf('Collapse sidebar')>=0){var r=b[i].getBoundingClientRect();if(r.width>0&&r.width<90&&r.top<300)return JSON.stringify([Math.round(r.left+r.width/2),Math.round(r.top+r.height/2)])}}return null})()");
  if (!pos) return false;
  const xy = JSON.parse(pos);
  await send('Input.dispatchMouseEvent', { type: 'mousePressed', x: xy[0], y: xy[1], button: 'left', clickCount: 1 });
  await send('Input.dispatchMouseEvent', { type: 'mouseReleased', x: xy[0], y: xy[1], button: 'left', clickCount: 1 });
  await sleep(1800);
  return true;
}
async function shot(tag) {
  try {
    const buf = execFileSync(ADB, ['-s', SER, 'exec-out', 'screencap', '-p'], { encoding: 'buffer', maxBuffer: 64e6 });
    if (!fs.existsSync(SHOTS)) fs.mkdirSync(SHOTS, { recursive: true });
    const p = path.join(SHOTS, 'geom-' + tag + '.png');
    fs.writeFileSync(p, buf);
    return p + ' ' + buf.length + 'B';
  } catch (e) { return '截图失败 ' + String(e.message).slice(0, 40); }
}
function alphaOf(bg) { const m = String(bg || '').match(/rgba?\(([^)]*)\)/); if (!m) return null; const p = m[1].split(','); return p.length >= 4 ? Number(p[3]) : 1; }
function judge(tag, o, strict) {
  const bad = [];
  o.warn = [];
  const cw = o.centerCol ? o.centerCol.w : 0;
  const min = Math.round(o.vw * 0.8);
  if (cw < min) bad.push('聊天列 ' + cw + ' < 0.8vw(' + min + ')');
  // v1.33.29：两态都必须有悬浮鲸鱼钮（收起态它是唯一入口，展开态它负责再收起）
  if (!o.fab) bad.push('悬浮鲸鱼钮 #bw-whale-fab 缺失');
  if (tag.indexOf('expanded') >= 0) {
    const a = alphaOf(o.sbBg && o.sbBg.bg);
    if (a === null) bad.push('读不到侧栏 alpha');
    else if (a < 0.87 || a > 0.97) {
      // 实测：本机 DSH 0.2.2-rc.5 的侧栏底色 alpha≈0.9，VM1 上那套 npm 版是 0（透明 + 父层供色）。
      // 这个数归 DSH 前端版本管、不归 App 管 ⇒ 只有基准宿主硬判，其它宿主记下来给人眼看。
      if (strict) bad.push('侧栏 alpha ' + a + ' 不在 [0.87,0.97]');
      else o.warn.push('侧栏 alpha ' + a + '（非基准宿主，只记录不拦）');
    }
  } else {
    // v1.33.29：收起态侧栏整个 display:none——alpha 读不到（旧 [0.4,0.5] 断言作废，
    // 且 PROBE 的 _root 兜底会抓到 left=0 的聊天根误判）。改断言侧栏列(*_sidebarCol)
    // 实测宽度已塌到 0（colW<8），配合上面的 FAB 存在 + 聊天列满宽即等价于旧断言。
    // DSH 0.2.2 起收起态换了机制：轨道不再压成 0px，而是整列 translateX(-280) +
    // visibility:hidden（App 1.34.12 删掉注入段里的 transform:none!important 才恢复这套机制，
    // 见 HANDOVER §7.60）。所以「已收起」判据改成三选一：轨道塌成 0 / 计算样式 visibility:hidden /
    // 整列移出屏幕左缘。三条都不成立才算没隐藏——那正好是「浮空工作区」这个回归的形态，
    // 比旧的 colW<8 更贴真机（旧断言在 0.2.2 上会把正常收起误判成 FAIL）。
    const colOff = !!(o.colRect && o.colRect.x + o.colRect.w <= 2);
    if (!(o.colW < 8 || o.colVis === 'hidden' || colOff)) {
      bad.push('收起态侧栏列未隐藏 colW=' + o.colW + ' vis=' + o.colVis + ' x=' + (o.colRect ? o.colRect.x : '?'));
    }
  }
  const tr = String(o.docBg).indexOf('rgba(0, 0, 0, 0)') >= 0 || String(o.docBg) === 'transparent';
  if (!tr) bad.push('页面不透明(壁纸红线) html=' + o.docBg);
  return bad;
}
const rows = [];
let envErr = null;
const envNotes = [];
try {
  const hosts = pickHosts();
  for (const h of hosts) {
// DSH 的鉴权提示页判据（HTTP 探测判不了 token，只能看这段文案）
const IS_AUTH = "(function(){var t=(document.body&&document.body.innerText)||'';return /authentication required|reopen the URL printed by dsh web/i.test(t)})()";
  const js = HOT ? execFileSync(process.execPath, [path.join(here, 'extract-injected-js.mjs')], { encoding: 'utf8', maxBuffer: 16e6 }).trim() : null;
    const key = h.name.replace(/[\\/:*?"<>|\s]+/g, '') || 'host';
    // token 每次 DSH 重启必换 ⇒ prefs 里那条先试（闸门测的就是 App 自己那条链），
    // 命中鉴权页就换现取的下一个候选，最多三发；全不成才算环境问题。
    const cands = [];
    const pt = prefsTok(h.url);
    if (pt) cands.push({ tok: pt, src: 'prefs' });
    let ready = -1, auth = false;
    const tried = [];
    for (let i = 0; i < 3; i++) {
      if (!cands[i]) for (const d of discoverTokens(h.map)) if (!cands.some((x) => x.tok === d.tok)) cands.push(d);
      const c = cands[i];
      if (!c) break;
      tried.push(c.src);
      h.url = setToken(h.url, c.tok);
      h.tokenSrc = c.src;
      ready = HOT ? await openHot(h.url) : await openCold(h.url);
      if (HOT) { try { await ev(js); } catch {} await sleep(1200); }
      if (ready < 0) break;
      auth = !!(await ev(IS_AUTH));
      if (!auth || HOT) break;
    }
    // 最后一发也撞上鉴权页时，别急着判 ENV：2026-11-19 闸门实测过一发「token 明明是对的、
    // 页面仍是 authentication required」的瞬时状态（3080 那层代理还没热起来）。等 20s 用同一条
    // URL 再开一次，成了就不算环境问题，只在行里留个 warn。
    let transientNote = '';
    if (auth && !HOT && cands.length) {
      await sleep(20000);
      if (await openCold(h.url) >= 0 && !(await ev(IS_AUTH))) { auth = false; (transientNote = 'token 第一发被拒、20s 后同 URL 重试成功（瞬时鉴权抖动）'); }
    }
    // 未鉴权/未就绪 = 环境问题，不是几何回归：别让它冒充 FAIL（旧版四态全假 FAIL 就是这个）
    let blocked = '';
    if (ready < 0) {
      let why = '';
      try { why = await ev("(function(){var t=(document.body&&document.body.innerText||'').replace(/\\s+/g,' ').trim();return (t?t.slice(0,70):'（空页）')+' @ '+location.href.slice(0,70)})()"); } catch {}
      blocked = '页面未就绪（' + maskUrl(h.url) + (why ? '）' + why : '）') + ' 试过 ' + tried.join(' / ');
    }
    else if (auth) blocked = '未鉴权：打开的是 authentication required 页（试过 ' + tried.join(' / ') + '）';
    if (blocked) { envNotes.push(h.name + '：' + blocked); for (const st of STATES) rows.push({ host: h.name, state: st, ready, env: true, fail: [], note: blocked }); continue; }
    for (const state of STATES) {
      if (state === 'expanded') { const t = await toggle(); if (!t) { rows.push({ host: h.name, state, ready, fail: ['找不到侧栏切换按钮'] }); continue; } }
      const o = JSON.parse(await ev(PROBE));
      const fail = judge(state, o, !!h.primary);
      const s = NOSHOT ? '(略)' : await shot(key + '-' + state);
      rows.push({ host: h.name, state, ready, tok: h.tokenSrc, cw: o.centerCol ? o.centerCol.w : 0, vw: o.vw, sbw: o.sbRect ? o.sbRect.w : 0, alpha: alphaOf(o.sbBg && o.sbBg.bg), pinned: o.pinned, sbPub: o.sbPub, docBg: o.docBg, shot: s, warn: o.warn.concat(transientNote ? [transientNote] : []), fail });
    }
  }
} catch (e) { envErr = String(e && e.message).slice(0, 160); }
if (!JSONOUT) {
  console.log('模式 = ' + (HOT ? '热跑(仅烟雾测，不能当闸门)' : '冷跑(真机口径)'));
  if (HOT) console.log('  ⚠ 热跑测的是已装包的行为：已装注入段的观察者在持续纠页，会把你第二次求值的坏代码修回去。');
  for (const r of rows) {
    console.log('  ' + r.host.padEnd(10) + ' ' + r.state.padEnd(9) + ' 就绪=' + String(r.ready).padEnd(6) + ' 聊天列=' + String(r.cw).padEnd(5) + ' 侧栏=' + String(r.sbw).padEnd(5) + ' alpha=' + String(r.alpha).padEnd(5) + ' 钉住=' + r.pinned + ' 截图=' + r.shot);
    if (r.warn && r.warn.length) console.log('      △ ' + r.warn.join(' ; '));
    if (r.fail && r.fail.length) console.log('      ✗ ' + r.fail.join(' ; '));
  }
}
const fails = rows.filter((r) => r.fail && r.fail.length);
const envRows = rows.filter((r) => r.env);
const verdict = envErr ? 'ENV' : (rows.length === 0 ? 'ENV' : (fails.length ? 'FAIL' : (envRows.length ? 'ENV' : 'PASS')));
const payload = JSON.stringify({ mode: HOT ? 'hot' : 'cold', verdict, envErr, envNotes, states: rows.length, envStates: envRows.length, fails: fails.map((r) => r.host + '/' + r.state + ': ' + r.fail.join('; ')),
  rows: rows.map((r) => ({ host: r.host, state: r.state, ready: r.ready, tok: r.tok, cw: r.cw, vw: r.vw, sbw: r.sbw, alpha: r.alpha, docBg: r.docBg, shot: r.shot, warn: r.warn, fail: r.fail })) });
// --json-out：把结论写进文件。发布流水线靠这个文件取结论，不依赖 stdout 捕获
// （cmd /c 在多对引号的命令行上会剥掉最外层引号，曾把看门狗的 > 重定向变成 node 的参数，输出全丢）。
const jout = opt('--json-out', '');
if (jout) fs.writeFileSync(jout, payload);
if (JSONOUT) console.log(payload);
console.log('VERDICT: ' + verdict + (envErr ? '  env=' + envErr : '') + '  states=' + rows.length + ' fails=' + fails.length + (envNotes.length ? '  envNotes=' + envNotes.join(' | ') : ''));
if (ws) { try { ws.close(); } catch {} }
process.exit(verdict === 'PASS' ? 0 : verdict === 'FAIL' ? 1 : 2);
