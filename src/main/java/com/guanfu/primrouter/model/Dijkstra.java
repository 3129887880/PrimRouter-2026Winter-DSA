package com.guanfu.primrouter.model;

public class Dijkstra {
    public static RoutingTable compute(int src, RouterGraph rGraph){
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

        for(int cnt = 0; cnt < rGraph.getNodeCount(); cnt++){
            int cur = -1;

            for(int i = 0; i < rGraph.maxNodeNum; i++){
                if(!visited[i] && dist[i] != Integer.MAX_VALUE && (cur == -1 || dist[i] < dist[cur])){
                    cur = i;
                }
            }
            if(cur == -1) break;
            visited[cur] = true;
            
            // 取第一条边
            int curEdge = rGraph.firstEdge(cur);

            while (curEdge != -1) {
                if(!rGraph.isDeadEdge(curEdge)){
                    int curNode = rGraph.edgeTo(curEdge);
                    int curWeight = rGraph.edgeWeight(curEdge);
                    if(!visited[curNode] && dist[cur] + curWeight < dist[curNode]){
                        prev[curNode] = cur;
                        dist[curNode] = dist[cur] + curWeight;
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
