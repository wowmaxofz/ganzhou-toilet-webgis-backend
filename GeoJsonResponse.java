package com.gis.model;

/**
 * 统一GeoJSON响应包装类
 * 所有接口返回的GeoJSON都通过此类包装
 */
public class GeoJsonResponse {

    /** 状态码：200成功，500失败 */
    private int code;
    /** 提示信息 */
    private String message;
    /** GeoJSON数据（FeatureCollection或Feature） */
    private Object data;

    public GeoJsonResponse() {
    }

    public GeoJsonResponse(int code, String message, Object data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    /** 成功响应 */
    public static GeoJsonResponse success(Object geojsonData) {
        return new GeoJsonResponse(200, "success", geojsonData);
    }

    /** 成功响应（带自定义消息） */
    public static GeoJsonResponse success(String message, Object geojsonData) {
        return new GeoJsonResponse(200, message, geojsonData);
    }

    /** 失败响应 */
    public static GeoJsonResponse error(String message) {
        return new GeoJsonResponse(500, message, null);
    }

    // ========== Getters & Setters ==========

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public Object getData() {
        return data;
    }

    public void setData(Object data) {
        this.data = data;
    }
}
