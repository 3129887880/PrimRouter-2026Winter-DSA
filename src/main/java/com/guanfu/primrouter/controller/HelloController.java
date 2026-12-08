package com.guanfu.primrouter.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HelloController {

    @GetMapping("/api/hello")
    public String hello() {
        return "OK, now primrouter is running. （。＾▽＾）";
    }
    
}