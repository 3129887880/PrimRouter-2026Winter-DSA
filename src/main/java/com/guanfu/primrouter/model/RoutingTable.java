package com.guanfu.primrouter.model;

public class RoutingTable {
    int[] dist;
    int[] nxt;

    // 初始化构造
    public RoutingTable(int maxNodeNum){
        dist = new int[maxNodeNum];
        nxt = new int[maxNodeNum];
        for(int i = 0 ; i < maxNodeNum; i++){
            dist[i] = Integer.MAX_VALUE;
            nxt[i] = -1;
        }
    }

    /* 查询距离函数 */
    public int getDist(int dst){
        return dist[dst];
    }

    /* 查询路径上下一节点函数 */
    public int getNxtNode(int dst){
        return nxt[dst];
    }
}
