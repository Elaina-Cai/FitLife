package com.fitlife.controller;

import com.fitlife.dao.FoodDAO;
import com.fitlife.entity.Food;
import com.fitlife.service.DietService;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 食物管理页控制器：从数据库读取食物并生成卡片，支持搜索与添加食物。
 */
public class FoodController {

    private static final List<String> PREFERRED_ORDER = Arrays.asList(
            "鸡胸肉", "鸡蛋", "西兰花", "苹果", "香蕉", "燕麦片", "牛奶", "三文鱼");

    @FXML
    private TextField searchField;

    @FXML
    private GridPane foodGrid;

    private final FoodDAO foodDAO = new FoodDAO();
    private final DietService dietService = new DietService();

    private List<Food> allFoods = new ArrayList<>();

    @FXML
    private void initialize() {
        loadFoods();
        searchField.textProperty().addListener(
                (observable, oldValue, newValue) -> render(newValue));

        // 如果是从首页搜索跳转过来的，自动带上关键字过滤
        String keyword = MainController.consumePendingFoodKeyword();
        if (keyword != null && !keyword.trim().isEmpty()) {
            searchField.setText(keyword.trim());
        }
    }

    private void loadFoods() {
        try {
            allFoods = foodDAO.findAll();
            // 按设计稿顺序排列，其余食物排在后面
            allFoods.sort((a, b) -> {
                int ia = PREFERRED_ORDER.indexOf(a.getFoodName());
                int ib = PREFERRED_ORDER.indexOf(b.getFoodName());
                if (ia < 0) {
                    ia = Integer.MAX_VALUE;
                }
                if (ib < 0) {
                    ib = Integer.MAX_VALUE;
                }
                if (ia != ib) {
                    return Integer.compare(ia, ib);
                }
                return Long.compare(
                        a.getId() == null ? 0 : a.getId(),
                        b.getId() == null ? 0 : b.getId());
            });
        } catch (Exception e) {
            e.printStackTrace();
            allFoods = new ArrayList<>();
        }
        render(searchField.getText());
    }

    private void render(String keyword) {
        foodGrid.getChildren().clear();
        foodGrid.getRowConstraints().clear();

        List<Food> filtered = new ArrayList<>();
        for (Food food : allFoods) {
            if (keyword == null || keyword.trim().isEmpty()
                    || (food.getFoodName() != null
                    && food.getFoodName().contains(keyword.trim()))) {
                filtered.add(food);
            }
        }

        int cols = 4;
        int rows = Math.max(1, (int) Math.ceil(filtered.size() / (double) cols));
        for (int r = 0; r < rows; r++) {
            RowConstraints rc = new RowConstraints();
            rc.setMinHeight(186);
            rc.setPrefHeight(186);
            rc.setVgrow(Priority.NEVER);
            foodGrid.getRowConstraints().add(rc);
        }

        for (int i = 0; i < filtered.size(); i++) {
            Food food = filtered.get(i);
            foodGrid.add(buildCard(food), i % cols, i / cols);
        }

        if (filtered.isEmpty()) {
            Label empty = new Label("没有找到相关食物");
            empty.getStyleClass().add("card-subtitle");
            foodGrid.add(empty, 0, 0);
        }
    }

    private VBox buildCard(Food food) {
        VBox card = new VBox();
        card.getStyleClass().add("food-card");
        card.setAlignment(Pos.CENTER);
        card.setSpacing(6);
        card.setMinHeight(186);
        card.setPrefHeight(186);

        // 图片与计量单位均来自 food 表，没有配图时显示占位图标
        String imageFile = food.getImageName();
        if (imageFile != null && !imageFile.trim().isEmpty()) {
            ImageView imageView = new ImageView();
            imageView.setFitWidth(152);
            imageView.setFitHeight(95);
            UiUtil.setRounded(imageView, imageFile.trim(), 12);
            // 正方形原图裁成 16:10 的横图，贴近参考图的卡片封面比例
            imageView.setViewport(new Rectangle2D(0, 300, 1536, 960));
            card.getChildren().add(imageView);
        } else {
            Label icon = new Label("🍽");
            icon.setStyle("-fx-font-size: 46px;");
            card.getChildren().add(icon);
        }

        Label name = new Label(food.getFoodName());
        name.getStyleClass().add("food-name");

        String unit = unitOf(food);
        Label calory = new Label(food.getCalories().intValue() + " 千卡/" + unit);
        calory.getStyleClass().add("food-calory");

        card.getChildren().addAll(name, calory);

        // 点击卡片查看营养详情，并可快速加入今日饮食
        card.setOnMouseClicked(e -> showFoodDetail(food));
        return card;
    }

