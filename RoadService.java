package com.gis.service;

import com.alibaba.fastjson.JSONObject;
import com.gis.util.GeoJsonUtil;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * 路网与路径分析服务
 * 使用 pgRouting 的 pgr_dijkstra 进行最短路径计算
 */
@Service
public class RoadService {

    private final JdbcTemplate jdbcTemplate;

    public RoadService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * 加载所有路网数据（GeoJSON）
     */
    public JSONObject getAllRoads() {
        String sql = "SELECT gid, name, road_type, oneway, maxspeed, length_m, " +
            "ST_AsGeoJSON(geom) AS geometry " +
            "FROM roads ORDER BY gid";

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql);
        return GeoJsonUtil.toFeatureCollection(rows);
    }

    /**
     * 查找距离指定坐标最近的路网节点ID
     */
    public Long findNearestNode(double lon, double lat) {
        String sql = "SELECT id FROM roads_vertices_pgr " +
            "ORDER BY the_geom <-> ST_SetSRID(ST_MakePoint(?, ?), 4326) " +
            "LIMIT 1";

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, lon, lat);
        if (rows.isEmpty() || rows.get(0).get("id") == null) {
            return null;
        }
        return ((Number) rows.get(0).get("id")).longValue();
    }

    /**
     * 最短路径分析（核心接口）
     * 计算起终点之间的最短路径，返回路径GeoJSON
     *
     * @param startLon 起点经度
     * @param startLat 起点纬度
     * @param endLon   终点经度
     * @param endLat   终点纬度
     * @return 最短路径 GeoJSON (FeatureCollection)
     */
    public JSONObject shortestPath(double startLon, double startLat,
                                    double endLon, double endLat) {

        // 步骤1：找到起点和终点最近的路网节点
        Long startNode = findNearestNode(startLon, startLat);
        Long endNode = findNearestNode(endLon, endLat);

        if (startNode == null || endNode == null) {
            return buildErrorResult("无法在路网中找到最近节点，请确认坐标位于于都县路网范围内");
        }

        if (startNode.equals(endNode)) {
            return buildErrorResult("起点和终点位于同一路段节点，距离过近");
        }

        // 步骤2：调用 pgr_dijkstra 计算最短路径
        String dijkstraSql =
            "SELECT di.seq, di.node, di.edge, di.cost, di.agg_cost, " +
            "   r.name AS road_name, r.road_type, r.length_m, " +
            "   ST_AsGeoJSON(r.geom) AS edge_geom " +
            "FROM pgr_dijkstra( " +
            "   'SELECT gid AS id, source, target, cost, reverse_cost FROM roads', " +
            "   ?, ?, FALSE " +
            ") AS di " +
            "LEFT JOIN roads r ON di.edge = r.gid " +
            "ORDER BY di.seq";

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(dijkstraSql,
            startNode, endNode);

        if (rows.isEmpty()) {
            JSONObject result = GeoJsonUtil.emptyFeatureCollection();
            result.put("error", "两点所在路网不连通，无法计算路径");
            result.put("start_node", startNode);
            result.put("end_node", endNode);
            result.put("straight_distance_m", Math.round(straightDistance(startLon, startLat, endLon, endLat)));
            return result;
        }

        // 步骤3：构建路径 GeoJSON
        return buildPathGeoJson(rows, startLon, startLat, endLon, endLat,
            startNode, endNode);
    }

    /**
     * 从当前位置到最近可达公厕的最短路径
     * 逐一尝试最近公厕，跳过不可达的，直到找到可连通的那个
     */
    public JSONObject pathToNearestToilet(double lon, double lat) {
        // 找出当前位置的路网节点
        Long myNode = findNearestNode(lon, lat);
        if (myNode == null) {
            return buildErrorResult("当前位置不在路网范围内");
        }

        // 按距离排序取全部开放公厕，逐个尝试找可达的
        String toiletListSql =
            "SELECT id, name, ST_X(geom) AS lon, ST_Y(geom) AS lat, " +
            "ST_Distance(geom::geography, ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography) AS dist_m " +
            "FROM toilets " +
            "WHERE status = '开放' " +
            "ORDER BY geom::geography <-> ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography";

        List<Map<String, Object>> toilets = jdbcTemplate.queryForList(toiletListSql,
            lon, lat, lon, lat);

        if (toilets.isEmpty()) {
            return buildErrorResult("未找到开放的公厕");
        }

        // 逐个尝试，找第一个能连通的
        for (Map<String, Object> toilet : toilets) {
            double tLon = ((Number) toilet.get("lon")).doubleValue();
            double tLat = ((Number) toilet.get("lat")).doubleValue();
            Long tNode = findNearestNode(tLon, tLat);

            if (tNode == null) continue;

            // 尝试 Dijkstra
            String testSql = "SELECT COUNT(*) AS cnt FROM pgr_dijkstra(" +
                "'SELECT gid AS id, source, target, cost, reverse_cost FROM roads', " +
                "?, ?, FALSE)";
            List<Map<String, Object>> testRows = jdbcTemplate.queryForList(testSql, myNode, tNode);
            int cnt = ((Number) testRows.get(0).get("cnt")).intValue();

            if (cnt > 0) {
                // 找到可达公厕，返回完整路径
                JSONObject pathResult = shortestPath(lon, lat, tLon, tLat);
                JSONObject result = new JSONObject();
                result.put("type", "FeatureCollection");
                result.put("nearest_toilet", toilet);
                result.put("tried_count", toilets.indexOf(toilet) + 1);
                if (pathResult.get("features") != null) {
                    result.put("features", pathResult.get("features"));
                }
                return result;
            }
        }

        // 所有公厕都不可达（极端情况：你所在的路网块内确实没公厕）
        Map<String, Object> closest = toilets.get(0);
        JSONObject result = GeoJsonUtil.emptyFeatureCollection();
        result.put("error", "你所在的路网区域内没有开放公厕（于都县乡村路网分散，建议扩大搜索范围）");
        result.put("closest_toilet", closest);
        result.put("closest_straight_dist_m", closest.get("dist_m"));
        result.put("total_toilets_checked", toilets.size());
        return result;
    }

    // ==================== 私有辅助方法 ====================

    /**
     * 构建路径GeoJSON
     */
    private JSONObject buildPathGeoJson(List<Map<String, Object>> rows,
                                         double startLon, double startLat,
                                         double endLon, double endLat,
                                         long startNode, long endNode) {
        // 合并所有路段几何为完整路径
        StringBuilder geomUnion = new StringBuilder();
        double totalCost = 0;
        double totalLength = 0;

        for (int i = 0; i < rows.size(); i++) {
            Map<String, Object> row = rows.get(i);
            String edgeGeom = (String) row.get("edge_geom");
            if (edgeGeom != null) {
                if (geomUnion.length() > 0) {
                    geomUnion.append(",");
                }
                // 提取 coordinates
                JSONObject geomObj = JSONObject.parseObject(edgeGeom);
                if (geomObj != null && geomObj.get("coordinates") != null) {
                    geomUnion.append(geomObj.get("coordinates").toString());
                }
            }
            if (row.get("cost") != null) {
                totalCost += ((Number) row.get("cost")).doubleValue();
            }
            if (row.get("length_m") != null) {
                totalLength += ((Number) row.get("length_m")).doubleValue();
            }
        }

        // 构建路径 LineString GeoJSON
        JSONObject pathGeom = new JSONObject();
        pathGeom.put("type", "LineString");
        // 将坐标段合并（简化为字符串拼接）
        pathGeom.put("coordinates", JSONObject.parseArray("[" + geomUnion.toString() + "]"));

        JSONObject feature = new JSONObject();
        feature.put("type", "Feature");
        feature.put("geometry", pathGeom);

        JSONObject props = new JSONObject();
        props.put("start_node", startNode);
        props.put("end_node", endNode);
        props.put("total_cost", Math.round(totalCost * 100.0) / 100.0);
        props.put("total_length_m", Math.round(totalLength * 100.0) / 100.0);
        props.put("edge_count", rows.size());
        feature.put("properties", props);

        // 添加起点和终点标记
        com.alibaba.fastjson.JSONArray features = new com.alibaba.fastjson.JSONArray();
        features.add(feature);

        // 起点标记
        features.add(GeoJsonUtil.createPointFeature(startLon, startLat,
            new com.alibaba.fastjson.JSONObject(
                java.util.Collections.singletonMap("label", "起点"))));

        // 终点标记
        features.add(GeoJsonUtil.createPointFeature(endLon, endLat,
            new com.alibaba.fastjson.JSONObject(
                java.util.Collections.singletonMap("label", "终点"))));

        JSONObject fc = new JSONObject();
        fc.put("type", "FeatureCollection");
        fc.put("features", features);
        return fc;
    }

    /**
     * 计算两点直线距离（米）
     */
    private double straightDistance(double lon1, double lat1, double lon2, double lat2) {
        try {
            String sql = "SELECT ST_Distance(" +
                "ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography, " +
                "ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography) AS dist_m";
            List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, lon1, lat1, lon2, lat2);
            if (!rows.isEmpty() && rows.get(0).get("dist_m") != null) {
                return ((Number) rows.get(0).get("dist_m")).doubleValue();
            }
        } catch (Exception e) {
            System.err.println("straightDistance failed: " + e.getMessage());
        }
        return 0;
    }

    /**
     * 构建错误结果
     */
    private JSONObject buildErrorResult(String message) {
        JSONObject result = GeoJsonUtil.emptyFeatureCollection();
        result.put("error", message);
        return result;
    }
}
