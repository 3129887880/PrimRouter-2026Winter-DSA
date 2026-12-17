package com.guanfu.primrouter.model;

import com.guanfu.primrouter.util.Map;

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