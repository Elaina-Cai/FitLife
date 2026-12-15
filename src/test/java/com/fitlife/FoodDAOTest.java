
package com.fitlife;

import com.fitlife.dao.DietDAO;
import com.fitlife.dao.FoodDAO;
import com.fitlife.entity.DietRecord;
import com.fitlife.entity.Food;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

/**
 * 食物管理 DAO 测试：新增、查询、修改、删除，以及被饮食记录引用时的外键保护
 */
public class FoodDAOTest {

    public static void main(String[] args) {

        FoodDAO foodDAO = new FoodDAO();
        DietDAO dietDAO = new DietDAO();

        String testName = "测试食物" + System.currentTimeMillis();
        Long foodId = null;
        Long dietRecordId = null;

        try {
            // 1. 新增食物
            Food food = new Food();
            food.setFoodName(testName);
            food.setCategory("测试类");
            food.setCalories(new BigDecimal("100"));
            food.setProtein(new BigDecimal("20"));
            food.setCarbohydrate(new BigDecimal("5"));
            food.setFat(new BigDecimal("2"));

            boolean inserted = foodDAO.insert(food);
            System.out.println("新增食物：" + (inserted ? "成功" : "失败"));

            // 通过名称找到刚新增的食物 ID
            List<Food> foods = foodDAO.findAll();
            for (Food item : foods) {
                if (testName.equals(item.getFoodName())) {
                    foodId = item.getId();
                }
            }

            if (foodId == null) {
                throw new IllegalStateException("没有找到刚新增的测试食物！");
            }
            System.out.println("新增食物 ID：" + foodId);

            // 2. 根据 ID 查询
            Food saved = foodDAO.findById(foodId);
            System.out.println("按 ID 查询：" + saved.getFoodName()
                    + "，" + saved.getCalories() + " 千卡/100g");

            // 3. 修改食物
            saved.setFoodName(testName + "改");
            saved.setCategory("测试类-修改");
            saved.setCalories(new BigDecimal("200"));
            saved.setProtein(new BigDecimal("30"));

            boolean updated = foodDAO.update(saved);
            System.out.println("修改食物：" + (updated ? "成功" : "失败"));

            Food afterUpdate = foodDAO.findById(foodId);
            System.out.println("修改后查询：" + afterUpdate.getFoodName()
                    + "，" + afterUpdate.getCalories() + " 千卡/100g");

            // 4. 新增一条引用该食物的饮食记录，验证外键保护
            DietRecord record = new DietRecord();
            record.setUserId(1L);
            record.setFoodId(foodId);
            record.setMealType("测试外键餐");
            record.setFoodWeight(new BigDecimal("100"));
            record.setCalories(new BigDecimal("200"));
            record.setProtein(new BigDecimal("30"));
            record.setCarbohydrate(new BigDecimal("5"));
            record.setFat(new BigDecimal("2"));
            record.setRecordDate(LocalDate.now());

            boolean recordAdded = dietDAO.insert(record);
            System.out.println("新增引用该食物的饮食记录：" + (recordAdded ? "成功" : "失败"));

            for (DietRecord item : dietDAO.findByUserIdAndDate(1L, LocalDate.now())) {
                if ("测试外键餐".equals(item.getMealType())) {
                    dietRecordId = item.getId();
                }
            }
            System.out.println("测试饮食记录 ID：" + dietRecordId);

            // 5. 删除被引用的食物，预期被 MySQL 外键阻止
            try {
                boolean deleted = foodDAO.deleteById(foodId);
                System.out.println("删除被引用的食物：" + (deleted ? "竟然删除成功（不符合预期）" : "影响 0 行"));
            } catch (SQLException e) {
                System.out.println("外键保护生效，删除被拒绝：" + e.getMessage());
            }

            // 6. 先删饮食记录，再删食物
            boolean recordDeleted = dietDAO.deleteByIdAndUserId(dietRecordId, 1L);
            System.out.println("删除测试饮食记录：" + (recordDeleted ? "成功" : "失败"));
            dietRecordId = null;

            boolean foodDeleted = foodDAO.deleteById(foodId);
            System.out.println("删除测试食物：" + (foodDeleted ? "成功" : "失败"));
            foodId = null;

            System.out.println("删除后再查询：" + (foodDAO.findById(saved.getId()) == null ? "已不存在" : "仍然存在"));

        } catch (Exception e) {
            System.out.println("食物管理测试失败！");
            e.printStackTrace();
        } finally {
            // 清理可能残留的测试数据，避免污染数据库
            if (dietRecordId != null) {
                try {
                    dietDAO.deleteByIdAndUserId(dietRecordId, 1L);
                } catch (Exception ignored) {
                }
            }
            if (foodId != null) {
                try {
                    foodDAO.deleteById(foodId);
                } catch (Exception ignored) {
                }
            }
        }
    }
}
