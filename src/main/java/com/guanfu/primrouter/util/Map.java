package com.guanfu.primrouter.util;

/*
================================== 以下为Map可调用函数说明 ==================================

2-1 Map构造函数
函数名：    Map();
参数说明：  无。
说明：      默认容量 200000 初始化哈希表（顶点 id 上限 131072，负载低于 0.66，无需扩容）。

2-2 Map构造函数-指定容量
函数名：    Map(int length);
参数说明：  初始槽数组容量。
说明：      按指定容量初始化哈希表，采用拉链法（槽数组 + 链表）。

2-3 计算槽位函数
函数名：    getIdx(K s);
参数说明：  待计算的键。
说明：      用 Hash.hashCode(s.toString()) % table.length 得到槽号，供类内各函数使用。

2-4 查找节点函数
函数名：    isHave(K s);
参数说明：  待查找的键。
说明：      沿槽位链表用 equals 逐个比较键，找到返回对应节点引用，不存在返回 null；仅供类内使用。

2-5 添加键值对函数
函数名：    put(K s, V x);
参数说明：  键，值。
说明：      键已存在则替换其值并返回旧值；不存在则新建节点头插到槽位链表，
            sizeCount++，返回 null。

2-6 查询值函数
函数名：    get(K s);
参数说明：  键。
说明：      返回键对应的值，不存在返回 null。

2-7 删除键值对函数
函数名：    remove(K s);
参数说明：  键。
说明：      找到并摘除节点（分链头、链中尾两种情况），sizeCount--，返回被删的值；
            不存在返回 null。

2-8 查询大小函数
函数名：    size();
参数说明：  无。
说明：      返回当前键值对个数。

2-9 判空函数
函数名：    empty();
参数说明：  无。
说明：      sizeCount 为 0 返回 true，否则返回 false。

*/

/* 约定找不到的时候都返回null */
public class Map<K, V> {
    // 链表节点
    private static class Node<K, V>{
        K key;
        V value;
        Node<K, V> next;
    }

    // 哈希邻接表
    private Node<K, V>[] table;
    // 计数器
    private int sizeCount = 0;

    /* 构造器函数 */
    public Map(){
        this(200000);
    }
    /* 构造器函数-重载 */
    @SuppressWarnings("unchecked")
    public  Map(int length){
        table = (Node<K, V>[]) new Node[length];
    }

    /* 名称直接映射id函数 */
    private int getIdx(K s){
        return Hash.hashCode(s.toString()) % table.length;
    }

    /* 查找键值对存在函数 */
    // 找到了返回存在的一对，未找到返回null
    private Node<K, V> isHave(K s){
        int idx = getIdx(s);
        Node<K, V> tmpNode = table[idx];
        while(tmpNode != null){
            if(tmpNode.key.equals(s)){
                return tmpNode;
            }
            tmpNode = tmpNode.next;
        }
        return null;
    }

    /* 添加键值对（字符串）函数 */
    public V put(K s, V x){
        // 有旧值则返回旧值
        Node<K, V> tmpNode = isHave(s);
        if(tmpNode == null){
            int idx = getIdx(s);
            Node<K, V> newNode = new Node<>();
            newNode.key = s;
            newNode.value = x;
            newNode.next = table[idx];
            table[idx] = newNode;
            sizeCount++;
            return null;
        }else{
            V t = tmpNode.value;
            tmpNode.value = x;
            return t;
        }
    }

    /* 根据键查询值函数 */
    public V get(K s){
        Node<K, V> tmpNode = isHave(s);
        if(tmpNode == null) return null;
        else return tmpNode.value;
    }

    /* 删除函数 */
    public V remove(K s){
        int idx = getIdx(s);
        Node<K, V> tmpNode = table[idx];
        if(tmpNode == null){
            return null;
        }
        if(tmpNode.key.equals(s)){
            table[idx] = tmpNode.next;
            sizeCount--;
            return tmpNode.value;
        }
        while(tmpNode.next != null){
            if(tmpNode.next.key.equals(s)){
                Node<K, V> removeNode = tmpNode.next;
                tmpNode.next = removeNode.next;
                sizeCount--;
                return removeNode.value;
            }
            tmpNode = tmpNode.next;
        }
        return null;
    }

    /* 查询map大小函数 */
    public int size(){
        return sizeCount;
    }

    /* 判空函数 */
    public boolean empty(){
        if(size() == 0){
            return true;
        }else{
            return false;
        }
    }
}
