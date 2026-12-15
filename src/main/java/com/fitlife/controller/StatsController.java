package com.fitlife.controller;

import com.fitlife.entity.BodyMetric;
import com.fitlife.service.BodyMetricService;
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
import java.util.List;

/**
 * 数据统计页控制器：切换时间范围，从 body_metric 表读取体重记录绘制折线。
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
    private LineChart<String, Number> weightLine;

    @FXML
    private CategoryAxis xAxis;

    @FXML
    private NumberAxis yAxis;

    @FXML
    private Label chartAnnotation;

    private final BodyMetricService bodyMetricService = new BodyMetricService();

    private List<Button> tabs;

    // 当前正在查看的页签与日期范围，保存身体数据后按原范围刷新
    private Button currentTab;
    private LocalDate currentStart;
    private LocalDate currentEnd;

    @FXML
    private void initialize() {
        tabs = Arrays.asList(tabWeek, tabMonth, tabQuarter, tabCustom);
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

                bodyMetricService.saveMetric(UiSession.getUserId(), date, weight, bodyFat);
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

    // 查询指定日期范围内的体重记录并绘制折线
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

        List<BodyMetric> metricList = new ArrayList<>();
        try {
            metricList = bodyMetricService.getRange(
                    UiSession.getUserId(), startDate, endDate);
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

        chartAnnotation.setVisible(false);
        weightLine.getData().clear();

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
        xAxis.setCategories(FXCollections.observableArrayList(Arrays.asList(labels)));
        yAxis.setAutoRanging(false);
        yAxis.setLowerBound(lower);
        yAxis.setUpperBound(upper);
        yAxis.setTickUnit(tickUnit);

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName("体重（kg）");
        for (int i = 0; i < labels.length; i++) {
            series.getData().add(new XYChart.Data<>(labels[i], values[i]));
        }
        weightLine.getData().setAll(series);

        // 折线渲染完成后，把最后一个点的数值气泡定位到对应坐标上方
        int lastIndex = values.length - 1;
        placeAnnotation(values[lastIndex], lastIndex, values.length);
    }

    // 均匀抽取最多 maxCount 个点（保留首尾）
    private List<BodyMetric> sample(List<BodyMetric> list, int maxCount) {
        if (list.size() <= maxCount) {
            return list;
        }
        List<BodyMetric> result = new ArrayList<>();
        for (int i = 0; i < maxCount; i++) {
            int index = (int) Math.round(i * (list.size() - 1) / (double) (maxCount - 1));
            result.add(list.get(index));
        }
        return result;
    }

    private void placeAnnotation(double value, int index, int count) {
        Platform.runLater(() -> {
            Node plot = weightLine.lookup(".chart-plot-background");
            if (plot == null) {
                return;
            }
            chartAnnotation.setText(String.format("%.1f kg", value));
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
