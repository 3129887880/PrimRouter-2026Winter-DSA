package com.guanfu.primrouter.model;

/*
================================== 性能评估模块 ==================================
在随机拓扑上测量“拓扑变化后全量重算路由表”的耗时（n 个源点各跑一次 Dijkstra），
并对结果做正确性校验：
    1. 路由闭环校验：按各路由器的下一跳逐跳转发必须能到达目的节点，且沿途边权和等于路由表距离；
    2. 最优性校验：对环回每条边 (u, v, w)，必须满足 dist[u] + w >= dist[v] 且 dist[v] + w >= dist[u]，
       即不存在更短的捷径。
任一校验失败 ok 即为 false。
*/

public class Benchmark {

    /* 一行评估结果：节点数、边数、平均全量刷新耗时（毫秒）、正确性 */
    public record Row(int nodes, int edges, double avgMs, boolean ok) {}

    /* 线性同余随机数（不依赖类库） */
    private static final class Rng {
        private long state;

        Rng(long seed) {
            state = seed == 0 ? 0x9E3779B97F4A7C15L : seed;
        }

        private long nextLong() {
            state ^= state << 13;
            state ^= state >>> 7;
            state ^= state << 17;
            return state;
        }

        int nextInt(int bound) {
            long r = nextLong() >>> 1;
            return (int) (r % bound);
        }

        int weight(int maxWeight, boolean skewed) {
            if (!skewed) return 1 + nextInt(maxWeight);
            // 偏态分布：约 80% 的边取小权重，20% 取大权重
            if (nextInt(100) < 80) {
                int small = Math.max(1, maxWeight / 5);
                return 1 + nextInt(small);
            }
            return 1 + nextInt(maxWeight);
        }
    }

    /* 生成随机拓扑并评估 */
    public static Row[] run(int[] sizes, double density, int maxWeight, int trials, boolean skewed) {
        Row[] result = new Row[sizes.length];
        for (int idx = 0; idx < sizes.length; idx++) {
            int n = sizes[idx];
            long seed = 0x9E3779B97F4A7C15L ^ ((long) n * 0xBF58476D1CE4E5B9L);
            Rng rng = new Rng(seed);

            // 建图：n 个路由器，按密度随机加边
            RouterGraph g = new RouterGraph(n);
            for (int i = 0; i < n; i++) {
                g.addNode("R" + (i + 1), new Pair[0]);
            }
            int maxEdges = n * (n - 1) / 2;
            int target = (int) Math.round(density * maxEdges);
            if (target > maxEdges) target = maxEdges;
            int edgeNum = 0;
            int attempts = 0;
            int attemptLimit = target * 40 + 1000;
            while (edgeNum < target && attempts < attemptLimit) {
                attempts++;
                int u = rng.nextInt(n);
                int v = rng.nextInt(n);
                if (u == v) continue;
                int w = rng.weight(maxWeight, skewed);
                if (g.addEdge(u, v, w)) edgeNum++;
            }

            // 计时：切换拓扑后对每个源点重算一遍路由表
            RoutingTable[] tables = null;
            long totalNs = 0;
            for (int t = 0; t < trials; t++) {
                long start = System.nanoTime();
                RoutingTable[] ts = new RoutingTable[n];
                for (int u = 0; u < n; u++) {
                    ts[u] = Dijkstra.compute(u, g);
                }
                totalNs += System.nanoTime() - start;
                tables = ts;
            }
            double avgMs = Math.round(totalNs / 1e6 / trials * 1000) / 1000.0;
            boolean ok = validate(g, n, tables);
            result[idx] = new Row(n, edgeNum, avgMs, ok);
        }
        return result;
    }

    /* 校验路由表正确性 */
    private static boolean validate(RouterGraph g, int n, RoutingTable[] tables) {
        // 1. 逐跳转发校验
        for (int src = 0; src < n; src++) {
            RoutingTable ts = tables[src];
            for (int dst = 0; dst < n; dst++) {
                if (dst == src) continue;
                if (ts.dist[dst] == Integer.MAX_VALUE) continue;
                int cur = src;
                long sum = 0;
                int steps = 0;
                while (cur != dst) {
                    RoutingTable t = tables[cur];
                    int hop = t.nxt[dst];
                    if (hop == -1) return false;
                    int w = g.getWeight(cur, hop);
                    if (w < 0) return false;
                    sum += w;
                    cur = hop;
                    if (++steps > n) return false;
                }
                if (sum != ts.dist[dst]) return false;
            }
        }
        // 2. 最优性校验（逐边三角不等式）
        int ec = g.getEdgeCount();
        for (int e = 0; e < ec; e += 2) {
            if (g.isDeadEdge(e)) continue;
            int u = g.edgeTo(e ^ 1);
            int v = g.edgeTo(e);
            int w = g.edgeWeight(e);
            for (int src = 0; src < n; src++) {
                RoutingTable ts = tables[src];
                int du = ts.dist[u];
                int dv = ts.dist[v];
                if (du != Integer.MAX_VALUE && (dv == Integer.MAX_VALUE || (long) du + w < dv)) return false;
                if (dv != Integer.MAX_VALUE && (du == Integer.MAX_VALUE || (long) dv + w < du)) return false;
            }
        }
        return true;
    }
}
