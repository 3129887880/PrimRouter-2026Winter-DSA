/* ==========================================================================
   PrimRouter 前端交互逻辑（原生 JS + vis-network）
   ========================================================================== */
"use strict";

const API = "/api";
const EDGE_SEP = "\u0001";

const state = {
  nodes: [],
  edges: [],
  src: null,
  dst: null,
  path: [],
};

/* Dijkstra 动态演示状态 */
const demo = {
  active: false,
  steps: [],
  idx: -1,
  timer: null,
  playing: false,
  src: null,
  dist: new Map(),
  confirmed: new Set(),
  current: null,
  relaxTo: null,
  relaxEdge: null,
  relaxImproved: false,
  treeEdges: new Set(),
};

/* 松弛边上的流动光点 */
const flow = { raf: null, el: null };

let network = null;
let nodesDS = null;
let edgesDS = null;
let lastSignature = "";
let toastTimer = null;

const $ = (id) => document.getElementById(id);

/* ---------- 基础工具 ---------- */

async function request(path, options = {}) {
  const opts = {
    ...options,
    headers: { "Content-Type": "application/json", ...(options.headers || {}) },
  };
  let res;
  try {
    res = await fetch(API + path, opts);
  } catch (e) {
    throw new Error("后端不可达：" + e.message);
  }
  let data = null;
  try {
    data = await res.json();
  } catch (e) {
    /* 非 JSON 响应 */
  }
  if (!res.ok) {
    throw new Error((data && (data.message || data.error)) || "请求失败（HTTP " + res.status + "）");
  }
  return data;
}

function esc(s) {
  return String(s).replace(/[&<>"']/g, (c) => ({
    "&": "&amp;",
    "<": "&lt;",
    ">": "&gt;",
    '"': "&quot;",
    "'": "&#39;",
  }[c]));
}

function toast(msg, ok = true) {
  const el = $("toast");
  el.textContent = msg;
  el.className = "toast show " + (ok ? "ok" : "err");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => {
    el.className = "toast";
  }, 2800);
}

function edgeKey(u, v) {
  return u < v ? u + EDGE_SEP + v : v + EDGE_SEP + u;
}

function nowStr() {
  const d = new Date();
  const p = (n) => String(n).padStart(2, "0");
  return p(d.getHours()) + ":" + p(d.getMinutes()) + ":" + p(d.getSeconds());
}

/* ---------- 下拉框 ---------- */

function fillSelect(el, items, placeholder) {
  const cur = el.value;
  el.innerHTML = "";
  if (placeholder) {
    const o = document.createElement("option");
    o.value = "";
    o.textContent = placeholder;
    el.appendChild(o);
  }
  items.forEach((it) => {
    const o = document.createElement("option");
    o.value = it.value;
    o.textContent = it.label;
    el.appendChild(o);
  });
  if (items.some((it) => it.value === cur)) el.value = cur;
  else if (items.length) el.value = items[0].value;
}

function syncSelectors() {
  const names = state.nodes.map((n) => ({ value: n, label: n }));
  fillSelect($("srcSel"), names);
  fillSelect($("dstSel"), names);
  fillSelect($("delNode"), names);
  fillSelect($("edgeU"), names);
  fillSelect($("edgeV"), names);
  if (state.src && state.nodes.includes(state.src)) $("srcSel").value = state.src;
  if (state.dst && state.nodes.includes(state.dst)) $("dstSel").value = state.dst;

  const edgeOpts = state.edges.map((e, i) => ({
    value: String(i),
    label: e[0] + " — " + e[1] + "（" + e[2] + "）",
  }));
  fillSelect($("edgeSel"), edgeOpts, edgeOpts.length ? null : "（暂无链路）");
}

/* ---------- 拓扑图渲染 ---------- */

function colorOf(bg, border) {
  return {
    background: bg,
    border: border,
    highlight: { background: bg, border: "#ffffff" },
    hover: { background: bg, border: "#ffffff" },
  };
}

