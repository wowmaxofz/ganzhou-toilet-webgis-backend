package com.gis.util;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;

import java.util.List;
import java.util.Map;

/**
 * GeoJSON 格式构建工具类
 * 用于将数据库查询结果转换为标准 GeoJSON 格式
 */
public class GeoJsonUtil {

    /**
     * 将属性列表转换为 FeatureCollection
     *
     * @param features 要素列表，每个Map需包含 "geometry" (GeoJSON字符串或JSON对象) 和 "properties" (Map)
     * @return GeoJSON FeatureCollection 的 JSONObject
     */
    public static JSONObject toFeatureCollection(List<Map<String, Object>> features) {
        JSONObject fc = new JSONObject();
        fc.put("type", "FeatureCollection");
        JSONArray featureArray = new JSONArray();

        if (features != null) {
            for (Map<String, Object> row : features) {
                JSONObject feature = new JSONObject();
                feature.put("type", "Feature");

                // 处理 geometry（可能是字符串或JSON对象）
                Object geomObj = row.get("geometry");
                if (geomObj instanceof String) {
                    feature.put("geometry", JSONObject.parse((String) geomObj));
                } else if (geomObj instanceof JSONObject) {
                    feature.put("geometry", geomObj);
                } else {
                    feature.put("geometry", geomObj);
                }

                // 处理 properties（排除 geometry 字段）
                JSONObject properties = new JSONObject();
                for (Map.Entry<String, Object> entry : row.entrySet()) {
                    if (!"geometry".equals(entry.getKey())) {
                        properties.put(entry.getKey(), entry.getValue());
                    }
                }
                feature.put("properties", properties);

                featureArray.add(feature);
            }
        }

        fc.put("features", featureArray);
        return fc;
    }

    /**
     * 创建单点 Feature
     */
    public static JSONObject createPointFeature(double lon, double lat, Map<String, Object> properties) {
        JSONObject feature = new JSONObject();
        feature.put("type", "Feature");

        JSONObject geometry = new JSONObject();
        geometry.put("type", "Point");
        JSONArray coords = new JSONArray();
        coords.add(lon);
        coords.add(lat);
        geometry.put("coordinates", coords);
        feature.put("geometry", geometry);

        if (properties != null) {
            feature.put("properties", new JSONObject(properties));
        }

        return feature;
    }

    /**
     * 创建空的 FeatureCollection
     */
    public static JSONObject emptyFeatureCollection() {
        JSONObject fc = new JSONObject();
        fc.put("type", "FeatureCollection");
        fc.put("features", new JSONArray());
        return fc;
    }

    /**
     * 直接解析数据库返回的 GeoJSON 字符串
     */
    public static JSONObject parseGeoJson(String geoJsonStr) {
        if (geoJsonStr == null || geoJsonStr.trim().isEmpty()) {
            return emptyFeatureCollection();
        }
        return JSONObject.parseObject(geoJsonStr);
    }
}
