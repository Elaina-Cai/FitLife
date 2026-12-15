package com.fitlife.controller;

import com.fitlife.entity.BodyMetric;
import com.fitlife.service.BodyMetricService;
import com.fitlife.service.DietService;
import com.fitlife.service.ExerciseService;
import com.fitlife.service.UserService;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 数据统计页控制器：切换时间范围与指标（体重 / 运动时长 / 摄入热量），
 * 分别从 body_metric、exercise_record、diet_record 表读取真实数据绘制折线。
 */
public class StatsController {

    @FXML
    private Button tabWeek;
    @FXML
    private Button tabMonth;
    @FXML
    private Button tabQuarter;
    @FXML
    private Button tabCustom;

    @FXML
    private Button metricWeight;
    @FXML
    private Button metricExercise;
    @FXML
    private Button metricCalories;

    @FXML
    private Label chartTitle;

    @FXML
    private Label legendLabel;

    @FXML
    private LineChart<String, Number> weightLine;

    @FXML
    private CategoryAxis xAxis;

    @FXML
    private NumberAxis yAxis;

    @FXML
    private Label chartAnnotation;

    private final BodyMetricService bodyMetricService = new BodyMetricService();
    private final ExerciseService exerciseService = new ExerciseService();
    private final DietService dietService = new DietService();
    private final UserService userService = new UserService();

    private List<Button> tabs;
    private List<Button> metricButtons;

    // 当前正在查看的指标（体重 / 运动 / 热量）、页签与日期范围，保存身体数据后按原范围刷新
    private String currentMetric = "体重";
    private Button currentTab;
    private LocalDate currentStart;
    private LocalDate currentEnd;

    @FXML
    private void initialize() {
        tabs = Arrays.asList(tabWeek, tabMonth, tabQuarter, tabCustom);
        metricButtons = Arrays.asList(metricWeight, metricExercise, metricCalories);
        showWeek();
    }

    @FXML
    private void showWeek() {
        LocalDate today = LocalDate.now();
        loadRange(tabWeek, today.minusDays(6), today);
    }

    @FXML
    private void showMonth() {
        LocalDate today = LocalDate.now();
        loadRange(tabMonth, today.minusDays(29), today);
    }

    @FXML
    private void showQuarter() {
        LocalDate today = LocalDate.now();
        loadRange(tabQuarter, today.minusDays(89), today);
    }

    // 指标切换：体重 / 运动时长 / 摄入热量
    @FXML
    private void showWeightMetric() {
        selectMetric(metricWeight, "体重");
    }

    @FXML
    private void showExerciseMetric() {
        selectMetric(metricExercise, "运动");
    }

    @FXML
    private void showCaloriesMetric() {
        selectMetric(metricCalories, "热量");
    }

    private void selectMetric(Button activeMetric, String metric) {
        for (Button button : metricButtons) {
            button.getStyleClass().remove("active");
        }
        if (!activeMetric.getStyleClass().contains("active")) {
            activeMetric.getStyleClass().add("active");
        }
        currentMetric = metric;
        if (currentTab != null && currentStart != null && currentEnd != null) {
            renderChart();
        } else {
            showWeek();
        }
    }

