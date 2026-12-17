package com.guanfu.primrouter.model;

/*
================================== 以下为Prim可调用函数说明 ==================================

6-1 Prim构造函数
函数名：    Prim();
参数说明：  无。
说明：      初始化空的 RouterGraph 与空路由表数组。

6-2 重算全部路由表函数
函数名：    refRoutingTables();
参数说明：  无。
说明：      对每个激活顶点当一次源，按 min(CPU 核数, maxNodeNum) 开线程并行调
            Dijkstra.computeHeap（并发写静态 trace 数组会乱，计算时先关 traceOn，
            算完恢复），组装成 RoutingTable[] 返回，非激活位置为 null。
            任何拓扑变化后都整体重算。

6-3 加点函数
函数名：    addNode(String nodeString, Pair<Integer, Integer>[] edges);
参数说明：  顶点名称，邻边数组（元素为 <邻居顶点 id, 边权重>）。
说明：      rGraph.addNode 成功后重算全部路由表，返回是否成功。

6-4 删点函数
函数名：    deleteNode(String aimString);
参数说明：  待删除顶点名称。
说明：      rGraph.deleteNode 成功后重算全部路由表，返回是否成功。

6-5 修改链路权重函数
函数名：    updateWeight(String uString, String vString, int w);
参数说明：  两端顶点名称，新权重。
说明：      rGraph.updateWeight 成功后重算全部路由表，返回是否成功。

6-6 添加链路函数
函数名：    addEdge(String uString, String vString, int w);
参数说明：  两端顶点名称，边权。
说明：      rGraph.addEdge 成功后重算全部路由表，返回是否成功。

6-7 删除链路函数
函数名：    deleteEdge(String uString, String vString);
参数说明：  两端顶点名称。
说明：      rGraph.deleteEdge 成功后重算全部路由表，返回是否成功。

6-8 顶点存在查询函数
函数名：    contains(String aim);
参数说明：  顶点名称。
说明：      转调 rGraph.contains。

6-9 查询链路权重函数
函数名：    getWeight(String uString, String vString);
参数说明：  两端顶点名称。
说明：      转调 rGraph.getWeight，不存在返回 -1。

6-10 名称查 id 函数
函数名：    getId(String routerName);
参数说明：  顶点名称。
说明：      私有，转调 rGraph.getId；id 不对外暴露。

6-11 查询下一跳函数
函数名：    getNxtNode(String srcString, String dstString);
参数说明：  源顶点名称，目的顶点名称。
说明：      查 src 的路由表 nxt[dst] 并转为名称返回；顶点不存在、源等于目的或不可达返回 null。

6-12 查询最短距离函数
函数名：    getDistance(String srcString, String dstString);
参数说明：  源顶点名称，目的顶点名称。
说明：      顶点不存在或不可达返回 -1，源等于目的返回 0，否则返回 dist[dst]。

6-13 查询路由表函数
函数名：    getTable(String srcString);
参数说明：  源顶点名称。
说明：      返回该顶点对应的 RoutingTable，不存在返回 null。

6-14 追踪算法函数
函数名：    trace(String srcString);
参数说明：  源顶点名称。
说明：      对该源重跑一次 Dijkstra.computeHeap 刷新静态 trace 数组，供 /api/demo 读取；
            源不存在返回 false。

6-15 获取全部顶点名称函数
函数名：    getAllNames();
参数说明：  无。
说明：      按 id 升序返回所有激活顶点的名称数组。

6-16 获取全部链路函数
函数名：    getAllEdges();
参数说明：  无。
说明：      每条存活逻辑边返回一行 [起点名称, 终点名称, 权重字符串]，按边槽顺序排列。

6-17 获取路由表行函数
函数名：    getTableRows(String srcString);
参数说明：  源顶点名称。
说明：      返回 src 路由表的可读形式：每行 [目的名称, 下一跳名称（无则 "-"）, 距离字符串]，
            只含激活且可达的其他顶点；顶点不存在返回 null。

*/

public class Prim {
    RouterGraph rGraph;
    RoutingTable[] rTables;

    public Prim(){
        rGraph = new RouterGraph();
        rTables = new RoutingTable[0];
        // 初始图中无点

    }

    /* 更新路由表函数 */
    public RoutingTable[] refRoutingTables(){
        RoutingTable[] newTables = new RoutingTable[rGraph.maxNodeNum];

        // 线程数取 CPU 核数与最大顶点数的较小值
        int threads = Math.min(Runtime.getRuntime().availableProcessors(), rGraph.maxNodeNum);
        // 并发计算不能写共享的 trace 数组，先关掉，算完恢复
        boolean oldTraceOn = Dijkstra.traceOn;
        Dijkstra.traceOn = false;

        Thread[] workers = new Thread[threads];
        for(int t = 0; t < threads; t++){
            final int start = t;
            workers[t] = new Thread(() -> {
                for(int i = start; i < rGraph.maxNodeNum; i += threads){
                    if(rGraph.isActive(i)){
                        newTables[i] = Dijkstra.computeHeap(i, rGraph);
                    }
                }
            });
            workers[t].start();
        }
        try{
            for(int t = 0; t < threads; t++){
                workers[t].join();
            }
        }catch(InterruptedException e){
            // 被中断时按已完成的部分返回
        }
        Dijkstra.traceOn = oldTraceOn;
        return newTables;
    }

