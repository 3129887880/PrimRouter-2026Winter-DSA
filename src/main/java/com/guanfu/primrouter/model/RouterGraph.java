package com.guanfu.primrouter.model;

import com.guanfu.primrouter.util.Map;

/*
================================== 以下为RouterGraph可调用函数说明 ==================================

3-1 RouterGraph构造函数
函数名：    RouterGraph();
参数说明：  无。
说明：      默认节点数（16）构造，初始化名称查询结构 nameToId（Map）与 id 查名称数组 idToName。

3-2 RouterGraph构造函数-指定容量
函数名：    RouterGraph(int nodesNum);
参数说明：  初始节点数。
说明：      调 super(nodesNum) 初始化 Graph，再按 maxNodeNum 初始化 nameToId 与 idToName。

3-3 顶点扩容重写函数
函数名：    exNode();
参数说明：  无。
说明：      重写父类 exNode，扩容成功后把 idToName 同步扩容并复制旧数据，保证按 id 仍能查到名称。

3-4 按名称添加顶点函数
函数名：    addNode(String nodeString, Pair<Integer, Integer>[] edges);
参数说明：  顶点名称，邻边数组（元素为 <邻居顶点 id, 边权重>）。
说明：      名称已存在返回 false（防止重名）；getNewId 取 id，取不到返回 false；
            先登记 nameToId，再调父类 addNode，父类失败则调 deleteNode 回滚并返回 false；
            成功记录 idToName 后返回 true。

3-5 按名称删除顶点函数
函数名：    deleteNode(String aimString);
参数说明：  待删除顶点名称。
说明：      名称查不到返回 false；移除 nameToId 中记录、idToName 对应处置 null，
            再调父类 deleteNode 完成逻辑删点。

3-6 查询顶点名称函数
函数名：    getName(int id);
参数说明：  顶点 id。
说明：      返回 idToName[id]，未激活或不存在时为 null。

3-7 修改链路权重函数
函数名：    updateWeight(String uString, String vString, int w);
参数说明：  两端顶点名称，新权重。
说明：      按名称查 id，任一不存在返回 false，再调父类 updateWeight。

3-8 添加链路函数
函数名：    addEdge(String uString, String vString, int w);
参数说明：  两端顶点名称，边权。
说明：      按名称查 id，任一不存在返回 false，再调父类 addEdge。

3-9 删除链路函数
函数名：    deleteEdge(String uString, String vString);
参数说明：  两端顶点名称。
说明：      按名称查 id，任一不存在返回 false，再调父类 deleteEdge。

3-10 顶点存在查询函数
函数名：    contains(String aim);
参数说明：  顶点名称。
说明：      nameToId 中能查到返回 true，否则返回 false。

3-11 查询链路权重函数
函数名：    getWeight(String uString, String vString);
参数说明：  两端顶点名称。
说明：      按名称查 id，任一不存在返回 -1，否则返回父类 getWeight。

3-12 名称查 id 函数
函数名：    getId(String routerName);
参数说明：  顶点名称。
说明：      返回名称对应的顶点 id，不存在返回 -1。

*/

public class RouterGraph extends Graph{
    protected Map<String, Integer> nameToId;
    protected String[] idToName;

    // 构造函数
    public RouterGraph(){
        this(16);
    }
    public RouterGraph(int nodesNum){
        super(nodesNum);
        nameToId = new Map<>();
        idToName = new String[maxNodeNum];
    }

    /* exNode重写 为了能id查name */
    @Override
    protected boolean exNode(){
        int lastLength = maxNodeNum;
        if(!super.exNode()) return false;
        String[] newIdToName = new String[maxNodeNum];
        System.arraycopy(idToName, 0, newIdToName, 0, lastLength);
        idToName = newIdToName;
        return true;
    }

    // 增
    public boolean addNode(String nodeString, Pair<Integer, Integer>[] edges) {
        if(nameToId.get(nodeString) != null){
            return false;
        }

        int nodeId = getNewId();
        if(nodeId == -1) return false;
        nameToId.put(nodeString, nodeId);
        if(!super.addNode(nodeId, edges)){
            deleteNode(nodeString);
            return false;
        }
        idToName[nodeId] = nodeString;
        return true;
    }

    // 删
    public boolean deleteNode(String aimString) {
        Integer aimNode = nameToId.get(aimString);
        if(aimNode == null) return false;
        nameToId.remove(aimString);
        idToName[aimNode] = null;
        return super.deleteNode(aimNode);
    }

    // 查
    public String getName(int id){
        return idToName[id];
    }

    // 改
    public boolean updateWeight(String uString, String vString, int w) {
        Integer u = nameToId.get(uString);
        Integer v = nameToId.get(vString);
        if(u == null || v == null) return false;
        return super.updateWeight(u, v, w);
    }
    
    /* 改-连接路由连接函数 */
    public boolean addEdge(String uString, String vString, int w){
        Integer u = nameToId.get(uString);
        Integer v = nameToId.get(vString);
        if(u == null || v == null) return false;
        return super.addEdge(u, v, w);
    }
    
    /* 删-删除路由链接函数 */
    public boolean deleteEdge(String uString, String vString){
        Integer u = nameToId.get(uString);
        Integer v = nameToId.get(vString);
        if(u == null || v == null) return false;
        return super.deleteEdge(u, v);
    }

    /* 查-查找某路由器是否存在 */
    public boolean contains(String aim){
        return nameToId.get(aim) != null;
    }

    /* 查-查询路径代价 */
    public int getWeight(String uString, String vString){
        Integer u = nameToId.get(uString);
        Integer v = nameToId.get(vString);
        if(u == null || v == null) return -1;
        return super.getWeight(u, v);
    }

    /* 访问接口 */
    public int getId(String routerName){
        Integer id = nameToId.get(routerName);
        return id == null ? -1 : id;
    }
}