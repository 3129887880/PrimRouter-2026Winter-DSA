package com.guanfu.primrouter.model;

import com.guanfu.primrouter.util.Find;

public abstract class Graph {
    
    /* 约定对于计数器，计数器值等于计数个数，使用时需要先修改内容再操作计数才能正确修改
        计数器值 = 已占用个数 = 下一次写入的下标 */

    // 顶点：链式前向星边索引、顶点是否激活、顶点数计数器
    protected int[] head;
    protected boolean[] active;
    protected int nodeCount = 0;
    protected int maxNodeNum = 0;
    // 删除后空置顶点 优先使用空置顶点 无空置再走nodeCount加新顶点
    // 本质是个栈，但为了更高的灵活性（find），且暂时未复用，所以还没封装
    protected int[] freeId;
    protected int freeIdCount = 0;

    // 边：链式前向星，去哪、权重、下一条边是谁、边计数器
    protected int[] to;
    protected int[] weight;
    protected int[] nxt;
    protected int edgeCount = 0;
    protected int maxEdgeNum = 0;
    // 删边用
    protected boolean[] deadEdge;
    protected int deadEdgeNum = 0;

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
        deadEdge = new boolean[maxEdgeNum];
    }

    /* 对于固定uv搜索边 */
    protected  int findEdge(int u, int v){
        int cur = head[u];
        while (cur != -1) {
            if (!deadEdge[cur] && to[cur] == v)
                return cur;
            cur = nxt[cur];
        }
        return -1;
    }

    /* 添加点与点间的边函数 */
    protected boolean addEdgeSide(int u, int v, int w){
        if(u == v || !active[u] || !active[v]) return false;
        to[edgeCount] = v;
        weight[edgeCount] = w;
        nxt[edgeCount] = head[u];

        head[u] = edgeCount++;
        return true;
    }

    /* 保证双向加边，逻辑边固定双向实际边 */
    protected boolean addEdge(int u, int v, int w){
        // 单独调用时容量检查
        while(edgeCount + 3 > maxEdgeNum){
            if(!exEdge()){
                System.err.println("加边失败，达到图边数量上限");
                return false;
            }
        }
        // 防重边
        if(findEdge(u, v) != -1) return false;
        boolean flag = true;
        flag &= addEdgeSide(u, v, w);
        flag &= addEdgeSide(v, u, w);
        return flag;
    }

    /* 验证数据合法性函数 */
    // 新加入的顶点、<新顶点边连接的顶点，该边权重>
    protected boolean isDataCorrect(int nodeId, Pair<Integer, Integer>[] edges){
        // 如果某顶点被添加过 防御性编程 大概率没啥用
        if(active[nodeId]){
            return false;
        }

        // 不会向不存在的点加边，也不会有自环
        for(int i = 0; i < edges.length; i++){
            // 如果有不存在目标顶点的边，freeid中的边得特别判断
            if(edges[i].first() >= nodeCount || edges[i].first() < 0 || Find.find(freeId, freeIdCount, edges[i].first()) != -1){
                return false;
            }
            // 如果有自环
            if(edges[i].first() == nodeId){
                return false;
            }
            for(int j = 0; j < edges.length; j++){
                if(i != j && edges[i].first() == edges[j].first()) return false;
            }
        }

        return true;
    }

    /* ID发放函数 */
    // 意义在于子类可以自由处理顶点的特征值，名称查找或者修改每个顶点的结构均可
    // 发id 调用方需要检查id是否成功发出，除非空间不足不然发id一定发一个正确的id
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

    /* 顶点添加函数 */
    // 加点需要先取空id再操作，子类会取空id存入哈希表方便根据顶点名称查id，再进行处理
    // 单独写取空id函数，如果取不出来执行扩容再取一次
    // 取id -> 加点 逻辑是在业务逻辑中进行的 分步操作
    protected boolean addNode(int nodeId, Pair<Integer, Integer>[] edges){
        
        // 数据校验正确再操作
        if(!isDataCorrect(nodeId, edges)){
            return false;
        }
        active[nodeId] = true;
        while(edgeCount + edges.length*2 > maxEdgeNum){
            if(!exEdge()){
                System.err.println("加边失败，达到图边数量上限");
                active[nodeId] = false;
                return false;
            }
        }
        for(int i = 0; i < edges.length; i++){
            // 双向加边，约定双单边添加，
            addEdge(nodeId, edges[i].first(), edges[i].second());
        }
        
        return true;
    }

    /* 扩容函数提升了程序的适应能力并避免了浪费空间 */
    /* 图扩容函数-顶点扩容 */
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

    /* 图扩容函数-边扩容 */
    protected boolean exEdge(){
        int newEdgeNum = maxEdgeNum*2;
        
        if(newEdgeNum > 200000) return false;
        
        int[] newTo = new int[newEdgeNum];
        int[] newWeight = new int[newEdgeNum];
        int[] newNxt = new int[newEdgeNum]; 
        boolean[] newDeadEdge = new boolean[newEdgeNum];
        System.arraycopy(to, 0, newTo, 0, maxEdgeNum);
        System.arraycopy(weight, 0, newWeight, 0, maxEdgeNum);
        System.arraycopy(nxt, 0, newNxt, 0, maxEdgeNum);
        System.arraycopy(deadEdge, 0, newDeadEdge, 0, maxEdgeNum);
        to = newTo;
        weight = newWeight;
        nxt = newNxt;
        deadEdge = newDeadEdge;

        maxEdgeNum = newEdgeNum;
        return true;
    }

    /* 边槽触发压缩函数 */
    protected boolean compactDeadEdge() {
        // 新建初始化
        int[] newTo = new int[maxEdgeNum];
        int[] newWeight = new int[maxEdgeNum];
        int[] newNxt = new int[maxEdgeNum];
        boolean[] newDeadEdge = new boolean[maxEdgeNum];
        int[] newHead = new int[maxNodeNum];
        for(int i = 0; i < head.length; i++){
            newHead[i] = -1;
        }
        // 转移旧数据
        int newEdgeCount = 0;
        for (int i = 0; i < edgeCount; i += 2) {
            if (deadEdge[i]) continue;
            int u = to[i ^ 1];
            int v = to[i];
            int w = weight[i];

            newTo[newEdgeCount] = v;
            newWeight[newEdgeCount] = w;
            newNxt[newEdgeCount] = newHead[u];
            newHead[u] = newEdgeCount++;

            newTo[newEdgeCount] = u;
            newWeight[newEdgeCount] = w;
            newNxt[newEdgeCount] = newHead[v];
            newHead[v] = newEdgeCount++;
        }

        // 更新并返回
        to = newTo;
        weight = newWeight;
        nxt = newNxt;
        deadEdge = newDeadEdge;
        head = newHead;
        edgeCount = newEdgeCount;
        deadEdgeNum = 0;

        return true;
    }

    /* 删边函数 */
    protected boolean deleteEdge(int u, int v){
        int cur = head[u];
        while(cur != -1){
            if(!deadEdge[cur] && to[cur] == v){
                deadEdge[cur] = true;
                deadEdge[cur^1] = true;
                deadEdgeNum += 2;

                // 触发式重建
                if (deadEdgeNum > maxEdgeNum / 2) {
                    return compactDeadEdge();
                }
                return true;
            }
            cur = nxt[cur];
        }

        return false;
    }

    /* 删除顶点函数 */
    protected boolean deleteNode(int aimNode){
        // 删除点放进空置序列
        active[aimNode] = false;            // 节点被休眠
        freeId[freeIdCount] = aimNode;
        freeIdCount++;

        // 应该删边了
        int cur = head[aimNode];
        head[aimNode] = -1;
        while(cur != -1){
            if(!deadEdge[cur]){
                deadEdge[cur] = true;
                deadEdge[cur^1] = true;
                deadEdgeNum += 2;
            }
            cur = nxt[cur];
        }

        // 触发式重建
        if (deadEdgeNum > maxEdgeNum / 2) {
            return compactDeadEdge();
        }

        return true;
    }

    /* 这是修改权重函数 */
    protected boolean updateWeight(int u, int v, int w){
        int cur = findEdge(u, v);
        if(cur == -1) return false;
        weight[cur] = w;
        weight[cur^1] = w;
        return true;
    }

    // 调试用
    protected void show(){
        for(int i = 0; i < nodeCount; i++){
            System.out.print("node:"+i);
            System.out.println();
            int cur = head[i];
            while(cur != -1){
                if(!deadEdge[cur])System.out.print(cur + " | ");
                cur = nxt[cur];
            }
            System.out.println();
        }
    }


}