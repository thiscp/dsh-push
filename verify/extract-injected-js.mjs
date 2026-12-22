// 注入 JS 语法闸（1.34.24 起：源码在 android-app/app/src/main/assets/，不再从 Kotlin 字符串链里抽）。
// 资产：
//   assets/inject_narrow.js  —— 窄屏补丁/侧栏/Quick Return/bwSess/bwCmpFix（旧 extractor 的第 2 段，22.9KB）
//   assets/inject_glass.js   —— 网页玻璃化 + 增量脏扫（旧 extractor 的第 5 段，20.3KB）
//   inject_glass.js 内含唯一占位符 __DSH_DIAG_ON__（WebActivity.kt 注入前 replace 成 true/false，等价旧 Kotlin 字符串插值）。
// 用法（保持旧调用方兼容：geom-matrix 用无参 stdout；perf-13424-bench/helpers 用 --all 的 .2/.5）：
//   node verify/extract-injected-js.mjs                 打印 inject_narrow.js 到 stdout（老行为：第 1 段）
//   node verify/extract-injected-js.mjs --out <文件>     写 inject_narrow.js 到文件
//   node verify/extract-injected-js.mjs --all <前缀>     写 <前缀>.2.js（=narrow）与 <前缀>.5.js（=glass，占位符展开为 false），并逐段 new Function 语法校验
// 退出码：0 全部通过 / 1 有段语法错 / 2 找不到资源或占位符异常
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
const here = path.dirname(fileURLToPath(import.meta.url));
const ASSETS = path.join(here, '..', 'android-app', 'app', 'src', 'main', 'assets');
const PLACEHOLDER = '__DSH_DIAG_ON__';
const argv = process.argv.slice(2);
const outAt = argv.indexOf('--out');
const allAt = argv.indexOf('--all');
// 旧编号 .2/.5 被 perf-13424-bench.mjs / perf-13424-helpers.mjs / qa 脚本硬编码，保留以兼容。
const FILES = [
  { name: 'inject_narrow.js', legacy: 2, placeholder: false },
  { name: 'inject_glass.js', legacy: 5, placeholder: true },
];
const blocks = [];
let bad = 0;
for (let n = 0; n < FILES.length; n++) {
  const f = FILES[n];
  const fp = path.join(ASSETS, f.name);
  if (!fs.existsSync(fp)) { console.error('找不到资产 ' + fp); process.exit(2); }
  const raw = fs.readFileSync(fp, 'utf8');
  const count = raw.split(PLACEHOLDER).length - 1;
  if (f.placeholder && count !== 1) { console.error('资产 ' + f.name + ' 占位符 ' + PLACEHOLDER + ' 数量应为 1，实际 ' + count); process.exit(2); }
  if (!f.placeholder && count !== 0) { console.error('资产 ' + f.name + ' 不应含占位符，实际 ' + count); process.exit(2); }
  // 语法闸：new Function 编译但不执行（等价 node --check）。占位符先展开成 false（DiagPrefs 默认值），与旧测量口径一致。
  const js = raw.split(PLACEHOLDER).join('false');
  let err = '';
  try { new Function(js); if (count) new Function(raw.split(PLACEHOLDER).join('true')); } catch (e) { err = String(e && e.message); bad++; }
  const lines = raw.split('\n').length;
  console.error('段 ' + (n + 1) + ' assets/' + f.name + '  ' + lines + ' 行  JS ' + js.length + ' 字节' + (count ? '（占位符 ' + PLACEHOLDER + ' ×' + count + '→false/true）' : '') + '  ' + (err ? 'SYNTAX_FAIL: ' + err : 'SYNTAX_OK'));
  blocks.push({ name: f.name, legacy: f.legacy, js });
}
console.error('共 ' + blocks.length + ' 段资产注入 JS，语法错 ' + bad + ' 段');
if (allAt >= 0 && argv[allAt + 1]) {
  for (const b of blocks) fs.writeFileSync(argv[allAt + 1] + '.' + b.legacy + '.js', b.js);
  console.error('写出 ' + argv[allAt + 1] + '.2.js（inject_narrow.js）与 ' + argv[allAt + 1] + '.5.js（inject_glass.js，占位符→false）');
} else if (outAt >= 0 && argv[outAt + 1]) {
  fs.writeFileSync(argv[outAt + 1], blocks[0].js);
} else if (allAt < 0 && outAt < 0) {
  process.stdout.write(blocks[0].js);
}
process.exit(bad ? 1 : 0);
