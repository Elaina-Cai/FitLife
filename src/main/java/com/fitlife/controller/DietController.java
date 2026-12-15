package com.fitlife.controller;

import com.fitlife.service.FoodService;
import com.fitlife.entity.DailyNutritionSummary;
import com.fitlife.entity.DietRecord;
import com.fitlife.entity.FitnessGoal;
import com.fitlife.entity.Food;
import com.fitlife.service.DietService;
import com.fitlife.service.ExerciseService;
import com.fitlife.service.FitnessGoalService;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.chart.PieChart;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 饮食管理页控制器：读取当日饮食记录与营养汇总，支持添加记录和切换日期。
 */
public class DietController {

    @FXML
    private Button dateButton;

    @FXML
    private Label statCalories;

    @FXML
    private Label statCaloriesGoal;

    @FXML
    private Label statNetCalories;

    @FXML
    private Label statCompletion;

    @FXML
    private PieChart completionPie;

    @FXML
    private PieChart dietPie;

    @FXML
    private Label nutritionCenterValue;

    @FXML
    private Label carbPct;

    @FXML
    private Label proteinPct;

    @FXML
    private Label fatPct;

    @FXML
    private VBox recordList;

    private final DietService dietService = new DietService();
    private final FitnessGoalService goalService = new FitnessGoalService();
    private final ExerciseService exerciseService = new ExerciseService();
    private final FoodService foodService = new FoodService();

    private LocalDate selectedDate = LocalDate.now();

    @FXML
    private void initialize() {
        completionPie.getStyleClass().add("progress-donut");
        // 小进度环固定尺寸，避免 PieChart 默认最小尺寸把卡片撑破
        completionPie.setMinSize(0, 0);
        completionPie.setPrefSize(48, 48);
        completionPie.setMaxSize(48, 48);
        updateDateButton();
        refresh();
    }

    private void updateDateButton() {
        dateButton.setText(selectedDate.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
                + "  ▾");
    }

    private void refresh() {
        long userId = UiSession.getUserId();

        BigDecimal calories = BigDecimal.ZERO;
        DailyNutritionSummary summary = null;
        FitnessGoal goal = null;
        List<DietRecord> records = Collections.emptyList();

        try {
            calories = dietService.getDailyCalories(userId, selectedDate);
            summary = dietService.getDailySummary(userId, selectedDate);
            goal = goalService.getGoal(userId);
            records = dietService.getByDate(userId, selectedDate);
        } catch (Exception e) {
            e.printStackTrace();
        }

        // 统计卡：摄入量来自后端记录；目标与完成度只在设置了 fitness_goal 后显示，否则显示 --
        int caloriesShown = calories == null ? 0 : (int) Math.round(calories.doubleValue());
        statCalories.setText(String.valueOf(caloriesShown));
        nutritionCenterValue.setText(String.valueOf(caloriesShown));

        // 净摄入 = 当日摄入 - 当日运动消耗（来自 exercise_record 的消耗快照汇总）
        int exerciseMinutes = 0;
        BigDecimal exerciseCalories = null;
        try {
            exerciseMinutes = exerciseService.getDailyDuration(userId, selectedDate);
            exerciseCalories = exerciseService.getDailyCalories(userId, selectedDate);
        } catch (Exception e) {
            e.printStackTrace();
        }
        if (exerciseMinutes <= 0) {
            statNetCalories.setText("净摄入 " + caloriesShown + " 千卡");
        } else if (exerciseCalories == null) {
            statNetCalories.setText("净摄入 -- 千卡");
        } else {
            double net = (calories == null ? 0 : calories.doubleValue())
                    - exerciseCalories.doubleValue();
            statNetCalories.setText("净摄入 " + Math.round(net) + " 千卡（运动 -"
                    + Math.round(exerciseCalories.doubleValue()) + "）");
        }

        boolean hasCaloriesGoal = goal != null && goal.getDailyCaloriesGoal() != null
                && goal.getDailyCaloriesGoal().compareTo(BigDecimal.ZERO) > 0;
        if (hasCaloriesGoal) {
            int caloriesGoalShown = (int) Math.round(goal.getDailyCaloriesGoal().doubleValue());
            int completion = caloriesGoalShown <= 0
                    ? 0 : (int) Math.round(caloriesShown * 100.0 / caloriesGoalShown);
            completion = Math.max(0, Math.min(100, completion));

            statCaloriesGoal.setText(String.valueOf(caloriesGoalShown));
            statCompletion.setText(String.valueOf(completion));
            completionPie.setData(FXCollections.observableArrayList(
                    new PieChart.Data("已完成", Math.max(0, completion)),
                    new PieChart.Data("剩余", Math.max(0, 100 - completion))
            ));
            UiUtil.applyPieColors(completionPie, "#35A56B", "#E8F2EB");
        } else {
            statCaloriesGoal.setText("--");
            statCompletion.setText("--");
            completionPie.setData(FXCollections.observableArrayList());
        }

        // 营养比例（按供能比换算，没有饮食记录时全为 0）
        int carb = 0;
        int protein = 0;
        int fat = 0;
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

        dietPie.setData(FXCollections.observableArrayList(
                new PieChart.Data("碳水", carb),
                new PieChart.Data("蛋白质", protein),
                new PieChart.Data("脂肪", fat)
        ));
        UiUtil.applyPieColors(dietPie, "#46B98C", "#8E84D8", "#F2A65A");

        fillRecords(records);
    }