const NODE_DEFAULT = colorOf("#172642", "#3b82f6");
const NODE_SRC = colorOf("#0369a1", "#7dd3fc");
const NODE_PATH = colorOf("#b45309", "#fbbf24");
const NODE_CONFIRMED = colorOf("#064e3b", "#34d399");
const EDGE_DEFAULT = { color: { color: "#42536f", highlight: "#7dd3fc", hover: "#7dd3fc" }, width: 2 };
const EDGE_PATH = { color: { color: "#fbbf24", highlight: "#fbbf24", hover: "#fbbf24" }, width: 5 };
const EDGE_RELAX_GOOD = { color: { color: "#34d399", highlight: "#34d399", hover: "#34d399" }, width: 5 };
const EDGE_RELAX_BAD = { color: { color: "#f59e0b", highlight: "#f59e0b", hover: "#f59e0b" }, width: 3 };
const EDGE_TREE = { color: { color: "#2f7d6b", highlight: "#3a9c85", hover: "#3a9c85" }, width: 3 };

function nodeColor(name) {
  if (state.path.includes(name)) return NODE_PATH;
  if (name === state.src) return NODE_SRC;
  return NODE_DEFAULT;
}

function pathEdgeKeys() {
  const set = new Set();
  for (let i = 0; i + 1 < state.path.length; i++) {
    set.add(edgeKey(state.path[i], state.path[i + 1]));
  }
  return set;
}

function edgeStyle(key) {
  return pathEdgeKeys().has(key) ? EDGE_PATH : EDGE_DEFAULT;
}

function initNetwork() {
  nodesDS = new vis.DataSet([]);
  edgesDS = new vis.DataSet([]);
  const options = {
    nodes: {
      shape: "dot",
      size: 24,
      borderWidth: 2,
      color: NODE_DEFAULT,
      font: { color: "#e6edf7", size: 14, face: "Segoe UI, Microsoft YaHei" },
    },
    edges: {
      smooth: false,
      color: EDGE_DEFAULT.color,
      width: 2,
      font: { color: "#a9bcd4", size: 12, strokeWidth: 3, strokeColor: "#0a0f1c", align: "top" },
    },
    physics: {
      enabled: true,
      barnesHut: {
        gravitationalConstant: -1800,
        springLength: 130,
        springConstant: 0.04,
        damping: 0.3,
      },
      stabilization: { iterations: 200, fit: true },
    },
    interaction: { hover: true, dragNodes: true, zoomView: true, tooltipDelay: 200 },
  };
  network = new vis.Network($("network"), { nodes: nodesDS, edges: edgesDS }, options);
  network.on("click", (params) => {
    if (!params.nodes || !params.nodes.length) return;
    const name = String(params.nodes[0]);
    if (demo.active) retargetDemo(name);
    else selectSource(name);
  });
  network.on("stabilizationIterationsDone", () => {
    network.setOptions({ physics: false });
  });
}

function renderNetwork() {
  if (!network) initNetwork();

  const sig =
    state.nodes.join("\u0002") + "||" + state.edges.map((e) => edgeKey(e[0], e[1]) + ":" + e[2]).join("\u0002");
  const structureChanged = sig !== lastSignature;
  lastSignature = sig;

  // 节点：先删后增改
  const aliveNodes = state.nodes;
  const oldNodeIds = nodesDS.getIds().map(String);
  const removedNodes = oldNodeIds.filter((id) => !aliveNodes.includes(id));
  if (removedNodes.length) nodesDS.remove(removedNodes);
  nodesDS.update(
    aliveNodes.map((n) => ({
      id: n,
      label: n,
      color: nodeColor(n),
    }))
  );

  // 边：先删后增改
  const newEdges = state.edges.map((e) => {
    const key = edgeKey(e[0], e[1]);
    const st = edgeStyle(key);
    return {
      id: key,
      from: e[0],
      to: e[1],
      label: String(e[2]),
      color: st.color,
      width: st.width,
    };
  });
  const keep = new Set(newEdges.map((e) => e.id));
  const removedEdges = edgesDS.getIds().filter((id) => !keep.has(id));
  if (removedEdges.length) edgesDS.remove(removedEdges);
  edgesDS.update(newEdges);

  if (structureChanged && state.nodes.length) {
    network.setOptions({ physics: true });
    network.stabilize(160);
  }
}

