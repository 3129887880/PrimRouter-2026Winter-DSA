package com.guanfu.primrouter.controller;

import com.guanfu.primrouter.model.Benchmark;
import com.guanfu.primrouter.model.DijkstraTrace;
import com.guanfu.primrouter.service.PrimService;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/*
 * PRIM 路由协议 REST 接口
 *
 * GET    /api/topology        当前拓扑（节点名列表 + 边列表 [u, v, w]）
 * POST   /api/node            新增路由器
 * DELETE /api/node/{name}     删除路由器
 * POST   /api/edge            新增链路
 * PUT    /api/edge            修改链路权重
 * DELETE /api/edge?u=&v=      删除链路
 * GET    /api/table?src=      某路由器整张路由表（目的 / 下一跳 / 距离，均为名称）
 * GET    /api/route?src=&dst= 查询最短路径：下一跳、距离、完整路径
 * POST   /api/sample          载入示例拓扑
 * POST   /api/reset           清空拓扑
 * POST   /api/random          随机生成拓扑
 * POST   /api/benchmark       性能评估
 */
@RestController
@RequestMapping("/api")
public class RouterController {

    private final PrimService service;

    public RouterController(PrimService service) {
        this.service = service;
    }

    /* ---------- 请求/响应结构 ---------- */

    public record Topology(String[] nodes, String[][] edges) {}
    public record Result(boolean ok, String message) {}
    public record NodeReq(String name) {}
    public record EdgeReq(String u, String v, Integer weight) {}
    public record RandomReq(Integer nodes, Double density, Integer maxWeight) {}
    public record BenchReq(int[] sizes, Double density, Integer maxWeight, Integer trials, String distribution) {}
    public record TableResult(boolean ok, String src, String[][] rows, String message) {}
    public record RouteResult(boolean reachable, String src, String dst, String nextHop, int distance, String[] path, String message) {}
    public record BenchResult(boolean ok, String message, Benchmark.Row[] rows) {}
    public record DemoResult(boolean ok, String src, DijkstraTrace.Step[] steps, String message) {}

    /* ---------- 拓扑 ---------- */

    @GetMapping("/topology")
    public Topology topology() {
        return new Topology(service.nodes(), service.edges());
    }

    @PostMapping("/node")
    public Result addNode(@RequestBody NodeReq req) {
        if (req == null || req.name() == null || req.name().trim().isEmpty()) {
            return new Result(false, "路由器名称不能为空");
        }
        String name = req.name().trim();
        boolean ok = service.addNode(name);
        return new Result(ok, ok ? "已添加路由器 " + name + "，路由表已实时重算" : "添加失败：名称已存在或图已达容量上限");
    }

    @DeleteMapping("/node/{name}")
    public Result deleteNode(@PathVariable String name) {
        boolean ok = service.deleteNode(name);
        return new Result(ok, ok ? "已删除路由器 " + name + "，路由表已实时重算" : "删除失败：路由器不存在");
    }

    @PostMapping("/edge")
    public Result addEdge(@RequestBody EdgeReq req) {
        if (req == null || req.u() == null || req.v() == null) {
            return new Result(false, "参数不完整");
        }
        if (req.weight() == null || req.weight() <= 0) {
            return new Result(false, "权重必须为正整数");
        }
        boolean ok = service.addEdge(req.u(), req.v(), req.weight());
        return new Result(ok, ok ? "已添加链路 " + req.u().trim() + " — " + req.v().trim() + "，路由表已实时重算"
                : "添加失败：路由器不存在、不能自环或链路已存在");
    }

    @PutMapping("/edge")
    public Result updateEdge(@RequestBody EdgeReq req) {
        if (req == null || req.u() == null || req.v() == null) {
            return new Result(false, "参数不完整");
        }
        if (req.weight() == null || req.weight() <= 0) {
            return new Result(false, "权重必须为正整数");
        }
        boolean ok = service.updateWeight(req.u(), req.v(), req.weight());
        return new Result(ok, ok ? "已修改链路 " + req.u().trim() + " — " + req.v().trim() + " 权重，路由表已实时重算"
                : "修改失败：链路不存在");
    }

    @DeleteMapping("/edge")
    public Result deleteEdge(@RequestParam String u, @RequestParam String v) {
        boolean ok = service.deleteEdge(u, v);
        return new Result(ok, ok ? "已删除链路 " + u + " — " + v + "，路由表已实时重算" : "删除失败：链路不存在");
    }

