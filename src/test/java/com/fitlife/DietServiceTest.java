
package com.fitlife;

import com.fitlife.dao.DietDAO;
import com.fitlife.entity.DailyNutritionSummary;
import com.fitlife.entity.DietRecord;
import com.fitlife.entity.Food;
import com.fitlife.server.service.DietService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class DietServiceTest {

    public static void main(String[] args) {

        testFindByDate();
        testDailySummary();
        testDietRecordCrud();
        testWeeklyStatistics();

    }

    // 测试营养计算功能
    public static void testCalculateNutrition() {

        try {
            Food food = new Food();

            food.setId(1L);
            food.setFoodName("鸡胸肉");
            food.setCalories(new BigDecimal("165"));
            food.setProtein(new BigDecimal("31"));
            food.setCarbohydrate(new BigDecimal("0"));
            food.setFat(new BigDecimal("3.6"));

            DietService service = new DietService();

            DietRecord record = service.calculateNutrition(
                    food, new BigDecimal("200")
            );

            System.out.println("营养计算成功！");
            System.out.println("食物：" + food.getFoodName());
            System.out.println("重量：" + record.getFoodWeight() + " 克");
            System.out.println("热量：" + record.getCalories() + " 千卡");
            System.out.println("蛋白质：" + record.getProtein() + " 克");
            System.out.println("碳水：" + record.getCarbohydrate() + " 克");
            System.out.println("脂肪：" + record.getFat() + " 克");

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // 测试新增饮食记录
    public static void testAddDietRecord() {

        try {
            DietService service = new DietService();

            boolean success = service.addDietRecord(
                    1L,
                    1L,
                    "午餐",
                    new BigDecimal("200"),
                    LocalDate.now()
            );

            if (success) {
                System.out.println("饮食记录添加成功！");
            } else {
                System.out.println("饮食记录添加失败！");
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // 测试按用户和日期查询饮食记录
    public static void testFindByDate() {

        try {
            DietDAO dao = new DietDAO();

            List<DietRecord> records =
                    dao.findByUserIdAndDate(1L, LocalDate.now());

            System.out.println("今日饮食记录查询成功！");
            System.out.println("共查询到 " + records.size() + " 条记录：");

            for (DietRecord record : records) {
                System.out.println(
                        "记录ID：" + record.getId()
                                + "，食物ID：" + record.getFoodId()
                                + "，用餐类型：" + record.getMealType()
                                + "，重量：" + record.getFoodWeight() + " 克"
                                + "，热量：" + record.getCalories() + " 千卡"
                );
            }

        } catch (Exception e) {
            System.out.println("饮食记录查询失败！");
            e.printStackTrace();
        }
    }

    // 测试每日营养汇总
    public static void testDailySummary() {

        try {
            DietService service = new DietService();

            DailyNutritionSummary summary = service.getDailySummary(
                    1L, LocalDate.now()
            );

            System.out.println("每日营养汇总查询成功！");
            System.out.println("用户ID：" + summary.getUserId()
                    + "，日期：" + summary.getRecordDate()
                    + "，记录数：" + summary.getRecordCount());
            System.out.println("总热量：" + summary.getTotalCalories() + " 千卡");
            System.out.println("蛋白质：" + summary.getTotalProtein() + " 克");
            System.out.println("碳水化合物：" + summary.getTotalCarbohydrate() + " 克");
            System.out.println("脂肪：" + summary.getTotalFat() + " 克");

        } catch (Exception e) {
            System.out.println("每日营养汇总查询失败！");
            e.printStackTrace();
        }
    }

    // 测试每周饮食统计
    public static void testWeeklyStatistics() {

        try {
            DietService service = new DietService();

            int recordDays = service.getWeeklyRecordDays(1L, LocalDate.now());
            BigDecimal weeklyCalories = service.getWeeklyCalories(1L, LocalDate.now());

            System.out.println("每周饮食统计成功！");
            System.out.println("本周有饮食记录的天数：" + recordDays + " 天");
            System.out.println("本周摄入总热量：" + weeklyCalories + " 千卡");

        } catch (Exception e) {
            System.out.println("每周饮食统计失败！");
            e.printStackTrace();
        }
    }

    // 测试饮食记录查询、修改、删除（使用测试数据，运行后自动清理）
    public static void testDietRecordCrud() {

        DietService service = new DietService();
        Long testRecordId = null;

        try {
            boolean added = service.addDietRecord(
                    1L, 1L, "测试餐", new BigDecimal("200"), LocalDate.now()
            );
            System.out.println("新增测试记录：" + (added ? "成功" : "失败"));

            List<DietRecord> todayList = service.getByDate(1L, LocalDate.now());
            for (DietRecord record : todayList) {
                if ("测试餐".equals(record.getMealType())) {
                    testRecordId = record.getId();
                }
            }
            System.out.println("按日期查询到测试记录 ID：" + testRecordId);

            if (testRecordId == null) {
                throw new IllegalStateException("没有查到刚新增的测试记录！");
            }

            boolean updated = service.update(
                    testRecordId, 1L, 1L, "测试餐",
                    new BigDecimal("100"), LocalDate.now()
            );
            System.out.println("修改测试记录：" + (updated ? "成功" : "失败"));

            List<DietRecord> allList = service.getAll(1L);
            System.out.println("用户全部记录条数：" + allList.size());

            DailyNutritionSummary summary = service.getDailySummary(1L, LocalDate.now());
            System.out.println("修改后当日汇总：热量=" + summary.getTotalCalories()
                    + " 千卡，蛋白质=" + summary.getTotalProtein()
                    + " 克，碳水=" + summary.getTotalCarbohydrate()
                    + " 克，脂肪=" + summary.getTotalFat() + " 克");

            boolean deleted = service.delete(testRecordId, 1L);
            System.out.println("删除测试记录：" + (deleted ? "成功" : "失败"));
            testRecordId = null;

            System.out.println("删除后当日记录数：" + service.getByDate(1L, LocalDate.now()).size());

        } catch (Exception e) {
            System.out.println("饮食记录 CRUD 测试失败！");
            e.printStackTrace();
        } finally {
            if (testRecordId != null) {
                try {
                    service.delete(testRecordId, 1L);
                } catch (Exception ignored) {
                }
            }
        }
    }
}