function updateNetworkColors() {
  if (!nodesDS) return;
  nodesDS.update(state.nodes.map((n) => ({ id: n, color: nodeColor(n) })));
  edgesDS.update(
    state.edges.map((e) => {
      const key = edgeKey(e[0], e[1]);
      const st = edgeStyle(key);
      return { id: key, color: st.color, width: st.width };
    })
  );
}

/* ---------- 拓扑数据 ---------- */

async function loadTopology() {
  if (demo.active) exitDemo();
  const t = await request("/topology");
  state.nodes = t.nodes || [];
  state.edges = t.edges || [];

  if (!state.src || !state.nodes.includes(state.src)) state.src = state.nodes[0] || null;
  if (!state.dst || !state.nodes.includes(state.dst)) {
    state.dst = state.nodes[1] || state.nodes[0] || null;
  }
  state.path = [];

  syncSelectors();
  renderNetwork();
  updateStatLine();
  clearRouteResult();
  await refreshTable();
}

function updateStatLine() {
  $("statLine").textContent =
    "路由器 " + state.nodes.length + " · 链路 " + state.edges.length + " · 最近刷新 " + nowStr();
}

/* ---------- 路由表 ---------- */

function clearTable() {
  $("tableSrc").textContent = "源节点：未选择";
  $("tableCount").textContent = "0 条";
  $("tableBody").innerHTML = '<tr><td colspan="3" class="muted center">请选择源节点</td></tr>';
}

async function refreshTable() {
  if (!state.src) {
    clearTable();
    return;
  }
  const src = state.src;
  try {
    const data = await request("/table?src=" + encodeURIComponent(src));
    $("tableSrc").textContent = "源节点：" + src;
    if (!data.ok || !data.rows) {
      $("tableCount").textContent = "0 条";
      $("tableBody").innerHTML = '<tr><td colspan="3" class="muted center">' + esc(data.message || "暂无路由") + "</td></tr>";
      return;
    }
    const rows = data.rows;
    $("tableCount").textContent = rows.length + " 条";
    if (!rows.length) {
      $("tableBody").innerHTML = '<tr><td colspan="3" class="muted center">该路由器没有可达的其他节点</td></tr>';
      return;
    }
    $("tableBody").innerHTML = rows
      .map(
        (r) =>
          '<tr data-dest="' + esc(r[0]) + '"><td>' + esc(r[0]) + "</td><td>" + esc(r[1]) + "</td><td>" + esc(r[2]) + "</td></tr>"
      )
      .join("");
  } catch (e) {
    toast(e.message, false);
  }
  updateStatLine();
}

/* ---------- 路径查询 ---------- */

function clearRouteResult() {
  const el = $("routeResult");
  el.className = "route-result muted";
  el.textContent = "选择源节点与目的节点后点击“查询”，将展示 Dijkstra 最短路径并在图中高亮";
}

async function queryRoute() {
  if (demo.active) exitDemo();
  const src = $("srcSel").value;
  const dst = $("dstSel").value;
  if (!src || !dst) {
    toast("请先选择源节点与目的节点", false);
    return;
  }
  state.src = src;
  state.dst = dst;
  try {
    const r = await request("/route?src=" + encodeURIComponent(src) + "&dst=" + encodeURIComponent(dst));
    const el = $("routeResult");
    if (r.reachable) {
      state.path = r.path || [];
      const chips = state.path
        .map((p) => '<span class="path-chip">' + esc(p) + "</span>")
        .join('<span class="arrow">→</span>');
      el.className = "route-result route-ok";
      el.innerHTML =
        '<div>下一跳 <b>' +
        esc(r.nextHop) +
        "</b> · 总代价 <b>" +
        r.distance +
        "</b>" +
        (state.path.length > 1 ? "" : "（" + esc(r.message) + "）") +
        "</div>" +
        (state.path.length > 1 ? '<div class="path-chips">' + chips + "</div>" : "");
    } else {
      state.path = [];
      el.className = "route-result route-err";
      el.textContent = r.message || "不可达";
    }
    updateNetworkColors();
  } catch (e) {
    toast(e.message, false);
  }
}

function selectSource(name) {
  if (!state.nodes.includes(name)) return;
  if (demo.active) exitDemo();
  state.src = name;
  $("srcSel").value = name;
  state.path = [];
  clearRouteResult();
  updateNetworkColors();
  refreshTable();
}

