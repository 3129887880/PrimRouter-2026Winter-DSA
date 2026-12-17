package com.guanfu.primrouter.model;

/*
 * Dijkstra 动态演示追踪：与 Dijkstra.compute 相同的数组版算法，
 * 但把每一轮“选点”和每次“松弛”都记录成一个 Step，供前端逐帧播放。
 */
public class DijkstraTrace {

    public static final int INF = Integer.MAX_VALUE;

    /*
     * 一步演示：
     *   type = "select"：选中并确认节点 node（本轮 dist 最小）
     *   type = "relax" ：从 from 到 to 的边（权重 weight）做松弛，
     *                    before/after 为更新前后的 dist[to]，improved 表示是否更新
     *   type = "done"  ：算法结束
     */
    public record Step(String type, String node, String from, String to,
                       int weight, int before, int after, boolean improved, String desc) {}

    public record Result(String src, Step[] steps, String message) {}

    public static Result run(int src, RouterGraph g) {
        int cap = g.getCapacity();
        int idCount = g.getNodeCount();
        int[] dist = new int[cap];
        boolean[] used = new boolean[cap];
        for (int i = 0; i < cap; i++) {
            dist[i] = INF;
        }
        dist[src] = 0;

        Step[] buf = new Step[idCount + g.getEdgeCount() + 2];
        int cnt = 0;
        String srcName = g.getName(src);
        int rounds = 0;

        while (true) {
            int cur = -1;
            for (int i = 0; i < idCount; i++) {
                if (!used[i] && dist[i] != INF && (cur == -1 || dist[i] < dist[cur])) {
                    cur = i;
                }
            }
            if (cur == -1) {
                buf[cnt++] = new Step("done", null, null, null, 0, 0, 0, false,
                        "算法结束：所有可达节点的最短距离已确定，Dijkstra 完成");
                break;
            }
            used[cur] = true;
            rounds++;
            String curName = g.getName(cur);
            buf[cnt++] = new Step("select", curName, null, null, 0, dist[cur], dist[cur], false,
                    "第 " + rounds + " 轮：未确定节点中 dist 最小的是 " + curName
                            + "（dist=" + dist[cur] + "），确认它的最短距离");

            for (int e = g.firstEdge(cur); e != -1; e = g.nextEdge(e)) {
                if (g.isDeadEdge(e)) continue;
                int v = g.edgeTo(e);
                if (used[v]) continue;
                int w = g.edgeWeight(e);
                String vName = g.getName(v);
                int before = dist[v];
                long nd = (long) dist[cur] + w;
                String beforeStr = before == INF ? "∞" : String.valueOf(before);
                boolean improved = nd < before;
                String desc;
                if (improved) {
                    dist[v] = (int) nd;
                    desc = "松弛边 " + curName + " → " + vName + "（权重 " + w + "）：dist[" + curName + "]+" + w
                            + "=" + nd + " < " + beforeStr + "，更新 dist[" + vName + "]=" + nd;
                } else {
                    desc = "松弛边 " + curName + " → " + vName + "（权重 " + w + "）：dist[" + curName + "]+" + w
                            + "=" + nd + " ≥ " + beforeStr + "，不更新";
                }
                buf[cnt++] = new Step("relax", null, curName, vName, w, before,
                        improved ? (int) nd : before, improved, desc);
            }
        }

        Step[] steps = new Step[cnt];
        System.arraycopy(buf, 0, steps, 0, cnt);
        return new Result(srcName, steps, "共 " + cnt + " 步");
    }
}
