package com.guanfu.primrouter.controller;

import com.guanfu.primrouter.model.Pair;
import com.guanfu.primrouter.model.Prim;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/*
 * 路由层：只调用 main 分支 Prim 已有的公开方法，不修改任何模型代码。
 * 供 simple.html 使用的精简 REST 接口。
 */
@RestController
@RequestMapping("/api")
public class RouterController {

    private final Prim prim = new Prim();

    public record Message(boolean ok, String message) {}
    public record NodeReq(String name) {}
    public record EdgeReq(String u, String v, Integer weight) {}
    public record Topology(String[] nodes, String[][] edges) {}
    public record TableResult(boolean ok, String src, String[][] rows, String message) {}
    public record RouteResult(boolean reachable, String src, String dst, String nextHop, int distance, String[] path, String message) {}
    public record Step(String type, String node, String from, String to, int weight, int before, int after, boolean improved, String desc) {}
    public record DemoResult(boolean ok, String src, Step[] steps, String message) {}

    /* ---------- 拓扑 ---------- */

    @GetMapping("/topology")
    public synchronized Topology topology() {
        return new Topology(prim.getAllNames(), prim.getAllEdges());
    }

    @PostMapping("/node")
    public synchronized ResponseEntity<Object> addNode(@RequestBody NodeReq req) {
        String name = req.name() == null ? "" : req.name().trim();
        if (name.isEmpty()) return bad("节点名称不能为空");
        if (prim.contains(name)) return bad("路由器已存在：" + name);
        if (!prim.addNode(name, noEdges())) return bad("添加节点失败");
        return okMsg("已添加节点 " + name);
    }

    @DeleteMapping("/node/{name}")
    public synchronized ResponseEntity<Object> deleteNode(@PathVariable String name) {
        if (!prim.deleteNode(name)) return bad("删除节点失败：" + name);
        return okMsg("已删除节点 " + name);
    }

    @PostMapping("/edge")
    public synchronized ResponseEntity<Object> addEdge(@RequestBody EdgeReq req) {
        String u = req.u(), v = req.v();
        if (u == null || v == null) return bad("请选择链路两端节点");
        int w = req.weight() == null ? 0 : req.weight();
        if (w <= 0) return bad("权重必须为正整数");
        if (!prim.contains(u) || !prim.contains(v)) return bad("节点不存在");
        if (u.equals(v)) return bad("两端不能是同一个节点");
        if (!prim.addEdge(u, v, w)) return bad("添加链路失败（可能已存在该链路）");
        return okMsg("已添加链路 " + u + " — " + v);
    }

    @DeleteMapping("/edge")
    public synchronized ResponseEntity<Object> deleteEdge(@RequestParam String u, @RequestParam String v) {
        if (!prim.deleteEdge(u, v)) return bad("删除链路失败：" + u + " — " + v);
        return okMsg("已删除链路 " + u + " — " + v);
    }

    /* ---------- 路由表与最短路径 ---------- */

    @GetMapping("/table")
    public synchronized ResponseEntity<Object> table(@RequestParam String src) {
        if (!prim.contains(src)) return bad("路由器不存在：" + src);
        String[][] rows = prim.getTableRows(src);
        if (rows == null) return bad("路由表不可用：" + src);
        return ResponseEntity.ok(new TableResult(true, src, rows, "查询成功"));
    }

    @GetMapping("/route")
    public synchronized RouteResult route(@RequestParam String src, @RequestParam String dst) {
        if (!prim.contains(src) || !prim.contains(dst)) {
            return new RouteResult(false, src, dst, null, -1, new String[0], "路由器不存在");
        }
        if (src.equals(dst)) {
            return new RouteResult(true, src, dst, src, 0, new String[]{src}, "查询成功");
        }
        int dist = prim.getDistance(src, dst);
        if (dist == -1) {
            return new RouteResult(false, src, dst, null, -1, new String[0], "不可达");
        }
        int max = prim.getAllNames().length;
        String[] buf = new String[max + 1];
        int cnt = 0;
        buf[cnt++] = src;
        String cur = src;
        while (!cur.equals(dst) && cnt <= max) {
            String nxt = prim.getNxtNode(cur, dst);
            if (nxt == null) break;
            buf[cnt++] = nxt;
            cur = nxt;
        }
        String[] path = new String[cnt];
        System.arraycopy(buf, 0, path, 0, cnt);
        return new RouteResult(true, src, dst, prim.getNxtNode(src, dst), dist, path, "查询成功");
    }

    /* ---------- Dijkstra 动态演示序列 ---------- */

