package com.guanfu.primrouter.util;

public class Find {
    // 查找函数，如果不存在返回-1，否则返回索引号
    public static int find(int[] a, int target){
       return find(a, target, a.length);
    }

    public static int find(int[] a, int length, int target){
        for(int i = 0; i < length; i++){
            if(a[i] == target){
                return i;
            }
        }
        return -1;
    }
}
