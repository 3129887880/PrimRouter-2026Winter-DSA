package com.guanfu.primrouter.util;

/*
================================== 以下为MinHeap可调用函数说明 ==================================

8-1 MinHeap构造函数
函数名：    MinHeap(int maxNodeNum);
参数说明：  顶点容量上限（与图一致）。
说明：      初始化堆数组 node、键值数组 key、位置数组 pos，pos 全部置 -1 表示不在堆中，
            size 归零。堆中存顶点 id 并按 key 比较，pos 记录顶点在堆中的下标，构成索引堆。

8-2 清空堆函数
函数名：    clear();
参数说明：  无。
说明：      pos 全部置 -1，size 归零。

8-3 判空函数
函数名：    isEmpty();
参数说明：  无。
说明：      size 为 0 返回 true，否则返回 false。

8-4 顶点是否在堆中函数
函数名：    contains(int v);
参数说明：  顶点 id。
说明：      pos[v] != -1 表示顶点在堆中，返回 true，否则返回 false。

8-5 入堆函数
函数名：    push(int v, int k);
参数说明：  顶点 id，键值（当前最短距离）。
说明：      顶点写入堆尾并记录 pos，size++，再上浮恢复小根性质；约定调用前该顶点不在堆中。

8-6 键值变小函数
函数名：    decrease(int v, int k);
参数说明：  顶点 id，新的更小键值。
说明：      按 pos 找到顶点在堆中的位置，改 key 后上浮恢复小根性质；
            约定调用前该顶点已在堆中，且 k 不大于旧 key。

8-7 出堆函数
函数名：    pop();
参数说明：  无。
说明：      返回堆顶顶点 id，pos 置 -1，size--；把堆尾搬到根再下沉恢复小根性质。
            约定堆非空时调用。

8-8 上浮函数
函数名：    siftUp(int idx);
参数说明：  待调整的堆位置下标。
说明：      key 小于父节点则交换，直到满足小根性质或到根。

8-9 下沉函数
函数名：    siftDown(int idx);
参数说明：  待调整的堆位置下标。
说明：      与左右孩子中 key 较小者比较，大于则交换，直到满足小根性质或到叶。

8-10 交换函数
函数名：    swap(int a, int b);
参数说明：  两个堆位置下标。
说明：      交换 node 与 key，并同步维护两个顶点对应的 pos。

*/

public class MinHeap {
    // 堆：堆中顶点、对应键值、顶点在堆中的下标、堆计数
    private int[] node;
    private int[] key;
    private int[] pos;
    private int size;

    /* 构造函数 */
    public MinHeap(int maxNodeNum) {
        node = new int[maxNodeNum];
        key = new int[maxNodeNum];
        pos = new int[maxNodeNum];
        for (int i = 0; i < maxNodeNum; i++) pos[i] = -1;
        size = 0;
    }

    /* 清空堆函数 */
    public void clear(){
        for(int i = 0; i < pos.length; i++){
            pos[i] = -1;
        }
        size = 0;
    }

    /* 判空函数 */
    public boolean isEmpty(){
        return size == 0;
    }

    /* 顶点是否在堆中函数 */
    public boolean contains(int v){
        return pos[v] != -1;
    }

    /* 入堆函数 */
    public void push(int v, int k){
        node[size] = v;
        key[size] = k;
        pos[v] = size;
        size++;
        siftUp(size - 1);
    }

    /* 键值变小函数 */
    public void decrease(int v, int k){
        int idx = pos[v];
        key[idx] = k;
        siftUp(idx);
    }

    /* 出堆函数 */
    public int pop(){
        int res = node[0];
        pos[res] = -1;
        size--;
        if(size > 0){
            node[0] = node[size];
            key[0] = key[size];
            pos[node[0]] = 0;
            siftDown(0);
        }
        return res;
    }

    /* 上浮函数 */
    private void siftUp(int idx){
        while(idx > 0){
            int parent = (idx - 1) / 2;
            if(key[parent] <= key[idx]) break;
            swap(parent, idx);
            idx = parent;
        }
    }

    /* 下沉函数 */
    private void siftDown(int idx){
        while(true){
            int left = idx * 2 + 1;
            if(left >= size) break;
            int small = left;
            int right = left + 1;
            if(right < size && key[right] < key[left]) small = right;
            if(key[idx] <= key[small]) break;
            swap(idx, small);
            idx = small;
        }
    }

    /* 交换函数 */
    private void swap(int a, int b){
        int tmpNode = node[a];
        node[a] = node[b];
        node[b] = tmpNode;
        int tmpKey = key[a];
        key[a] = key[b];
        key[b] = tmpKey;
        pos[node[a]] = a;
        pos[node[b]] = b;
    }
}
