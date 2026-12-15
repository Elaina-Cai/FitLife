
package com.fitlife;

import com.fitlife.entity.FitnessGoal;
import com.fitlife.entity.User;
import com.fitlife.server.service.ExerciseService;
import com.fitlife.server.service.FitnessGoalService;
import com.fitlife.server.service.UserService;

import java.math.BigDecimal;
import java.time.LocalDate;

public class FitnessGoalServiceTest {

    public static void main(String[] args) {

        testSaveAndGetGoal();
        testGoalReached();

    }

    // 测试保存与查询健身目标（使用测试用户）
    public static void testSaveAndGetGoal() {

        try {
            UserService userService = new UserService();
            FitnessGoalService goalService = new FitnessGoalService();

            String username = "tg" + (System.currentTimeMillis() % 100000000L);
            userService.register(username, "123456", "目标测试");
            User user = userService.login(username, "123456");

            boolean saved = goalService.saveGoal(
                    user.getId(),
                    3,
                    30,
                    new BigDecimal("2000"),
                    new BigDecimal("100"),
                    new BigDecimal("250"),
                    new BigDecimal("60")
            );
            System.out.println("保存健身目标：" + (saved ? "成功" : "失败"));

            FitnessGoal goal = goalService.getGoal(user.getId());
            if (goal != null) {
                System.out.println("查询健身目标成功！");
                System.out.println("每周运动天数目标：" + goal.getWeeklyExerciseDays() + " 天");
                System.out.println("每日运动时长目标：" + goal.getDailyExerciseMinutes() + " 分钟");
                System.out.println("每日热量目标：" + goal.getDailyCaloriesGoal() + " 千卡");
                System.out.println("每日蛋白质目标：" + goal.getDailyProteinGoal() + " 克");
                System.out.println("每日碳水目标：" + goal.getDailyCarbohydrateGoal() + " 克");
                System.out.println("每日脂肪目标：" + goal.getDailyFatGoal() + " 克");
            } else {
                System.out.println("未查询到健身目标。");
            }

            // 再次保存，验证修改逻辑
            boolean updated = goalService.saveGoal(
                    user.getId(),
                    5,
                    45,
                    new BigDecimal("1800"),
                    new BigDecimal("90"),
                    new BigDecimal("220"),
                    new BigDecimal("50")
            );
            System.out.println("修改健身目标：" + (updated ? "成功" : "失败"));

            FitnessGoal after = goalService.getGoal(user.getId());
            System.out.println("修改后每周运动天数目标：" + after.getWeeklyExerciseDays() + " 天");

        } catch (Exception e) {
            System.out.println("健身目标保存查询测试失败！");
            e.printStackTrace();
        }
    }

    // 测试目标完成情况判断
    public static void testGoalReached() {

        try {
            UserService userService = new UserService();
            FitnessGoalService goalService = new FitnessGoalService();
            ExerciseService exerciseService = new ExerciseService();

            String username = "tr" + (System.currentTimeMillis() % 100000000L);
            userService.register(username, "123456", "达标测试");
            User user = userService.login(username, "123456");
            Long userId = user.getId();

            // 设置目标：每周运动 1 天，每日运动 30 分钟
            goalService.saveGoal(
                    userId,
                    1,
                    30,
                    new BigDecimal("2000"),
                    new BigDecimal("100"),
                    new BigDecimal("250"),
                    new BigDecimal("60")
            );

            // 添加今天的运动记录：40 分钟
            exerciseService.addExerciseRecord(
                    userId, "慢跑", "有氧", 40, LocalDate.now(), "达标测试"
            );

            boolean weeklyReached =
                    goalService.isWeeklyExerciseGoalReached(userId, LocalDate.now());
            boolean dailyReached =
                    goalService.isDailyExerciseGoalReached(userId, LocalDate.now());

            System.out.println("每周运动目标完成：" + (weeklyReached ? "是" : "否"));
            System.out.println("每日运动目标完成：" + (dailyReached ? "是" : "否"));

        } catch (Exception e) {
            System.out.println("目标完成情况测试失败！");
            e.printStackTrace();
        }
    }
}
