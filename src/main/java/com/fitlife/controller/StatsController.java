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
import javafx.scene.control.Button;
import javafx.scene.control.Label;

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

    @FXML
    private void initialize() {
        tabs = Arrays.asList(tabWeek, tabMonth, tabQuarter, tabCustom);
        showWeek();
    }

    @FXML
    private void showWeek() {
        loadRange(tabWeek, 7);
    }

    @FXML
    private void showMonth() {
        loadRange(tabMonth, 30);
    }

    @FXML
    private void showQuarter() {
        loadRange(tabQuarter, 90);
    }

    @FXML
    private void showCustom() {
        loadRange(tabCustom, 14);
    }

    // 查询最近 days 天的体重记录并绘制折线
    private void loadRange(Button activeTab, int days) {
        for (Button tab : tabs) {
            tab.getStyleClass().remove("active");
        }
        if (!activeTab.getStyleClass().contains("active")) {
            activeTab.getStyleClass().add("active");
        }

        LocalDate today = LocalDate.now();
        List<BodyMetric> metricList = new ArrayList<>();
        try {
            metricList = bodyMetricService.getRange(
                    UiSession.getUserId(), today.minusDays(days - 1L), today);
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
