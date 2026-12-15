package com.fitlife.controller;

import com.fitlife.entity.ExerciseRecord;
import com.fitlife.entity.ExerciseTemplate;
import com.fitlife.entity.FitnessGoal;
import com.fitlife.service.ExerciseMetService;
import com.fitlife.service.ExerciseService;
import com.fitlife.service.ExerciseTemplateService;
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

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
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
    private VBox recommendList;

    @FXML
    private Button tabRecords;

    @FXML
    private Button tabRecommend;

    @FXML
    private Label recordFooter;

    @FXML
    private BarChart<String, Number> weeklyBar;

    private final ExerciseService exerciseService = new ExerciseService();
    private final FitnessGoalService goalService = new FitnessGoalService();
    private final ExerciseMetService exerciseMetService = new ExerciseMetService();
    private final ExerciseTemplateService exerciseTemplateService = new ExerciseTemplateService();

    private LocalDate selectedDate = LocalDate.now();

    @FXML
    private void initialize() {
        updateDateButton();
        showRecords();
    }

    // 切换到「训练记录」页签
    @FXML
    private void showRecords() {
        setTabActive(tabRecords);
        recordList.setVisible(true);
        recordList.setManaged(true);
        recommendList.setVisible(false);
        recommendList.setManaged(false);
        recordFooter.setText("坚持运动，遇见更好的自己 🌿");
        refresh();
    }

    // 切换到「运动推荐」页签
    @FXML
    private void showRecommend() {
        setTabActive(tabRecommend);
        recordList.setVisible(false);
        recordList.setManaged(false);
        recommendList.setVisible(true);
        recommendList.setManaged(true);
        recordFooter.setText("点击「去记录」快速添加一次训练");
        fillRecommendations();
    }

    private void setTabActive(Button activeTab) {
        tabRecords.getStyleClass().remove("active");
        tabRecommend.getStyleClass().remove("active");
        if (!activeTab.getStyleClass().contains("active")) {
            activeTab.getStyleClass().add("active");
        }
    }

    // 运动推荐列表：内容来自 exercise_template 表，按用户目标方向过滤，消耗按 MET × 体重 × 时长实时计算
    private void fillRecommendations() {
        recommendList.getChildren().clear();

        List<ExerciseTemplate> templateList;
        BigDecimal weight = null;
        FitnessGoal goal = null;
        try {
            templateList = exerciseTemplateService.getAll();
            weight = exerciseService.getCurrentWeight(UiSession.getUserId());
            goal = goalService.getGoal(UiSession.getUserId());
        } catch (Exception e) {
            e.printStackTrace();
            Label error = new Label("读取运动推荐失败，请检查数据库连接！");
            error.getStyleClass().add("card-subtitle");
            recommendList.getChildren().add(error);
            return;
        }

        if (templateList == null || templateList.isEmpty()) {
            Label empty = new Label("暂无运动推荐，请先在 exercise_template 表中添加模板");
            empty.getStyleClass().add("card-subtitle");
            recommendList.getChildren().add(empty);
            return;
        }

        // 按目标方向（减脂 / 维持 / 增肌）过滤模板；未设置方向或没有匹配项时展示全部
        String goalType = goal == null || goal.getGoalType() == null
                ? null : goal.getGoalType().trim();
        List<ExerciseTemplate> filteredList = new ArrayList<>();
        if (goalType != null && !goalType.isEmpty()) {
            for (ExerciseTemplate template : templateList) {
                if (goalType.equals(template.getGoalMode())) {
                    filteredList.add(template);
                }
            }
        }
        if (filteredList.isEmpty()) {
            filteredList.addAll(templateList);
        }

        Label hint = new Label(goalType == null || goalType.isEmpty()
                ? "尚未设置目标方向，为你展示全部推荐"
                : "按目标方向「" + goalType + "」为你推荐");
        hint.getStyleClass().add("card-subtitle");
        hint.setPadding(new Insets(0, 4, 4, 4));
        recommendList.getChildren().add(hint);

        for (ExerciseTemplate template : filteredList) {
            HBox row = new HBox();
            row.getStyleClass().add("record-item");
            row.setAlignment(Pos.CENTER_LEFT);
            row.setSpacing(12);

            if (template.getImageName() != null && !template.getImageName().trim().isEmpty()) {
                ImageView imageView = new ImageView();
                imageView.setFitWidth(54);
                imageView.setFitHeight(54);
                UiUtil.setRounded(imageView, template.getImageName(), 12);
                row.getChildren().add(imageView);
            } else {
                Label icon = new Label("🔥");
                icon.getStyleClass().addAll("record-thumb", "record-thumb-green");
                row.getChildren().add(icon);
            }

            VBox texts = new VBox(4);
            texts.setAlignment(Pos.CENTER_LEFT);
            HBox.setHgrow(texts, Priority.ALWAYS);

            Label nameLabel = new Label(template.getName());
            nameLabel.getStyleClass().add("record-name");

            BigDecimal met = null;
            try {
                met = exerciseMetService.getMet(template.getName(), template.getCategory());
            } catch (Exception e) {
                e.printStackTrace();
            }
            BigDecimal calories = exerciseMetService.calculateCalories(
                    met, weight, template.getDuration());
            String calorieText = calories == null
                    ? "-- 千卡" : "约 " + Math.round(calories.doubleValue()) + " 千卡";
            String description = template.getDescription() == null
                    ? "" : " · " + template.getDescription();
            Label descLabel = new Label(template.getDuration() + " 分钟 · "
                    + calorieText + description);
            descLabel.getStyleClass().add("record-desc");

            texts.getChildren().addAll(nameLabel, descLabel);

            Button recordButton = new Button("去记录");
            recordButton.getStyleClass().add("btn-mini");
            recordButton.setFocusTraversable(false);
            recordButton.setOnAction(e -> openAddExerciseDialog(
                    template.getName(), template.getCategory(), template.getDuration()));

            row.getChildren().addAll(texts, recordButton);
            recommendList.getChildren().add(row);
        }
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

        // 统计卡（全部来自后端记录；没有设置目标时显示 --，不再用默认值兜底）
        BigDecimal dailyCalories = null;
        try {
            dailyCalories = exerciseService.getDailyCalories(userId, selectedDate);
        } catch (Exception e) {
            e.printStackTrace();
        }

        statDuration.setText(String.valueOf(dailyDuration));

        boolean hasExerciseGoal = goal != null && goal.getDailyExerciseMinutes() != null
                && goal.getDailyExerciseMinutes() > 0;
        statDurationGoal.setText(hasExerciseGoal
                ? "目标 " + goal.getDailyExerciseMinutes() + " 分钟" : "未设置目标");

        if (dailyDuration <= 0) {
            statCalories.setText("0");
        } else if (dailyCalories == null) {
            statCalories.setText("--");
        } else {
            statCalories.setText(String.valueOf(Math.round(dailyCalories.doubleValue())));
        }

        if (goal != null && goal.getWeeklyExerciseDays() != null) {
            int weekGoal = goal.getWeeklyExerciseDays();
            int completion = (int) Math.round(weeklyCount * 100.0 / weekGoal);
            completion = Math.max(0, Math.min(100, completion));
            statCompletion.setText(String.valueOf(completion));
        } else {
            statCompletion.setText("--");
        }

        fillRecords(records);
        fillChart(userId);
    }

    private void fillRecords(List<ExerciseRecord> records) {
        recordList.getChildren().clear();

        // 没有记录时给出空状态提示，不再用示例数据冒充
        if (records == null || records.isEmpty()) {
            Label empty = new Label("还没有运动记录，点击右上角「记录运动」开始打卡吧");
            empty.getStyleClass().add("card-subtitle");
            empty.setPadding(new Insets(18, 4, 0, 4));
            recordList.getChildren().add(empty);
            return;
        }

        // 全部记录都展示出来（按时间倒序由 DAO 返回），页面本身可滚动
        for (ExerciseRecord record : records) {
            String name = record.getExerciseName() == null ? "运动" : record.getExerciseName();
            String calorieText = record.getCalories() == null
                    ? "-- 千卡" : Math.round(record.getCalories().doubleValue()) + " 千卡";
            String desc = record.getDuration() + " 分钟 · " + calorieText;

            String imageFile = null;
            try {
                imageFile = exerciseTemplateService.resolveImage(
                        name, record.getExerciseType());
            } catch (Exception e) {
                e.printStackTrace();
            }

            recordList.getChildren().add(buildRow(name, desc,
                    dateLabel(record.getExerciseDate()),
                    imageFile, record));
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

        // 柱状图直接使用后端统计出的本周每天时长
        int[] data = minutes;

        int maxMinutes = 0;
        for (int m : minutes) {
            maxMinutes = Math.max(maxMinutes, m);
        }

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

    private HBox buildRow(String name, String desc, String time, String imageFile,
                          ExerciseRecord record) {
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

        // 行尾操作按钮：编辑 / 删除
        Button editButton = new Button("编辑");
        editButton.getStyleClass().add("record-action");
        editButton.setFocusTraversable(false);
        editButton.setOnAction(e -> editRecord(record));

        Button deleteButton = new Button("删除");
        deleteButton.getStyleClass().addAll("record-action", "record-action-danger");
        deleteButton.setFocusTraversable(false);
        deleteButton.setOnAction(e -> confirmDeleteRecord(record.getId()));

        HBox actions = new HBox(4, editButton, deleteButton);
        actions.setAlignment(Pos.CENTER_RIGHT);

        row.getChildren().addAll(texts, timeLabel, actions);
        return row;
    }

    // 修改运动记录：可调整名称、类型、时长、日期与备注，保存时按 MET 重新计算消耗
    private void editRecord(ExerciseRecord record) {
        if (record == null) {
            return;
        }
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("修改运动记录");
        dialog.setHeaderText("修改运动记录（保存后会按 MET 重新计算消耗）");
        UiUtil.styleDialog(dialog);

        TextField nameField = new TextField(
                record.getExerciseName() == null ? "" : record.getExerciseName());
        nameField.setPromptText("例如：慢跑");

        ComboBox<String> typeBox = new ComboBox<>(
                FXCollections.observableArrayList("有氧", "力量", "瑜伽", "球类", "其他"));
        String currentType = record.getExerciseType() == null ? "有氧" : record.getExerciseType().trim();
        if (!typeBox.getItems().contains(currentType)) {
            typeBox.getItems().add(currentType);
        }
        typeBox.setValue(currentType);
        typeBox.setMaxWidth(Double.MAX_VALUE);

        TextField durationField = new TextField(String.valueOf(record.getDuration()));
        durationField.setPromptText("分钟");

        DatePicker datePicker = new DatePicker(
                record.getExerciseDate() == null ? selectedDate : record.getExerciseDate());
        UiUtil.limitToToday(datePicker);

        TextField remarkField = new TextField(
                record.getRemark() == null ? "" : record.getRemark());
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
                LocalDate date = datePicker.getValue() == null
                        ? record.getExerciseDate() : datePicker.getValue();
                exerciseService.update(
                        record.getId(),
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

    // 删除一条运动记录（带确认）
    private void confirmDeleteRecord(Long recordId) {
        if (recordId == null) {
            return;
        }
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("删除运动记录");
        confirm.setHeaderText(null);
        confirm.setContentText("确定删除这条运动记录吗？");
        UiUtil.styleDialog(confirm);
        ButtonType deleteType = new ButtonType("删除", ButtonBar.ButtonData.OK_DONE);
        confirm.getButtonTypes().setAll(
                deleteType, new ButtonType("取消", ButtonBar.ButtonData.CANCEL_CLOSE));
        if (confirm.showAndWait().orElse(null) != deleteType) {
            return;
        }
        try {
            exerciseService.delete(recordId, UiSession.getUserId());
            refresh();
        } catch (Exception e) {
            showAlert("删除失败，请检查数据库连接！");
            e.printStackTrace();
        }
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
        openAddExerciseDialog(null, null, null);
    }

    // 打开「记录运动」对话框，可带入推荐项目的名称 / 类型 / 时长
    private void openAddExerciseDialog(String prefillName, String prefillType, Integer prefillDuration) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("记录运动");
        dialog.setHeaderText("填写本次运动信息");
        UiUtil.styleDialog(dialog);

        TextField nameField = new TextField();
        nameField.setPromptText("例如：慢跑");
        if (prefillName != null) {
            nameField.setText(prefillName);
        }

        ComboBox<String> typeBox = new ComboBox<>(
                FXCollections.observableArrayList("有氧", "力量", "瑜伽", "球类", "其他"));
        typeBox.setValue(prefillType == null ? "有氧" : prefillType);
        typeBox.setMaxWidth(Double.MAX_VALUE);

        TextField durationField = new TextField(prefillDuration == null
                ? "30" : String.valueOf(prefillDuration));
        durationField.setPromptText("分钟");

        DatePicker datePicker = new DatePicker(selectedDate);
        UiUtil.limitToToday(datePicker);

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
                // 保存后回到训练记录页签查看新记录
                showRecords();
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
