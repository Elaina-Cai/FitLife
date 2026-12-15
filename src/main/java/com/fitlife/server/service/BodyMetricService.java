package com.fitlife.server.service;

import com.fitlife.dao.BodyMetricDAO;
import com.fitlife.entity.BodyMetric;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

public class BodyMetricService {

    private BodyMetricDAO bodyMetricDAO = new BodyMetricDAO();

    // 查询某段日期内的身体指标
    public List<BodyMetric> getRange(
            Long userId,
            LocalDate startDate,
            LocalDate endDate
    ) throws SQLException {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("查询日期不能为空！");
        }

        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException("开始日期不能晚于结束日期！");
        }

        return bodyMetricDAO.findByUserIdAndDateRange(userId, startDate, endDate);
    }

    // 查询最近一条身体指标
    public BodyMetric getLatest(Long userId) throws SQLException {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        return bodyMetricDAO.findLatestByUserId(userId);
    }

    // 保存某天的体重 / 体脂率（同一天重复保存则覆盖）
    public boolean saveMetric(
            Long userId,
            LocalDate recordDate,
            BigDecimal weight,
            BigDecimal bodyFat
    ) throws SQLException {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        if (recordDate == null) {
            throw new IllegalArgumentException("记录日期不能为空！");
        }

        if (weight == null
                || weight.compareTo(new BigDecimal("20")) < 0
                || weight.compareTo(new BigDecimal("300")) > 0) {
            throw new IllegalArgumentException("体重必须在 20 到 300 kg 之间！");
        }

        if (bodyFat != null
                && (bodyFat.compareTo(new BigDecimal("3")) < 0
                || bodyFat.compareTo(new BigDecimal("70")) > 0)) {
            throw new IllegalArgumentException("体脂率必须在 3% 到 70% 之间！");
        }

        BodyMetric metric = new BodyMetric();
        metric.setUserId(userId);
        metric.setRecordDate(recordDate);
        metric.setWeight(weight);
        metric.setBodyFat(bodyFat);

        return bodyMetricDAO.upsert(metric);
    }

    // 计算最近两次体重记录的变化值（最近一次 - 上一次），不足两条返回 null
    public BigDecimal getWeightChange(Long userId) throws SQLException {

        if (userId == null || userId <= 0) {
            throw new IllegalArgumentException("用户 ID 不合法！");
        }

        LocalDate end = LocalDate.now();
        LocalDate start = end.minusDays(60);
        List<BodyMetric> metricList = bodyMetricDAO.findByUserIdAndDateRange(userId, start, end);

        if (metricList == null || metricList.size() < 2) {
            return null;
        }

        BodyMetric last = metricList.get(metricList.size() - 1);
        BodyMetric previous = metricList.get(metricList.size() - 2);

        if (last.getWeight() == null || previous.getWeight() == null) {
            return null;
        }

        return last.getWeight().subtract(previous.getWeight());
    }
}
