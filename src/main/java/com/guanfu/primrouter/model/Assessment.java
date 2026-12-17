package com.guanfu.primrouter.model;

/*
================================== 以下为Assessment可调用函数说明 ==================================

9-1 运行全部内置场景函数
函数名：    runAll();
参数说明：  无。
说明：      内置 8 个场景（不同顶点数、连接密度、权重范围）挨个调 runCase，
            返回 AssessmentCase[] 给 /api/assessment。

9-2 单场景评估函数
函数名：    runCase(String weightRange, int nodes, double density, int wMin, int wMax, long seed, int repeat);
参数说明：  权重范围文字、顶点数、连边概率（0~1）、权重下限、权重上限、随机种子、重复次数。
说明：      新建一张临时 RouterGraph 造图（不动当前图），先每个源两版都算一遍核对结果：
            dist 要完全一样，nxt 要满足 dist[s][d] = w(s,n) + dist[n][d]；
            再分别计时，跑 repeat 次取平均，返回 AssessmentCase。
            评估时把 Dijkstra.traceOn 置 false，算完恢复。

9-3 构造随机拓扑函数
函数名：    buildGraph(int nodes, double density, int wMin, int wMax, long seed);
参数说明：  顶点数、连接概率、权重下限、权重上限、随机种子。
说明：      加 nodes 个顶点（R0 起），所有 i < j 点对按 density 概率调 addEdge，
            权重在 [wMin, wMax] 里随便取；随机数用自己写的 LCG，不用库里的。

9-4 最短距离比较函数
函数名：    sameTable(RoutingTable a, RoutingTable b);
参数说明：  两版对同一个源算出的路由表。
说明：      逐项比 dist，全等返回 true；权重相等时最短路可能不止一条，nxt 不同是正常的，不比。

9-5 下一跳合法性校验函数
函数名：    validNxt(RoutingTable[] tables, int src, RouterGraph g);
参数说明：  全部源的同一版路由表、源 id、路由图。
说明：      每个可达目的 d 都要满足：nxt[d] 是 src 的邻点，且 dist_s[d] = w(src,n) + dist_n[d]，
            不满足返回 false。

9-6 随机数函数
函数名：    nextDouble() / nextInt(int bound);
参数说明：  bound 是上界（取不到）。
说明：      rndState = (rndState * 1103515245 + 12345) & 0x7fffffff，造图用的。

9-7 评估结果记录函数
记录名：    AssessmentCase(String weightRange, int nodes, int edges, double normalMs, double heapMs, double speedup, boolean same);
说明：      weightRange 权重范围文字，nodes 顶点数，edges 逻辑边数，
            normalMs / heapMs 两版平均耗时（毫秒），speedup 加速比，same 两版结果是否一致。

*/

public class Assessment {
    /* 评估结果 */
    public record AssessmentCase(String weightRange, int nodes, int edges,
                                 double normalMs, double heapMs, double speedup, boolean same) {}

    // 随机数状态（LCG）
    private static long rndState = 1;

    /* 运行全部内置场景函数 */
    public static AssessmentCase[] runAll(){
        AssessmentCase[] cases = new AssessmentCase[8];
        int idx = 0;
        cases[idx++] = runCase("1~10", 50, 0.3, 1, 10, System.nanoTime(), 3);
        cases[idx++] = runCase("1~10", 100, 0.3, 1, 10, System.nanoTime(), 3);
        cases[idx++] = runCase("1~10", 200, 0.3, 1, 10, System.nanoTime(), 3);
        cases[idx++] = runCase("1~10", 300, 0.3, 1, 10, System.nanoTime(), 3);
        cases[idx++] = runCase("1~10", 100, 0.1, 1, 10, System.nanoTime(), 3);
        cases[idx++] = runCase("1~10", 100, 0.6, 1, 10, System.nanoTime(), 3);
        cases[idx++] = runCase("1~1000", 100, 0.3, 1, 1000, System.nanoTime(), 3);
        cases[idx++] = runCase("1~100000", 100, 0.3, 1, 100000, System.nanoTime(), 3);
        return cases;
    }