/* ---------- 拓扑修改 ---------- */

async function mutate(fn) {
  try {
    const r = await fn();
    toast((r && r.message) || (r && r.ok ? "操作成功" : "操作失败"), !!(r && r.ok));
    await loadTopology();
  } catch (e) {
    toast(e.message, false);
  }
}

function readInt(el) {
  const v = parseInt(el.value, 10);
  return Number.isFinite(v) ? v : NaN;
}

function bindTopoButtons() {
  $("btnAddNode").addEventListener("click", () => {
    const name = $("nodeName").value.trim();
    if (!name) {
      toast("请输入路由器名称", false);
      return;
    }
    mutate(async () => {
      const r = await request("/node", { method: "POST", body: JSON.stringify({ name }) });
      if (r.ok) $("nodeName").value = "";
      return r;
    });
  });

  $("btnDelNode").addEventListener("click", () => {
    const name = $("delNode").value;
    if (!name) {
      toast("没有可删除的路由器", false);
      return;
    }
    mutate(() => request("/node/" + encodeURIComponent(name), { method: "DELETE" }));
  });

  $("btnAddEdge").addEventListener("click", () => {
    const u = $("edgeU").value;
    const v = $("edgeV").value;
    const weight = readInt($("edgeW"));
    if (!u || !v) {
      toast("请先添加路由器", false);
      return;
    }
    if (!Number.isFinite(weight) || weight <= 0) {
      toast("权重必须为正整数", false);
      return;
    }
    mutate(() => request("/edge", { method: "POST", body: JSON.stringify({ u, v, weight }) }));
  });

  $("btnUpdateEdge").addEventListener("click", () => {
    const idx = parseInt($("edgeSel").value, 10);
    const edge = state.edges[idx];
    const weight = readInt($("newW"));
    if (!edge) {
      toast("请选择要修改的链路", false);
      return;
    }
    if (!Number.isFinite(weight) || weight <= 0) {
      toast("权重必须为正整数", false);
      return;
    }
    mutate(() =>
      request("/edge", { method: "PUT", body: JSON.stringify({ u: edge[0], v: edge[1], weight }) })
    );
  });

  $("btnDelEdge").addEventListener("click", () => {
    const idx = parseInt($("edgeSel").value, 10);
    const edge = state.edges[idx];
    if (!edge) {
      toast("请选择要删除的链路", false);
      return;
    }
    mutate(() =>
      request("/edge?u=" + encodeURIComponent(edge[0]) + "&v=" + encodeURIComponent(edge[1]), {
        method: "DELETE",
      })
    );
  });

  $("btnSample").addEventListener("click", () => mutate(() => request("/sample", { method: "POST" })));

  $("btnReset").addEventListener("click", () => mutate(() => request("/reset", { method: "POST" })));

  $("btnRandom").addEventListener("click", () => {
    const nodes = readInt($("randN"));
    const density = parseFloat($("randD").value);
    const maxWeight = readInt($("randW"));
    if (!Number.isFinite(nodes) || nodes < 2 || nodes > 60) {
      toast("节点数需在 2~60 之间", false);
      return;
    }
    if (!Number.isFinite(density) || density <= 0 || density > 1) {
      toast("连接密度需在 (0, 1] 之间", false);
      return;
    }
    if (!Number.isFinite(maxWeight) || maxWeight < 1) {
      toast("最大权重需为正整数", false);
      return;
    }
    mutate(() =>
      request("/random", { method: "POST", body: JSON.stringify({ nodes, density, maxWeight }) })
    );
  });

  $("btnRoute").addEventListener("click", queryRoute);

  $("btnClearRoute").addEventListener("click", () => {
    state.path = [];
    clearRouteResult();
    updateNetworkColors();
  });

  $("srcSel").addEventListener("change", () => selectSource($("srcSel").value));

  $("tableBody").addEventListener("click", (e) => {
    const tr = e.target.closest("tr[data-dest]");
    if (!tr) return;
    const dest = tr.getAttribute("data-dest");
    $("dstSel").value = dest;
    queryRoute();
  });
}

/* ---------- 性能评估 ---------- */

