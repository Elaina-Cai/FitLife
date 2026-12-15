package com.fitlife.controller;

import com.fitlife.entity.DailyNutritionSummary;
import com.fitlife.entity.ExerciseRecord;
import com.fitlife.entity.FitnessGoal;
import com.fitlife.service.DietService;
import com.fitlife.service.ExerciseService;
import com.fitlife.service.FitnessGoalService;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Rectangle2D;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Rectangle;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Locale;

/**
 * 首页仪表盘控制器：读取今日饮食/运动/目标数据，空数据时使用示例值兜底。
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
    private Label statExercise;

    @FXML
    private Label statExerciseGoal;

    @FXML
    private Label statWeight;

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

    @FXML
    private void initialize() {
        UiUtil.setCircle(topAvatar, "avatar-elaina.png");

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

        try {
            calories = dietService.getDailyCalories(userId, today);
            exerciseMinutes = exerciseService.getDailyDuration(userId, today);
            weeklyCount = exerciseService.getWeeklyCount(userId, today);
            goal = goalService.getGoal(userId);
            summary = dietService.getDailySummary(userId, today);
        } catch (Exception e) {
            e.printStackTrace();
        }

        // 今日热量（无记录时展示示例值）
        boolean hasDiet = calories != null && calories.compareTo(BigDecimal.ZERO) > 0;
        int caloriesShown = hasDiet ? calories.intValue() : 1280;
        int caloriesGoalShown = 2000;
        if (goal != null && goal.getDailyCaloriesGoal() != null
                && goal.getDailyCaloriesGoal().compareTo(BigDecimal.ZERO) > 0) {
            caloriesGoalShown = goal.getDailyCaloriesGoal().intValue();
        }
        statCalories.setText(String.valueOf(caloriesShown));
        statCaloriesGoal.setText("/ " + caloriesGoalShown + " 千卡");
        nutritionCenterValue.setText(String.valueOf(caloriesShown));

        // 营养比例（按供能比换算；无数据用示例值）
        int carb = 52;
        int protein = 28;
        int fat = 20;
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

        // 今日运动
        boolean hasExercise = exerciseMinutes > 0;
        int exerciseShown = hasExercise ? exerciseMinutes : 45;
        int exerciseGoalShown = 60;
        if (goal != null && goal.getDailyExerciseMinutes() != null
                && goal.getDailyExerciseMinutes() > 0) {
            exerciseGoalShown = goal.getDailyExerciseMinutes();
        }
        statExercise.setText(String.valueOf(exerciseShown));
        statExerciseGoal.setText("/ " + exerciseGoalShown + " 分钟");
        todayExercise.setText(String.valueOf(exerciseShown));
        todayCalories.setText("消耗 " + Math.round(exerciseShown * 7.8) + " 千卡");

        // 体重（演示值）
        statWeight.setText(String.valueOf(UiSession.getWeight()));

        // 本周达成
        int weekGoal = 7;
        if (goal != null && goal.getWeeklyExerciseDays() != null) {
            weekGoal = goal.getWeeklyExerciseDays();
        }
        statWeek.setText((hasExercise ? weeklyCount : 4) + "/" + weekGoal);

        // 今日运动柱状图：本周每天运动时长，全为 0 时用示例值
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

        boolean allZero = true;
        int maxMinutes = 0;
        for (int m : weekMinutes) {
            if (m > 0) {
                allZero = false;
            }
            maxMinutes = Math.max(maxMinutes, m);
        }

        int[] barData = allZero
                ? new int[]{15, 22, 30, 25, 45, 38, 20}
                : weekMinutes;

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        String[] dayNames = {"一", "二", "三", "四", "五", "六", "日"};
        for (int i = 0; i < 7; i++) {
            series.getData().add(new XYChart.Data<>(dayNames[i], barData[i]));
        }
        exerciseBar.setBarGap(0);
        exerciseBar.setCategoryGap(22);
        exerciseBar.getData().add(series);
    }

    @FXML
    private void goDiet() {
        MainController.getInstance().navigateToDiet();
    }

    @FXML
    private void handleSearch() {
        MainController.getInstance().navigateToFood();
    }
}
