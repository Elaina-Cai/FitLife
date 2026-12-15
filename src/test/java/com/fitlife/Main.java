
package com.fitlife;

import com.fitlife.dao.FoodDAO;
import com.fitlife.entity.Food;

import java.util.List;

public class Main {

    public static void main(String[] args) {

        try {
            FoodDAO foodDAO = new FoodDAO();

            List<Food> foods = foodDAO.findAll();

            System.out.println("食物查询成功！");
            System.out.println("共查询到 " + foods.size() + " 种食物：");

            for (Food food : foods) {
                System.out.println(
                        food.getId() + " | " +
                                food.getFoodName() + " | " +
                                food.getCalories() + " 千卡"
                );
            }

        } catch (Exception e) {
            System.out.println("食物查询失败！");
            e.printStackTrace();
        }
    }
}
