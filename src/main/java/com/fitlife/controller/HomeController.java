package com.fitlife.controller;

import com.fitlife.entity.BodyMetric;
import com.fitlife.entity.DailyNutritionSummary;
import com.fitlife.entity.ExerciseRecord;
import com.fitlife.entity.FitnessGoal;
import com.fitlife.entity.User;
import com.fitlife.service.BodyMetricService;
import com.fitlife.service.DietService;
import com.fitlife.service.ExerciseService;
import com.fitlife.service.FitnessGoalService;
import com.fitlife.service.UserService;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Rectangle2D;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 首页仪表盘控制器：读取今日饮食/运动/目标数据，全部来自后端记录。
 */
public class HomeController {

    @FXML
    private TextField searchField;

    @FXML
    private ImageView topAvatar;

    @FXML
    private ImageView bannerImage;

    @FXML
    private StackPane bannerClip;

    @FXML
    private Label topName;

    @FXML
    private Label bannerDate;

    @FXML
    private Label statCalories;

    @FXML
    private Label statCaloriesGoal;

    @FXML
    private Label statNetCalories;

    @FXML
    private Label statExercise;

    @FXML
    private Label statExerciseGoal;

    @FXML
    private Label statWeight;

    @FXML
    private Label statWeightChange;

    @FXML
    private Label statWeek;

    @FXML
    private PieChart nutritionPie;

    @FXML
    private Label nutritionCenterValue;

    @FXML
    private Label carbPct;

    @FXML
    private Label proteinPct;

    @FXML
    private Label fatPct;

    @FXML
    private Label todayExercise;

    @FXML
    private Label todayCalories;

    @FXML
    private BarChart<String, Number> exerciseBar;

    private final DietService dietService = new DietService();
    private final ExerciseService exerciseService = new ExerciseService();
    private final FitnessGoalService goalService = new FitnessGoalService();
    private final BodyMetricService bodyMetricService = new BodyMetricService();
    private final UserService userService = new UserService();

