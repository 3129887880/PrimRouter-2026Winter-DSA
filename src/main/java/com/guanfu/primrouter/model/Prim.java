package com.guanfu.primrouter.model;

import com.guanfu.primrouter.model.RouterGraph;
import com.guanfu.primrouter.model.Dijkstra;
import com.guanfu.primrouter.model.RoutingTable;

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

    /* 仅按名称加点函数（无初始邻边） */
    @SuppressWarnings("unchecked")
    public boolean addNode(String nodeString){
        return addNode(nodeString, new Pair[0]);
    }

    /* 查询完整最短路径函数（返回节点名称序列，不可达返回 null） */
    public String[] getPath(String srcString, String dstString){
        int src = getId(srcString);
        int dst = getId(dstString);
        if(src == -1 || dst == -1) return null;
        if(src == dst) return new String[]{srcString};
        RoutingTable srcTable = rTables[src];
        if(srcTable == null || srcTable.dist[dst] == Integer.MAX_VALUE) return null;

        String[] path = new String[rGraph.getNodeCount()];
        int cnt = 0;
        int cur = src;
        path[cnt++] = rGraph.getName(cur);
        while(cur != dst){
            RoutingTable t = rTables[cur];
            if(t == null) return null;
            int hop = t.nxt[dst];
            if(hop == -1) return null;
            cur = hop;
            if(cnt >= path.length) return null;
            path[cnt++] = rGraph.getName(cur);
        }
        String[] res = new String[cnt];
        System.arraycopy(path, 0, res, 0, cnt);
        return res;
    }

    /* 批量载入拓扑函数（先建本地图，全部成功后再替换并刷新一次路由表） */
    @SuppressWarnings("unchecked")
    public boolean loadTopology(String[] nodeNames, String[][] edges){
        if(nodeNames == null || edges == null) return false;
        RouterGraph newGraph = new RouterGraph();
        for(int i = 0; i < nodeNames.length; i++){
            if(nodeNames[i] == null) return false;
            String name = nodeNames[i].trim();
            if(name.isEmpty()) return false;
            if(!newGraph.addNode(name, new Pair[0])) return false;
        }
        for(int i = 0; i < edges.length; i++){
            if(edges[i] == null || edges[i].length < 3) return false;
            int w;
            try{
                w = Integer.parseInt(edges[i][2]);
            }catch(NumberFormatException e){
                return false;
            }
            if(w <= 0) return false;
            if(!newGraph.addEdge(edges[i][0], edges[i][1], w)) return false;
        }
        rGraph = newGraph;
        rTables = refRoutingTables();
        return true;
    }

    /* 记录 Dijkstra 计算过程函数（用于前端动态演示） */
    public DijkstraTrace.Result getTrace(String srcString){
        int src = getId(srcString);
        if(src == -1) return null;
        return DijkstraTrace.run(src, rGraph);
    }
}