async function runBenchmark() {
  const raw = $("benchSizes").value.trim();
  const parts = raw.split(/[,，\s]+/).filter(Boolean);
  const sizes = parts.map((s) => parseInt(s, 10));
  if (!sizes.length || sizes.some((n) => !Number.isFinite(n))) {
    toast("节点规模格式不正确，应形如 10,20,40", false);
    return;
  }
  const density = parseFloat($("benchDensity").value);
  const maxWeight = readInt($("benchMaxW"));
  const trials = readInt($("benchTrials"));
  const distribution = $("benchDist").value;

  const btn = $("btnBench");
  btn.disabled = true;
  btn.textContent = "评估中…";
  try {
    const r = await request("/benchmark", {
      method: "POST",
      body: JSON.stringify({ sizes, density, maxWeight, trials, distribution }),
    });
    if (!r.ok) {
      toast(r.message || "评估失败", false);
      $("benchNote").textContent = r.message || "评估失败";
      return;
    }
    const rows = r.rows || [];
    $("benchBody").innerHTML = rows
      .map(
        (row) =>
          "<tr><td>" +
          row.nodes +
          "</td><td>" +
          row.edges +
          '</td><td>' +
          row.avgMs.toFixed(3) +
          '</td><td class="' +
          (row.ok ? "ok-tag" : "bad-tag") +
          '">' +
          (row.ok ? "通过" : "失败") +
          "</td></tr>"
      )
      .join("");
    const maxMs = Math.max(...rows.map((x) => x.avgMs), 0.000001);
    $("benchBars").innerHTML = rows
      .map((row) => {
        const pct = Math.max(2, Math.round((row.avgMs / maxMs) * 100));
        return (
          '<div class="bar-row"><span>' +
          row.nodes +
          " 节点</span>" +
          '<div class="bar-track"><div class="bar-fill" style="width:' +
          pct +
          '%"></div></div>' +
          '<span class="bar-val">' +
          row.avgMs.toFixed(3) +
          " ms</span></div>"
        );
      })
      .join("");
    $("benchNote").textContent =
      "密度 " +
      density +
      " · 权重上限 " +
      maxWeight +
      " · 重复 " +
      trials +
      " 次 · " +
      (distribution === "skewed" ? "偏态分布" : "均匀分布") +
      " · 校验全部通过即为正确";
    toast(r.message || "评估完成", true);
  } catch (e) {
    toast(e.message, false);
    $("benchNote").textContent = e.message;
  } finally {
    btn.disabled = false;
    btn.textContent = "开始评估";
  }
}

/* ---------- Dijkstra 动态演示 ---------- */

function demoNodeColor(n) {
  if (n === demo.current) return NODE_SRC;
  if (n === demo.relaxTo && demo.relaxImproved) return NODE_PATH;
  if (demo.confirmed.has(n)) return NODE_CONFIRMED;
  return NODE_DEFAULT;
}

function demoLabel(n) {
  const d = demo.dist.has(n) ? demo.dist.get(n) : Infinity;
  return n + "\n" + (d === Infinity ? "∞" : String(d));
}

function renderDemoFrame() {
  if (!nodesDS) return;
  nodesDS.update(
    state.nodes.map((n) => ({
      id: n,
      label: demo.active ? demoLabel(n) : n,
      color: demo.active ? demoNodeColor(n) : nodeColor(n),
    }))
  );
  edgesDS.update(
    state.edges.map((e) => {
      const key = edgeKey(e[0], e[1]);
      if (demo.active && demo.relaxEdge === key) {
        const st = demo.relaxImproved ? EDGE_RELAX_GOOD : EDGE_RELAX_BAD;
        return { id: key, color: st.color, width: st.width };
      }
      if (demo.active && demo.treeEdges.has(key)) {
        return { id: key, color: EDGE_TREE.color, width: EDGE_TREE.width };
      }
      const st = edgeStyle(key);
      return { id: key, color: st.color, width: st.width };
    })
  );
}