    /* ---------- 路由查询 ---------- */

    @GetMapping("/table")
    public TableResult table(@RequestParam String src) {
        if (!service.contains(src)) {
            return new TableResult(false, src, null, "路由器不存在");
        }
        String[][] rows = service.tableRows(src);
        if (rows == null) {
            return new TableResult(false, src, null, "该路由器暂无路由表");
        }
        return new TableResult(true, src, rows, "共 " + rows.length + " 条可达路由");
    }

    @GetMapping("/route")
    public RouteResult route(@RequestParam String src, @RequestParam String dst) {
        if (!service.contains(src) || !service.contains(dst)) {
            return new RouteResult(false, src, dst, null, -1, null, "源或目的路由器不存在");
        }
        if (src.equals(dst)) {
            return new RouteResult(true, src, dst, "-", 0, new String[]{src}, "源与目的相同");
        }
        String hop = service.nextHop(src, dst);
        if (hop == null) {
            return new RouteResult(false, src, dst, null, -1, null, "两点之间不可达");
        }
        int dist = service.distance(src, dst);
        String[] path = service.path(src, dst);
        return new RouteResult(true, src, dst, hop, dist, path, "查询成功");
    }

    /* ---------- Dijkstra 动态演示 ---------- */

    @GetMapping("/demo")
    public DemoResult demo(@RequestParam String src) {
        if (!service.contains(src)) {
            return new DemoResult(false, src, null, "路由器不存在");
        }
        DijkstraTrace.Result r = service.trace(src);
        if (r == null) {
            return new DemoResult(false, src, null, "路由器不存在");
        }
        return new DemoResult(true, r.src(), r.steps(), r.message());
    }

    /* ---------- 拓扑重建 ---------- */

    @PostMapping("/sample")
    public Result sample() {
        service.loadSample();
        return new Result(true, "已载入示例拓扑");
    }

    @PostMapping("/reset")
    public Result reset() {
        service.reset();
        return new Result(true, "拓扑已清空");
    }

    @PostMapping("/random")
    public Result random(@RequestBody RandomReq req) {
        int nodes = req == null || req.nodes() == null ? 10 : req.nodes();
        double density = req == null || req.density() == null ? 0.3 : req.density();
        int maxWeight = req == null || req.maxWeight() == null ? 20 : req.maxWeight();
        if (nodes < 2 || nodes > 60) {
            return new Result(false, "随机拓扑节点数需在 2~60 之间");
        }
        if (density <= 0 || density > 1) {
            return new Result(false, "密度需在 (0, 1] 之间");
        }
        if (maxWeight < 1 || maxWeight > 1000000) {
            return new Result(false, "最大权重需在 1~1000000 之间");
        }
        boolean ok = service.random(nodes, density, maxWeight);
        return new Result(ok, ok ? "已生成 " + nodes + " 个节点的随机拓扑" : "生成失败，请调整参数重试");
    }

    /* ---------- 性能评估 ---------- */

    @PostMapping("/benchmark")
    public BenchResult benchmark(@RequestBody BenchReq req) {
        if (req == null || req.sizes() == null || req.sizes().length == 0) {
            return new BenchResult(false, "请填写节点规模", null);
        }
        if (req.sizes().length > 8) {
            return new BenchResult(false, "节点规模最多 8 组", null);
        }
        int[] sizes = new int[req.sizes().length];
        for (int i = 0; i < sizes.length; i++) {
            int n = req.sizes()[i];
            if (n < 2 || n > 250) {
                return new BenchResult(false, "每组节点数需在 2~250 之间", null);
            }
            sizes[i] = n;
        }
        double density = req.density() == null ? 0.3 : req.density();
        if (density < 0.02 || density > 0.5) {
            return new BenchResult(false, "连接密度需在 0.02~0.5 之间", null);
        }
        int maxWeight = req.maxWeight() == null ? 100 : req.maxWeight();
        if (maxWeight < 1 || maxWeight > 1000000) {
            return new BenchResult(false, "最大权重需在 1~1000000 之间", null);
        }
        int trials = req.trials() == null ? 3 : req.trials();
        if (trials < 1 || trials > 10) {
            return new BenchResult(false, "重复次数需在 1~10 之间", null);
        }
        boolean skewed = "skewed".equalsIgnoreCase(req.distribution());
        Benchmark.Row[] rows = service.benchmark(sizes, density, maxWeight, trials, skewed);
        return new BenchResult(true, "评估完成", rows);
    }
}
