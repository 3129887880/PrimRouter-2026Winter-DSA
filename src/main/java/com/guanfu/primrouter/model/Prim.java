package com.guanfu.primrouter.model;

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
        for(int i = 0; i < rGraph.maxNodeNum; i++){
            if(rGraph.isActive(i) == false) newTables[i] = null;
            else{
                newTables[i] = Dijkstra.compute(i, rGraph);
            }
        }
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
        Dijkstra.compute(id, rGraph);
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