    // 自定义：弹出起止日期选择框，再按所选范围查询
    @FXML
    private void showCustom() {
        LocalDate today = LocalDate.now();

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("自定义时间范围");
        dialog.setHeaderText("选择要查看的起止日期");
        UiUtil.styleDialog(dialog);

        DatePicker startPicker = new DatePicker(today.minusDays(29));
        DatePicker endPicker = new DatePicker(today);

        GridPane grid = new GridPane();
        grid.getStyleClass().add("form-grid");
        grid.setHgap(12);
        grid.setVgap(10);
        grid.addRow(0, new Label("开始日期"), startPicker);
        grid.addRow(1, new Label("结束日期"), endPicker);

        dialog.getDialogPane().setContent(grid);
        ButtonType okType = new ButtonType("查看", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(
                okType, new ButtonType("取消", ButtonBar.ButtonData.CANCEL_CLOSE));

        dialog.showAndWait().ifPresent(result -> {
            if (result != okType) {
                return;
            }
            LocalDate start = startPicker.getValue();
            LocalDate end = endPicker.getValue();
            if (start == null || end == null) {
                showAlert("请选择开始日期和结束日期！");
                return;
            }
            if (start.isAfter(end)) {
                showAlert("开始日期不能晚于结束日期！");
                return;
            }
            loadRange(tabCustom, start, end);
        });
    }

    // 记录身体数据：录入某天的体重与体脂率（体脂率选填）
    @FXML
    private void recordMetric() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("记录身体数据");
        dialog.setHeaderText("填写体重与体脂率（同一天重复保存会覆盖）");
        UiUtil.styleDialog(dialog);

        BodyMetric latest = null;
        try {
            latest = bodyMetricService.getLatest(UiSession.getUserId());
        } catch (Exception e) {
            e.printStackTrace();
        }

        DatePicker datePicker = new DatePicker(LocalDate.now());
        TextField weightField = new TextField(latest == null || latest.getWeight() == null
                ? "" : latest.getWeight().stripTrailingZeros().toPlainString());
        weightField.setPromptText("例如 52.5");
        TextField fatField = new TextField(latest == null || latest.getBodyFat() == null
                ? "" : latest.getBodyFat().stripTrailingZeros().toPlainString());
        fatField.setPromptText("选填，例如 23.9");

        GridPane grid = new GridPane();
        grid.getStyleClass().add("form-grid");
        grid.setHgap(12);
        grid.setVgap(10);
        grid.addRow(0, new Label("日期"), datePicker);
        grid.addRow(1, new Label("体重（kg）"), weightField);
        grid.addRow(2, new Label("体脂率（%）"), fatField);

        dialog.getDialogPane().setContent(grid);
        ButtonType okType = new ButtonType("保存", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(
                okType, new ButtonType("取消", ButtonBar.ButtonData.CANCEL_CLOSE));

        dialog.showAndWait().ifPresent(result -> {
            if (result != okType) {
                return;
            }
            try {
                LocalDate date = datePicker.getValue();
                if (date == null) {
                    showAlert("请选择记录日期！");
                    return;
                }
                BigDecimal weight = new BigDecimal(weightField.getText().trim());
                String fatText = fatField.getText() == null ? "" : fatField.getText().trim();
                BigDecimal bodyFat = fatText.isEmpty() ? null : new BigDecimal(fatText);

                long userId = UiSession.getUserId();
                bodyMetricService.saveMetric(userId, date, weight, bodyFat);
                // 体重单点维护：同步用户资料里的体重，个人中心与目标页读到的都是最新值
                userService.updateWeight(userId, weight);
                showAlert("身体数据已保存！");
                // 按当前选中的页签与日期范围重新加载折线
                if (currentTab != null && currentStart != null && currentEnd != null) {
                    loadRange(currentTab, currentStart, currentEnd);
                } else {
                    showWeek();
                }
            } catch (NumberFormatException e) {
                showAlert("体重和体脂率请输入数字！");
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

    // 记录当前时间范围，刷新时间页签的高亮样式后按当前指标重绘折线
    private void loadRange(Button activeTab, LocalDate startDate, LocalDate endDate) {
        currentTab = activeTab;
        currentStart = startDate;
        currentEnd = endDate;
        for (Button tab : tabs) {
            tab.getStyleClass().remove("active");
        }
        if (!activeTab.getStyleClass().contains("active")) {
            activeTab.getStyleClass().add("active");
        }
        renderChart();
    }

    // 按当前选中的指标绘制折线
    private void renderChart() {
        chartAnnotation.setVisible(false);
        weightLine.getData().clear();
        if ("运动".equals(currentMetric)) {
            renderExerciseChart();
        } else if ("热量".equals(currentMetric)) {
            renderCaloriesChart();
        } else {
            renderWeightChart();
        }
    }

    // 体重折线：数据来自 body_metric 表
    private void renderWeightChart() {
        chartTitle.setText("体重变化（kg）");
        legendLabel.setText("体重（kg）");

        List<BodyMetric> metricList = new ArrayList<>();
        try {
            metricList = bodyMetricService.getRange(
                    UiSession.getUserId(), currentStart, currentEnd);
        } catch (Exception e) {
            e.printStackTrace();
        }

        // 只保留有体重数值的记录
        List<BodyMetric> weightList = new ArrayList<>();
        for (BodyMetric metric : metricList) {
            if (metric.getWeight() != null) {
                weightList.add(metric);
            }
        }

        if (weightList.isEmpty()) {
            xAxis.setCategories(FXCollections.observableArrayList());
            return;
        }

        // 记录过多时均匀抽取最多 7 个点，避免 x 轴标签挤在一起
        List<BodyMetric> sampled = sample(weightList, 7);

        DateTimeFormatter labelFormatter = DateTimeFormatter.ofPattern("M/d");
        String[] labels = new String[sampled.size()];
        double[] values = new double[sampled.size()];
        double min = Double.MAX_VALUE;
        double max = -Double.MAX_VALUE;

        for (int i = 0; i < sampled.size(); i++) {
            BodyMetric metric = sampled.get(i);
            labels[i] = metric.getRecordDate().format(labelFormatter);
            values[i] = metric.getWeight().doubleValue();
            min = Math.min(min, values[i]);
            max = Math.max(max, values[i]);
        }

        // 根据实际数据范围设置 y 轴
        double lower = Math.floor(min) - 1;
        double upper = Math.ceil(max) + 1;
        if (upper - lower < 4) {
            upper = lower + 4;
        }
        double tickUnit = (upper - lower) <= 6 ? 1 : ((upper - lower) <= 12 ? 2 : 5);
        applyAxis(labels, lower, upper, tickUnit);
        applySeries("体重（kg）", labels, values);

        int lastIndex = values.length - 1;
        placeAnnotation(String.format("%.1f kg", values[lastIndex]),
                values[lastIndex], lastIndex, values.length);
    }

    // 运动时长折线：按天汇总 exercise_record.duration
    private void renderExerciseChart() {
        chartTitle.setText("每日运动时长（分钟）");
        legendLabel.setText("运动时长（分钟）");

        Map<LocalDate, Integer> durationMap = new HashMap<>();
        try {
            durationMap = exerciseService.getDailyDurationRange(
                    UiSession.getUserId(), currentStart, currentEnd);
        } catch (Exception e) {
            e.printStackTrace();
        }

        if (durationMap == null || durationMap.isEmpty()) {
            xAxis.setCategories(FXCollections.observableArrayList());
            return;
        }

        List<LocalDate> days = sample(allDays(currentStart, currentEnd), 7);
        DateTimeFormatter labelFormatter = DateTimeFormatter.ofPattern("M/d");
        String[] labels = new String[days.size()];
        double[] values = new double[days.size()];
        double max = 0;

        for (int i = 0; i < days.size(); i++) {
            LocalDate day = days.get(i);
            labels[i] = day.format(labelFormatter);
            Integer minutes = durationMap.get(day);
            values[i] = minutes == null ? 0 : minutes;
            max = Math.max(max, values[i]);
        }

        double upper = Math.max(30, Math.ceil(max / 15.0) * 15);
        double tickUnit = upper <= 60 ? 15 : (upper <= 120 ? 30 : 60);
        applyAxis(labels, 0, upper, tickUnit);
        applySeries("运动时长（分钟）", labels, values);

        int lastIndex = values.length - 1;
        placeAnnotation(String.format("%.0f 分钟", values[lastIndex]),
                values[lastIndex], lastIndex, values.length);
    }

    // 摄入热量折线：按天汇总 diet_record.calories
    private void renderCaloriesChart() {
        chartTitle.setText("每日摄入热量（千卡）");
        legendLabel.setText("摄入热量（千卡）");

        Map<LocalDate, BigDecimal> calorieMap = new HashMap<>();
        try {
            calorieMap = dietService.getDailyCaloriesRange(
                    UiSession.getUserId(), currentStart, currentEnd);
        } catch (Exception e) {
            e.printStackTrace();
        }

        if (calorieMap == null || calorieMap.isEmpty()) {
            xAxis.setCategories(FXCollections.observableArrayList());
            return;
        }

        List<LocalDate> days = sample(allDays(currentStart, currentEnd), 7);
        DateTimeFormatter labelFormatter = DateTimeFormatter.ofPattern("M/d");
        String[] labels = new String[days.size()];
        double[] values = new double[days.size()];
        double max = 0;

        for (int i = 0; i < days.size(); i++) {
            LocalDate day = days.get(i);
            labels[i] = day.format(labelFormatter);
            BigDecimal calories = calorieMap.get(day);
            values[i] = calories == null ? 0 : calories.doubleValue();
            max = Math.max(max, values[i]);
        }

        double upper = Math.max(500, Math.ceil(max / 500.0) * 500);
        double tickUnit = upper <= 2000 ? 500 : 1000;
        applyAxis(labels, 0, upper, tickUnit);
        applySeries("摄入热量（千卡）", labels, values);

        int lastIndex = values.length - 1;
        placeAnnotation(String.format("%.0f 千卡", values[lastIndex]),
                values[lastIndex], lastIndex, values.length);
    }

    // 统一设置 x 轴标签与 y 轴范围
    private void applyAxis(String[] labels, double lower, double upper, double tickUnit) {
        xAxis.setCategories(FXCollections.observableArrayList(Arrays.asList(labels)));
        yAxis.setAutoRanging(false);
        yAxis.setLowerBound(lower);
        yAxis.setUpperBound(upper);
        yAxis.setTickUnit(tickUnit);
    }

    // 统一填充折线数据
    private void applySeries(String name, String[] labels, double[] values) {
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName(name);
        for (int i = 0; i < labels.length; i++) {
            series.getData().add(new XYChart.Data<>(labels[i], values[i]));
        }
        weightLine.getData().setAll(series);
    }

    // 生成起止日期之间的每一天（含首尾）
    private List<LocalDate> allDays(LocalDate start, LocalDate end) {
        List<LocalDate> days = new ArrayList<>();
        LocalDate day = start;
        while (!day.isAfter(end)) {
            days.add(day);
            day = day.plusDays(1);
        }
        return days;
    }

    // 均匀抽取最多 maxCount 个点（保留首尾）
    private <T> List<T> sample(List<T> list, int maxCount) {
        if (list.size() <= maxCount) {
            return list;
        }
        List<T> result = new ArrayList<>();
        for (int i = 0; i < maxCount; i++) {
            int index = (int) Math.round(i * (list.size() - 1) / (double) (maxCount - 1));
            result.add(list.get(index));
        }
        return result;
    }

    // 折线渲染完成后，把最后一个点的数值气泡定位到对应坐标上方
    private void placeAnnotation(String text, double value, int index, int count) {
        Platform.runLater(() -> {
            Node plot = weightLine.lookup(".chart-plot-background");
            if (plot == null) {
                return;
            }
            chartAnnotation.setText(text);
            chartAnnotation.setVisible(true);
            chartAnnotation.applyCss();
            chartAnnotation.autosize();

            Bounds b = plot.getBoundsInParent();
            double pointX = b.getMinX() + b.getWidth() * (index + 0.5) / count;
            double ratio = (value - yAxis.getLowerBound())
                    / (yAxis.getUpperBound() - yAxis.getLowerBound());
            double pointY = b.getMinY() + b.getHeight() * (1 - ratio);

            double w = chartAnnotation.getWidth();
            double h = chartAnnotation.getHeight();
            double x = Math.min(Math.max(pointX - w / 2 - 16, b.getMinX()), b.getMaxX() - w);
            double y = Math.max(b.getMinY(), pointY - h - 12);
            chartAnnotation.setLayoutX(x);
            chartAnnotation.setLayoutY(y);
        });
    }
}