/* 从第 0 步累计到第 i 步（i = -1 为初始帧） */
function applyDemoStep(i) {
  if (!demo.active) return;
  const d = new Map();
  state.nodes.forEach((n) => d.set(n, Infinity));
  if (demo.src) d.set(demo.src, 0);
  const confirmed = new Set();
  const treeMap = new Map();
  let current = null;
  let relaxTo = null;
  let relaxEdge = null;
  let relaxImproved = false;

  for (let j = 0; j <= i; j++) {
    const s = demo.steps[j];
    if (s.type === "select") {
      confirmed.add(s.node);
      current = s.node;
      relaxTo = null;
      relaxEdge = null;
      relaxImproved = false;
    } else if (s.type === "relax") {
      current = s.from;
      relaxTo = s.to;
      relaxImproved = !!s.improved;
      relaxEdge = edgeKey(s.from, s.to);
      if (s.improved) {
        d.set(s.to, s.after);
        treeMap.set(s.to, relaxEdge);
      }
    } else {
      current = null;
      relaxTo = null;
      relaxEdge = null;
      relaxImproved = false;
    }
  }

  demo.dist = d;
  demo.confirmed = confirmed;
  demo.current = current;
  demo.relaxTo = relaxTo;
  demo.relaxEdge = relaxEdge;
  demo.relaxImproved = relaxImproved;
  demo.treeEdges = new Set(treeMap.values());
  demo.idx = i;

  $("demoProgress").textContent = (i < 0 ? 0 : i + 1) + " / " + demo.steps.length;
  $("demoDesc").textContent =
    i < 0
      ? "初始状态：dist[" + demo.src + "] = 0，其余节点为 ∞。浅绿色边表示已进入当前最短路径树。点击「播放」或「下一步」开始演示。"
      : demo.steps[i].desc;
  renderDemoFrame();

  const s = i >= 0 ? demo.steps[i] : null;
  if (s && s.type === "relax") {
    playFlow(s.from, s.to, s.improved ? "#34d399" : "#f59e0b", flowDuration());
  } else {
    stopFlow();
  }
}

function stopDemoTimer() {
  if (demo.timer) {
    clearInterval(demo.timer);
    demo.timer = null;
  }
  demo.playing = false;
  stopFlow();
  const btn = $("btnDemoPlay");
  if (btn) btn.textContent = "▶ 播放";
}

function flowDuration() {
  const sp = parseInt($("demoSpeed").value, 10) || 1200;
  return Math.max(450, Math.min(1000, Math.round(sp * 0.8)));
}

function ensureFlowDot() {
  if (!flow.el) {
    flow.el = document.createElement("div");
    flow.el.className = "flow-dot";
    $("network").appendChild(flow.el);
  }
  return flow.el;
}

function stopFlow() {
  if (flow.raf) {
    cancelAnimationFrame(flow.raf);
    flow.raf = null;
  }
  if (flow.el) flow.el.style.opacity = "0";
}

/* 让光点沿 from → to 的边流动一次 */
function playFlow(from, to, colorHex, durationMs) {
  stopFlow();
  if (!network || !from || !to) return;
  const el = ensureFlowDot();
  el.style.background = colorHex;
  el.style.boxShadow = "0 0 12px 5px " + colorHex + "99";
  el.style.opacity = "1";
  const dur = durationMs || 800;
  const start = performance.now();

  const frame = (now) => {
    const pos = network.getPositions([from, to]);
    const a = pos[from];
    const b = pos[to];
    if (!a || !b) {
      el.style.opacity = "0";
      flow.raf = null;
      return;
    }
    const p1 = network.canvasToDOM(a);
    const p2 = network.canvasToDOM(b);
    const t = Math.min(1, (now - start) / dur);
    const e = t < 0.5 ? 2 * t * t : 1 - Math.pow(-2 * t + 2, 2) / 2;
    el.style.left = p1.x + (p2.x - p1.x) * e + "px";
    el.style.top = p1.y + (p2.y - p1.y) * e + "px";
    el.style.transform =
      "translate(-50%, -50%) scale(" + (0.75 + 0.5 * Math.sin(Math.PI * t)) + ")";
    if (t < 1) {
      flow.raf = requestAnimationFrame(frame);
    } else {
      el.style.opacity = "0";
      flow.raf = null;
    }
  };
  flow.raf = requestAnimationFrame(frame);
}

