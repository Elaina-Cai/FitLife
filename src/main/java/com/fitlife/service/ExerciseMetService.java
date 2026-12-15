package com.fitlife.service;

import com.fitlife.remote.ApiClient;
import com.fitlife.util.ApiJson;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;

/**
 * 运动 MET 系数与消耗计算服务（客户端）：MET 查表请求服务端，
 * 消耗公式（ACSM）在本地计算，供添加运动时即时预览。
 */
public class ExerciseMetService {

    // 查询某运动项目适用的 MET 系数
    public BigDecimal getMet(String exerciseName, String exerciseType) throws SQLException {
        BigDecimal met = ApiJson.toDecimal(ApiClient.get("/api/exercise/met",
                ApiClient.query("name", exerciseName, "type", exerciseType)).get("met"));
        return met;
    }

    // 按 ACSM 公式计算运动消耗，任一项缺失时返回 null（页面显示 --）
    public BigDecimal calculateCalories(BigDecimal met, BigDecimal weightKg, Integer durationMinutes) {
        if (met == null || weightKg == null || durationMinutes == null || durationMinutes <= 0) {
            return null;
        }
        return met.multiply(new BigDecimal("3.5"))
                .multiply(weightKg)
                .multiply(new BigDecimal(durationMinutes))
                .divide(new BigDecimal("200"), 1, RoundingMode.HALF_UP);
    }
}
