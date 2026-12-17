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
            if(rGraph.active[i] == false) newTables[i] = null;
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

    
}