    private void fillRecords(List<DietRecord> records) {
        recordList.getChildren().clear();

        // 没有记录时给出空状态提示，不再用示例数据冒充
        if (records == null || records.isEmpty()) {
            Label empty = new Label("这一天还没有饮食记录，点击下方「添加饮食」开始记录吧");
            empty.getStyleClass().add("card-subtitle");
            empty.setPadding(new Insets(18, 4, 0, 4));
            recordList.getChildren().add(empty);
            return;
        }

        // 按早餐 / 午餐 / 晚餐 / 加餐分组显示，每组显示小计热量与条数
        String[] mealOrder = {"早餐", "午餐", "晚餐", "加餐"};
        List<DietRecord> remaining = new ArrayList<>(records);
        for (String meal : mealOrder) {
            List<DietRecord> group = new ArrayList<>();
            for (DietRecord record : remaining) {
                if (meal.equals(mealTypeOf(record))) {
                    group.add(record);
                }
            }
            if (group.isEmpty()) {
                continue;
            }
            remaining.removeAll(group);
            appendMealGroup(meal, group);
        }
        if (!remaining.isEmpty()) {
            appendMealGroup("其他", remaining);
        }
    }

    // 追加一个餐次分组：标题 + 小计 + 该组每条饮食记录
    private void appendMealGroup(String mealName, List<DietRecord> group) {
        double subtotal = 0;
        for (DietRecord record : group) {
            if (record.getCalories() != null) {
                subtotal += record.getCalories().doubleValue();
            }
        }

        HBox header = new HBox();
        header.getStyleClass().add("diet-meal-header");
        header.setAlignment(Pos.CENTER_LEFT);
        Label title = new Label(mealName);
        title.getStyleClass().add("diet-meal-title");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label sum = new Label("共 " + Math.round(subtotal) + " 千卡 · " + group.size() + " 项");
        sum.getStyleClass().add("diet-meal-sum");
        header.getChildren().addAll(title, spacer, sum);
        recordList.getChildren().add(header);

        for (DietRecord record : group) {
            Food food = null;
            try {
                food = foodService.findById(record.getFoodId());
            } catch (Exception e) {
                e.printStackTrace();
            }

            String foodName = food == null ? "食物" : food.getFoodName();
            String imageFile = food == null ? null : food.getImageName();

            String desc = Math.round(record.getCalories().doubleValue()) + " 千卡 · 碳水 "
                    + strip(record.getCarbohydrate()) + "g · 蛋白质 "
                    + strip(record.getProtein()) + "g";

            recordList.getChildren().add(buildRow(foodName, desc,
                    timeText(record.getRecordTime()), imageFile, record, food));
        }
    }

