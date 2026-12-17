package com.guanfu.primrouter.service;

import com.guanfu.primrouter.model.Benchmark;
import com.guanfu.primrouter.model.DijkstraTrace;
import com.guanfu.primrouter.model.Prim;
import org.springframework.stereotype.Service;

/*
 * PRIM 路由协议业务服务：封装模型层 Prim，供 REST 接口调用。
 * 所有方法加 synchronized，保证单例服务下并发请求不会同时改图/改路由表。
 */
@Service
public class PrimService {

    private Prim prim = new Prim();

    /* 演示用示例拓扑：8 个路由器，13 条链路 */
    private static final String[] SAMPLE_NODES = {"R1", "R2", "R3", "R4", "R5", "R6", "R7", "R8"};

    private static final String[][] SAMPLE_EDGES = {
            {"R1", "R2", "4"}, {"R1", "R3", "2"}, {"R2", "R3", "1"},
            {"R2", "R4", "5"}, {"R3", "R4", "8"}, {"R3", "R5", "10"},
            {"R4", "R5", "2"}, {"R4", "R6", "6"}, {"R5", "R6", "3"},
            {"R5", "R7", "7"}, {"R6", "R7", "1"}, {"R6", "R8", "4"},
            {"R7", "R8", "5"}
    };

    /* ---------- 拓扑查询 ---------- */

    public synchronized String[] nodes() {
        return prim.getAllNames();
    }

    public synchronized String[][] edges() {
        return prim.getAllEdges();
    }

    public synchronized boolean contains(String name) {
        return name != null && prim.contains(name);
    }

    /* ---------- 拓扑修改（每次修改后 Prim 自动全量重算路由表） ---------- */

    public synchronized boolean addNode(String name) {
        if (name == null || name.trim().isEmpty()) return false;
        return prim.addNode(name.trim());
    }

    public synchronized boolean deleteNode(String name) {
        if (name == null) return false;
        return prim.deleteNode(name.trim());
    }

    public synchronized boolean addEdge(String u, String v, int w) {
        if (u == null || v == null || w <= 0) return false;
        return prim.addEdge(u.trim(), v.trim(), w);
    }

    public synchronized boolean updateWeight(String u, String v, int w) {
        if (u == null || v == null || w <= 0) return false;
        return prim.updateWeight(u.trim(), v.trim(), w);
    }

    public synchronized boolean deleteEdge(String u, String v) {
        if (u == null || v == null) return false;
        return prim.deleteEdge(u.trim(), v.trim());
    }

    /* ---------- 路由查询 ---------- */

    public synchronized String[][] tableRows(String src) {
        return prim.getTableRows(src);
    }

    public synchronized String nextHop(String src, String dst) {
        return prim.getNxtNode(src, dst);
    }

    public synchronized int distance(String src, String dst) {
        return prim.getDistance(src, dst);
    }

    public synchronized String[] path(String src, String dst) {
        return prim.getPath(src, dst);
    }

    public synchronized DijkstraTrace.Result trace(String src) {
        return prim.getTrace(src);
    }

    /* ---------- 拓扑重建 ---------- */

    public synchronized void loadSample() {
        prim.loadTopology(SAMPLE_NODES, SAMPLE_EDGES);
    }

    public synchronized boolean reset() {
        prim = new Prim();
        return true;
    }

    /* 随机拓扑：n 个路由器，按密度随机加边，权重 1..maxWeight */
    public synchronized boolean random(int n, double density, int maxWeight) {
        if (n < 2 || n > 60 || density <= 0 || density > 1 || maxWeight < 1 || maxWeight > 1000000) return false;

        String[] names = new String[n];
        for (int i = 0; i < n; i++) names[i] = "R" + (i + 1);

        boolean[][] used = new boolean[n][n];
        int maxEdges = n * (n - 1) / 2;
        int target = (int) Math.round(density * maxEdges);
        if (target < 1) target = 1;
        if (target > maxEdges) target = maxEdges;

        String[][] edges = new String[target][3];
        long state = System.nanoTime() ^ 0x9E3779B97F4A7C15L;
        if (state == 0) state = 1;
        int cnt = 0;
        int attempts = 0;
        int attemptLimit = target * 40 + 1000;
        while (cnt < target && attempts < attemptLimit) {
            attempts++;
            state ^= state << 13;
            state ^= state >>> 7;
            state ^= state << 17;
            int u = (int) ((state >>> 1) % n);
            state ^= state << 13;
            state ^= state >>> 7;
            state ^= state << 17;
            int v = (int) ((state >>> 1) % n);
            if (u == v || used[u][v]) continue;
            used[u][v] = true;
            used[v][u] = true;
            state ^= state << 13;
            state ^= state >>> 7;
            state ^= state << 17;
            int w = 1 + (int) ((state >>> 1) % maxWeight);
            edges[cnt][0] = names[u];
            edges[cnt][1] = names[v];
            edges[cnt][2] = String.valueOf(w);
            cnt++;
        }
        if (cnt < target) return false;
        return prim.loadTopology(names, edges);
    }

    /* ---------- 性能评估 ---------- */

    public synchronized Benchmark.Row[] benchmark(int[] sizes, double density, int maxWeight, int trials, boolean skewed) {
        return Benchmark.run(sizes, density, maxWeight, trials, skewed);
    }
}
