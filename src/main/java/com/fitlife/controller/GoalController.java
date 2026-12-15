package com.fitlife.controller;

import com.fitlife.entity.BodyMetric;
import com.fitlife.entity.FitnessGoal;
import com.fitlife.service.BodyMetricService;
import com.fitlife.service.ExerciseService;
import com.fitlife.service.FitnessGoalService;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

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
    private Label goalNameLabel;

    @FXML
    private Label goalPeriodLabel;

    @FXML
    private LineChart<String, Number> trendLine;

    @FXML
    private NumberAxis trendYAxis;

    private final FitnessGoalService goalService = new FitnessGoalService();
    private final ExerciseService exerciseService = new ExerciseService();
    private final BodyMetricService bodyMetricService = new BodyMetricService();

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
        currentGoal = null;

        try {
            currentGoal = goalService.getGoal(userId);
            weeklyCount = exerciseService.getWeeklyCount(userId, today);
        } catch (Exception e) {
            e.printStackTrace();
        }

        if (currentGoal != null && currentGoal.getWeeklyExerciseDays() != null) {
            weeklyGoal = currentGoal.getWeeklyExerciseDays();
        }

        int pct = (int) Math.round(weeklyCount * 100.0 / weeklyGoal);
        pct = Math.max(0, Math.min(100, pct));

        if (pct <= 0) {
            goalPie.setData(FXCollections.observableArrayList(
                    new PieChart.Data("未完成", 100)));
        } else {
            goalPie.setData(FXCollections.observableArrayList(
                    new PieChart.Data("已完成", pct),
                    new PieChart.Data("未完成", 100 - pct)));
        }

        progressPct.setText(pct + "%");
        progressPct2.setText(pct + "%");
        progressDays.setText(String.valueOf(weeklyCount));
        // 分母与目标里的每周运动天数保持一致
        progressGoalDays.setText("/ " + weeklyGoal + " 天");
        goalProgress.setProgress(pct / 100.0);
        weeklyRule.setText("每周运动 ≥ " + weeklyGoal + " 次");

        // 目标名称与周期（来自 fitness_goal 表）
        if (currentGoal == null) {
            goalNameLabel.setText("未设置目标");
            goalPeriodLabel.setText("点击「修改目标」设置");
        } else {
            String name = currentGoal.getGoalName();
            goalNameLabel.setText(name == null || name.trim().isEmpty() ? "减脂塑形" : name);
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy.MM.dd");
            if (currentGoal.getStartDate() != null && currentGoal.getEndDate() != null) {
                goalPeriodLabel.setText(currentGoal.getStartDate().format(formatter)
                        + "  -  " + currentGoal.getEndDate().format(formatter));
            } else {
                goalPeriodLabel.setText("未设置");
            }
        }
    }

    private void fillTrend() {
        long userId = UiSession.getUserId();
        LocalDate today = LocalDate.now();
        LocalDate start = today.minusDays(6);

        List<BodyMetric> metricList = null;
        try {
            metricList = bodyMetricService.getRange(userId, start, today);
        } catch (Exception e) {
            e.printStackTrace();
        }

        if (metricList == null || metricList.isEmpty()) {
            trendLine.getData().clear();
            return;
        }

        DateTimeFormatter labelFormatter = DateTimeFormatter.ofPattern("M/d");
        XYChart.Series<String, Number> weightSeries = new XYChart.Series<>();
        weightSeries.setName("体重（kg）");
        XYChart.Series<String, Number> fatSeries = new XYChart.Series<>();
        fatSeries.setName("体脂率（%）");

        double minValue = Double.MAX_VALUE;
        double maxValue = -Double.MAX_VALUE;
        boolean hasWeight = false;
        boolean hasFat = false;

        for (BodyMetric metric : metricList) {
            String label = metric.getRecordDate().format(labelFormatter);

            if (metric.getWeight() != null) {
                double w = metric.getWeight().doubleValue();
                weightSeries.getData().add(new XYChart.Data<>(label, w));
                minValue = Math.min(minValue, w);
                maxValue = Math.max(maxValue, w);
                hasWeight = true;
            }

            if (metric.getBodyFat() != null) {
                double f = metric.getBodyFat().doubleValue();
                fatSeries.getData().add(new XYChart.Data<>(label, f));
                minValue = Math.min(minValue, f);
                maxValue = Math.max(maxValue, f);
                hasFat = true;
            }
        }

        if (!hasWeight && !hasFat) {
            trendLine.getData().clear();
            return;
        }

        // 根据实际数据范围设置 y 轴，保证体重与体脂两条线都能完整显示
        double rawLower = minValue - 2;
        double rawUpper = maxValue + 2;
        double span = rawUpper - rawLower;
        double tickUnit = span <= 12 ? 2 : (span <= 30 ? 5 : 10);
        double lower = Math.floor(rawLower / tickUnit) * tickUnit;
        double upper = Math.ceil(rawUpper / tickUnit) * tickUnit;
        if (lower < 0) {
            lower = 0;
        }
        if (upper - lower < tickUnit * 2) {
            upper = lower + tickUnit * 2;
        }
        trendYAxis.setAutoRanging(false);
        trendYAxis.setLowerBound(lower);
        trendYAxis.setUpperBound(upper);
        trendYAxis.setTickUnit(tickUnit);

        if (hasWeight && hasFat) {
            trendLine.getData().setAll(weightSeries, fatSeries);
        } else if (hasWeight) {
            trendLine.getData().setAll(weightSeries);
        } else {
            trendLine.getData().setAll(fatSeries);
        }
    }

    @FXML
    private void editGoal() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("修改健身目标");
        dialog.setHeaderText("设置目标名称、周期与每日指标");
        UiUtil.styleDialog(dialog);

        TextField nameField = new TextField(
                currentGoal != null && currentGoal.getGoalName() != null
                        && !currentGoal.getGoalName().trim().isEmpty()
                        ? currentGoal.getGoalName() : "减脂塑形");
        DatePicker startPicker = new DatePicker(
                currentGoal != null && currentGoal.getStartDate() != null
                        ? currentGoal.getStartDate() : LocalDate.now());
        DatePicker endPicker = new DatePicker(
                currentGoal != null && currentGoal.getEndDate() != null
                        ? currentGoal.getEndDate() : LocalDate.now().plusDays(90));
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
        grid.addRow(0, new Label("目标名称"), nameField);
        grid.addRow(1, new Label("开始日期"), startPicker);
        grid.addRow(2, new Label("结束日期"), endPicker);
        grid.addRow(3, new Label("每周运动天数"), daysField);
        grid.addRow(4, new Label("每日运动时长（分钟）"), minutesField);
        grid.addRow(5, new Label("每日热量目标（千卡）"), caloriesField);
        grid.addRow(6, new Label("每日蛋白质目标（克）"), proteinField);
        grid.addRow(7, new Label("每日碳水目标（克）"), carbField);
        grid.addRow(8, new Label("每日脂肪目标（克）"), fatField);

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
                        nameField.getText(),
                        startPicker.getValue(),
                        endPicker.getValue(),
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
