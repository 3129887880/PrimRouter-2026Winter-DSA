package com.guanfu.primrouter.model;

import com.guanfu.primrouter.util.MinHeap;

/*
================================== 以下为Dijkstra可调用函数说明 ==================================

5-1 朴素最短路径计算函数
函数名：    computeNormal(int src, RouterGraph rGraph);
参数说明：  源顶点 id，路由图。
说明：      朴素 Dijkstra：每轮扫描未访问顶点取 dist 最小者，确认后松弛其邻边，
            结果写入 RoutingTable（dist 为最短距离，nxt[i] 为从 src 出发去 i 的第一跳，
            不可达为 -1）。复杂度 O(V^2 + E)，保留用于与堆优化版做性能对比。

5-2 堆优化最短路径计算函数
函数名：    computeHeap(int src, RouterGraph rGraph);
参数说明：  源顶点 id，路由图。
说明：      小根堆（MinHeap 索引堆）维护未确认顶点，堆顶即 dist 最小者；
            松弛成功时若顶点已在堆中则 decrease，否则 push，复杂度 O((V+E)logV)；
            结果与朴素版完全一致，Prim 默认调用这个。

            两者都把算法过程记入静态数组 traceFrom/traceTo/traceBefore/traceAfter
            （条数 traceCnt），供路由层 /api/demo 播放：traceTo 为 null 是 select 步
            （确认 from，after 为其 dist），否则是 relax 步（from 松弛到 to，
            before/after 为松弛前后 dist）。后调用的 compute 会覆盖前一次的 trace。
            约定调用方保证 src 合法且已激活。

*/

public class Dijkstra {
    /* 增加用来记录算法步骤的容器 */
    public static int traceCnt;
    public static String[] traceFrom;
    public static String[] traceTo;
    public static int[] traceBefore;
    public static int[] traceAfter;

    /* 朴素版：每轮扫描全部顶点选 dist 最小者 */
    public static RoutingTable computeNormal(int src, RouterGraph rGraph){
        RoutingTable newTable = new RoutingTable(rGraph.maxNodeNum);
        int[] prev = new int[rGraph.maxNodeNum];
        int[] dist = new int[rGraph.maxNodeNum];
        boolean[] visited = new boolean[rGraph.maxNodeNum];
        for(int i = 0; i < rGraph.maxNodeNum; i++){
            prev[i] = -1;
            dist[i] = Integer.MAX_VALUE;
            visited[i] = false;
        }
        dist[src] = 0;

        /* ----- */
        int cap = rGraph.getNodeCount() + rGraph.getEdgeCount() + 1;
        traceFrom = new String[cap];
        traceTo = new String[cap];
        traceBefore = new int[cap];
        traceAfter = new int[cap];
        traceCnt = 0;
        /* ----- */

        for(int cnt = 0; cnt < rGraph.getNodeCount(); cnt++){
            int cur = -1;

            for(int i = 0; i < rGraph.maxNodeNum; i++){
                if(!visited[i] && dist[i] != Integer.MAX_VALUE && (cur == -1 || dist[i] < dist[cur])){
                    cur = i;
                }
            }
            if(cur == -1) break;
            visited[cur] = true;

            /* ----- */
            traceFrom[traceCnt] = rGraph.getName(cur);
            traceTo[traceCnt] = null;
            traceBefore[traceCnt] = 0;
            traceAfter[traceCnt] = dist[cur];
            traceCnt++;
            /* ----- */
            
            // 取第一条边
            int curEdge = rGraph.firstEdge(cur);

            while (curEdge != -1) {
                if(!rGraph.isDeadEdge(curEdge)){
                    int curNode = rGraph.edgeTo(curEdge);
                    int curWeight = rGraph.edgeWeight(curEdge);
                    if(!visited[curNode]){

                        /* --- */
                        int before = dist[curNode];
                        /* --- */

                        if(dist[cur] + curWeight < dist[curNode]){
                            prev[curNode] = cur;
                            dist[curNode] = dist[cur] + curWeight;
                        }

                        /* ----- */
                        traceFrom[traceCnt] = rGraph.getName(cur);
                        traceTo[traceCnt] = rGraph.getName(curNode);
                        traceBefore[traceCnt] = before;
                        traceAfter[traceCnt] = dist[curNode];
                        traceCnt++;
                        /* ----- */
                    }
                }
                curEdge = rGraph.nextEdge(curEdge);
            }
        }

        newTable.dist = dist;
        for(int i = 0; i < rGraph.maxNodeNum; i++){
            if(dist[i] != Integer.MAX_VALUE && i != src){
                int last = i;
                while(prev[last] != src){
                    last = prev[last];
                }
                newTable.nxt[i] = last;
            }
        }

        return newTable;
    }

    /* 堆优化版 用索引小根堆选dist最小 */
    public static RoutingTable computeHeap(int src, RouterGraph rGraph){
        RoutingTable newTable = new RoutingTable(rGraph.maxNodeNum);
        int[] prev = new int[rGraph.maxNodeNum];
        int[] dist = new int[rGraph.maxNodeNum];
        boolean[] visited = new boolean[rGraph.maxNodeNum];
        for(int i = 0; i < rGraph.maxNodeNum; i++){
            prev[i] = -1;
            dist[i] = Integer.MAX_VALUE;
            visited[i] = false;
        }
        dist[src] = 0;

        /* ----- */
        int cap = rGraph.getNodeCount() + rGraph.getEdgeCount() + 1;
        traceFrom = new String[cap];
        traceTo = new String[cap];
        traceBefore = new int[cap];
        traceAfter = new int[cap];
        traceCnt = 0;
        /* ----- */

        MinHeap heap = new MinHeap(rGraph.maxNodeNum);
        heap.push(src, 0);

        while(!heap.isEmpty()){
            int cur = heap.pop();
            visited[cur] = true;

            /* ----- */
            traceFrom[traceCnt] = rGraph.getName(cur);
            traceTo[traceCnt] = null;
            traceBefore[traceCnt] = 0;
            traceAfter[traceCnt] = dist[cur];
            traceCnt++;
            /* ----- */

            // 取第一条边
            int curEdge = rGraph.firstEdge(cur);

            while (curEdge != -1) {
                if(!rGraph.isDeadEdge(curEdge)){
                    int curNode = rGraph.edgeTo(curEdge);
                    int curWeight = rGraph.edgeWeight(curEdge);
                    if(!visited[curNode]){

                        /* --- */
                        int before = dist[curNode];
                        /* --- */

                        if(dist[cur] + curWeight < dist[curNode]){
                            prev[curNode] = cur;
                            dist[curNode] = dist[cur] + curWeight;
                            if(heap.contains(curNode)) heap.decrease(curNode, dist[curNode]);
                            else heap.push(curNode, dist[curNode]);
                        }

                        /* ----- */
                        traceFrom[traceCnt] = rGraph.getName(cur);
                        traceTo[traceCnt] = rGraph.getName(curNode);
                        traceBefore[traceCnt] = before;
                        traceAfter[traceCnt] = dist[curNode];
                        traceCnt++;
                        /* ----- */
                    }
                }
                curEdge = rGraph.nextEdge(curEdge);
            }
        }

        newTable.dist = dist;
        for(int i = 0; i < rGraph.maxNodeNum; i++){
            if(dist[i] != Integer.MAX_VALUE && i != src){
                int last = i;
                while(prev[last] != src){
                    last = prev[last];
                }
                newTable.nxt[i] = last;
            }
        }

        return newTable;
    }
}
