package com.fitlife;

import com.fitlife.entity.BodyMetric;
import com.fitlife.server.service.BodyMetricService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class BodyMetricServiceTest {

    public static void main(String[] args) throws Exception {

        BodyMetricService service = new BodyMetricService();
        long userId = 1L;
        LocalDate today = LocalDate.now();

        // 保存今天的体重 / 体脂率（同一天重复保存会覆盖）
        boolean saved = service.saveMetric(userId, today,
                new BigDecimal("52.5"), new BigDecimal("23.9"));
        System.out.println("保存今日指标：" + saved);

        // 查询最近一条
        BodyMetric latest = service.getLatest(userId);
        System.out.println("最近一条：" + latest.getRecordDate()
                + " 体重 " + latest.getWeight()
                + " 体脂率 " + latest.getBodyFat());

        // 查询最近 7 天
        List<BodyMetric> list = service.getRange(userId, today.minusDays(6), today);
        System.out.println("最近 7 天记录数：" + list.size());

        // 体重变化（最近一次 - 上一次）
        BigDecimal change = service.getWeightChange(userId);
        System.out.println("最近两次体重变化：" + change);

        // 参数校验
        try {
            service.saveMetric(userId, today, new BigDecimal("5"), null);
            System.out.println("校验失败：体重过小未拦截！");
        } catch (IllegalArgumentException e) {
            System.out.println("校验生效：" + e.getMessage());
        }
    }
}