    // 餐次名称：空值或未知餐次归为「其他」
    private String mealTypeOf(DietRecord record) {
        if (record.getMealType() == null || record.getMealType().trim().isEmpty()) {
            return "其他";
        }
        String meal = record.getMealType().trim();
        if ("早餐".equals(meal) || "午餐".equals(meal) || "晚餐".equals(meal) || "加餐".equals(meal)) {
            return meal;
        }
        return "其他";
    }

    private HBox buildRow(
            String name,
            String desc,
            String time,
            String imageFile,
            DietRecord record,
            Food food
    ) {
        HBox row = new HBox();
        row.getStyleClass().add("record-item");
        row.setAlignment(Pos.CENTER_LEFT);
        row.setSpacing(12);

        // 支持内置食物图片与自定义食物图片，加载失败时显示占位图标
        Image foodImage = UiUtil.loadFoodImage(imageFile);
        if (foodImage != null) {
            ImageView imageView = new ImageView();
            imageView.setFitWidth(52);
            imageView.setFitHeight(52);
            UiUtil.setRounded(imageView, foodImage, 12);
            row.getChildren().add(imageView);
        } else {
            Label icon = new Label("🍽");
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
        editButton.setOnAction(e -> editRecord(record, food));

        Button deleteButton = new Button("删除");
        deleteButton.getStyleClass().addAll("record-action", "record-action-danger");
        deleteButton.setFocusTraversable(false);
        deleteButton.setOnAction(e -> confirmDeleteRecord(record.getId()));

        HBox actions = new HBox(4, editButton, deleteButton);
        actions.setAlignment(Pos.CENTER_RIGHT);

        row.getChildren().addAll(texts, timeLabel, actions);
        return row;
    }

    // 修改饮食记录：可调整食物、餐次、重量、日期与时间，保存时按最新重量重新计算营养
    private void editRecord(DietRecord record, Food currentFood) {
        List<Food> foods;
        try {
            foods = foodService.findVisible(UiSession.getUserId());
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("读取食物列表失败，请检查服务器连接！");
            return;
        }
        if (currentFood != null && foods.stream().noneMatch(f -> f.getId().equals(currentFood.getId()))) {
            foods.add(currentFood);
        }

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("修改饮食记录");
        dialog.setHeaderText("修改饮食记录（保存后会按新重量重新计算营养）");
        UiUtil.styleDialog(dialog);

        ComboBox<Food> foodBox = new ComboBox<>(FXCollections.observableArrayList(foods));
        foodBox.setMaxWidth(Double.MAX_VALUE);
        foodBox.setConverter(new StringConverter<Food>() {
            @Override
            public String toString(Food food) {
                if (food == null) {
                    return "";
                }
                return food.getUserId() == null
                        ? food.getFoodName() : food.getFoodName() + "（自定义）";
            }

            @Override
            public Food fromString(String text) {
                return null;
            }
        });
        Food selectedFood = currentFood;
        if (selectedFood == null) {
            for (Food item : foods) {
                if (item.getId().equals(record.getFoodId())) {
                    selectedFood = item;
                }
            }
        }
        foodBox.setValue(selectedFood);

        ComboBox<String> mealBox = new ComboBox<>(
                FXCollections.observableArrayList("早餐", "午餐", "晚餐", "加餐"));
        String currentMeal = record.getMealType() == null ? "早餐" : record.getMealType().trim();
        mealBox.setValue(mealBox.getItems().contains(currentMeal) ? currentMeal : "早餐");
        mealBox.setMaxWidth(Double.MAX_VALUE);

        TextField weightField = new TextField(record.getFoodWeight() == null
                ? "100" : strip(record.getFoodWeight()));
        weightField.setPromptText("克");

        DatePicker datePicker = new DatePicker(
                record.getRecordDate() == null ? selectedDate : record.getRecordDate());
        UiUtil.limitToToday(datePicker);

        TextField timeField = new TextField(record.getRecordTime() == null
                ? LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
                : record.getRecordTime().format(DateTimeFormatter.ofPattern("HH:mm")));
        timeField.setPromptText("HH:mm");

        GridPane grid = new GridPane();
        grid.getStyleClass().add("form-grid");
        grid.setHgap(12);
        grid.setVgap(10);
        grid.addRow(0, new Label("食物"), foodBox);
        grid.addRow(1, new Label("餐次"), mealBox);
        grid.addRow(2, new Label("重量（克）"), weightField);
        grid.addRow(3, new Label("日期"), datePicker);
        grid.addRow(4, new Label("时间（HH:mm）"), timeField);

        dialog.getDialogPane().setContent(grid);
        ButtonType okType = new ButtonType("保存", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(
                okType, new ButtonType("取消", ButtonBar.ButtonData.CANCEL_CLOSE));

        dialog.showAndWait().ifPresent(result -> {
            if (result != okType) {
                return;
            }
            Food food = foodBox.getValue();
            if (food == null) {
                showAlert("请选择食物！");
                return;
            }
            if (datePicker.getValue() == null) {
                showAlert("请选择日期！");
                return;
            }
            try {
                BigDecimal weight = new BigDecimal(weightField.getText().trim());
                LocalTime recordTime;
                try {
                    recordTime = LocalTime.parse(timeField.getText().trim(),
                            DateTimeFormatter.ofPattern("H:mm"));
                } catch (DateTimeParseException e) {
                    showAlert("时间格式请使用 HH:mm，例如 12:30！");
                    return;
                }
                dietService.update(
                        record.getId(),
                        UiSession.getUserId(),
                        food.getId(),
                        mealBox.getValue(),
                        weight,
                        datePicker.getValue(),
                        recordTime
                );
                refresh();
            } catch (NumberFormatException e) {
                showAlert("重量请输入数字！");
            } catch (IllegalArgumentException e) {
                showAlert(e.getMessage());
            } catch (Exception e) {
                showAlert("保存失败，请检查服务器连接！");
                e.printStackTrace();
            }
        });
    }

    // 删除一条饮食记录（带确认）
    private void confirmDeleteRecord(Long recordId) {
        if (recordId == null) {
            return;
        }
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("删除饮食记录");
        confirm.setHeaderText(null);
        confirm.setContentText("确定删除这条饮食记录吗？");
        UiUtil.styleDialog(confirm);
        ButtonType deleteType = new ButtonType("删除", ButtonBar.ButtonData.OK_DONE);
        confirm.getButtonTypes().setAll(
                deleteType, new ButtonType("取消", ButtonBar.ButtonData.CANCEL_CLOSE));
        if (confirm.showAndWait().orElse(null) != deleteType) {
            return;
        }
        try {
            dietService.delete(recordId, UiSession.getUserId());
            refresh();
        } catch (Exception e) {
            showAlert("删除失败，请检查服务器连接！");
            e.printStackTrace();
        }
    }

    private String strip(BigDecimal value) {
        if (value == null) {
            return "0";
        }
        return value.stripTrailingZeros().toPlainString();
    }

    // 记录时间直接来自 diet_record.record_time，没有记录时间时显示 --
    private String timeText(LocalTime recordTime) {
        if (recordTime == null) {
            return "--";
        }
        return recordTime.format(DateTimeFormatter.ofPattern("HH:mm"));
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
    private void addDiet() {
        List<Food> foods;
        try {
            // 按账号隔离：只列出系统内置食物与当前用户自己添加的自定义食物
            foods = foodService.findVisible(UiSession.getUserId());
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("读取食物列表失败，请检查服务器连接！");
            return;
        }

        if (foods.isEmpty()) {
            showAlert("没有可选的食物，请先在食物管理中添加食物！");
            return;
        }

        // 最近吃过的食物排在前面，方便快速选择
        List<Long> recentFoodIds = Collections.emptyList();
        try {
            recentFoodIds = dietService.getRecentFoodIds(UiSession.getUserId(), 10);
        } catch (Exception e) {
            e.printStackTrace();
        }
        List<Food> orderedFoods = new ArrayList<>();
        for (Long foodId : recentFoodIds) {
            for (Food food : foods) {
                if (food.getId().equals(foodId) && !orderedFoods.contains(food)) {
                    orderedFoods.add(food);
                }
            }
        }
        for (Food food : foods) {
            if (!orderedFoods.contains(food)) {
                orderedFoods.add(food);
            }
        }

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("添加饮食记录");
        dialog.setHeaderText("选择食物并填写食用重量（最近吃过的食物排在前面）");
        UiUtil.styleDialog(dialog);

        ComboBox<Food> foodBox = new ComboBox<>(FXCollections.observableArrayList(orderedFoods));
        foodBox.setPromptText("请选择食物");
        foodBox.setMaxWidth(Double.MAX_VALUE);
        foodBox.setConverter(new StringConverter<Food>() {
            @Override
            public String toString(Food food) {
                if (food == null) {
                    return "";
                }
                return food.getUserId() == null
                        ? food.getFoodName() : food.getFoodName() + "（自定义）";
            }

            @Override
            public Food fromString(String text) {
                return null;
            }
        });

        ComboBox<String> mealBox = new ComboBox<>(
                FXCollections.observableArrayList("早餐", "午餐", "晚餐", "加餐"));
        mealBox.setValue("早餐");
        mealBox.setMaxWidth(Double.MAX_VALUE);

        TextField weightField = new TextField("100");
        weightField.setPromptText("克");

        TextField timeField = new TextField(
                LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")));
        timeField.setPromptText("HH:mm");

        GridPane grid = new GridPane();
        grid.getStyleClass().add("form-grid");
        grid.setHgap(12);
        grid.setVgap(10);
        grid.addRow(0, new Label("食物"), foodBox);
        grid.addRow(1, new Label("餐次"), mealBox);
        grid.addRow(2, new Label("重量（克）"), weightField);
        grid.addRow(3, new Label("时间（HH:mm）"), timeField);

        dialog.getDialogPane().setContent(grid);
        ButtonType okType = new ButtonType("保存", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(
                okType, new ButtonType("取消", ButtonBar.ButtonData.CANCEL_CLOSE));

        dialog.showAndWait().ifPresent(result -> {
            if (result != okType) {
                return;
            }

            Food food = foodBox.getValue();
            if (food == null) {
                showAlert("请选择食物！");
                return;
            }

            try {
                BigDecimal weight = new BigDecimal(weightField.getText().trim());
                LocalTime recordTime;
                try {
                    recordTime = LocalTime.parse(timeField.getText().trim(),
                            DateTimeFormatter.ofPattern("H:mm"));
                } catch (DateTimeParseException e) {
                    showAlert("时间格式请使用 HH:mm，例如 12:30！");
                    return;
                }
                dietService.addDietRecord(
                        UiSession.getUserId(),
                        food.getId(),
                        mealBox.getValue(),
                        weight,
                        selectedDate,
                        recordTime
                );
                refresh();
            } catch (NumberFormatException e) {
                showAlert("重量请输入数字！");
            } catch (IllegalArgumentException e) {
                showAlert(e.getMessage());
            } catch (Exception e) {
                showAlert("添加失败，请检查服务器连接！");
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
