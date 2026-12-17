package com.guanfu.primrouter.model;

/*
================================== 以下为RoutingTable可调用函数说明 ==================================

4-1 RoutingTable构造函数
函数名：    RoutingTable(int maxNodeNum);
参数说明：  最大顶点数。
说明：      分配 dist 与 nxt 数组，dist 全置 Integer.MAX_VALUE 表示不可达，nxt 全置 -1 表示无下一跳。

4-2 查询最短距离函数
函数名：    getDist(int dst);
参数说明：  目的顶点 id。
说明：      返回以本表所属顶点为源到 dst 的最短距离。

4-3 查询下一跳函数
函数名：    getNxtNode(int dst);
参数说明：  目的顶点 id。
说明：      返回去 dst 的下一跳顶点 id，-1 表示不可达或无下一跳。

*/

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
