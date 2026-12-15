package com.fitlife.service;

import com.fitlife.entity.BodyMetric;
import com.fitlife.remote.ApiClient;
import com.fitlife.util.ApiJson;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 身体指标服务（客户端）：通过 HTTP 调用服务端读写体重 / 体脂率记录。
 */
public class BodyMetricService {

    // 查询某段日期内的身体指标
    public List<BodyMetric> getRange(Long userId, LocalDate startDate, LocalDate endDate) throws SQLException {
        Map<String, Object> result = ApiClient.get("/api/metrics", ApiClient.query(
                "start", ApiJson.date(startDate), "end", ApiJson.date(endDate)));
        List<BodyMetric> metrics = new ArrayList<>();
        for (Map<String, Object> item : ApiJson.asMapList(result.get("metrics"))) {
            metrics.add(ApiJson.bodyMetricFromMap(item));
        }
        return metrics;
    }

    // 查询最近一条身体指标
    public BodyMetric getLatest(Long userId) throws SQLException {
        Map<String, Object> result = ApiClient.get("/api/metrics/latest");
        return ApiJson.bodyMetricFromMap(ApiJson.asMap(result.get("metric")));
    }

    // 保存某天的体重 / 体脂率（同一天重复保存则覆盖）
    public boolean saveMetric(Long userId, LocalDate recordDate, BigDecimal weight, BigDecimal bodyFat)
            throws SQLException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("recordDate", ApiJson.date(recordDate));
        body.put("weight", ApiJson.dec(weight));
        body.put("bodyFat", ApiJson.dec(bodyFat));
        return Boolean.TRUE.equals(ApiClient.post("/api/metrics", body).get("success"));
    }

    // 计算最近两次体重记录的变化值（最近一次 - 上一次），不足两条返回 null
    public BigDecimal getWeightChange(Long userId) throws SQLException {
        Map<String, Object> result = ApiClient.get("/api/metrics/change");
        return ApiJson.toDecimal(result.get("change"));
    }
}
