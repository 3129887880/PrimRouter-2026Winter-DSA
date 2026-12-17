package com.guanfu.primrouter.controller;

import com.guanfu.primrouter.model.Prim;
import com.guanfu.primrouter.model.Pair;
import com.guanfu.primrouter.model.Dijkstra;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@RestController
@RequestMapping("/api")
public class RouterController {
    private final Prim prim = new Prim();

    // 获取拓扑关系
    public record Topology(String[] nodes, String[][] edges) {}
    @GetMapping("/topology")
    public synchronized Topology topology() {
        return new Topology(prim.getAllNames(), prim.getAllEdges());
    }

    // 加点
    public record NodeReq(String name) {}
    @PostMapping("/node")
    @SuppressWarnings("unchecked")
    public synchronized boolean addNode(@RequestBody NodeReq req) {
        if(req.name()== null || req.name().trim().isEmpty()) return false;
        return prim.addNode(req.name(), new Pair[0]);
    }
    // 删点
    @DeleteMapping("/node/{name}")
    public synchronized boolean deleteNode(@PathVariable String name) {
        return prim.deleteNode(name);
    }

    // 加边
    public record EdgeReq(String u, String v, Integer weight) {}
    @PostMapping("/edge")
    public synchronized boolean postMethodName(@RequestBody EdgeReq req) {
        return prim.addEdge(req.u(), req.v(), req.weight());
    }
    // 删边
    @DeleteMapping("/edge")
    public synchronized boolean deleteEdge(@RequestParam String u, @RequestParam String v) {
        return prim.deleteEdge(u, v);
    }

    // 取路由表
    @GetMapping("/table")
    public synchronized String[][] table(@RequestParam String src) {
        return prim.getTableRows(src);
    }

    // 追踪Dijkstra
    public record Step(String type, String from, String to, int before, int after, boolean improved) {}
    @GetMapping("/demo")
    public synchronized Step[] demo(@RequestParam String src) {
        if (!prim.trace(src)) return new Step[0];
        Step[] steps = new Step[Dijkstra.traceCnt];
        for (int i = 0; i < steps.length; i++) {
            String to = Dijkstra.traceTo[i];
            steps[i] = new Step(to == null ? "select" : "relax",
                    Dijkstra.traceFrom[i], to,
                    Dijkstra.traceBefore[i], Dijkstra.traceAfter[i],
                    Dijkstra.traceAfter[i] < Dijkstra.traceBefore[i]);
        }
        return steps;
    }


    // 最短路径
    public record Route(boolean reachable, int distance, String[] path) {}
    @GetMapping("/route")
    public synchronized Route route(@RequestParam String src, @RequestParam String dst) {
        int dist = prim.getDistance(src, dst);
        if (dist == -1) return new Route(false, -1, new String[0]);
        String[] buf = new String[prim.getAllNames().length + 1];
        int cnt = 0;
        String cur = src;
        buf[cnt++] = cur;
        while (!cur.equals(dst)) {
            cur = prim.getNxtNode(cur, dst);
            buf[cnt++] = cur;
        }
        String[] path = new String[cnt];
        System.arraycopy(buf, 0, path, 0, cnt);
        return new Route(true, dist, path);
    }

    // 拓扑样例
    private static final String[] SAMPLE_NODES = {"R1", "R2", "R3", "R4", "R5", "R6", "R7", "R8"};
    private static final String[][] SAMPLE_EDGES = {
        {"R1", "R2", "4"}, {"R1", "R3", "2"}, {"R2", "R3", "1"}, {"R2", "R4", "5"},
        {"R3", "R4", "8"}, {"R3", "R5", "10"}, {"R4", "R5", "2"}, {"R4", "R6", "6"},
        {"R5", "R6", "3"}, {"R5", "R7", "7"}, {"R6", "R7", "1"}, {"R6", "R8", "4"},
        {"R7", "R8", "5"}
    };

    @PostMapping("/sample")
    @SuppressWarnings("unchecked")
    public synchronized void sample() {
        for (String n : prim.getAllNames()) prim.deleteNode(n);
        for (String n : SAMPLE_NODES) prim.addNode(n, new Pair[0]);
        for (String[] e : SAMPLE_EDGES) prim.addEdge(e[0], e[1], Integer.parseInt(e[2]));
    }
    
}
