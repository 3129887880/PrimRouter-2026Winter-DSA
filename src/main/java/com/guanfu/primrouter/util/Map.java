package com.guanfu.primrouter.util;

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
    public  Map(int length){
        table = (Node<K, V>[]) new Node[length];
    }

    /* 名称直接映射id函数 */
    public int getIdx(K s){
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
