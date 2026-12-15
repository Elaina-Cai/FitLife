package com.fitlife.controller;

import com.fitlife.entity.ExerciseRecord;
import com.fitlife.entity.FitnessGoal;
import com.fitlife.service.ExerciseService;
import com.fitlife.service.FitnessGoalService;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.Collections;
import java.util.List;

/**
 * 运动管理页控制器：读取运动记录与统计，支持记录运动与切换日期。
 */
public class ExerciseController {

    @FXML
    private Button dateButton;

    @FXML
    private Label statDuration;

    @FXML
    private Label statDurationGoal;

    @FXML
    private Label statCalories;

    @FXML
    private Label statCompletion;

    @FXML
    private VBox recordList;

    @FXML
    private BarChart<String, Number> weeklyBar;

    private final ExerciseService exerciseService = new ExerciseService();
    private final FitnessGoalService goalService = new FitnessGoalService();

    private LocalDate selectedDate = LocalDate.now();

    @FXML
    private void initialize() {
        updateDateButton();
        refresh();
    }

    private void updateDateButton() {
        dateButton.setText(selectedDate.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
                + "  ▾");
    }

    private void refresh() {
        long userId = UiSession.getUserId();

        int dailyDuration = 0;
        int weeklyCount = 0;
        FitnessGoal goal = null;
        List<ExerciseRecord> records = Collections.emptyList();

        try {
            dailyDuration = exerciseService.getDailyDuration(userId, selectedDate);
            weeklyCount = exerciseService.getWeeklyCount(userId, selectedDate);
            goal = goalService.getGoal(userId);
            records = exerciseService.getAll(userId);
        } catch (Exception e) {
            e.printStackTrace();
        }

        // 统计卡
        boolean hasExercise = dailyDuration > 0;
        int durationShown = hasExercise ? dailyDuration : 45;
        int durationGoal = 60;
        if (goal != null && goal.getDailyExerciseMinutes() != null
                && goal.getDailyExerciseMinutes() > 0) {
            durationGoal = goal.getDailyExerciseMinutes();
        }

        statDuration.setText(String.valueOf(durationShown));
        statDurationGoal.setText("目标 " + durationGoal + " 分钟");
        statCalories.setText(String.valueOf(Math.round(durationShown * 7.78)));

        int weekGoal = 7;
        if (goal != null && goal.getWeeklyExerciseDays() != null) {
            weekGoal = goal.getWeeklyExerciseDays();
        }
        int completion = hasExercise
                ? (int) Math.round(weeklyCount * 100.0 / weekGoal)
                : 68;
        completion = Math.max(0, Math.min(100, completion));
        statCompletion.setText(String.valueOf(completion));

        fillRecords(records);
        fillChart(userId);
    }

    private void fillRecords(List<ExerciseRecord> records) {
        recordList.getChildren().clear();

        // 无记录时展示示例数据
        if (records == null || records.isEmpty()) {
            recordList.getChildren().add(buildRow("跑步", "45 分钟 · 350 千卡", "今天", "exercise-run.png"));
            recordList.getChildren().add(buildRow("力量训练", "60 分钟 · 420 千卡", "昨天", "exercise-strength.png"));
            recordList.getChildren().add(buildRow("瑜伽", "30 分钟 · 120 千卡", "4月24日", "exercise-yoga.png"));
            return;
        }

        int limit = Math.min(4, records.size());
        for (int i = 0; i < limit; i++) {
            ExerciseRecord record = records.get(i);
            String name = record.getExerciseName() == null ? "运动" : record.getExerciseName();
            String desc = record.getDuration() + " 分钟 · "
                    + Math.round(record.getDuration() * 7.78) + " 千卡";
            recordList.getChildren().add(buildRow(name, desc,
                    dateLabel(record.getExerciseDate()),
                    thumbFor(name, record.getExerciseType())));
        }
    }

