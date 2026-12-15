package com.fitlife.controller;

import com.fitlife.entity.BodyMetric;
import com.fitlife.entity.FitnessGoal;
import com.fitlife.entity.User;
import com.fitlife.service.BodyMetricService;
import com.fitlife.service.EnergyCalculator;
import com.fitlife.service.ExerciseService;
import com.fitlife.service.FitnessGoalService;
import com.fitlife.service.UserService;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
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
    private Label calorieRule;

    @FXML
    private Label exerciseRule;

    @FXML
    private Label goalNameLabel;

    @FXML
    private Label goalPeriodLabel;

    @FXML
    private Label goalTypeLabel;

    @FXML
    private Label targetWeightLabel;

    @FXML
    private Label targetGapLabel;

    @FXML
    private LineChart<String, Number> trendLine;

    @FXML
    private NumberAxis trendYAxis;

    private final FitnessGoalService goalService = new FitnessGoalService();
    private final ExerciseService exerciseService = new ExerciseService();
    private final BodyMetricService bodyMetricService = new BodyMetricService();
    private final UserService userService = new UserService();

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

        int weeklyCount = 0;
        currentGoal = null;

        try {
            currentGoal = goalService.getGoal(userId);
            weeklyCount = exerciseService.getWeeklyCount(userId, today);
        } catch (Exception e) {
            e.printStackTrace();
        }

        // 当前体重：优先最近一条身体指标，没有则取用户资料里的体重
        BodyMetric latestMetric = null;
        User user = null;
        try {
            latestMetric = bodyMetricService.getLatest(userId);
            user = userService.getById(userId);
        } catch (Exception e) {
            e.printStackTrace();
        }

        // 目标名称与周期（来自 fitness_goal 表）
        if (currentGoal == null) {
            goalNameLabel.setText("未设置目标");
            goalPeriodLabel.setText("点击「修改目标」设置");
        } else {
            String name = currentGoal.getGoalName();
            goalNameLabel.setText(name == null || name.trim().isEmpty() ? "未设置目标" : name);
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy.MM.dd");
            if (currentGoal.getStartDate() != null && currentGoal.getEndDate() != null) {
                goalPeriodLabel.setText(currentGoal.getStartDate().format(formatter)
                        + "  -  " + currentGoal.getEndDate().format(formatter));
            } else {
                goalPeriodLabel.setText("未设置");
            }
        }

        // 目标方向、目标体重与距离目标还差多少
        String goalType = currentGoal == null ? null : currentGoal.getGoalType();
        if (goalType == null || goalType.trim().isEmpty()) {
            goalTypeLabel.setText("未设置");
        } else {
            goalTypeLabel.setText(goalType.trim());
        }

        BigDecimal targetWeight = currentGoal == null ? null : currentGoal.getTargetWeight();
        if (targetWeight == null) {
            targetWeightLabel.setText("未设置");
            targetGapLabel.setText("");
        } else {
            targetWeightLabel.setText(strip(targetWeight) + " kg");
            BigDecimal currentWeight = latestMetric != null && latestMetric.getWeight() != null
                    ? latestMetric.getWeight()
                    : (user == null ? null : user.getWeight());
            if (currentWeight == null) {
                targetGapLabel.setText("当前体重未知");
                targetGapLabel.setStyle(
                        "-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #A7B5AC;");
            } else {
                // 增肌看还需要涨多少，减脂/维持看还需要降多少
                BigDecimal remaining = "增肌".equals(goalType)
                        ? targetWeight.subtract(currentWeight)
                        : currentWeight.subtract(targetWeight);
                if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
                    targetGapLabel.setText("已达成目标");
                    targetGapLabel.setStyle(
                            "-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #35A56B;");
                } else {
                    BigDecimal gap = remaining.setScale(1, java.math.RoundingMode.HALF_UP);
                    targetGapLabel.setText("还差 " + strip(gap) + " kg");
                    targetGapLabel.setStyle(
                            "-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #E8734A;");
                }
            }
        }

        // 完成度：只在设置了每周运动天数时计算，否则显示 --
        Integer weeklyGoal = currentGoal == null ? null : currentGoal.getWeeklyExerciseDays();
        if (weeklyGoal == null || weeklyGoal <= 0) {
            goalPie.setData(FXCollections.observableArrayList());
            progressPct.setText("--");
            progressPct2.setText("--");
            progressDays.setText("--");
            progressGoalDays.setText("");
            goalProgress.setProgress(0);
            weeklyRule.setText("尚未设置每周运动目标");
        } else {
            int pct = (int) Math.round(weeklyCount * 100.0 / weeklyGoal);
            pct = Math.max(0, Math.min(100, pct));

            if (pct <= 0) {
                goalPie.setData(FXCollections.observableArrayList(
                        new PieChart.Data("未完成", 100)));
                UiUtil.applyPieColors(goalPie, "#E8F2EB");
            } else {
                goalPie.setData(FXCollections.observableArrayList(
                        new PieChart.Data("已完成", pct),
                        new PieChart.Data("未完成", 100 - pct)));
                UiUtil.applyPieColors(goalPie, "#35A56B", "#E8F2EB");
            }

            progressPct.setText(pct + "%");
            progressPct2.setText(pct + "%");
            progressDays.setText(String.valueOf(weeklyCount));
            // 分母与目标里的每周运动天数保持一致
            progressGoalDays.setText("/ " + weeklyGoal + " 天");
            goalProgress.setProgress(pct / 100.0);
            weeklyRule.setText("每周运动 ≥ " + weeklyGoal + " 次");
        }

        // 目标详情后两条同样来自 fitness_goal，不再写死文案
        if (currentGoal == null || currentGoal.getDailyCaloriesGoal() == null
                || currentGoal.getDailyCaloriesGoal().doubleValue() <= 0) {
            calorieRule.setText("尚未设置每日热量目标");
        } else {
            calorieRule.setText("每日摄入热量 ≤ "
                    + currentGoal.getDailyCaloriesGoal().stripTrailingZeros().toPlainString()
                    + " 千卡");
        }

        if (currentGoal == null || currentGoal.getDailyExerciseMinutes() == null
                || currentGoal.getDailyExerciseMinutes() <= 0) {
            exerciseRule.setText("尚未设置每日运动目标");
        } else {
            exerciseRule.setText("每日运动 ≥ " + currentGoal.getDailyExerciseMinutes() + " 分钟");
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
        dialog.setHeaderText("设置目标名称、周期、方向与每日指标");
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

        // 按 Mifflin-St Jeor 公式估算：活动系数 + 目标方向 + 一键填入（含建议目标体重）
        ComboBox<String> activityBox = new ComboBox<>(FXCollections.observableArrayList(
                "久坐（1.2）", "轻度活动（1.375）", "中度活动（1.55）", "高强度（1.725）"));
        activityBox.setValue("轻度活动（1.375）");
        activityBox.setMaxWidth(Double.MAX_VALUE);
        ComboBox<String> modeBox = new ComboBox<>(FXCollections.observableArrayList(
                "减脂", "维持", "增肌"));
        String currentType = currentGoal == null ? null : currentGoal.getGoalType();
        if ("维持".equals(currentType) || "增肌".equals(currentType)) {
            modeBox.setValue(currentType);
        } else {
            modeBox.setValue("减脂");
        }
        modeBox.setMaxWidth(Double.MAX_VALUE);
        TextField targetWeightField = new TextField(
                currentGoal != null && currentGoal.getTargetWeight() != null
                        ? currentGoal.getTargetWeight().stripTrailingZeros().toPlainString() : "");
        targetWeightField.setPromptText("选填，例如 50");
        Button calcButton = new Button("按我的资料计算");
        calcButton.getStyleClass().add("btn-outline");
        calcButton.setOnAction(e -> {
            try {
                User user = userService.getById(UiSession.getUserId());
                BodyMetric latest = bodyMetricService.getLatest(UiSession.getUserId());
                BigDecimal weight = latest != null && latest.getWeight() != null
                        ? latest.getWeight() : (user == null ? null : user.getWeight());

                if (user == null || user.getHeight() == null || weight == null
                        || user.getAge() == null || user.getGender() == null) {
                    showAlert("请先在个人中心完善身高、体重、年龄、性别资料！");
                    return;
                }

                double bmr = EnergyCalculator.calcBmr(
                        weight.doubleValue(), user.getHeight().doubleValue(),
                        user.getAge(), user.getGender());
                double tdee = EnergyCalculator.calcTdee(bmr, activityFactor(activityBox.getValue()));
                String mode = modeBox.getValue();
                double calories = EnergyCalculator.suggestCalories(tdee, bmr, mode);
                double protein = EnergyCalculator.suggestProtein(weight.doubleValue(), mode);
                double fat = EnergyCalculator.suggestFat(weight.doubleValue());
                double carb = EnergyCalculator.suggestCarb(calories, protein, fat);

                // 目标体重按周期周数估算（周期未填时按 12 周计）
                LocalDate start = startPicker.getValue();
                LocalDate end = endPicker.getValue();
                int weeks = 12;
                if (start != null && end != null && !start.isAfter(end)) {
                    weeks = (int) Math.max(1, Math.round(
                            java.time.temporal.ChronoUnit.DAYS.between(start, end) / 7.0));
                }
                double targetWeight = EnergyCalculator.suggestTargetWeight(
                        weight.doubleValue(), user.getHeight().doubleValue(), weeks, mode);

                caloriesField.setText(String.valueOf(Math.round(calories)));
                proteinField.setText(String.valueOf(Math.round(protein)));
                carbField.setText(String.valueOf(Math.round(carb)));
                fatField.setText(String.valueOf(Math.round(fat)));
                targetWeightField.setText(strip(
                        BigDecimal.valueOf(targetWeight).setScale(1, java.math.RoundingMode.HALF_UP)));
            } catch (Exception ex) {
                showAlert("计算失败，请检查数据库连接！");
                ex.printStackTrace();
            }
        });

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
        grid.addRow(9, new Label("活动水平"), activityBox);
        grid.addRow(10, new Label("目标方向"), modeBox);
        grid.addRow(11, new Label("目标体重（kg）"), targetWeightField);
        grid.add(calcButton, 1, 12);

        dialog.getDialogPane().setContent(grid);
        ButtonType okType = new ButtonType("保存", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(
                okType, new ButtonType("取消", ButtonBar.ButtonData.CANCEL_CLOSE));

        dialog.showAndWait().ifPresent(result -> {
            if (result != okType) {
                return;
            }

            try {
                String targetWeightText = targetWeightField.getText() == null
                        ? "" : targetWeightField.getText().trim();
                BigDecimal targetWeight = targetWeightText.isEmpty()
                        ? null : new BigDecimal(targetWeightText);
                goalService.saveGoal(
                        UiSession.getUserId(),
                        nameField.getText(),
                        startPicker.getValue(),
                        endPicker.getValue(),
                        modeBox.getValue(),
                        targetWeight,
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

    // 从「轻度活动（1.375）」这类选项文字中取出活动系数
    private double activityFactor(String text) {
        if (text == null) {
            return 1.375;
        }
        if (text.contains("1.2")) {
            return 1.2;
        }
        if (text.contains("1.375")) {
            return 1.375;
        }
        if (text.contains("1.55")) {
            return 1.55;
        }
        if (text.contains("1.725")) {
            return 1.725;
        }
        return 1.375;
    }

    // 去掉小数末尾多余的 0，例如 50.00 -> 50、52.50 -> 52.5
    private String strip(BigDecimal value) {
        if (value == null) {
            return "0";
        }
        return value.stripTrailingZeros().toPlainString();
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