    @FXML
    private void initialize() {
        // Banner：整幅照片铺满右侧，裁切出横幅比例（只保留人物上半身区域）
        bannerImage.setImage(UiUtil.loadImage("banner-hero.png"));
        bannerImage.setViewport(new Rectangle2D(0, 110, 2016, 700));
        Rectangle bannerClipRect = new Rectangle();
        bannerClipRect.setArcWidth(32);
        bannerClipRect.setArcHeight(32);
        bannerClipRect.widthProperty().bind(bannerClip.widthProperty());
        bannerClipRect.heightProperty().bind(bannerClip.heightProperty());
        bannerClip.setClip(bannerClipRect);

        topName.setText(UiSession.getNickname());
        bannerDate.setText(LocalDate.now().format(
                DateTimeFormatter.ofPattern("yyyy年M月d日 EEEE", Locale.CHINA)));

        long userId = UiSession.getUserId();
        LocalDate today = LocalDate.now();

        BigDecimal calories = BigDecimal.ZERO;
        int exerciseMinutes = 0;
        int weeklyCount = 0;
        FitnessGoal goal = null;
        DailyNutritionSummary summary = null;
        BodyMetric latestMetric = null;
        BigDecimal weightChange = null;
        BigDecimal exerciseCalories = null;
        User user = null;

        try {
            calories = dietService.getDailyCalories(userId, today);
            exerciseMinutes = exerciseService.getDailyDuration(userId, today);
            exerciseCalories = exerciseService.getDailyCalories(userId, today);
            weeklyCount = exerciseService.getWeeklyCount(userId, today);
            goal = goalService.getGoal(userId);
            summary = dietService.getDailySummary(userId, today);
            latestMetric = bodyMetricService.getLatest(userId);
            weightChange = bodyMetricService.getWeightChange(userId);
            user = userService.getById(userId);
        } catch (Exception e) {
            e.printStackTrace();
        }

        // 头像来自 user.avatar（支持内置资源与自定义图片），未设置时使用占位头像
        UiUtil.setCircle(topAvatar, UiUtil.loadAvatar(user == null ? null : user.getAvatar()));

        // 今日热量（全部来自后端记录）；没有设置目标时显示 --，不再用默认值兜底
        int caloriesShown = calories == null ? 0 : (int) Math.round(calories.doubleValue());
        boolean hasCaloriesGoal = goal != null && goal.getDailyCaloriesGoal() != null
                && goal.getDailyCaloriesGoal().compareTo(BigDecimal.ZERO) > 0;
        statCalories.setText(String.valueOf(caloriesShown));
        statCaloriesGoal.setText(hasCaloriesGoal
                ? "/ " + Math.round(goal.getDailyCaloriesGoal().doubleValue()) + " 千卡" : "/ -- 千卡");
        nutritionCenterValue.setText(String.valueOf(caloriesShown));

        // 营养比例（按供能比换算，没有饮食记录时全为 0）
        int carb = 0;
        int protein = 0;
        int fat = 0;
        if (summary != null) {
            double c = summary.getTotalCarbohydrate().doubleValue() * 4;
            double p = summary.getTotalProtein().doubleValue() * 4;
            double f = summary.getTotalFat().doubleValue() * 9;
            double total = c + p + f;
            if (total > 0) {
                carb = (int) Math.round(c / total * 100);
                protein = (int) Math.round(p / total * 100);
                fat = Math.max(0, 100 - carb - protein);
            }
        }
        carbPct.setText(carb + "%");
        proteinPct.setText(protein + "%");
        fatPct.setText(fat + "%");

        nutritionPie.setData(FXCollections.observableArrayList(
                new PieChart.Data("碳水", carb),
                new PieChart.Data("蛋白质", protein),
                new PieChart.Data("脂肪", fat)
        ));
        UiUtil.applyPieColors(nutritionPie, "#46B98C", "#8E84D8", "#F2A65A");

        // 今日运动（消耗来自 exercise_record.calories 汇总，没有可计算的记录时显示 --）
        boolean hasExerciseGoal = goal != null && goal.getDailyExerciseMinutes() != null
                && goal.getDailyExerciseMinutes() > 0;
        statExercise.setText(String.valueOf(exerciseMinutes));
        statExerciseGoal.setText(hasExerciseGoal
                ? "/ " + goal.getDailyExerciseMinutes() + " 分钟" : "/ -- 分钟");
        todayExercise.setText(String.valueOf(exerciseMinutes));
        if (exerciseMinutes <= 0) {
            todayCalories.setText("消耗 0 千卡");
        } else if (exerciseCalories == null) {
            todayCalories.setText("消耗 -- 千卡");
        } else {
            todayCalories.setText("消耗 " + Math.round(exerciseCalories.doubleValue()) + " 千卡");
        }

        // 净摄入 = 今日摄入 - 今日运动消耗；没有运动消耗时等于摄入
        if (exerciseMinutes <= 0) {
            statNetCalories.setText("净摄入 " + caloriesShown + " 千卡");
        } else if (exerciseCalories == null) {
            statNetCalories.setText("净摄入 -- 千卡");
        } else {
            double net = (calories == null ? 0 : calories.doubleValue())
                    - exerciseCalories.doubleValue();
            statNetCalories.setText("净摄入 " + Math.round(net) + " 千卡");
        }

        // 体重：优先取最近一条身体指标，没有则取用户资料里的体重
        BigDecimal weight = latestMetric != null && latestMetric.getWeight() != null
                ? latestMetric.getWeight()
                : (user == null ? null : user.getWeight());
        if (weight == null) {
            statWeight.setText("--");
            statWeightChange.setText("");
        } else {
            statWeight.setText(weight.stripTrailingZeros().toPlainString());
            if (weightChange != null && weightChange.compareTo(BigDecimal.ZERO) != 0) {
                String arrow = weightChange.compareTo(BigDecimal.ZERO) < 0 ? "↓ " : "↑ ";
                statWeightChange.setText(arrow
                        + weightChange.abs().stripTrailingZeros().toPlainString());
                statWeightChange.setStyle(weightChange.compareTo(BigDecimal.ZERO) < 0
                        ? "-fx-font-size: 12px; -fx-text-fill: #35A56B; -fx-font-weight: bold;"
                        : "-fx-font-size: 12px; -fx-text-fill: #E8734A; -fx-font-weight: bold;");
            } else {
                statWeightChange.setText("");
            }
        }

        // 本周达成；没有设置周目标时显示 --
        if (goal != null && goal.getWeeklyExerciseDays() != null) {
            statWeek.setText(weeklyCount + "/" + goal.getWeeklyExerciseDays());
        } else {
            statWeek.setText(weeklyCount + "/--");
        }

        // 今日运动柱状图：本周每天运动时长（来自后端运动记录）
        int[] weekMinutes = new int[7];
        try {
            LocalDate monday = today.with(
                    TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            for (int i = 0; i < 7; i++) {
                List<ExerciseRecord> records =
                        exerciseService.getByDate(userId, monday.plusDays(i));
                for (ExerciseRecord record : records) {
                    weekMinutes[i] += record.getDuration();
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        String[] dayNames = {"一", "二", "三", "四", "五", "六", "日"};
        int maxMinutes = 0;
        for (int i = 0; i < 7; i++) {
            series.getData().add(new XYChart.Data<>(dayNames[i], weekMinutes[i]));
            maxMinutes = Math.max(maxMinutes, weekMinutes[i]);
        }
        // y 轴上限随本周最长运动时长动态调整，避免超过 60 分钟的柱子被裁掉
        if (exerciseBar.getYAxis() instanceof NumberAxis) {
            NumberAxis axis = (NumberAxis) exerciseBar.getYAxis();
            int upper = Math.max(60, ((maxMinutes + 14) / 15) * 15);
            axis.setUpperBound(upper);
            axis.setTickUnit(upper <= 60 ? 15 : (upper <= 120 ? 30 : 60));
        }
        exerciseBar.setBarGap(0);
        exerciseBar.setCategoryGap(22);
        exerciseBar.getData().setAll(series);
    }

    @FXML
    private void goDiet() {
        MainController.getInstance().navigateToDiet();
    }

    @FXML
    private void goExercise() {
        MainController.getInstance().navigateToExercise();
    }

    @FXML
    private void goStats() {
        MainController.getInstance().navigateToStats();
    }

    @FXML
    private void goProfile() {
        MainController.getInstance().navigateToProfile();
    }

    @FXML
    private void handleSearch() {
        String keyword = searchField.getText();
        MainController.getInstance().navigateToFood(
                keyword == null ? "" : keyword.trim());
    }

    // 铃铛按钮：根据今日真实数据生成提醒内容
    @FXML
    private void showNotifications() {
        long userId = UiSession.getUserId();
        LocalDate today = LocalDate.now();
        List<String> lines = new ArrayList<>();

        try {
            BigDecimal calories = dietService.getDailyCalories(userId, today);
            int exerciseMinutes = exerciseService.getDailyDuration(userId, today);
            BigDecimal exerciseCalories = exerciseService.getDailyCalories(userId, today);
            int weeklyCount = exerciseService.getWeeklyCount(userId, today);
            FitnessGoal goal = goalService.getGoal(userId);
            BodyMetric latest = bodyMetricService.getLatest(userId);

            int caloriesShown = calories == null ? 0 : (int) Math.round(calories.doubleValue());
            boolean hasCaloriesGoal = goal != null && goal.getDailyCaloriesGoal() != null
                    && goal.getDailyCaloriesGoal().compareTo(BigDecimal.ZERO) > 0;
            if (caloriesShown <= 0) {
                lines.add("• 今天还没有饮食记录，记得按时吃饭哦");
            } else if (hasCaloriesGoal) {
                int caloriesGoal = (int) Math.round(goal.getDailyCaloriesGoal().doubleValue());
                if (caloriesShown > caloriesGoal) {
                    lines.add("• 今日热量已超出目标 " + (caloriesShown - caloriesGoal) + " 千卡");
                } else {
                    lines.add("• 今日已摄入 " + caloriesShown + " / " + caloriesGoal
                            + " 千卡，还剩 " + (caloriesGoal - caloriesShown) + " 千卡");
                }
            } else {
                lines.add("• 今日已摄入 " + caloriesShown + " 千卡，尚未设置每日热量目标");
            }

            // 净摄入：摄入 - 运动消耗
            if (exerciseMinutes > 0 && exerciseCalories != null) {
                long net = Math.round((calories == null ? 0 : calories.doubleValue())
                        - exerciseCalories.doubleValue());
                lines.add("• 今日净摄入约 " + net + " 千卡（已扣除运动消耗 "
                        + Math.round(exerciseCalories.doubleValue()) + " 千卡）");
            }

            boolean hasExerciseGoal = goal != null && goal.getDailyExerciseMinutes() != null
                    && goal.getDailyExerciseMinutes() > 0;
            String calorieText = exerciseCalories == null
                    ? "" : "，消耗约 " + Math.round(exerciseCalories.doubleValue()) + " 千卡";
            if (exerciseMinutes <= 0) {
                lines.add("• 今天还没有运动打卡，去运动一下吧");
            } else if (hasExerciseGoal) {
                int minutesGoal = goal.getDailyExerciseMinutes();
                if (exerciseMinutes >= minutesGoal) {
                    lines.add("• 今日运动 " + exerciseMinutes + " 分钟" + calorieText
                            + "，已达成每日目标");
                } else {
                    lines.add("• 今日运动 " + exerciseMinutes + " 分钟" + calorieText
                            + "，距离目标还差 " + (minutesGoal - exerciseMinutes) + " 分钟");
                }
            } else {
                lines.add("• 今日运动 " + exerciseMinutes + " 分钟" + calorieText
                        + "，尚未设置每日运动目标");
            }

            if (goal != null && goal.getWeeklyExerciseDays() != null) {
                int weekGoal = goal.getWeeklyExerciseDays();
                if (weeklyCount >= weekGoal) {
                    lines.add("• 本周已运动 " + weeklyCount + " 天，已达成周目标");
                } else {
                    lines.add("• 本周已运动 " + weeklyCount + " 天，距离周目标还差 "
                            + (weekGoal - weeklyCount) + " 天");
                }
            } else {
                lines.add("• 本周已运动 " + weeklyCount + " 天，尚未设置每周运动目标");
            }

            if (latest != null && latest.getWeight() != null) {
                lines.add("• 最新体重 " + latest.getWeight().stripTrailingZeros().toPlainString()
                        + " kg（" + latest.getRecordDate().format(
                        DateTimeFormatter.ofPattern("M月d日")) + "）");
            }

            // 本周小结：运动天数、饮食记录天数与累计摄入热量
            int weeklyDietDays = dietService.getWeeklyRecordDays(userId, today);
            BigDecimal weeklyCalories = dietService.getWeeklyCalories(userId, today);
            String weeklyGoalText = goal != null && goal.getWeeklyExerciseDays() != null
                    ? "（目标 " + goal.getWeeklyExerciseDays() + " 天）" : "";
            lines.add("• 本周小结：运动 " + weeklyCount + " 天" + weeklyGoalText
                    + "，饮食记录 " + weeklyDietDays + " 天，累计摄入约 "
                    + Math.round(weeklyCalories == null ? 0 : weeklyCalories.doubleValue()) + " 千卡");

            // 健身目标到期提醒：已过期、今天到期或 7 天内到期时提示
            if (goal != null && goal.getEndDate() != null) {
                long daysLeft = ChronoUnit.DAYS.between(today, goal.getEndDate());
                if (daysLeft < 0) {
                    lines.add("• 健身目标已于 " + goal.getEndDate()
                            + " 到期，可前往「健身目标」页更新目标");
                } else if (daysLeft == 0) {
                    lines.add("• 健身目标今天到期，记得查看完成情况并更新目标");
                } else if (daysLeft <= 7) {
                    lines.add("• 健身目标还有 " + daysLeft + " 天到期（" + goal.getEndDate() + "）");
                }
            }

            if (goal == null) {
                lines.add("• 还没有设置健身目标，去「健身目标」页设置每日热量与运动目标吧");
            }
        } catch (Exception e) {
            e.printStackTrace();
            lines.add("• 读取数据失败，请检查服务器连接");
        }

        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("消息提醒");
        alert.setHeaderText("FitLife 今日提醒");
        alert.setContentText(String.join("\n", lines));
        UiUtil.styleDialog(alert);
        alert.showAndWait();
    }
}
