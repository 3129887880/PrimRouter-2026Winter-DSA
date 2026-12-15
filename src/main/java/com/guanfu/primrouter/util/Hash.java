package com.guanfu.primrouter.util;

/* 字符串哈希，未写其他数据类型，目前用不到 */
public class Hash{
    public static int hashCode(String s){
        int h = 0;
        for(int i = 0; i < s.length(); i++){
            h = h*31 + s.charAt(i);
        }
        h ^= h >>> 16;
        return  h & 0x7fffffff;
    }
}