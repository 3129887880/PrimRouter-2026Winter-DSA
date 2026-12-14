package com.guanfu.primrouter.model;

import com.guanfu.primrouter.util.Find;

public abstract class Graph {
    
    /* 约定对于计数器，计数器值等于计数个数，使用时需要先修改内容再操作计数才能正确修改
        计数器值 = 已占用个数 = 下一次写入的下标 */

    // 节点：链式前向星边索引、节点是否激活、节点数计数器
    protected int[] head;
    protected boolean[] active;
    protected int nodeCount = 0;
    protected int maxNodeNum = 0;
    // 删除后空置节点 优先使用空置节点 无空置再走nodeCount加新节点
    protected int[] freeId;
    protected int freeIdCount = 0;

    // 边：链式前向星，去哪、权重、下一条边是谁、边计数器
    protected int[] to;
    protected int[] weight;
    protected int[] nxt;
    protected int edgeCount = 0;
    protected int maxEdgeNum = 0;

    // 构造函数
    protected Graph(int nodesNum){
        maxNodeNum = Math.max(nodesNum, 4);
        maxEdgeNum = maxNodeNum*8;
        head = new int[maxNodeNum];
        freeId = new int[maxNodeNum];
        for(int i = 0; i < head.length; i++){
            head[i] = -1;
        }

        active = new boolean[head.length];
        // 这里的边点初始化默认按照边是点的4倍来算，算上无向边双向为8倍 最小是32
        to = new int[maxEdgeNum];
        weight = new int[maxEdgeNum];
        nxt = new int[maxEdgeNum];
    }

    protected boolean addEdge(int u, int v, int w){
        if(u == v) return false;
        to[edgeCount] = v;
        weight[edgeCount] = w;
        nxt[edgeCount] = head[u];

        head[u] = edgeCount++;
        return true;
    }

    // 新加入的节点、<新节点边连接的节点，该边权重>
    protected boolean isDataCorrect(int nodeId, Pair<Integer, Integer>[] edges){
        // 如果某节点被添加过 防御性编程 大概率没啥用
        if(active[nodeId]){
            return false;
        }

        // 不会向不存在的点加边，也不会有自环
        for(int i = 0; i < edges.length; i++){
            // 如果有不存在目标节点的边，freeid中的边得特别判断
            if(edges[i].first() >= nodeCount || edges[i].first() < 0 || Find.find(freeId, freeIdCount, edges[i].first()) != -1){
                return false;
            }
            // 如果有自环
            if(edges[i].first() == nodeId){
                return false;
            }
        }

        return true;
    }

    // 发id 调用方需要id是否成功发出，除非空间不足不然发id一定发一个正确的id
    protected int getNewId(){
        int newId = -1;
        if(freeIdCount != 0){
            freeIdCount--;
            newId = freeId[freeIdCount];
        }else{
            // 提前一格扩容，保持余量
            if(nodeCount + 2 > maxNodeNum){
                if(!exNode()){
                    System.err.println("取新点失败，图顶点达到上限！");
                    return -1;
                }
            }
            newId = nodeCount++;
        }
        return newId;
    }

    // 加点需要先取空id再操作，子类会取空id存入哈希表方便根据节点名称查id，再进行处理
    // 单独写取空id函数，如果取不出来执行扩容再取一次
    // 取id -> 加点 逻辑是在业务逻辑中进行的 分步操作
    protected boolean addNode(int nodeId, Pair<Integer, Integer>[] edges){
        
        // 数据校验正确再操作
        if(!isDataCorrect(nodeId, edges)){
            return false;
        }
        while(edgeCount + edges.length*2 > maxEdgeNum){
            if(!exEdge()){
                System.err.println("加边失败，达到图边数量上限");
                return false;
            }
        }
        for(int i = 0; i < edges.length; i++){
            // 双向加边
            addEdge(nodeId, edges[i].first(), edges[i].second());
            addEdge(edges[i].first(), nodeId, edges[i].second());
        }
        active[nodeId] = true;
        return true;
    }

    // 点扩容
    protected boolean exNode(){
        int newNodeNum = maxNodeNum*2;

        if(newNodeNum > 200000) return false;

        int[] newHead = new int[newNodeNum];
        for(int i = 0; i < newHead.length; i++){
            newHead[i] = -1;
        }
        System.arraycopy(head, 0, newHead, 0, maxNodeNum);
        head = newHead;

        boolean[] newActive = new boolean[newNodeNum];
        System.arraycopy(active, 0, newActive, 0, maxNodeNum);
        active = newActive;

        int[] newFreeId = new int[newNodeNum];
        System.arraycopy(freeId, 0, newFreeId, 0, maxNodeNum);
        freeId = newFreeId;

        maxNodeNum = newNodeNum;
        return true;
    }

    // 边扩容
    protected boolean exEdge(){
        int newEdgeNum = maxEdgeNum*2;
        
        if(newEdgeNum > 200000) return false;
        
        int[] newTo = new int[newEdgeNum];
        int[] newWeight = new int[newEdgeNum];
        int[] newNxt = new int[newEdgeNum]; 
        System.arraycopy(to, 0, newTo, 0, maxEdgeNum);
        System.arraycopy(weight, 0, newWeight, 0, maxEdgeNum);
        System.arraycopy(nxt, 0, newNxt, 0, maxEdgeNum);
        to = newTo;
        weight = newWeight;
        nxt = newNxt;

        maxEdgeNum = newEdgeNum;
        return true;
    }


    // 调试用
    protected void show(){
        for(int i = 0; i < nodeCount; i++){
            System.out.print("node:"+i);
            System.out.println();
            int cur = head[i];
            while(cur != -1){
                System.out.print(cur + " | ");
                cur = nxt[cur];
            }
            System.out.println();
        }
    }


}