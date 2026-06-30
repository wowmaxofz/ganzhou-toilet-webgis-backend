package com.gis.controller;

import com.alibaba.fastjson.JSONObject;
import com.gis.model.GeoJsonResponse;
import com.gis.service.RoadService;
import org.springframework.web.bind.annotation.*;

/**
 * 路网与最短路径接口控制器
 */
@RestController
@RequestMapping("/api/roads")
public class RoadController {

    private final RoadService roadService;

    public RoadController(RoadService roadService) {
        this.roadService = roadService;
    }

    /**
     * GET /api/roads
     * 加载所有路网数据
     */
    @GetMapping
    public GeoJsonResponse getAllRoads() {
        JSONObject data = roadService.getAllRoads();
        return GeoJsonResponse.success(data);
    }

    /**
     * GET /api/roads/shortest-path?startLon=115.41&startLat=25.95&endLon=115.42&endLat=25.96
     * 最短路径分析（核心接口）
     * 返回路径 LineString GeoJSON，包含起终点标记
     */
    @GetMapping("/shortest-path")
    public GeoJsonResponse shortestPath(
            @RequestParam double startLon,
            @RequestParam double startLat,
            @RequestParam double endLon,
            @RequestParam double endLat) {

        JSONObject result = roadService.shortestPath(startLon, startLat, endLon, endLat);

        if (result.containsKey("error")) {
            return GeoJsonResponse.success(result.getString("error"), result);
        }
        return GeoJsonResponse.success(result);
    }

    /**
     * GET /api/roads/nearest-toilet?lon=115.41&lat=25.95
     * 从当前位置到最近开放公厕的最短路径
     */
    @GetMapping("/nearest-toilet")
    public GeoJsonResponse pathToNearestToilet(
            @RequestParam double lon,
            @RequestParam double lat) {

        JSONObject result = roadService.pathToNearestToilet(lon, lat);

        if (result.containsKey("error")) {
            // 即使无路径，也返回最近公厕（供前端展示"不可达但最近的公厕"）
            return GeoJsonResponse.success(result.getString("error"), result);
        }
        return GeoJsonResponse.success(result);
    }

    /**
     * GET /api/roads/nearest-node?lon=115.41&lat=25.95
     * 查找最近路网节点（调试用）
     */
    @GetMapping("/nearest-node")
    public GeoJsonResponse findNearestNode(
            @RequestParam double lon,
            @RequestParam double lat) {

        Long nodeId = roadService.findNearestNode(lon, lat);
        if (nodeId == null) {
            return GeoJsonResponse.error("未找到最近路网节点");
        }
        JSONObject data = new JSONObject();
        data.put("node_id", nodeId);
        return GeoJsonResponse.success(data);
    }
}
