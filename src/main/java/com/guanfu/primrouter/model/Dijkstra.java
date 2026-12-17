package com.guanfu.primrouter.model;

import com.guanfu.primrouter.util.MinHeap;

/*
================================== 以下为Dijkstra可调用函数说明 ==================================

5-1 朴素最短路径计算函数
函数名：    computeNormal(int src, RouterGraph rGraph);
参数说明：  源顶点 id，路由图。
说明：      朴素 Dijkstra：每轮扫一遍没确认的顶点，挑 dist 最小的确认，再松弛它的邻边，
            结果写进 RoutingTable（dist 是最短距离，nxt[i] 是从 src 去 i 的第一跳，
            不可达为 -1）。留着和堆优化版比性能。

5-2 堆优化最短路径计算函数
函数名：    computeHeap(int src, RouterGraph rGraph);
参数说明：  源顶点 id，路由图。
说明：      用小根堆（MinHeap 索引堆）挑 dist 最小的顶点，堆顶就是最小的；
            松弛成功时在堆里就 decrease，不在就 push；结果和朴素版完全一样，Prim 里用这个。

            两版都会把过程记进静态数组 traceFrom/traceTo/traceBefore/traceAfter
            （条数 traceCnt），/api/demo 拿去做演示：traceTo 为 null 是 select 步
            （确认 from，after 是它的 dist），否则是 relax 步（from 松弛到 to，
            before/after 是松弛前后的 dist）。后一次 compute 会盖掉前一次的 trace。
            traceOn 为 false 时不分配也不记步骤（性能评估用），默认 true。
            调用方保证 src 合法且已激活。

*/

public class Dijkstra {
    /* 增加用来记录算法步骤的容器 */
    public static int traceCnt;
    public static String[] traceFrom;
    public static String[] traceTo;
    public static int[] traceBefore;
    public static int[] traceAfter;
    /* 步骤记录开关 */
    public static boolean traceOn = true;

    /* 朴素版 每轮扫描全部顶点选最小 */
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
        if(traceOn){
            int cap = rGraph.getNodeCount() + rGraph.getEdgeCount() + 1;
            traceFrom = new String[cap];
            traceTo = new String[cap];
            traceBefore = new int[cap];
            traceAfter = new int[cap];
            traceCnt = 0;
        }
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
            if(traceOn){
                traceFrom[traceCnt] = rGraph.getName(cur);
                traceTo[traceCnt] = null;
                traceBefore[traceCnt] = 0;
                traceAfter[traceCnt] = dist[cur];
                traceCnt++;
            }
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
                        if(traceOn){
                            traceFrom[traceCnt] = rGraph.getName(cur);
                            traceTo[traceCnt] = rGraph.getName(curNode);
                            traceBefore[traceCnt] = before;
                            traceAfter[traceCnt] = dist[curNode];
                            traceCnt++;
                        }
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
        if(traceOn){
            int cap = rGraph.getNodeCount() + rGraph.getEdgeCount() + 1;
            traceFrom = new String[cap];
            traceTo = new String[cap];
            traceBefore = new int[cap];
            traceAfter = new int[cap];
            traceCnt = 0;
        }
        /* ----- */

        MinHeap heap = new MinHeap(rGraph.maxNodeNum);
        heap.push(src, 0);

        while(!heap.isEmpty()){
            int cur = heap.pop();
            visited[cur] = true;

            /* ----- */
            if(traceOn){
                traceFrom[traceCnt] = rGraph.getName(cur);
                traceTo[traceCnt] = null;
                traceBefore[traceCnt] = 0;
                traceAfter[traceCnt] = dist[cur];
                traceCnt++;
            }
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
                        if(traceOn){
                            traceFrom[traceCnt] = rGraph.getName(cur);
                            traceTo[traceCnt] = rGraph.getName(curNode);
                            traceBefore[traceCnt] = before;
                            traceAfter[traceCnt] = dist[curNode];
                            traceCnt++;
                        }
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