    /* 单场景评估函数 */
    public static AssessmentCase runCase(String weightRange, int nodes, double density, int wMin, int wMax, long seed, int repeat){
        RouterGraph g = buildGraph(nodes, density, wMin, wMax, seed);
        int edges = g.getEdgeCount() / 2;

        // 评估时关掉 trace，不然分配步骤数组会拖慢计时
        boolean oldTraceOn = Dijkstra.traceOn;
        Dijkstra.traceOn = false;

        // 准确性校验：两版最短距离一致，且下一跳都是合法最短路首跳
        boolean same = true;
        RoutingTable[] normalTables = new RoutingTable[nodes];
        RoutingTable[] heapTables = new RoutingTable[nodes];
        for(int i = 0; i < nodes; i++){
            normalTables[i] = Dijkstra.computeNormal(i, g);
            heapTables[i] = Dijkstra.computeHeap(i, g);
            if(!sameTable(normalTables[i], heapTables[i])) same = false;
        }
        for(int i = 0; i < nodes; i++){
            if(!validNxt(normalTables, i, g) || !validNxt(heapTables, i, g)) same = false;
        }

        // 朴素版计时
        long t0 = System.nanoTime();
        for(int r = 0; r < repeat; r++){
            for(int i = 0; i < nodes; i++){
                Dijkstra.computeNormal(i, g);
            }
        }
        long normalNs = System.nanoTime() - t0;

        // 堆优化版计时
        t0 = System.nanoTime();
        for(int r = 0; r < repeat; r++){
            for(int i = 0; i < nodes; i++){
                Dijkstra.computeHeap(i, g);
            }
        }
        long heapNs = System.nanoTime() - t0;

        Dijkstra.traceOn = oldTraceOn;

        double normalMs = normalNs / 1000000.0 / repeat;
        double heapMs = heapNs / 1000000.0 / repeat;
        double speedup = heapNs == 0 ? 0 : (double) normalNs / heapNs;
        return new AssessmentCase(weightRange, nodes, edges, normalMs, heapMs, speedup, same);
    }

    /* 构造随机拓扑函数 */
    @SuppressWarnings("unchecked")
    private static RouterGraph buildGraph(int nodes, double density, int wMin, int wMax, long seed){
        RouterGraph g = new RouterGraph(nodes);
        String[] names = new String[nodes];
        for(int i = 0; i < nodes; i++){
            names[i] = "R" + i;
            g.addNode(names[i], new Pair[0]);
        }
        rndState = seed & 0x7fffffff;
        if(rndState == 0) rndState = 1;
        int span = wMax - wMin + 1;
        for(int i = 0; i < nodes; i++){
            for(int j = i + 1; j < nodes; j++){
                if(nextDouble() < density){
                    g.addEdge(names[i], names[j], wMin + nextInt(span));
                }
            }
        }
        return g;
    }

    /* 最短距离逐项比较函数 */
    private static boolean sameTable(RoutingTable a, RoutingTable b){
        if(a.dist.length != b.dist.length) return false;
        for(int i = 0; i < a.dist.length; i++){
            if(a.dist[i] != b.dist[i]) return false;
        }
        return true;
    }

    /* 下一跳合法性校验函数 */
    private static boolean validNxt(RoutingTable[] tables, int src, RouterGraph g){
        RoutingTable t = tables[src];
        for(int d = 0; d < g.maxNodeNum; d++){
            if(d == src || t.dist[d] == Integer.MAX_VALUE) continue;
            int n = t.nxt[d];
            if(n < 0 || n >= tables.length || tables[n] == null) return false;
            int w = g.getWeight(src, n);
            if(w == -1) return false;
            if(tables[n].dist[d] == Integer.MAX_VALUE) return false;
            if((long)t.dist[d] != (long)w + tables[n].dist[d]) return false;
        }
        return true;
    }

    /* 随机小数 [0,1) */
    private static double nextDouble(){
        rndState = (rndState * 1103515245 + 12345) & 0x7fffffff;
        return rndState / 2147483648.0;
    }

    /* 随机整数 [0,bound) */
    private static int nextInt(int bound){
        rndState = (rndState * 1103515245 + 12345) & 0x7fffffff;
        return (int)(rndState % bound);
    }
}
