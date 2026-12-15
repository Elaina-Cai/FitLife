package com.fitlife.server.service;

import com.fitlife.dao.ExerciseMetDAO;
import com.fitlife.entity.ExerciseMet;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;

/**
 * 运动 MET 系数与消耗计算服务。
 * 公式（ACSM）：消耗(kcal) = MET × 3.5 × 体重(kg) ÷ 200 × 时长(分钟)
 */
public class ExerciseMetService {

    private ExerciseMetDAO exerciseMetDAO = new ExerciseMetDAO();

    // 查询某运动项目适用的 MET：先按项目名匹配，再按运动类型匹配，最后按「其他」兜底
    public BigDecimal getMet(String exerciseName, String exerciseType) throws SQLException {

        ExerciseMet met = null;

        if (exerciseName != null && !exerciseName.trim().isEmpty()) {
            met = exerciseMetDAO.findByName(exerciseName.trim());
        }

        if (met == null && exerciseType != null && !exerciseType.trim().isEmpty()) {
            met = exerciseMetDAO.findByName(exerciseType.trim());
        }

        if (met == null) {
            met = exerciseMetDAO.findByName("其他");
        }

        return met == null ? null : met.getMet();
    }

    // 按 ACSM 公式计算运动消耗，任一项缺失时返回 null（页面显示 --）
    public BigDecimal calculateCalories(
            BigDecimal met,
            BigDecimal weightKg,
            Integer durationMinutes
    ) {

        if (met == null || weightKg == null
                || durationMinutes == null || durationMinutes <= 0) {
            return null;
        }

        return met.multiply(new BigDecimal("3.5"))
                .multiply(weightKg)
                .multiply(new BigDecimal(durationMinutes))
                .divide(new BigDecimal("200"), 1, RoundingMode.HALF_UP);
    }
}
