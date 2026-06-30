package com.gis;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 于都县公厕位置查询与最短路径规划系统 — 启动类
 */
@SpringBootApplication
public class GisApplication {

    public static void main(String[] args) {
        SpringApplication.run(GisApplication.class, args);
        System.out.println("========================================");
        System.out.println("  于都县公厕GIS系统后端启动成功！");
        System.out.println("  API地址: http://localhost:8081");
        System.out.println("========================================");
    }
}
