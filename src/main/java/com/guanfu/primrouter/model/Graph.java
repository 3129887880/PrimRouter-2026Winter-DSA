package com.guanfu.primrouter.model;

import com.guanfu.primrouter.util.Find;

/*
================================== 以下为Graph可调用函数说明 ==================================

1-1 Graph构造函数
函数名：    Graph(int nodesNum);
参数说明：  初始节点数。
说明：      初始化构造Graph对象。
            图结构采用链式前向星存储图，对比邻接矩阵避免了空间浪费，
            对比邻接表每条边是一个对象，用数组存边，内存连续，数据量大时更快，
            缺点在于删边麻烦，但我们路由不常增删，并且对于存图、遍历、Dijkstra来说
            链式前向星的操作比较友好，索引可计算。

1-2 图上单向边搜索函数
函数名：    findEdge(int u, int v);
参数说明：  起点顶点 id，目标顶点 id。
说明：      沿 u 的邻接表查找一条存活（非 dead）且指向 v 的实边并返回边槽号，
            不存在返回 -1；其反向边槽号为返回值 ^ 1。

1-3 单向加边函数
函数名：    addEdgeSide(int u, int v, int w);
参数说明：  起点顶点id、目标顶点id、边权。
说明：      在 u 的邻接表头插入一条 u→v 的单向实边，占用一个边槽；
            u == v 或任一端点未激活返回 false。只加单边，约定由 addEdge 成对调用。

1-4 双向加边函数
函数名：    addEdge(int u, int v, int w);
参数说明：  顶点一id、顶点二id、边权。
说明：      逻辑边固定为两条实边。先做边容量预检，不足扩容，再防重边。
            然后连续两次 addEdgeSide，使 u→v 与 v→u
            占相邻槽 2k 和 2k+1（反向边 = 槽号 ^ 1）。成功返回 true。

1-5 新增顶点数据校验函数
函数名：    isDataCorrect(int nodeId, Pair<Integer, Integer>[] edges);
参数说明：  待新增顶点 id，邻边数组（元素为 <邻居顶点 id, 边权重>）。
说明：      校验 nodeId 尚未占用；每条边的邻居存在（0 <= id < nodeCount 且不在 freeId 中）、
            不是自环、没有重复邻居。全部通过返回 true。

1-6 顶点 ID 发放函数
函数名：    getNewId();
参数说明：  无。
说明：      优先从 freeId（空置顶点栈）弹出回收的 id；栈空时取 nodeCount 自增，
            取前检查容量，必要时 exNode 扩容。返回 -1 表示达到上限，调用方必须检查；
            addNode 失败时由调用方负责把 id 归还 freeId。

1-7 顶点添加函数
函数名：    addNode(int nodeId, Pair<Integer, Integer>[] edges);
参数说明：  顶点 id，邻边数组（元素为 <邻居顶点 id, 边权重>）。
说明：      先 isDataCorrect 校验，置 active，做边容量预检（exEdge，失败回滚 active），
            再逐条 edges 双向加边。成功返回 true，失败返回 false。

1-8 顶点扩容函数
函数名：    exNode();
参数说明：  无。
说明：      顶点容量翻倍（超过 200000 返回 false），新 head 初始化为 -1 后复制旧数据，
            复制 active、freeId，更新 maxNodeNum。

1-9 边扩容函数
函数名：    exEdge();
参数说明：  无。
说明：      边槽容量翻倍（超过 200000 返回 false），分别复制 to、weight、nxt、deadEdge，
            更新 maxEdgeNum。

1-10 边槽压缩重建函数
函数名：    compactDeadEdge();
参数说明：  无。
说明：      死边超过容量一半时触发。按边对（i += 2）扫描全部槽位，跳过 dead 的边对，
            由 to[i ^ 1] 得 u、to[i] 得 v，把存活边对写入新数组并重新头插链表；
            完成后替换数组，edgeCount 更新为存活边数，deadEdge 全 false，deadEdgeNum 归零。

1-11 删边函数
函数名：    deleteEdge(int u, int v);
参数说明：  两个端点的顶点 id。
说明：      沿 head[u] 找到存活的 u→v 槽，成对置 dead（cur 与 cur ^ 1），deadEdgeNum += 2；
            死边超过容量一半触发 compactDeadEdge。删除的是逻辑边（两条实边）。

1-12 删除顶点函数
函数名：    deleteNode(int aimNode);
参数说明：  待删除顶点 id。
说明：      置 active 为 false 并将 id 压入 freeId；先保存 head 链头再把 head[aimNode] 置 -1，
            遍历该顶点的边链表把每条边成对标记 dead，最后触发压缩检查。

1-13 修改权重函数
函数名：    updateWeight(int u, int v, int w);
参数说明：  两个端点的顶点 id，新权重。
说明：      findEdge 找到 u→v 边槽，找不到返回 false；
            两条实边（cur 与 cur ^ 1）权重同时修改，成功返回 true。

1-14 调试打印函数
函数名：    show();
参数说明：  无。
说明：      逐顶点打印邻接表中存活的边槽号，仅调试用。
*/

public abstract class Graph {
    
    /* 约定对于计数器，计数器值等于计数个数，使用时需要先修改内容再操作计数才能正确修改
        计数器值 = 已占用个数 = 下一次写入的下标 */

    // 顶点：链式前向星边索引、顶点是否激活、顶点数计数器
    private int[] head;
    private boolean[] active;
    private int nodeCount = 0;
    protected  int maxNodeNum = 0;
    // 删除后空置顶点 优先使用空置顶点 无空置再走nodeCount加新顶点
    // 本质是个栈，但为了更高的灵活性（find），且暂时未复用，所以还没封装
    private int[] freeId;
    private int freeIdCount = 0;

    // 边：链式前向星，去哪、权重、下一条边是谁、边计数器
    private int[] to;
    private int[] weight;
    private int[] nxt;
    private int edgeCount = 0;
    private int maxEdgeNum = 0;
    // 删边用
    private boolean[] deadEdge;
    private int deadEdgeNum = 0;

    // 构造函数
    protected Graph(){
        this(4);
    }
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
    protected int findEdge(int u, int v){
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
        freeId[freeIdCount] = aimNode;
        freeIdCount++;
        // 如果本就是休眠节点 即是子类调用回收发放的id用 直接返回即可
        if(!active[aimNode]) return true;
        active[aimNode] = false;            // 节点被休眠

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

    /* 这是查询权重函数 */
    protected int getWeight(int u, int v){
        int idx = findEdge(u, v);
        if(idx == -1) return idx;
        return weight[idx];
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
    
    /* 外部接口，解耦合用 */
    public int getCapacity()         { return maxNodeNum; }
    public int getNodeCount()        { return nodeCount; }
    public boolean isActive(int u)   { return active[u]; }
    public int firstEdge(int u)      { return head[u]; }
    public int nextEdge(int e)       { return nxt[e]; }
    public int edgeTo(int e)         { return to[e]; }
    public int edgeWeight(int e)     { return weight[e]; }
    public boolean isDeadEdge(int e) { return deadEdge[e]; }
    public int getEdgeCount()        { return edgeCount; }
}