    // 食物详情对话框：展示每 100g 营养，并可直接选择餐次与重量加入今日饮食
    private void showFoodDetail(Food food) {
        String unit = unitOf(food);

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("食物详情");
        dialog.setHeaderText(food.getFoodName() + "（每 " + unit + " 营养）");
        UiUtil.styleDialog(dialog);

        GridPane grid = new GridPane();
        grid.getStyleClass().add("form-grid");
        grid.setHgap(12);
        grid.setVgap(10);
        grid.addRow(0, new Label("类别"), new Label(
                food.getCategory() == null || food.getCategory().trim().isEmpty()
                        ? "其他" : food.getCategory()));
        grid.addRow(1, new Label("热量"), new Label(
                strip(food.getCalories()) + " 千卡"));
        grid.addRow(2, new Label("蛋白质"), new Label(
                strip(food.getProtein()) + " 克"));
        grid.addRow(3, new Label("碳水"), new Label(
                strip(food.getCarbohydrate()) + " 克"));
        grid.addRow(4, new Label("脂肪"), new Label(
                strip(food.getFat()) + " 克"));

        ComboBox<String> mealBox = new ComboBox<>(
                FXCollections.observableArrayList("早餐", "午餐", "晚餐", "加餐"));
        mealBox.setValue(mealByHour());
        mealBox.setMaxWidth(Double.MAX_VALUE);

        TextField weightField = new TextField("100");
        weightField.setPromptText("克");

        grid.addRow(5, new Label("加入餐次"), mealBox);
        grid.addRow(6, new Label("重量（克）"), weightField);

        dialog.getDialogPane().setContent(grid);
        ButtonType addType = new ButtonType("加入今日饮食", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(
                addType, new ButtonType("关闭", ButtonBar.ButtonData.CANCEL_CLOSE));

        dialog.showAndWait().ifPresent(result -> {
            if (result != addType) {
                return;
            }
            try {
                BigDecimal weight = new BigDecimal(weightField.getText().trim());
                dietService.addDietRecord(
                        UiSession.getUserId(),
                        food.getId(),
                        mealBox.getValue(),
                        weight,
                        LocalDate.now()
                );
                showAlert("已加入今日饮食记录！");
            } catch (NumberFormatException e) {
                showAlert("重量请输入数字！");
            } catch (IllegalArgumentException e) {
                showAlert(e.getMessage());
            } catch (Exception e) {
                showAlert("添加失败，请检查数据库连接！");
                e.printStackTrace();
            }
        });
    }

    // 按当前时间推测默认餐次
    private String mealByHour() {
        int hour = java.time.LocalTime.now().getHour();
        if (hour < 10) {
            return "早餐";
        }
        if (hour < 14) {
            return "午餐";
        }
        if (hour < 17) {
            return "加餐";
        }
        if (hour < 21) {
            return "晚餐";
        }
        return "加餐";
    }

    // 计量单位来自 food.unit，缺省按 100g
    private String unitOf(Food food) {
        if (food.getUnit() == null || food.getUnit().trim().isEmpty()) {
            return "100g";
        }
        return food.getUnit().trim();
    }

    private String strip(BigDecimal value) {
        if (value == null) {
            return "0";
        }
        return value.stripTrailingZeros().toPlainString();
    }

    @FXML
    private void addFood() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("添加食物");
        dialog.setHeaderText("填写食物营养信息（每 100g）");
        UiUtil.styleDialog(dialog);

        TextField nameField = new TextField();
        nameField.setPromptText("例如：鸡胸肉");

        ComboBox<String> categoryBox = new ComboBox<>(
                FXCollections.observableArrayList("主食", "肉类", "蛋类", "蔬菜", "水果", "饮品", "其他"));
        categoryBox.setValue("其他");
        categoryBox.setMaxWidth(Double.MAX_VALUE);

        ComboBox<String> unitBox = new ComboBox<>(
                FXCollections.observableArrayList("100g", "100ml"));
        unitBox.setValue("100g");
        unitBox.setMaxWidth(Double.MAX_VALUE);

        TextField caloriesField = new TextField("0");
        TextField proteinField = new TextField("0");
        TextField carbField = new TextField("0");
        TextField fatField = new TextField("0");

        GridPane grid = new GridPane();
        grid.getStyleClass().add("form-grid");
        grid.setHgap(12);
        grid.setVgap(10);
        grid.addRow(0, new Label("食物名称"), nameField);
        grid.addRow(1, new Label("类别"), categoryBox);
        grid.addRow(2, new Label("计量单位"), unitBox);
        grid.addRow(3, new Label("热量（千卡）"), caloriesField);
        grid.addRow(4, new Label("蛋白质（克）"), proteinField);
        grid.addRow(5, new Label("碳水（克）"), carbField);
        grid.addRow(6, new Label("脂肪（克）"), fatField);

        dialog.getDialogPane().setContent(grid);
        ButtonType okType = new ButtonType("保存", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(
                okType, new ButtonType("取消", ButtonBar.ButtonData.CANCEL_CLOSE));

        dialog.showAndWait().ifPresent(result -> {
            if (result != okType) {
                return;
            }

            try {
                String name = nameField.getText() == null ? "" : nameField.getText().trim();
                if (name.isEmpty()) {
                    showAlert("食物名称不能为空！");
                    return;
                }

                // 同名食物不允许重复添加
                if (foodDAO.findByName(name) != null) {
                    showAlert("食物「" + name + "」已存在，请勿重复添加！");
                    return;
                }

                Food food = new Food();
                food.setFoodName(name);
                food.setCategory(categoryBox.getValue());
                food.setUnit(unitBox.getValue());
                food.setCalories(new BigDecimal(caloriesField.getText().trim()));
                food.setProtein(new BigDecimal(proteinField.getText().trim()));
                food.setCarbohydrate(new BigDecimal(carbField.getText().trim()));
                food.setFat(new BigDecimal(fatField.getText().trim()));

                foodDAO.insert(food);
                loadFoods();
            } catch (NumberFormatException e) {
                showAlert("营养数值请输入数字！");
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
