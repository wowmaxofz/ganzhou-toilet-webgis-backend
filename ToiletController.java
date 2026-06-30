package com.gis.controller;

import com.alibaba.fastjson.JSONObject;
import com.gis.model.GeoJsonResponse;
import com.gis.model.Toilet;
import com.gis.service.ToiletService;
import org.springframework.web.bind.annotation.*;

/**
 * 公厕数据接口控制器
 * 提供数据加载、属性查询、空间查询、缓冲区分析、要素编辑等REST API
 */
@RestController
@RequestMapping("/api/toilets")
public class ToiletController {

    private final ToiletService toiletService;

    public ToiletController(ToiletService toiletService) {
        this.toiletService = toiletService;
    }

    // ==================== 1. 数据加载 ====================

    /**
     * GET /api/toilets
     * 加载所有公厕数据（GeoJSON）
     */
    @GetMapping
    public GeoJsonResponse getAll() {
        JSONObject data = toiletService.getAllToilets();
        return GeoJsonResponse.success("共 " + data.getJSONArray("features").size() + " 条记录", data);
    }

    // ==================== 2. 属性查询 ====================

    /**
     * GET /api/toilets/search?keyword=xxx
     * 按名称模糊查询
     */
    @GetMapping("/search")
    public GeoJsonResponse searchByName(@RequestParam String keyword) {
        JSONObject data = toiletService.searchByName(keyword);
        return GeoJsonResponse.success(data);
    }

    /**
     * GET /api/toilets/filter?feeType=免费&status=开放&accessible=有
     * 组合条件筛选
     */
    @GetMapping("/filter")
    public GeoJsonResponse filter(
            @RequestParam(required = false) String feeType,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String accessible,
            @RequestParam(required = false) String name) {
        JSONObject data = toiletService.combinedQuery(name, feeType, status, accessible);
        return GeoJsonResponse.success(data);
    }

    // ==================== 3. 空间查询 ====================

    /**
     * GET /api/toilets/bbox?minLon=115.40&minLat=25.94&maxLon=115.43&maxLat=25.97
     * 矩形框选查询
     */
    @GetMapping("/bbox")
    public GeoJsonResponse queryByBBox(
            @RequestParam double minLon,
            @RequestParam double minLat,
            @RequestParam double maxLon,
            @RequestParam double maxLat) {
        JSONObject data = toiletService.queryByBBox(minLon, minLat, maxLon, maxLat);
        return GeoJsonResponse.success(data);
    }

    /**
     * GET /api/toilets/point?lon=115.4113&lat=25.9576
     * 点击查询最近公厕
     */
    @GetMapping("/point")
    public GeoJsonResponse queryByPoint(
            @RequestParam double lon,
            @RequestParam double lat) {
        JSONObject data = toiletService.queryByPoint(lon, lat);
        return GeoJsonResponse.success(data);
    }

    // ==================== 4. 缓冲区分析 ====================

    /**
     * GET /api/toilets/buffer?lon=115.4113&lat=25.9576&radius=1000
     * 缓冲区查询：指定点周围指定半径（米）内的公厕
     */
    @GetMapping("/buffer")
    public GeoJsonResponse bufferQuery(
            @RequestParam double lon,
            @RequestParam double lat,
            @RequestParam double radius) {
        JSONObject data = toiletService.bufferQuery(lon, lat, radius);
        return GeoJsonResponse.success(data);
    }

    // ==================== 5. 要素编辑 ====================

    /**
     * GET /api/toilets/{id}
     * 查询单个公厕详情
     */
    @GetMapping("/{id}")
    public GeoJsonResponse getById(@PathVariable int id) {
        java.util.Map<String, Object> toilet = toiletService.getToiletById(id);
        if (toilet == null) {
            return GeoJsonResponse.error("公厕不存在: id=" + id);
        }
        return GeoJsonResponse.success(toilet);
    }

    /**
     * POST /api/toilets
     * 新增公厕
     * Body: JSON { "name":"xxx", "longitude":115.41, "latitude":25.95, ... }
     */
    @PostMapping
    public GeoJsonResponse add(@RequestBody Toilet toilet) {
        if (toilet.getName() == null || toilet.getName().isEmpty()) {
            return GeoJsonResponse.error("公厕名称不能为空");
        }
        if (toilet.getLongitude() == null || toilet.getLatitude() == null) {
            return GeoJsonResponse.error("经纬度坐标不能为空");
        }

        int rows = toiletService.addToilet(toilet);
        if (rows > 0) {
            return GeoJsonResponse.success("新增成功");
        }
        return GeoJsonResponse.error("新增失败");
    }

    /**
     * PUT /api/toilets/{id}
     * 更新公厕信息
     */
    @PutMapping("/{id}")
    public GeoJsonResponse update(@PathVariable int id, @RequestBody Toilet toilet) {
        int rows = toiletService.updateToilet(id, toilet);
        if (rows > 0) {
            return GeoJsonResponse.success("更新成功");
        }
        return GeoJsonResponse.error("更新失败，公厕可能不存在: id=" + id);
    }

    /**
     * DELETE /api/toilets/{id}
     * 删除公厕
     */
    @DeleteMapping("/{id}")
    public GeoJsonResponse delete(@PathVariable int id) {
        int rows = toiletService.deleteToilet(id);
        if (rows > 0) {
            return GeoJsonResponse.success("删除成功");
        }
        return GeoJsonResponse.error("删除失败，公厕可能不存在: id=" + id);
    }
}