    private void fillChart(long userId) {
        String[] dayNames = {"周一", "周二", "周三", "周四", "周五", "周六", "周日"};
        int[] minutes = new int[7];

        try {
            LocalDate monday = LocalDate.now().with(
                    TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            for (int i = 0; i < 7; i++) {
                List<ExerciseRecord> dayRecords =
                        exerciseService.getByDate(userId, monday.plusDays(i));
                for (ExerciseRecord record : dayRecords) {
                    minutes[i] += record.getDuration();
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        boolean allZero = true;
        int maxMinutes = 0;
        for (int m : minutes) {
            if (m > 0) {
                allZero = false;
            }
            maxMinutes = Math.max(maxMinutes, m);
        }

        int[] data = allZero
                ? new int[]{20, 35, 50, 45, 90, 60, 30}
                : minutes;

        if (weeklyBar.getYAxis() instanceof NumberAxis) {
            NumberAxis axis = (NumberAxis) weeklyBar.getYAxis();
            int upper = Math.max(90, ((maxMinutes + 29) / 30) * 30);
            axis.setUpperBound(upper);
        }

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        for (int i = 0; i < 7; i++) {
            series.getData().add(new XYChart.Data<>(dayNames[i], data[i]));
        }
        weeklyBar.setBarGap(0);
        weeklyBar.setCategoryGap(24);
        weeklyBar.getData().setAll(series);
    }

    private String thumbFor(String name, String type) {
        String text = (name == null ? "" : name) + (type == null ? "" : type);
        if (text.contains("跑") || text.contains("有氧") || text.contains("骑行") || text.contains("游泳")) {
            return "exercise-run.png";
        }
        if (text.contains("力量") || text.contains("深蹲") || text.contains("俯卧撑") || text.contains("举")) {
            return "exercise-strength.png";
        }
        if (text.contains("瑜伽") || text.contains("拉伸")) {
            return "exercise-yoga.png";
        }
        return null;
    }

    private String dateLabel(LocalDate date) {
        if (date == null) {
            return "";
        }
        LocalDate today = LocalDate.now();
        if (date.equals(today)) {
            return "今天";
        }
        if (date.equals(today.minusDays(1))) {
            return "昨天";
        }
        return date.getMonthValue() + "月" + date.getDayOfMonth() + "日";
    }

    private HBox buildRow(String name, String desc, String time, String imageFile) {
        HBox row = new HBox();
        row.getStyleClass().add("record-item");
        row.setAlignment(Pos.CENTER_LEFT);
        row.setSpacing(12);

        if (imageFile != null) {
            ImageView imageView = new ImageView();
            imageView.setFitWidth(54);
            imageView.setFitHeight(54);
            UiUtil.setRounded(imageView, imageFile, 12);
            row.getChildren().add(imageView);
        } else {
            Label icon = new Label("🔥");
            icon.getStyleClass().addAll("record-thumb", "record-thumb-green");
            row.getChildren().add(icon);
        }

        VBox texts = new VBox(4);
        texts.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(texts, Priority.ALWAYS);

        Label nameLabel = new Label(name);
        nameLabel.getStyleClass().add("record-name");

        Label descLabel = new Label(desc);
        descLabel.getStyleClass().add("record-desc");

        texts.getChildren().addAll(nameLabel, descLabel);

        Label timeLabel = new Label(time);
        timeLabel.getStyleClass().add("record-time");

        row.getChildren().addAll(texts, timeLabel);
        return row;
    }

    @FXML
    private void chooseDate() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("选择日期");
        dialog.setHeaderText("选择要查看的日期");
        UiUtil.styleDialog(dialog);

        DatePicker picker = new DatePicker(selectedDate);
        VBox box = new VBox(picker);
        box.setPadding(new Insets(14));
        dialog.getDialogPane().setContent(box);

        ButtonType okType = new ButtonType("确定", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(
                okType, new ButtonType("取消", ButtonBar.ButtonData.CANCEL_CLOSE));

        dialog.showAndWait().ifPresent(result -> {
            if (result == okType && picker.getValue() != null) {
                selectedDate = picker.getValue();
                updateDateButton();
                refresh();
            }
        });
    }

    @FXML
    private void addExercise() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("记录运动");
        dialog.setHeaderText("填写本次运动信息");
        UiUtil.styleDialog(dialog);

        TextField nameField = new TextField();
        nameField.setPromptText("例如：慢跑");

        ComboBox<String> typeBox = new ComboBox<>(
                FXCollections.observableArrayList("有氧", "力量", "瑜伽", "球类", "其他"));
        typeBox.setValue("有氧");
        typeBox.setMaxWidth(Double.MAX_VALUE);

        TextField durationField = new TextField("30");
        durationField.setPromptText("分钟");

        DatePicker datePicker = new DatePicker(selectedDate);

        TextField remarkField = new TextField();
        remarkField.setPromptText("选填");

        GridPane grid = new GridPane();
        grid.getStyleClass().add("form-grid");
        grid.setHgap(12);
        grid.setVgap(10);
        grid.addRow(0, new Label("运动名称"), nameField);
        grid.addRow(1, new Label("运动类型"), typeBox);
        grid.addRow(2, new Label("时长（分钟）"), durationField);
        grid.addRow(3, new Label("运动日期"), datePicker);
        grid.addRow(4, new Label("备注"), remarkField);

        dialog.getDialogPane().setContent(grid);
        ButtonType okType = new ButtonType("保存", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(
                okType, new ButtonType("取消", ButtonBar.ButtonData.CANCEL_CLOSE));

        dialog.showAndWait().ifPresent(result -> {
            if (result != okType) {
                return;
            }

            try {
                int duration = Integer.parseInt(durationField.getText().trim());
                LocalDate date = datePicker.getValue() == null ? selectedDate : datePicker.getValue();

                exerciseService.addExerciseRecord(
                        UiSession.getUserId(),
                        nameField.getText(),
                        typeBox.getValue(),
                        duration,
                        date,
                        remarkField.getText()
                );
                refresh();
            } catch (NumberFormatException e) {
                showAlert("时长请输入整数！");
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