    @GetMapping("/demo")
    public synchronized ResponseEntity<Object> demo(@RequestParam String src) {
        if (!prim.contains(src)) return bad("路由器不存在：" + src);
        Step[] steps = trace(src);
        return ResponseEntity.ok(new DemoResult(true, src, steps, "共 " + steps.length + " 步"));
    }

    /* ---------- 示例拓扑 ---------- */

    @PostMapping("/sample")
    public synchronized ResponseEntity<Object> sample() {
        for (String n : prim.getAllNames()) prim.deleteNode(n);
        for (String n : SAMPLE_NODES) prim.addNode(n, noEdges());
        for (String[] e : SAMPLE_EDGES) prim.addEdge(e[0], e[1], Integer.parseInt(e[2]));
        return okMsg("已载入示例拓扑");
    }

    /* ---------- 内部工具 ---------- */

    private static final String[] SAMPLE_NODES = {"R1", "R2", "R3", "R4", "R5", "R6", "R7", "R8"};
    private static final String[][] SAMPLE_EDGES = {
            {"R1", "R2", "4"}, {"R1", "R3", "2"}, {"R2", "R3", "1"}, {"R2", "R4", "5"},
            {"R3", "R4", "8"}, {"R3", "R5", "10"}, {"R4", "R5", "2"}, {"R4", "R6", "6"},
            {"R5", "R6", "3"}, {"R5", "R7", "7"}, {"R6", "R7", "1"}, {"R6", "R8", "4"},
            {"R7", "R8", "5"}
    };

    @SuppressWarnings("unchecked")
    private static Pair<Integer, Integer>[] noEdges() {
        return new Pair[0];
    }

    private static ResponseEntity<Object> okMsg(String message) {
        return ResponseEntity.ok(new Message(true, message));
    }

    private static ResponseEntity<Object> bad(String message) {
        return ResponseEntity.badRequest().body(new Message(false, message));
    }

    private static int indexOf(String[] arr, String target) {
        for (int i = 0; i < arr.length; i++) if (arr[i].equals(target)) return i;
        return -1;
    }

    /* 与 Dijkstra 同源的数组版算法，额外记录每一步 选点/松弛 供前端播放 */
    private Step[] trace(String src) {
        String[] names = prim.getAllNames();
        String[][] edges = prim.getAllEdges();
        int n = names.length;
        int[] dist = new int[n];
        boolean[] used = new boolean[n];
        for (int i = 0; i < n; i++) dist[i] = Integer.MAX_VALUE;
        dist[indexOf(names, src)] = 0;
        Step[] buf = new Step[n + edges.length * 2 + 2];
        int cnt = 0, rounds = 0;
        while (true) {
            int cur = -1;
            for (int i = 0; i < n; i++) {
                if (!used[i] && dist[i] != Integer.MAX_VALUE && (cur == -1 || dist[i] < dist[cur])) cur = i;
            }
            if (cur == -1) {
                buf[cnt++] = new Step("done", null, null, null, 0, 0, 0, false, "算法结束：所有可达节点的最短距离已确定，Dijkstra 完成");
                break;
            }
            used[cur] = true;
            rounds++;
            String cn = names[cur];
            buf[cnt++] = new Step("select", cn, null, null, 0, dist[cur], dist[cur], false,
                    "第 " + rounds + " 轮：未确定节点中 dist 最小的是 " + cn + "（dist=" + dist[cur] + "），确认它的最短距离");
            for (String[] e : edges) {
                int other;
                if (e[0].equals(cn)) other = indexOf(names, e[1]);
                else if (e[1].equals(cn)) other = indexOf(names, e[0]);
                else continue;
                if (other == -1 || used[other]) continue;
                int w = Integer.parseInt(e[2]);
                String on = names[other];
                int before = dist[other];
                long nd = (long) dist[cur] + w;
                boolean improved = nd < before;
                String beforeText = before == Integer.MAX_VALUE ? "∞" : String.valueOf(before);
                String desc = improved
                        ? "松弛边 " + cn + " → " + on + "（权重 " + w + "）：dist[" + cn + "]+" + w + "=" + nd + " < " + beforeText + "，更新 dist[" + on + "]=" + nd
                        : "松弛边 " + cn + " → " + on + "（权重 " + w + "）：dist[" + cn + "]+" + w + "=" + nd + " ≥ " + beforeText + "，不更新";
                if (improved) dist[other] = (int) nd;
                buf[cnt++] = new Step("relax", null, cn, on, w, before, improved ? (int) nd : before, improved, desc);
            }
        }
        Step[] steps = new Step[cnt];
        System.arraycopy(buf, 0, steps, 0, cnt);
        return steps;
    }
}
