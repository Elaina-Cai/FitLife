
package com.fitlife;

import com.fitlife.entity.ExerciseRecord;
import com.fitlife.entity.User;
import com.fitlife.server.service.ExerciseService;
import com.fitlife.server.service.UserService;

import java.time.LocalDate;
import java.util.List;

public class ExerciseServiceTest {

    public static void main(String[] args) {

        testFindByDate();
        testDailyDuration();
        testExerciseRecordCrud();
        testWeeklyStatisticsAndStreak();

    }

    // 测试新增运动记录
    public static void testAddExerciseRecord() {

        try {
            ExerciseService service = new ExerciseService();

            boolean success = service.addExerciseRecord(
                    1L,
                    "慢跑",
                    "有氧",
                    30,
                    LocalDate.now(),
                    "操场慢跑"
            );

            if (success) {
                System.out.println("运动记录添加成功！");
            } else {
                System.out.println("运动记录添加失败！");
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // 测试按用户和日期查询运动记录
    public static void testFindByDate() {

        try {
            ExerciseService service = new ExerciseService();

            List<ExerciseRecord> records =
                    service.getByDate(1L, LocalDate.now());

            System.out.println("今日运动记录查询成功！");
            System.out.println("共查询到 " + records.size() + " 条记录：");

            for (ExerciseRecord record : records) {
                System.out.println(
                        "记录ID：" + record.getId()
                                + "，运动名称：" + record.getExerciseName()
                                + "，运动类型：" + record.getExerciseType()
                                + "，时长：" + record.getDuration() + " 分钟"
                );
            }

        } catch (Exception e) {
            System.out.println("运动记录查询失败！");
            e.printStackTrace();
        }
    }

    // 测试每日运动时长统计
    public static void testDailyDuration() {

        try {
            ExerciseService service = new ExerciseService();

            int totalDuration = service.getDailyDuration(1L, LocalDate.now());

            System.out.println("每日运动时长统计成功！");
            System.out.println("用户ID：1，日期：" + LocalDate.now()
                    + "，运动总时长：" + totalDuration + " 分钟");

        } catch (Exception e) {
            System.out.println("每日运动时长统计失败！");
            e.printStackTrace();
        }
    }

    // 测试每周运动统计与连续打卡（使用测试用户造数据）
    public static void testWeeklyStatisticsAndStreak() {

        try {
            UserService userService = new UserService();
            ExerciseService exerciseService = new ExerciseService();

            String username = "tw" + (System.currentTimeMillis() % 100000000L);
            userService.register(username, "123456", "统计测试");
            User user = userService.login(username, "123456");
            Long userId = user.getId();

            LocalDate today = LocalDate.now();

            // 造数据：今天、昨天、前天各一条运动记录
            exerciseService.addExerciseRecord(userId, "慢跑", "有氧", 30, today, "统计测试");
            exerciseService.addExerciseRecord(userId, "快走", "有氧", 20, today.minusDays(1), "统计测试");
            exerciseService.addExerciseRecord(userId, "骑行", "有氧", 25, today.minusDays(2), "统计测试");

            int weeklyCount = exerciseService.getWeeklyCount(userId, today);
            int weeklyDuration = exerciseService.getWeeklyDuration(userId, today);
            int change = exerciseService.getWeeklyDurationChange(userId, today);
            int streakDays = exerciseService.getStreakDays(userId);

            System.out.println("每周运动统计成功！");
            System.out.println("本周运动次数：" + weeklyCount + " 次");
            System.out.println("本周运动总时长：" + weeklyDuration + " 分钟");
            System.out.println("与上周相比时长变化：" + change + " 分钟");
            System.out.println("连续打卡天数：" + streakDays + " 天");

        } catch (Exception e) {
            System.out.println("每周运动统计测试失败！");
            e.printStackTrace();
        }
    }

    // 测试运动记录查询、修改、删除（使用测试数据，运行后自动清理）
    public static void testExerciseRecordCrud() {

        ExerciseService service = new ExerciseService();
        Long testRecordId = null;

        try {
            boolean added = service.addExerciseRecord(
                    1L, "测试运动", "测试类型", 20, LocalDate.now(), "CRUD 测试"
            );
            System.out.println("新增测试记录：" + (added ? "成功" : "失败"));

            List<ExerciseRecord> todayList = service.getByDate(1L, LocalDate.now());
            for (ExerciseRecord record : todayList) {
                if ("测试运动".equals(record.getExerciseName())) {
                    testRecordId = record.getId();
                }
            }
            System.out.println("按日期查询到测试记录 ID：" + testRecordId);

            if (testRecordId == null) {
                throw new IllegalStateException("没有查到刚新增的测试记录！");
            }

            boolean updated = service.update(
                    testRecordId, 1L, "测试运动", "测试类型",
                    45, LocalDate.now(), "已修改"
            );
            System.out.println("修改测试记录：" + (updated ? "成功" : "失败"));

            List<ExerciseRecord> allList = service.getAll(1L);
            System.out.println("用户全部记录条数：" + allList.size());

            int totalDuration = service.getDailyDuration(1L, LocalDate.now());
            System.out.println("修改后当日运动总时长：" + totalDuration + " 分钟");

            boolean deleted = service.delete(testRecordId, 1L);
            System.out.println("删除测试记录：" + (deleted ? "成功" : "失败"));
            testRecordId = null;

            System.out.println("删除后当日记录数：" + service.getByDate(1L, LocalDate.now()).size());

        } catch (Exception e) {
            System.out.println("运动记录 CRUD 测试失败！");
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
