(function(){
  if (window.__perf) return;
  var P = window.__perf = {
    t0: performance.now(), cur: null,
    intervals: {}, timeouts: {}, rafs: {}, observers: {},
    longtasks: [], errors: [], genLog: [],
    native: { barShow: [], saveSess: [] }
  };
  var now = performance.now.bind(performance);
  P.now = now;
  function getRec(kind, key, extra){
    var bag = P[kind]; var r = bag[key];
    if (!r) { r = bag[key] = { key: key, calls: 0, totalMs: 0, maxMs: 0, api: {}, qsaSel: {} }; }
    if (extra) for (var k in extra) if (Object.prototype.hasOwnProperty.call(extra, k) && r[k] === undefined) r[k] = extra[k];
    return r;
  }
  P.reset = function(){
    P.t0 = now();
    ['intervals','timeouts','rafs','observers'].forEach(function(kind){
      var bag = P[kind];
      for (var k in bag) { var r = bag[k]; r.calls = 0; r.totalMs = 0; r.maxMs = 0; r.api = {}; r.qsaSel = {}; if (kind === 'observers') { r.records = 0; r.maxRecords = 0; } }
    });
    P.longtasks.length = 0; P.errors.length = 0; P.genLog.length = 0;
    P.native.barShow.length = 0; P.native.saveSess.length = 0;
    P.pageMO.calls = 0; P.pageMO.records = 0; P.pageMO.childList = 0; P.pageMO.attrs = 0; P.pageMO.charData = 0;
  };
  function countApi(key, arg0){
    var c = P.cur; if (!c) return;
    c.api[key] = (c.api[key] || 0) + 1;
    if (key === 'qsa') { var s = String(arg0).slice(0, 140); c.qsaSel[s] = (c.qsaSel[s] || 0) + 1; }
  }
  function wrapProto(obj, name, key, selArg){
    var orig = obj && obj[name];
    if (typeof orig !== 'function') return;
    obj[name] = function(){ countApi(key, selArg ? arguments[0] : undefined); return orig.apply(this, arguments); };
  }
  try {
    wrapProto(Document.prototype, 'querySelectorAll', 'qsa', true);
    wrapProto(Element.prototype, 'querySelectorAll', 'qsa', true);
    wrapProto(Document.prototype, 'querySelector', 'qs', false);
    wrapProto(Element.prototype, 'querySelector', 'qs', false);
    wrapProto(Document.prototype, 'getElementById', 'gebi', false);
    wrapProto(Element.prototype, 'getBoundingClientRect', 'gbcr', false);
    wrapProto(Element.prototype, 'getAttribute', 'getAttr', false);
    wrapProto(CSSStyleDeclaration.prototype, 'setProperty', 'setProp', false);
    wrapProto(CSSStyleDeclaration.prototype, 'removeProperty', 'rmProp', false);
    var _gcs = window.getComputedStyle;
    window.getComputedStyle = function(){ countApi('gcs', undefined); return _gcs.apply(window, arguments); };
  } catch (e) { P.errors.push('wrap:' + e.message); }
  var fnMeta = new WeakMap();
  function meta(fn){
    if (typeof fn !== 'function') return { name: '', src: String(fn).slice(0, 90) };
    var m = fnMeta.get(fn);
    if (!m) { m = { name: fn.name || '', src: String(fn).replace(/\s+/g, ' ').slice(0, 90) }; fnMeta.set(fn, m); }
    return m;
  }
  var _si = window.setInterval, _ci = window.clearInterval;
  window.setInterval = function(fn, delay){
    var m = meta(fn); var key = delay + '|' + m.name + '|' + m.src;
    var rec = getRec('intervals', key, { delay: delay, name: m.name, src: m.src });
    var wrapped = function(){
      var prev = P.cur; P.cur = rec; var t = now();
      try { return fn.apply(this, arguments); }
      finally { var dt = now() - t; rec.calls++; rec.totalMs += dt; if (dt > rec.maxMs) rec.maxMs = dt; P.cur = prev; }
    };
    var id = _si.call(window, wrapped, delay); rec.id = id; return id;
  };
  window.clearInterval = function(id){ var bag = P.intervals; for (var k in bag) if (bag[k].id === id) bag[k].clearedAt = now(); return _ci.call(window, id); };
  var _st = window.setTimeout, _ct = window.clearTimeout;
  window.setTimeout = function(fn, delay){
    if (typeof fn !== 'function') return _st.apply(window, arguments);
    var m = meta(fn); var key = delay + '|' + m.name + '|' + m.src;
    var rec = getRec('timeouts', key, { delay: delay, name: m.name, src: m.src });
    var args = Array.prototype.slice.call(arguments, 2);
    var wrapped = function(){
      var prev = P.cur; P.cur = rec; var t = now();
      try { return fn.apply(this, args); }
      finally { var dt = now() - t; rec.calls++; rec.totalMs += dt; if (dt > rec.maxMs) rec.maxMs = dt; P.cur = prev; }
    };
    return _st.call(window, wrapped, delay);
  };
  window.clearTimeout = function(id){ return _ct.call(window, id); };
  var _raf = window.requestAnimationFrame;
  window.requestAnimationFrame = function(fn){
    var m = meta(fn); var key = m.name + '|' + m.src;
    var rec = getRec('rafs', key, { name: m.name, src: m.src });
    return _raf.call(window, function(ts){
      var prev = P.cur; P.cur = rec; var t = now();
      try { return fn(ts); }
      finally { var dt = now() - t; rec.calls++; rec.totalMs += dt; if (dt > rec.maxMs) rec.maxMs = dt; P.cur = prev; }
    });
  };
  var _MO = window.MutationObserver;
  function WrappedMO(cb){
    var m = meta(cb); var key = m.name + '|' + m.src;
    var rec = getRec('observers', key, { name: m.name, src: m.src });
    rec.createdAt = now();
    var wrapped = function(ms, obs){
      var prev = P.cur; P.cur = rec; var t = now();
      try { return cb.call(this, ms, obs); }
      finally { var dt = now() - t; rec.calls++; rec.totalMs += dt; if (dt > rec.maxMs) rec.maxMs = dt; rec.records += ms.length; if (ms.length > rec.maxRecords) rec.maxRecords = ms.length; P.cur = prev; }
    };
    var o = new _MO(wrapped); rec.observer = o; return o;
  }
  WrappedMO.prototype = _MO.prototype;
  window.MutationObserver = WrappedMO;
  try {
    P.pageMO = { calls: 0, records: 0, childList: 0, attrs: 0, charData: 0 };
    var pmo = new _MO(function(ms){
      P.pageMO.calls++;
      for (var i = 0; i < ms.length; i++) { var m = ms[i]; P.pageMO.records++; if (m.type === 'childList') P.pageMO.childList++; else if (m.type === 'attributes') P.pageMO.attrs++; else P.pageMO.charData++; }
    });
    pmo.observe(document.documentElement, { childList: true, subtree: true, attributes: true, characterData: true });
    P.pageMOObserver = pmo;
  } catch (e) { P.errors.push('pageMO:' + e.message); }
  try {
    var po = new PerformanceObserver(function(list){
      var es = list.getEntries();
      for (var i = 0; i < es.length; i++) P.longtasks.push({ start: Math.round(es[i].startTime), dur: Math.round(es[i].duration * 10) / 10, name: es[i].name });
    });
    po.observe({ entryTypes: ['longtask'] });
    P.po = po;
  } catch (e) { P.errors.push('po:' + e.message); }
  window.addEventListener('error', function(ev){ P.errors.push({ kind: 'error', msg: String(ev.message || '').slice(0, 200) }); });
  window.addEventListener('unhandledrejection', function(ev){ P.errors.push({ kind: 'rejection', msg: String(ev.reason || '').slice(0, 200) }); });
  var _gen = (typeof window.__abpGen === 'number') ? window.__abpGen : 0;
  try {
    Object.defineProperty(window, '__abpGen', {
      configurable: true,
      get: function(){ return _gen; },
      set: function(v){ _gen = v; P.genLog.push({ t: Math.round((now() - P.t0) * 10) / 10, v: v }); }
    });
  } catch (e) { P.errors.push('genSpy:' + e.message); }
  P.snap = function(){
    var o = { at: Math.round((now() - P.t0) * 10) / 10, gen: _gen, genLog: P.genLog.slice() };
    var kinds = ['intervals','timeouts','rafs','observers'];
    for (var ki = 0; ki < kinds.length; ki++) {
      var kind = kinds[ki]; o[kind] = [];
      for (var k in P[kind]) {
        var r = P[kind][k];
        o[kind].push({ key: r.key, delay: r.delay, name: r.name, src: r.src, calls: r.calls, totalMs: Math.round(r.totalMs * 1000) / 1000, maxMs: Math.round(r.maxMs * 1000) / 1000, avgMs: r.calls ? Math.round(r.totalMs / r.calls * 1000) / 1000 : 0, records: r.records || 0, maxRecords: r.maxRecords || 0, api: r.api, qsaSel: r.qsaSel });
      }
    }
    o.longtasks = P.longtasks.slice();
    o.errors = P.errors.slice();
    o.pageMO = { calls: P.pageMO.calls, records: P.pageMO.records, childList: P.pageMO.childList, attrs: P.pageMO.attrs, charData: P.pageMO.charData };
    o.native = JSON.parse(JSON.stringify(P.native));
    return o;
  };
})();