    /* 加点函数 */
    public boolean addNode(String nodeString, Pair<Integer, Integer>[] edges) {
        if(!rGraph.addNode(nodeString, edges)) return false;
        rTables = refRoutingTables();
        return true;
    }

    /* 删点函数 */
    public boolean deleteNode(String aimString){
        if(!rGraph.deleteNode(aimString)) return false;
        rTables = refRoutingTables();
        return true;
    }

    /* 修改路由连接权重函数 */
    public boolean updateWeight(String uString, String vString, int w) {
        if(!rGraph.updateWeight(uString, vString, w)) return false;
        rTables = refRoutingTables();
        return true;
    }

    /* 修改路由连接函数 */
    public boolean addEdge(String uString, String vString, int w){
        if(!rGraph.addEdge(uString, vString, w)) return false;
        rTables = refRoutingTables();
        return true;
    }

    /* 删除路由连接函数 */
    public boolean deleteEdge(String uString, String vString){
        if(!rGraph.deleteEdge(uString, vString)) return false;
        rTables = refRoutingTables();
        return true;
    }

    /* 查找路由存在函数 */
    public boolean contains(String aim){
        return rGraph.contains(aim);
    }

    /* 查询路径代价函数 */
    public int getWeight(String uString, String vString){
        return rGraph.getWeight(uString, vString);
    }

    /* 根据名字查id */
    // id绝对不暴露给用户，没意义
    private int getId(String routerName){
        return rGraph.getId(routerName);
    }

    /* 查询路由表 */
    // 下一步
    public String getNxtNode(String srcString, String dstString){
        int src = getId(srcString);
        int dst = getId(dstString);
        if(src == -1 || dst == -1) return null;
        if(src == dst) return null;
        int id = rTables[src].nxt[dst];
        if(id == -1) return null; 
        return rGraph.getName(id);
    }
    // 距离
    public int getDistance(String srcString, String dstString){
        int src = getId(srcString);
        int dst = getId(dstString);
        if(src == -1 || dst == -1) return -1;
        if(src == dst) return 0;
        if(rTables[src].dist[dst] == Integer.MAX_VALUE) return -1;
        return rTables[src].dist[dst];
    }
    // 取表
    public RoutingTable getTable(String srcString){
        int srcId = getId(srcString);
        if(srcId == -1) return null;
        return rTables[srcId];
    }

    // 追踪算法
    public boolean trace(String srcString) {
        int id = getId(srcString);
        if (id == -1) return false;
        Dijkstra.computeHeap(id, rGraph);
        return true;
    }

    // 点名称列表
    public String[] getAllNames(){
        int n = 0;
        for(int i = 0; i < rGraph.getNodeCount(); i++){
            if(rGraph.isActive(i)) n++;
        }
        String[] names = new String[n];
        int cnt = 0;
        for(int i = 0; i < rGraph.getNodeCount(); i++){
            if(rGraph.isActive(i)) names[cnt++] = rGraph.getName(i);
        }
        return names;
    }
    // 边
    public String[][] getAllEdges(){
        int n = 0;
        for(int i = 0; i < rGraph.getEdgeCount(); i+=2){
            if(!rGraph.isDeadEdge(i)) n++;
        }
        String[][] edges = new String[n][3];
        int cnt = 0;
        for(int i = 0; i < rGraph.getEdgeCount(); i+=2){
            if(rGraph.isDeadEdge(i)) continue;
            int u = rGraph.edgeTo(i^1);
            int v = rGraph.edgeTo(i);
            edges[cnt][0] = rGraph.getName(u);
            edges[cnt][1] = rGraph.getName(v);
            edges[cnt][2] = String.valueOf(rGraph.edgeWeight(i));
            cnt++;
        }
        return edges;
    }

    // 表
    public String[][] getTableRows(String srcString){
        int srcId = rGraph.getId(srcString);
        if(srcId == -1) return null;
        RoutingTable t = rTables[srcId];
        if(t == null) return null;

        int n = 0;
        for(int i = 0; i < rGraph.getNodeCount(); i++){
            if(rGraph.isActive(i) && i != srcId && t.dist[i] != Integer.MAX_VALUE) n++;
        }
        String[][] rows = new String[n][3];
        int cnt = 0;
        for(int i = 0; i < rGraph.getNodeCount(); i++){
            if(!rGraph.isActive(i) || i == srcId || t.dist[i] == Integer.MAX_VALUE) continue;
            rows[cnt][0] = rGraph.getName(i);
            int nxt = t.nxt[i];
            rows[cnt][1] = (nxt == -1) ? "-" : rGraph.getName(nxt);
            rows[cnt][2] = String.valueOf(t.dist[i]);
            cnt++;
        }
        return rows;
    } 
}
