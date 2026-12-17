package com.guanfu.primrouter.controller;

import com.guanfu.primrouter.model.Prim;
import com.guanfu.primrouter.model.Pair;
import com.guanfu.primrouter.model.Dijkstra;
import com.guanfu.primrouter.model.Assessment;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/*
================================== 以下为RouterController可调用函数说明 ==================================

说明：REST 接口层，只调 Prim 的公开方法；所有接口都 synchronized，一次只处理一个请求，
      免得 Prim 和 Dijkstra 的静态 trace 数组被并发改掉。

7-1 获取拓扑接口
函数名：    GET /api/topology;
参数说明：  无。
说明：      返回 Topology{nodes, edges}，nodes 为激活顶点名称，edges 每行为 [起点, 终点, 权重]。

7-2 添加顶点接口
函数名：    POST /api/node;
参数说明：  请求体 NodeReq 里的 name。
说明：      name 为空或纯空格返回 false，否则调 prim.addNode 并返回结果。

7-3 删除顶点接口
函数名：    DELETE /api/node/{name};
参数说明：  地址里的 name。
说明：      调 prim.deleteNode 并返回结果。

7-4 添加链路接口
函数名：    POST /api/edge;
参数说明：  请求体 EdgeReq 里的 u、v、weight。
说明：      weight 为空或不大于 0 返回 false，否则调 prim.addEdge 并返回结果。

7-5 删除链路接口
函数名：    DELETE /api/edge?u=...&v=...;
参数说明：  地址里的 u、v。
说明：      调 prim.deleteEdge 并返回结果。

7-6 修改链路权重接口
函数名：    PUT /api/edge;
参数说明：  请求体 EdgeReq 里的 u、v、weight。
说明：      u/v 为空、weight 为空或不大于 0 返回 false，否则调 prim.updateWeight 并返回结果。

7-7 获取路由表接口
函数名：    GET /api/table?src=...;
参数说明：  地址里的 src（源顶点名）。
说明：      返回 prim.getTableRows(src) 的二维数组（每行 目的、下一跳、距离），节点不存在返回 null。

7-8 Dijkstra 演示接口
函数名：    GET /api/demo?src=...;
参数说明：  地址里的 src（源顶点名）。
说明：      先 prim.trace(src) 刷新 Dijkstra 静态 trace 数组，再转为 Step[] 返回；
            type 为 select 或 relax，select 步 to 为 null，improved 为 after < before；
            src 不存在返回空数组。

7-9 最短路径接口
函数名：    GET /api/route?src=...&dst=...;
参数说明：  地址里的 src、dst（顶点名称）。
说明：      返回 Route{reachable, distance, path}；不可达时 reachable=false；
            可达时从 src 反复取 prim.getNxtNode(cur, dst) 走到 dst 拼出 path。

7-10 载入示例拓扑接口
函数名：    POST /api/sample;
参数说明：  无请求体。
说明：      删除全部顶点后按 SAMPLE_NODES、SAMPLE_EDGES 重建 8 点 13 边的示例拓扑。

7-11 性能评估接口
函数名：    GET /api/assessment;
参数说明：  无。
说明：      调 Assessment.runAll 跑内置场景（不同规模、密度、权重范围），
            返回 AssessmentCase[]（两版耗时、加速比、准确性是否一致）。

*/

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
        if (req.weight() == null || req.weight() <= 0) return false;
        return prim.addEdge(req.u(), req.v(), req.weight());
    }
    // 删边
    @DeleteMapping("/edge")
    public synchronized boolean deleteEdge(@RequestParam String u, @RequestParam String v) {
        return prim.deleteEdge(u, v);
    }

    // 改权重
    @PutMapping("/edge")
    public synchronized boolean updateWeight(@RequestBody EdgeReq req) {
        if (req.u() == null || req.v() == null) return false;
        if (req.weight() == null || req.weight() <= 0) return false;
        return prim.updateWeight(req.u(), req.v(), req.weight());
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

    // 性能评估
    @GetMapping("/assessment")
    public synchronized Assessment.AssessmentCase[] assessment() {
        return Assessment.runAll();
    }
    
}
