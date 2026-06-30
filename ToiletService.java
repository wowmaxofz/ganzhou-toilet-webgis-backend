package com.gis.service;

import com.alibaba.fastjson.JSONObject;
import com.gis.model.Toilet;
import com.gis.util.GeoJsonUtil;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

/**
 * 公厕数据服务
 * 所有空间查询均使用 PostGIS 函数，返回 GeoJSON 格式
 */
@Service
public class ToiletService {

    private final JdbcTemplate jdbcTemplate;

    public ToiletService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // ==================== 1. 数据加载 ====================

    /**
     * 加载所有公厕数据（返回GeoJSON FeatureCollection）
     * 对应前端页面初始化时加载全部点位
     */
    public JSONObject getAllToilets() {
        String sql = "SELECT " +
            "id, name, address, tel, fee_type, status, accessible, open_time, " +
            "ST_X(geom) AS longitude, ST_Y(geom) AS latitude, " +
            "ST_AsGeoJSON(geom) AS geometry " +
            "FROM toilets ORDER BY id";

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql);
        return GeoJsonUtil.toFeatureCollection(rows);
    }

    // ==================== 2. 属性查询 ====================

    /**
     * 按名称模糊查询公厕
     */
    public JSONObject searchByName(String keyword) {
        String sql = "SELECT id, name, address, tel, fee_type, status, accessible, " +
            "ST_X(geom) AS longitude, ST_Y(geom) AS latitude, " +
            "ST_AsGeoJSON(geom) AS geometry " +
            "FROM toilets WHERE name LIKE ? ORDER BY id";

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql,
            "%" + keyword + "%");
        return GeoJsonUtil.toFeatureCollection(rows);
    }

    /**
     * 按收费类型筛选
     */
    public JSONObject filterByFeeType(String feeType) {
        String sql = "SELECT id, name, address, tel, fee_type, status, accessible, " +
            "ST_X(geom) AS longitude, ST_Y(geom) AS latitude, " +
            "ST_AsGeoJSON(geom) AS geometry " +
            "FROM toilets WHERE fee_type = ? ORDER BY id";

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, feeType);
        return GeoJsonUtil.toFeatureCollection(rows);
    }

    /**
     * 按运行状态筛选
     */
    public JSONObject filterByStatus(String status) {
        String sql = "SELECT id, name, address, tel, fee_type, status, accessible, " +
            "ST_X(geom) AS longitude, ST_Y(geom) AS latitude, " +
            "ST_AsGeoJSON(geom) AS geometry " +
            "FROM toilets WHERE status = ? ORDER BY id";

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, status);
        return GeoJsonUtil.toFeatureCollection(rows);
    }

    /**
     * 按无障碍设施筛选
     */
    public JSONObject filterByAccessible(String accessible) {
        String sql = "SELECT id, name, address, tel, fee_type, status, accessible, " +
            "ST_X(geom) AS longitude, ST_Y(geom) AS latitude, " +
            "ST_AsGeoJSON(geom) AS geometry " +
            "FROM toilets WHERE accessible = ? ORDER BY id";

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, accessible);
        return GeoJsonUtil.toFeatureCollection(rows);
    }

    /**
     * 组合条件查询（名称+收费+状态+无障碍）
     */
    @SuppressWarnings("null")
    public JSONObject combinedQuery(String name, String feeType, String status, String accessible) {
        StringBuilder sql = new StringBuilder(
            "SELECT id, name, address, tel, fee_type, status, accessible, " +
            "ST_X(geom) AS longitude, ST_Y(geom) AS latitude, " +
            "ST_AsGeoJSON(geom) AS geometry " +
            "FROM toilets WHERE 1=1");

        if (name != null && !name.isEmpty()) {
            sql.append(" AND name LIKE '%").append(name).append("%'");
        }
        if (feeType != null && !feeType.isEmpty()) {
            sql.append(" AND fee_type = '").append(feeType).append("'");
        }
        if (status != null && !status.isEmpty()) {
            sql.append(" AND status = '").append(status).append("'");
        }
        if (accessible != null && !accessible.isEmpty()) {
            sql.append(" AND accessible = '").append(accessible).append("'");
        }
        sql.append(" ORDER BY id");

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql.toString());
        return GeoJsonUtil.toFeatureCollection(rows);
    }

    // ==================== 3. 空间查询 ====================

    /**
     * 矩形框选查询（bounding box）
     * @param minLon 最小经度
     * @param minLat 最小纬度
     * @param maxLon 最大经度
     * @param maxLat 最大纬度
     */
    public JSONObject queryByBBox(double minLon, double minLat, double maxLon, double maxLat) {
        String sql = "SELECT id, name, address, tel, fee_type, status, accessible, " +
            "ST_X(geom) AS longitude, ST_Y(geom) AS latitude, " +
            "ST_AsGeoJSON(geom) AS geometry " +
            "FROM toilets " +
            "WHERE geom && ST_MakeEnvelope(?, ?, ?, ?, 4326) " +
            "ORDER BY id";

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql,
            minLon, minLat, maxLon, maxLat);
        return GeoJsonUtil.toFeatureCollection(rows);
    }

    /**
     * 点击查询（查询包含该点的公厕）
     */
    public JSONObject queryByPoint(double lon, double lat) {
        String sql = "SELECT id, name, address, tel, fee_type, status, accessible, " +
            "ST_X(geom) AS longitude, ST_Y(geom) AS latitude, " +
            "ST_AsGeoJSON(geom) AS geometry " +
            "FROM toilets " +
            "WHERE ST_DWithin(geom, ST_SetSRID(ST_MakePoint(?, ?), 4326), 0.0001) " +
            "ORDER BY geom <-> ST_SetSRID(ST_MakePoint(?, ?), 4326) " +
            "LIMIT 1";

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql,
            lon, lat, lon, lat);
        return GeoJsonUtil.toFeatureCollection(rows);
    }

    // ==================== 4. 缓冲区分析 ====================

    /**
     * 缓冲区查询：以指定点为中心、指定半径（米）查询范围内公厕
     * 使用 geography 类型计算真实距离
     */
    public JSONObject bufferQuery(double lon, double lat, double radiusMeters) {
        String sql = "SELECT id, name, address, tel, fee_type, status, accessible, " +
            "ST_X(geom) AS longitude, ST_Y(geom) AS latitude, " +
            "ST_Distance(geom::geography, ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography) AS distance_m, " +
            "ST_AsGeoJSON(geom) AS geometry " +
            "FROM toilets " +
            "WHERE ST_DWithin(geom::geography, ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography, ?) " +
            "ORDER BY distance_m";

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql,
            lon, lat, lon, lat, radiusMeters);
        return GeoJsonUtil.toFeatureCollection(rows);
    }

    // ==================== 5. 要素编辑 ====================

    /**
     * 根据ID查询单个公厕
     */
    public Map<String, Object> getToiletById(int id) {
        String sql = "SELECT id, name, address, tel, fee_type, status, accessible, " +
            "open_time, source_type, remark, " +
            "ST_X(geom) AS longitude, ST_Y(geom) AS latitude, " +
            "ST_AsGeoJSON(geom) AS geometry " +
            "FROM toilets WHERE id = ?";

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql, id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    /**
     * 新增公厕
     */
    public int addToilet(Toilet toilet) {
        String sql = "INSERT INTO toilets (name, address, tel, fee_type, status, " +
            "accessible, open_time, source_type, remark, geom) " +
            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, " +
            "ST_SetSRID(ST_MakePoint(?, ?), 4326))";

        return jdbcTemplate.update(sql,
            toilet.getName(),
            toilet.getAddress(),
            toilet.getTel(),
            toilet.getFeeType() != null ? toilet.getFeeType() : "免费",
            toilet.getStatus() != null ? toilet.getStatus() : "开放",
            toilet.getAccessible() != null ? toilet.getAccessible() : "无",
            toilet.getOpenTime(),
            toilet.getSourceType() != null ? toilet.getSourceType() : "manual",
            toilet.getRemark(),
            toilet.getLongitude(),
            toilet.getLatitude()
        );
    }

    /**
     * 更新公厕信息
     */
    public int updateToilet(int id, Toilet toilet) {
        String sql = "UPDATE toilets SET " +
            "name = ?, address = ?, tel = ?, fee_type = ?, status = ?, " +
            "accessible = ?, open_time = ?, remark = ?, " +
            "geom = ST_SetSRID(ST_MakePoint(?, ?), 4326) " +
            "WHERE id = ?";

        return jdbcTemplate.update(sql,
            toilet.getName(),
            toilet.getAddress(),
            toilet.getTel(),
            toilet.getFeeType(),
            toilet.getStatus(),
            toilet.getAccessible(),
            toilet.getOpenTime(),
            toilet.getRemark(),
            toilet.getLongitude(),
            toilet.getLatitude(),
            id
        );
    }

    /**
     * 删除公厕
     */
    public int deleteToilet(int id) {
        String sql = "DELETE FROM toilets WHERE id = ?";
        return jdbcTemplate.update(sql, id);
    }
}
