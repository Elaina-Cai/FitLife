package com.fitlife.service;

/**
 * 能量与营养目标计算工具（供「修改目标 - 按我的资料计算」使用）。
 * BMR 采用 Mifflin-St Jeor 公式，TDEE = BMR × 活动系数。
 */
public final class EnergyCalculator {

    private EnergyCalculator() {
    }

    // 基础代谢率（千卡/天）：男 +5，女 -161，其他取男女中间值 -78
    public static double calcBmr(double weightKg, double heightCm, int age, String gender) {

        double base = 10 * weightKg + 6.25 * heightCm - 5 * age;

        if ("男".equals(gender)) {
            return base + 5;
        }
        if ("女".equals(gender)) {
            return base - 161;
        }
        return base - 78;
    }

    // 每日总消耗（千卡/天）= BMR × 活动系数
    public static double calcTdee(double bmr, double activityFactor) {
        return bmr * activityFactor;
    }

    // 建议每日摄入热量：减脂 TDEE-400（不低于 BMR 与 1200），维持 = TDEE，增肌 = TDEE+300
    public static double suggestCalories(double tdee, double bmr, String mode) {

        double target = tdee;

        if ("减脂".equals(mode)) {
            target = tdee - 400;
            double floor = Math.max(bmr, 1200);
            if (target < floor) {
                target = floor;
            }
        } else if ("增肌".equals(mode)) {
            target = tdee + 300;
        }

        return target;
    }

    // 建议每日蛋白质（克）：减脂 1.6 g/kg，增肌 1.8 g/kg，维持 1.2 g/kg
    public static double suggestProtein(double weightKg, String mode) {

        if ("减脂".equals(mode)) {
            return weightKg * 1.6;
        }
        if ("增肌".equals(mode)) {
            return weightKg * 1.8;
        }
        return weightKg * 1.2;
    }

    // 建议每日脂肪（克）：0.9 g/kg
    public static double suggestFat(double weightKg) {
        return weightKg * 0.9;
    }

    // 建议每日碳水（克）：剩余热量 ÷ 4，最低为 0
    public static double suggestCarb(double calories, double protein, double fat) {
        double carb = (calories - protein * 4 - fat * 9) / 4.0;
        return Math.max(carb, 0);
    }
}
