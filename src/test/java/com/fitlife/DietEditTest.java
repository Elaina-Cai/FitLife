package com.fitlife;

import com.fitlife.dao.FoodDAO;
import com.fitlife.entity.DietRecord;
import com.fitlife.entity.Food;
import com.fitlife.server.service.DietService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * 饮食记录修改/删除 + 自定义食物修改自测：
 * 使用账号 id=9 与 2020 年的测试日期，避免影响演示账号的统计数据；测试结束后清理全部测试数据。
 */
public class DietEditTest {

    private static final Long USER_A = 9L;
    private static final Long USER_B = 1L;
    private static final LocalDate DAY1 = LocalDate.of(2020, 1, 1);
    private static final LocalDate DAY2 = LocalDate.of(2020, 1, 2);

    public static void main(String[] args) throws Exception {

        DietService dietService = new DietService();
        FoodDAO foodDAO = new FoodDAO();

        Food chicken = foodDAO.findByName("鸡胸肉", USER_A);
        check(chicken != null, "找到内置食物：鸡胸肉");

        Long recordId = null;
        Long customFoodId = null;

        try {
            // 1. 新增一条测试饮食记录（2020-01-01 早餐 100g 鸡胸肉）
            check(dietService.addDietRecord(USER_A, chicken.getId(), "早餐",
                    new BigDecimal("100"), DAY1, LocalTime.of(8, 0)), "新增测试饮食记录成功");

            List<DietRecord> day1Records = dietService.getByDate(USER_A, DAY1);
            check(day1Records.size() == 1, "2020-01-01 有 1 条记录");
            DietRecord created = day1Records.get(0);
            recordId = created.getId();
            check(created.getCalories().compareTo(new BigDecimal("165.0")) == 0,
                    "新增时热量计算正确：" + created.getCalories());
            check(created.getRecordTime() != null && created.getRecordTime().equals(LocalTime.of(8, 0)),
                    "新增时记录时间正确：" + created.getRecordTime());

            // 2. 修改记录：改为 2020-01-02 午餐 200g 鸡胸肉 12:30
            check(dietService.update(recordId, USER_A, chicken.getId(), "午餐",
                    new BigDecimal("200"), DAY2, LocalTime.of(12, 30)), "修改饮食记录成功");

            check(dietService.getByDate(USER_A, DAY1).isEmpty(), "修改日期后原日期记录已移除");
            List<DietRecord> day2Records = dietService.getByDate(USER_A, DAY2);
            check(day2Records.size() == 1, "新日期有 1 条记录");
            DietRecord updated = day2Records.get(0);
            check(updated.getId().equals(recordId), "修改后记录 ID 不变");
            check("午餐".equals(updated.getMealType()), "餐次已更新为午餐");
            check(updated.getFoodWeight().compareTo(new BigDecimal("200")) == 0,
                    "重量已更新为 200g：" + updated.getFoodWeight());
            check(updated.getCalories().compareTo(new BigDecimal("330.0")) == 0,
                    "修改后按新重量重算热量 330：" + updated.getCalories());
            check(updated.getProtein().compareTo(new BigDecimal("62.0")) == 0,
                    "修改后重算蛋白质 62：" + updated.getProtein());
            check(updated.getRecordTime() != null && updated.getRecordTime().equals(LocalTime.of(12, 30)),
                    "修改后记录时间保留为 12:30：" + updated.getRecordTime());

            // 3. 越权保护：其他账号不能修改或删除这条记录
            check(!dietService.update(recordId, USER_B, chicken.getId(), "晚餐",
                    new BigDecimal("50"), DAY2, LocalTime.of(19, 0)), "其他账号无法修改该记录");
            check(!dietService.delete(recordId, USER_B), "其他账号无法删除该记录");
            check(dietService.getByDate(USER_A, DAY2).size() == 1, "越权操作后记录仍存在且未被改动");
            check("午餐".equals(dietService.getByDate(USER_A, DAY2).get(0).getMealType()),
                    "越权修改未生效，餐次仍为午餐");

            // 4. 本人删除记录
            check(dietService.delete(recordId, USER_A), "本人删除饮食记录成功");
            check(dietService.getByDate(USER_A, DAY2).isEmpty(), "删除后 2020-01-02 无记录");
            check(!dietService.delete(recordId, USER_A), "重复删除返回 false");
            recordId = null;

            // 5. 自定义食物修改：保留归属与图片，更新名称/类别/单位/营养
            String name = "编辑测试食物" + System.currentTimeMillis();
            Food custom = new Food();
            custom.setFoodName(name);
            custom.setCategory("其他");
            custom.setUnit("100g");
            custom.setCalories(new BigDecimal("100"));
            custom.setProtein(new BigDecimal("10"));
            custom.setCarbohydrate(new BigDecimal("12"));
            custom.setFat(new BigDecimal("3"));
            custom.setImageName("custom:not-used.png");
            custom.setUserId(USER_A);
            check(foodDAO.insert(custom), "新增自定义食物成功");
            for (Food item : foodDAO.findVisible(USER_A)) {
                if (name.equals(item.getFoodName())) {
                    customFoodId = item.getId();
                }
            }
            check(customFoodId != null, "查询到新增的自定义食物 ID：" + customFoodId);

            Food edited = new Food();
            edited.setId(customFoodId);
            edited.setFoodName(name + "改");
            edited.setCategory("肉类");
            edited.setUnit("100ml");
            edited.setCalories(new BigDecimal("188"));
            edited.setProtein(new BigDecimal("22.5"));
            edited.setCarbohydrate(new BigDecimal("6"));
            edited.setFat(new BigDecimal("7.2"));
            edited.setImageName(custom.getImageName());
            edited.setUserId(USER_A);
            check(foodDAO.update(edited), "修改自定义食物成功");

            Food after = foodDAO.findById(customFoodId);
            check(after != null && (name + "改").equals(after.getFoodName()), "食物名称已更新");
            check("肉类".equals(after.getCategory()) && "100ml".equals(after.getUnit()), "类别与单位已更新");
            check(after.getCalories().compareTo(new BigDecimal("188.00")) == 0
                    && after.getProtein().compareTo(new BigDecimal("22.50")) == 0
                    && after.getCarbohydrate().compareTo(new BigDecimal("6.00")) == 0
                    && after.getFat().compareTo(new BigDecimal("7.20")) == 0, "营养数值已更新");
            check(USER_A.equals(after.getUserId()), "修改后归属账号保持不变");
            check(custom.getImageName().equals(after.getImageName()), "修改后图片保持不变");
            check(foodDAO.findVisible(USER_A).stream().anyMatch(f -> (name + "改").equals(f.getFoodName())),
                    "修改后本人仍可见");
            check(foodDAO.findVisible(USER_B).stream().noneMatch(f -> (name + "改").equals(f.getFoodName())),
                    "其他账号仍不可见");

        } finally {
            if (recordId != null) {
                try {
                    dietService.delete(recordId, USER_A);
                } catch (Exception ignored) {
                }
            }
            if (customFoodId != null) {
                try {
                    foodDAO.deleteById(customFoodId);
                } catch (Exception ignored) {
                }
            }
        }

        check(dietService.getByDate(USER_A, DAY1).isEmpty() && dietService.getByDate(USER_A, DAY2).isEmpty(),
                "测试日期记录已清理干净");
        check(foodDAO.findVisible(USER_A).stream()
                        .noneMatch(f -> f.getFoodName() != null && f.getFoodName().startsWith("编辑测试食物")),
                "测试自定义食物已清理（不影响账号里已有的其他食物）");

        System.out.println("DietEditTest 全部通过");
    }

    private static void check(boolean condition, String name) {
        if (!condition) {
            throw new AssertionError("失败：" + name);
        }
        System.out.println("通过：" + name);
    }
}
