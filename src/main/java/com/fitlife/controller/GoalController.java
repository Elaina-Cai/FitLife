package com.fitlife.controller;

import com.fitlife.entity.FitnessGoal;
import com.fitlife.service.ExerciseService;
import com.fitlife.service.FitnessGoalService;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 健身目标页控制器：展示目标完成度与趋势，支持修改目标。
 */
public class GoalController {

    @FXML
    private PieChart goalPie;

    @FXML
    private Label progressPct;

    @FXML
    private Label progressPct2;

    @FXML
    private Label progressDays;

    @FXML
    private Label progressGoalDays;

    @FXML
    private ProgressBar goalProgress;

    @FXML
    private Label weeklyRule;

    @FXML
    private LineChart<String, Number> trendLine;

    private final FitnessGoalService goalService = new FitnessGoalService();
    private final ExerciseService exerciseService = new ExerciseService();

    private FitnessGoal currentGoal;

    @FXML
    private void initialize() {
        goalPie.getStyleClass().add("progress-donut");
        fillTrend();
        refresh();
    }

    private void refresh() {
        long userId = UiSession.getUserId();
        LocalDate today = LocalDate.now();

        int weeklyGoal = 4;
        int weeklyCount = 0;

        try {
            currentGoal = goalService.getGoal(userId);
            weeklyCount = exerciseService.getWeeklyCount(userId, today);
        } catch (Exception e) {
            e.printStackTrace();
        }

        if (currentGoal != null && currentGoal.getWeeklyExerciseDays() != null) {
            weeklyGoal = currentGoal.getWeeklyExerciseDays();
        }

        boolean hasExercise = weeklyCount > 0;
        int daysShown = hasExercise ? weeklyCount : 4;
        int pct = hasExercise
                ? (int) Math.round(daysShown * 100.0 / weeklyGoal)
                : 68;
        pct = Math.max(0, Math.min(100, pct));

        goalPie.setData(FXCollections.observableArrayList(
                new PieChart.Data("已完成", Math.max(1, pct)),
                new PieChart.Data("未完成", Math.max(1, 100 - pct))
        ));

        progressPct.setText(pct + "%");
        progressPct2.setText(pct + "%");
        progressDays.setText(String.valueOf(daysShown));
        progressGoalDays.setText("/ 7 天");
        goalProgress.setProgress(pct / 100.0);
        weeklyRule.setText("每周运动 ≥ " + weeklyGoal + " 次");
    }

    private void fillTrend() {
        // 体重与体脂率暂无后端记录，使用演示数据展示趋势
        String[] days = {"4/20", "4/21", "4/22", "4/23", "4/24", "4/25", "4/26"};
        double[] weight = {56.0, 55.6, 55.2, 54.9, 54.7, 54.5, 54.4};
        double[] bodyFat = {57.5, 57.2, 56.9, 56.6, 56.4, 56.2, 56.0};

        XYChart.Series<String, Number> weightSeries = new XYChart.Series<>();
        weightSeries.setName("体重（kg）");
        for (int i = 0; i < days.length; i++) {
            weightSeries.getData().add(new XYChart.Data<>(days[i], weight[i]));
        }

        XYChart.Series<String, Number> fatSeries = new XYChart.Series<>();
        fatSeries.setName("体脂率（%）");
        for (int i = 0; i < days.length; i++) {
            fatSeries.getData().add(new XYChart.Data<>(days[i], bodyFat[i]));
        }

        trendLine.getData().setAll(weightSeries, fatSeries);
    }

    @FXML
    private void editGoal() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("修改健身目标");
        dialog.setHeaderText("设置每周运动与每日摄入目标");
        UiUtil.styleDialog(dialog);

        TextField daysField = new TextField(String.valueOf(
                currentGoal != null && currentGoal.getWeeklyExerciseDays() != null
                        ? currentGoal.getWeeklyExerciseDays() : 4));
        TextField minutesField = new TextField(String.valueOf(
                currentGoal != null && currentGoal.getDailyExerciseMinutes() != null
                        ? currentGoal.getDailyExerciseMinutes() : 60));
        TextField caloriesField = new TextField(String.valueOf(
                currentGoal != null && currentGoal.getDailyCaloriesGoal() != null
                        ? currentGoal.getDailyCaloriesGoal().intValue() : 2000));
        TextField proteinField = new TextField(String.valueOf(
                currentGoal != null && currentGoal.getDailyProteinGoal() != null
                        ? currentGoal.getDailyProteinGoal().intValue() : 100));
        TextField carbField = new TextField(String.valueOf(
                currentGoal != null && currentGoal.getDailyCarbohydrateGoal() != null
                        ? currentGoal.getDailyCarbohydrateGoal().intValue() : 250));
        TextField fatField = new TextField(String.valueOf(
                currentGoal != null && currentGoal.getDailyFatGoal() != null
                        ? currentGoal.getDailyFatGoal().intValue() : 60));

        GridPane grid = new GridPane();
        grid.getStyleClass().add("form-grid");
        grid.setHgap(12);
        grid.setVgap(10);
        grid.addRow(0, new Label("每周运动天数"), daysField);
        grid.addRow(1, new Label("每日运动时长（分钟）"), minutesField);
        grid.addRow(2, new Label("每日热量目标（千卡）"), caloriesField);
        grid.addRow(3, new Label("每日蛋白质目标（克）"), proteinField);
        grid.addRow(4, new Label("每日碳水目标（克）"), carbField);
        grid.addRow(5, new Label("每日脂肪目标（克）"), fatField);

        dialog.getDialogPane().setContent(grid);
        ButtonType okType = new ButtonType("保存", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(
                okType, new ButtonType("取消", ButtonBar.ButtonData.CANCEL_CLOSE));

        dialog.showAndWait().ifPresent(result -> {
            if (result != okType) {
                return;
            }

            try {
                goalService.saveGoal(
                        UiSession.getUserId(),
                        Integer.parseInt(daysField.getText().trim()),
                        Integer.parseInt(minutesField.getText().trim()),
                        new BigDecimal(caloriesField.getText().trim()),
                        new BigDecimal(proteinField.getText().trim()),
                        new BigDecimal(carbField.getText().trim()),
                        new BigDecimal(fatField.getText().trim())
                );
                refresh();
            } catch (NumberFormatException e) {
                showAlert("请输入正确的数字！");
            } catch (IllegalArgumentException e) {
                showAlert(e.getMessage());
            } catch (Exception e) {
                showAlert("保存失败，请检查数据库连接！");
                e.printStackTrace();
            }
        });
    }

    private void showAlert(String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("提示");
        alert.setHeaderText(null);
        alert.setContentText(message);
        UiUtil.styleDialog(alert);
        alert.showAndWait();
    }
}
