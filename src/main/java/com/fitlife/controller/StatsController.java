package com.fitlife.controller;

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

import java.util.Arrays;
import java.util.List;

/**
 * 数据统计页控制器：切换时间范围并刷新体重折线。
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

    private List<Button> tabs;

    @FXML
    private void initialize() {
        tabs = Arrays.asList(tabWeek, tabMonth, tabQuarter, tabCustom);
        showWeek();
    }

    @FXML
    private void showWeek() {
        switchTab(tabWeek,
                new String[]{"4/20", "4/21", "4/22", "4/23", "4/24", "4/25", "4/26"},
                new double[]{53.8, 53.4, 53.1, 52.9, 52.8, 52.6, 52.5},
                50, 54);
    }

    @FXML
    private void showMonth() {
        switchTab(tabMonth,
                new String[]{"3/30", "4/4", "4/9", "4/14", "4/19", "4/23", "4/26"},
                new double[]{55.2, 54.8, 54.3, 53.9, 53.5, 53.0, 52.5},
                50, 56);
    }

    @FXML
    private void showQuarter() {
        switchTab(tabQuarter,
                new String[]{"1/15", "2/4", "2/25", "3/18", "4/4", "4/16", "4/26"},
                new double[]{58.5, 57.6, 56.4, 55.2, 54.3, 53.5, 52.5},
                50, 60);
    }

    @FXML
    private void showCustom() {
        switchTab(tabCustom,
                new String[]{"4/20", "4/21", "4/22", "4/23", "4/24", "4/25", "4/26"},
                new double[]{53.2, 53.0, 52.9, 52.8, 52.7, 52.6, 52.5},
                50, 54);
    }

    private void switchTab(Button activeTab, String[] labels, double[] values,
                           double yLower, double yUpper) {
        for (Button tab : tabs) {
            tab.getStyleClass().remove("active");
        }
        if (!activeTab.getStyleClass().contains("active")) {
            activeTab.getStyleClass().add("active");
        }

        xAxis.setCategories(FXCollections.observableArrayList(Arrays.asList(labels)));
        yAxis.setAutoRanging(false);
        yAxis.setLowerBound(yLower);
        yAxis.setUpperBound(yUpper);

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
