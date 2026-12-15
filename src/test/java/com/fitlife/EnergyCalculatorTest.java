package com.fitlife;

import com.fitlife.service.EnergyCalculator;
import com.fitlife.server.service.ExerciseMetService;

import java.math.BigDecimal;

public class EnergyCalculatorTest {

    public static void main(String[] args) throws Exception {

        // testuser：女，165cm，52.5kg，20 岁
        double bmr = EnergyCalculator.calcBmr(52.5, 165, 20, "女");
        double tdee = EnergyCalculator.calcTdee(bmr, 1.375);
        double calories = EnergyCalculator.suggestCalories(tdee, bmr, "减脂");
        double protein = EnergyCalculator.suggestProtein(52.5, "减脂");
        double fat = EnergyCalculator.suggestFat(52.5);
        double carb = EnergyCalculator.suggestCarb(calories, protein, fat);

        System.out.printf("BMR=%.1f 千卡，TDEE=%.1f 千卡%n", bmr, tdee);
        System.out.printf("减脂建议：热量=%.0f 千卡，蛋白质=%.0f g，脂肪=%.0f g，碳水=%.0f g%n",
                calories, protein, fat, carb);

        ExerciseMetService metService = new ExerciseMetService();

        BigDecimal met = metService.getMet("慢跑", "有氧");
        BigDecimal kcal = metService.calculateCalories(met, new BigDecimal("52.5"), 45);
        System.out.println("慢跑 MET=" + met + "，52.5kg 45 分钟消耗=" + kcal + " 千卡");

        System.out.println("未知项目（类型有氧）MET=" + metService.getMet("随便动动", "有氧"));
        System.out.println("缺体重时消耗=" + metService.calculateCalories(met, null, 45));

        // 目标体重：减脂按每周 0.5% 下降且不低于 BMI 18.5，增肌按每周 0.25% 上升，维持不变
        double cutTarget = EnergyCalculator.suggestTargetWeight(52.5, 165, 12, "减脂");
        double gainTarget = EnergyCalculator.suggestTargetWeight(52.5, 165, 12, "增肌");
        double keepTarget = EnergyCalculator.suggestTargetWeight(52.5, 165, 12, "维持");
        System.out.printf("目标体重（12 周）：减脂=%.2f kg，增肌=%.2f kg，维持=%.2f kg%n",
                cutTarget, gainTarget, keepTarget);

        boolean cutOk = Math.abs(cutTarget - 50.37) < 0.02 && cutTarget < 52.5;
        boolean gainOk = Math.abs(gainTarget - 54.075) < 0.01;
        boolean keepOk = Math.abs(keepTarget - 52.5) < 0.001;
        System.out.println("目标体重校验：" + (cutOk && gainOk && keepOk ? "通过" : "失败"));
    }
}