function startDemoTimer() {
  stopDemoTimer();
  if (!demo.active) return;
  demo.playing = true;
  $("btnDemoPlay").textContent = "⏸ 暂停";
  const speed = parseInt($("demoSpeed").value, 10) || 1200;
  demo.timer = setInterval(() => {
    if (demo.idx >= demo.steps.length - 1) {
      stopDemoTimer();
      return;
    }
    applyDemoStep(demo.idx + 1);
  }, speed);
}

async function startDemo() {
  const src = state.src;
  if (!src) {
    toast("请先选择源节点", false);
    return;
  }
  let data;
  try {
    data = await request("/demo?src=" + encodeURIComponent(src));
  } catch (e) {
    toast(e.message, false);
    return;
  }
  if (!data.ok || !data.steps || !data.steps.length) {
    toast(data.message || "无法演示", false);
    return;
  }
  stopDemoTimer();
  demo.active = true;
  demo.steps = data.steps;
  demo.src = src;
  demo.idx = -1;
  $("demoPanel").classList.remove("hidden");
  $("routeCard").classList.add("hidden");
  $("demoSrcBadge").textContent = "源：" + src;
  state.path = [];
  clearRouteResult();
  updateNetworkColors();
  applyDemoStep(-1);
  startDemoTimer();
}

function exitDemo() {
  stopDemoTimer();
  if (!demo.active) return;
  demo.active = false;
  demo.steps = [];
  demo.idx = -1;
  demo.current = null;
  demo.relaxTo = null;
  demo.relaxEdge = null;
  demo.relaxImproved = false;
  demo.treeEdges = new Set();
  $("demoPanel").classList.add("hidden");
  $("routeCard").classList.remove("hidden");
  renderNetwork();
  updateNetworkColors();
}

/* 演示中点击节点：直接以该节点为源点重新演示 */
async function retargetDemo(name) {
  if (!state.nodes.includes(name)) return;
  state.src = name;
  $("srcSel").value = name;
  state.path = [];
  clearRouteResult();
  updateNetworkColors();
  refreshTable();
  await startDemo();
}

function bindDemoControls() {
  $("btnDemo").addEventListener("click", startDemo);
  $("btnDemoPlay").addEventListener("click", () => {
    if (!demo.active) return;
    if (demo.playing) {
      stopDemoTimer();
    } else {
      if (demo.idx >= demo.steps.length - 1) applyDemoStep(-1);
      startDemoTimer();
    }
  });
  $("btnDemoNext").addEventListener("click", () => {
    if (!demo.active) return;
    stopDemoTimer();
    if (demo.idx < demo.steps.length - 1) applyDemoStep(demo.idx + 1);
  });
  $("btnDemoPrev").addEventListener("click", () => {
    if (!demo.active) return;
    stopDemoTimer();
    applyDemoStep(Math.max(-1, demo.idx - 1));
  });
  $("btnDemoExit").addEventListener("click", exitDemo);
  $("demoSpeed").addEventListener("change", () => {
    if (demo.active && demo.playing) startDemoTimer();
  });
}

/* ---------- 页签与初始化 ---------- */

function bindTabs() {
  document.querySelectorAll(".tab").forEach((btn) => {
    btn.addEventListener("click", () => {
      document.querySelectorAll(".tab").forEach((b) => b.classList.toggle("active", b === btn));
      document.querySelectorAll(".tab-panel").forEach((p) => {
        p.classList.toggle("active", p.id === btn.dataset.tab);
      });
      if (btn.dataset.tab === "tab-topo" && network) {
        setTimeout(() => network.redraw(), 60);
      }
    });
  });
}

async function init() {
  bindTabs();
  bindTopoButtons();
  bindDemoControls();
  $("btnBench").addEventListener("click", runBenchmark);

  try {
    const t = await request("/topology");
    if ((t.nodes || []).length === 0 && (t.edges || []).length === 0) {
      await request("/sample", { method: "POST" });
    }
  } catch (e) {
    toast(e.message, false);
    return;
  }
  try {
    await loadTopology();
  } catch (e) {
    toast(e.message, false);
  }
}

if (document.readyState === "loading") {
  document.addEventListener("DOMContentLoaded", init);
} else {
  init();
}
