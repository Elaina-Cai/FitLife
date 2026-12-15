package com.fitlife.controller;

import com.fitlife.service.FoodService;
import com.fitlife.entity.Food;
import com.fitlife.service.DietService;
import com.fitlife.service.FoodImageService;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.io.File;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * 食物管理页控制器：只展示系统内置食物与当前账号自己添加的自定义食物，
 * 支持搜索、添加食物（可选配图）、为自定义食物更换图片或删除。
 */
public class FoodController {

    private static final List<String> PREFERRED_ORDER = Arrays.asList(
            "鸡胸肉", "鸡蛋", "西兰花", "苹果", "香蕉", "燕麦片", "牛奶", "三文鱼");

    @FXML
    private TextField searchField;

    @FXML
    private ComboBox<String> categoryFilter;

    @FXML
    private ComboBox<String> sortBox;

    @FXML
    private GridPane foodGrid;

    private final FoodService foodService = new FoodService();
    private final DietService dietService = new DietService();
    private final FoodImageService foodImageService = new FoodImageService();

    private List<Food> allFoods = new ArrayList<>();

    // 记住上次选择食物图片的目录
    private static File lastFoodImageDir;

    @FXML
    private void initialize() {
        // 类别筛选与排序选项，配合关键字搜索一起作用于食物网格
        categoryFilter.getItems().setAll(
                "全部类别", "主食", "肉类", "蛋类", "蔬菜", "水果", "饮品", "其他");
        categoryFilter.setValue("全部类别");
        sortBox.getItems().setAll(
                "默认排序", "热量从低到高", "热量从高到低", "蛋白质从高到低");
        sortBox.setValue("默认排序");

        loadFoods();
        searchField.textProperty().addListener(
                (observable, oldValue, newValue) -> render(newValue));
        categoryFilter.valueProperty().addListener(
                (observable, oldValue, newValue) -> render(searchField.getText()));
        sortBox.valueProperty().addListener(
                (observable, oldValue, newValue) -> render(searchField.getText()));

        // 如果是从首页搜索跳转过来的，自动带上关键字过滤
        String keyword = MainController.consumePendingFoodKeyword();
        if (keyword != null && !keyword.trim().isEmpty()) {
            searchField.setText(keyword.trim());
        }
    }

    private void loadFoods() {
        try {
            // 按账号隔离：只读取系统内置食物 + 当前用户自己添加的自定义食物
            allFoods = foodService.findVisible(UiSession.getUserId());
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

        String lowerKeyword = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        String selectedCategory = categoryFilter.getValue() == null
                ? "全部类别" : categoryFilter.getValue();

        List<Food> filtered = new ArrayList<>();
        for (Food food : allFoods) {
            // 关键字搜索忽略大小写
            String foodName = food.getFoodName() == null
                    ? "" : food.getFoodName().toLowerCase(Locale.ROOT);
            if (!lowerKeyword.isEmpty() && !foodName.contains(lowerKeyword)) {
                continue;
            }
            // 类别筛选：未填写类别的食物归为「其他」
            if (!"全部类别".equals(selectedCategory)) {
                String category = food.getCategory() == null || food.getCategory().trim().isEmpty()
                        ? "其他" : food.getCategory().trim();
                if (!selectedCategory.equals(category)) {
                    continue;
                }
            }
            filtered.add(food);
        }

        // 排序方式：默认保持设计稿顺序，其余按数值排序
        String sort = sortBox.getValue() == null ? "默认排序" : sortBox.getValue();
        if ("热量从低到高".equals(sort)) {
            filtered.sort(Comparator.comparing(
                    (Food f) -> f.getCalories() == null ? BigDecimal.ZERO : f.getCalories()));
        } else if ("热量从高到低".equals(sort)) {
            filtered.sort(Comparator.comparing(
                    (Food f) -> f.getCalories() == null ? BigDecimal.ZERO : f.getCalories())
                    .reversed());
        } else if ("蛋白质从高到低".equals(sort)) {
            filtered.sort(Comparator.comparing(
                    (Food f) -> f.getProtein() == null ? BigDecimal.ZERO : f.getProtein())
                    .reversed());
        }

        int cols = 4;
        int rows = Math.max(1, (int) Math.ceil(filtered.size() / (double) cols));
        for (int r = 0; r < rows; r++) {
            RowConstraints rc = new RowConstraints();
            rc.setMinHeight(206);
            rc.setPrefHeight(206);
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
        card.setMinHeight(206);
        card.setPrefHeight(206);

        // 图片来自 food.image_name（内置资源或自定义图片），没有配图或文件缺失时显示占位图标
        String imageFile = food.getImageName();
        StackPane cover = new StackPane();
        cover.setMinSize(152, 95);
        cover.setPrefSize(152, 95);
        cover.setMaxSize(152, 95);

        Image foodImage = UiUtil.loadFoodImage(imageFile);
        if (foodImage != null) {
            ImageView imageView = new ImageView();
            imageView.setFitWidth(152);
            imageView.setFitHeight(95);
            UiUtil.setRounded(imageView, foodImage, 12);
            if (!FoodImageService.isCustom(imageFile)) {
                // 内置正方形原图裁成 16:10 的横图，贴近参考图的卡片封面比例
                imageView.setViewport(new Rectangle2D(0, 300, 1536, 960));
            }
            cover.getChildren().add(imageView);
        } else {
            Label icon = new Label("🍽");
            icon.setStyle("-fx-font-size: 46px;");
            cover.getChildren().add(icon);
        }

        // 自己添加的食物显示「自定义」角标，并支持编辑、更换图片与删除
        boolean custom = food.getUserId() != null;
        if (custom) {
            Label badge = new Label("自定义");
            badge.getStyleClass().add("food-badge");
            StackPane.setAlignment(badge, Pos.TOP_RIGHT);
            StackPane.setMargin(badge, new Insets(6, 6, 0, 0));
            cover.getChildren().add(badge);

            MenuItem editItem = new MenuItem("编辑食物");
            editItem.setOnAction(e -> editFood(food));
            MenuItem changeImageItem = new MenuItem("更换图片");
            changeImageItem.setOnAction(e -> changeFoodImage(food));
            MenuItem deleteItem = new MenuItem("删除食物");
            deleteItem.setOnAction(e -> deleteFood(food));
            ContextMenu menu = new ContextMenu(editItem, changeImageItem, deleteItem);
            card.setOnContextMenuRequested(e ->
                    menu.show(card, e.getScreenX(), e.getScreenY()));
        }

        card.getChildren().add(cover);

        Label name = new Label(food.getFoodName());
        name.getStyleClass().add("food-name");

        String unit = unitOf(food);
        Label calory = new Label(Math.round(food.getCalories().doubleValue()) + " 千卡/" + unit);
        calory.getStyleClass().add("food-calory");

        card.getChildren().addAll(name, calory);

        // 自定义食物在卡片底部显示明确的「编辑 / 删除」按钮
        if (custom) {
            Button editButton = new Button("编辑");
            editButton.getStyleClass().add("food-action");
            editButton.setFocusTraversable(false);
            editButton.setOnAction(e -> editFood(food));

            Button deleteButton = new Button("删除");
            deleteButton.getStyleClass().addAll("food-action", "food-action-danger");
            deleteButton.setFocusTraversable(false);
            deleteButton.setOnAction(e -> deleteFood(food));

            HBox actions = new HBox(4, editButton, deleteButton);
            actions.setAlignment(Pos.CENTER);
            actions.setOnMouseClicked(javafx.event.Event::consume);
            card.getChildren().add(actions);
        }

        // 左键点击卡片查看营养详情，并可快速加入今日饮食
        card.setOnMouseClicked(e -> {
            if (e.getButton() == javafx.scene.input.MouseButton.PRIMARY) {
                showFoodDetail(food);
            }
        });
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
        ButtonType closeType = new ButtonType("关闭", ButtonBar.ButtonData.CANCEL_CLOSE);
        ButtonType editType = null;
        ButtonType deleteType = null;
        if (food.getUserId() != null) {
            editType = new ButtonType("编辑食物", ButtonBar.ButtonData.OTHER);
            deleteType = new ButtonType("删除食物", ButtonBar.ButtonData.OTHER);
            dialog.getDialogPane().getButtonTypes().addAll(addType, editType, deleteType, closeType);
        } else {
            dialog.getDialogPane().getButtonTypes().addAll(addType, closeType);
        }

        ButtonType result = dialog.showAndWait().orElse(null);
        if (result == null || result == closeType) {
            return;
        }
        if (result == editType) {
            editFood(food);
            return;
        }
        if (result == deleteType) {
            deleteFood(food);
            return;
        }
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
            showAlert("添加失败，请检查服务器连接！");
            e.printStackTrace();
        }
    }

    // 编辑自定义食物：修改名称、类别、计量单位与营养数值（图片通过「更换图片」单独维护）
    private void editFood(Food food) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("编辑食物");
        dialog.setHeaderText("修改自定义食物营养信息（每 100g）");
        UiUtil.styleDialog(dialog);
        dialog.getDialogPane().setPrefWidth(480);

        TextField nameField = new TextField(food.getFoodName());

        ComboBox<String> categoryBox = new ComboBox<>(
                FXCollections.observableArrayList("主食", "肉类", "蛋类", "蔬菜", "水果", "饮品", "其他"));
        String currentCategory = food.getCategory() == null || food.getCategory().trim().isEmpty()
                ? "其他" : food.getCategory().trim();
        if (!categoryBox.getItems().contains(currentCategory)) {
            categoryBox.getItems().add(currentCategory);
        }
        categoryBox.setValue(currentCategory);
        categoryBox.setMaxWidth(Double.MAX_VALUE);

        ComboBox<String> unitBox = new ComboBox<>(
                FXCollections.observableArrayList("100g", "100ml"));
        String currentUnit = unitOf(food);
        if (!unitBox.getItems().contains(currentUnit)) {
            unitBox.getItems().add(currentUnit);
        }
        unitBox.setValue(currentUnit);
        unitBox.setMaxWidth(Double.MAX_VALUE);

        TextField caloriesField = new TextField(strip(food.getCalories()));
        TextField proteinField = new TextField(strip(food.getProtein()));
        TextField carbField = new TextField(strip(food.getCarbohydrate()));
        TextField fatField = new TextField(strip(food.getFat()));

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

        Label hint = new Label("提示：如需更换图片，可在食物卡片上右键选择「更换图片」。");
        hint.getStyleClass().add("card-subtitle");
        hint.setWrapText(true);

        VBox box = new VBox(10, grid, hint);
        box.setPadding(new Insets(14));
        dialog.getDialogPane().setContent(box);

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
                if (name.length() > 100) {
                    showAlert("食物名称不能超过 100 个字符！");
                    return;
                }
                // 同名校验排除自己，只在当前账号可见范围内判断
                Food existing = foodService.findByName(name, UiSession.getUserId());
                if (existing != null && !existing.getId().equals(food.getId())) {
                    showAlert("食物「" + name + "」已存在，请勿重复添加！");
                    return;
                }

                BigDecimal calories = new BigDecimal(caloriesField.getText().trim());
                BigDecimal protein = new BigDecimal(proteinField.getText().trim());
                BigDecimal carbohydrate = new BigDecimal(carbField.getText().trim());
                BigDecimal fat = new BigDecimal(fatField.getText().trim());
                validateNutrition(calories, protein, carbohydrate, fat);

                Food updated = new Food();
                updated.setId(food.getId());
                updated.setFoodName(name);
                updated.setCategory(categoryBox.getValue());
                updated.setUnit(unitBox.getValue());
                updated.setCalories(calories);
                updated.setProtein(protein);
                updated.setCarbohydrate(carbohydrate);
                updated.setFat(fat);
                updated.setImageName(food.getImageName());
                updated.setUserId(food.getUserId());

                if (!foodService.update(updated)) {
                    showAlert("保存失败，请检查服务器连接！");
                    return;
                }
                loadFoods();
            } catch (NumberFormatException e) {
                showAlert("营养数值请输入数字！");
            } catch (IllegalArgumentException e) {
                showAlert(e.getMessage());
            } catch (Exception e) {
                showAlert("保存失败，请检查服务器连接！");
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

    // 为自己添加的自定义食物更换图片：保存新图并清理旧的自定义图片文件
    private void changeFoodImage(Food food) {
        File file = chooseImageFile(foodGrid.getScene() == null ? null : foodGrid.getScene().getWindow());
        if (file == null) {
            return;
        }
        String newImage = null;
        String oldImage = food.getImageName();
        try {
            newImage = foodImageService.saveCustomImage(UiSession.getUserId(), file);
            food.setImageName(newImage);
            if (!foodService.update(food)) {
                food.setImageName(oldImage);
                FoodImageService.deleteCustomImage(newImage);
                showAlert("图片保存失败，请检查服务器连接！");
                return;
            }
            FoodImageService.deleteCustomImage(oldImage);
            loadFoods();
        } catch (IllegalArgumentException e) {
            showAlert(e.getMessage());
        } catch (Exception e) {
            food.setImageName(oldImage);
            if (newImage != null) {
                FoodImageService.deleteCustomImage(newImage);
            }
            showAlert("图片保存失败，请检查服务器连接！");
            e.printStackTrace();
        }
    }

    // 删除自己添加的自定义食物：被饮食记录引用时提示引用条数，并允许连同相关记录一并删除
    private void deleteFood(Food food) {
        int refCount = 0;
        try {
            refCount = foodService.countDietReferences(food.getId());
        } catch (Exception e) {
            e.printStackTrace();
        }

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("删除食物");
        confirm.setHeaderText(null);
        UiUtil.styleDialog(confirm);
        ButtonType deleteType;
        if (refCount > 0) {
            confirm.setContentText("自定义食物「" + food.getFoodName() + "」已被 " + refCount
                    + " 条饮食记录引用。\n删除食物将同时删除这 " + refCount
                    + " 条饮食记录，确定继续吗？");
            deleteType = new ButtonType("一并删除", ButtonBar.ButtonData.OK_DONE);
        } else {
            confirm.setContentText("确定删除自定义食物「" + food.getFoodName() + "」吗？");
            deleteType = new ButtonType("删除", ButtonBar.ButtonData.OK_DONE);
        }
        confirm.getButtonTypes().setAll(
                deleteType, new ButtonType("取消", ButtonBar.ButtonData.CANCEL_CLOSE));
        if (confirm.showAndWait().orElse(null) != deleteType) {
            return;
        }
        try {
            String oldImage = food.getImageName();
            if (foodService.deleteWithDietRecords(food.getId())) {
                FoodImageService.deleteCustomImage(oldImage);
                loadFoods();
                showAlert(refCount > 0
                        ? "已删除食物「" + food.getFoodName() + "」及 " + refCount + " 条相关饮食记录。"
                        : "已删除食物「" + food.getFoodName() + "」。");
            }
        } catch (SQLException e) {
            showAlert("删除失败：该食物仍被饮食记录引用！");
        } catch (Exception e) {
            showAlert("删除失败，请检查服务器连接！");
            e.printStackTrace();
        }
    }

    // 校验营养数值：非负，且不超过每 100g/100ml 的合理上限（热量 1000 千卡、三大营养素 100 克）
    private void validateNutrition(BigDecimal calories, BigDecimal protein,
                                   BigDecimal carbohydrate, BigDecimal fat) {
        if (calories.compareTo(BigDecimal.ZERO) < 0 || protein.compareTo(BigDecimal.ZERO) < 0
                || carbohydrate.compareTo(BigDecimal.ZERO) < 0 || fat.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("营养数值不能为负数！");
        }
        if (calories.compareTo(new BigDecimal("1000")) > 0) {
            throw new IllegalArgumentException("热量不能超过 1000 千卡！");
        }
        if (protein.compareTo(new BigDecimal("100")) > 0
                || carbohydrate.compareTo(new BigDecimal("100")) > 0
                || fat.compareTo(new BigDecimal("100")) > 0) {
            throw new IllegalArgumentException("蛋白质、碳水、脂肪不能超过 100 克！");
        }
    }

    // 打开文件选择框选择图片（记住上次目录）
    private File chooseImageFile(javafx.stage.Window owner) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("选择食物图片");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                "图片文件（PNG/JPG/JPEG/GIF/BMP）", "*.png", "*.jpg", "*.jpeg", "*.gif", "*.bmp"));

        Path startDir = lastFoodImageDir != null
                ? lastFoodImageDir.toPath()
                : Paths.get(System.getProperty("user.home"), "Pictures");
        if (Files.isDirectory(startDir)) {
            chooser.setInitialDirectory(startDir.toFile());
        }

        File file = chooser.showOpenDialog(owner);
        if (file != null) {
            lastFoodImageDir = file.getParentFile();
        }
        return file;
    }

    // 生成 16:10 裁剪后的图片预览（与保存时裁剪区域一致）
    private ImageView buildPreview(Image image) {
        ImageView preview = new ImageView(image);
        preview.setFitWidth(120);
        preview.setFitHeight(75);
        double imageWidth = image.getWidth();
        double imageHeight = image.getHeight();
        double targetRatio = (double) FoodImageService.IMAGE_WIDTH / FoodImageService.IMAGE_HEIGHT;
        double cropWidth;
        double cropHeight;
        if (imageWidth / imageHeight > targetRatio) {
            cropHeight = imageHeight;
            cropWidth = imageHeight * targetRatio;
        } else {
            cropWidth = imageWidth;
            cropHeight = imageWidth / targetRatio;
        }
        preview.setViewport(new Rectangle2D(
                (imageWidth - cropWidth) / 2,
                (imageHeight - cropHeight) / 2,
                cropWidth,
                cropHeight));
        UiUtil.setRounded(preview, image, 10);
        return preview;
    }

    @FXML
    private void addFood() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("添加食物");
        dialog.setHeaderText("填写食物营养信息（每 100g），可为自己添加的食物配图");
        UiUtil.styleDialog(dialog);
        dialog.getDialogPane().setPrefWidth(520);

        TextField nameField = new TextField();
        nameField.setPromptText("例如：鸡胸肉");

        // 图片选择（选填）：保存时复制并裁剪到本机，属于当前账号的自定义食物图片
        File[] selectedImage = new File[1];
        StackPane previewBox = new StackPane();
        previewBox.getStyleClass().add("food-image-preview");
        previewBox.setMinSize(120, 75);
        previewBox.setPrefSize(120, 75);
        previewBox.setMaxSize(120, 75);
        Label placeholder = new Label("🍽");
        placeholder.setStyle("-fx-font-size: 30px;");
        previewBox.getChildren().add(placeholder);

        Label imageHint = new Label("未选择图片（使用默认图标）");
        imageHint.getStyleClass().add("card-subtitle");
        imageHint.setWrapText(true);
        imageHint.setMaxWidth(190);

        Button chooseImage = new Button("选择图片");
        chooseImage.setId("foodImageChoose");
        chooseImage.getStyleClass().add("btn-outline");
        chooseImage.setFocusTraversable(false);
        Button clearImage = new Button("清除");
        clearImage.setId("foodImageClear");
        clearImage.getStyleClass().add("btn-outline");
        clearImage.setFocusTraversable(false);
        clearImage.setDisable(true);

        chooseImage.setOnAction(e -> {
            File file = chooseImageFile(dialog.getDialogPane().getScene() == null
                    ? null : dialog.getDialogPane().getScene().getWindow());
            if (file == null) {
                return;
            }
            try {
                FoodImageService.validateImageFile(file);
                Image image = new Image(file.toURI().toString());
                if (image.isError() || image.getWidth() <= 0 || image.getHeight() <= 0) {
                    throw new IllegalArgumentException("无法识别该图片文件，请更换一张 PNG/JPG 等常见格式图片！");
                }
                selectedImage[0] = file;
                previewBox.getChildren().setAll(buildPreview(image));
                imageHint.setText("已选择：" + file.getName());
                clearImage.setDisable(false);
            } catch (IllegalArgumentException ex) {
                showAlert(ex.getMessage());
            }
        });

        clearImage.setOnAction(e -> {
            selectedImage[0] = null;
            previewBox.getChildren().setAll(placeholder);
            imageHint.setText("未选择图片（使用默认图标）");
            clearImage.setDisable(true);
        });

        HBox imageButtons = new HBox(8, chooseImage, clearImage);
        imageButtons.setAlignment(Pos.CENTER_LEFT);
        VBox imageText = new VBox(6, imageHint, imageButtons);
        HBox imageRow = new HBox(10, previewBox, imageText);
        imageRow.setAlignment(Pos.CENTER_LEFT);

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
        grid.addRow(1, new Label("食物图片"), imageRow);
        grid.addRow(2, new Label("类别"), categoryBox);
        grid.addRow(3, new Label("计量单位"), unitBox);
        grid.addRow(4, new Label("热量（千卡）"), caloriesField);
        grid.addRow(5, new Label("蛋白质（克）"), proteinField);
        grid.addRow(6, new Label("碳水（克）"), carbField);
        grid.addRow(7, new Label("脂肪（克）"), fatField);

        dialog.getDialogPane().setContent(grid);
        ButtonType okType = new ButtonType("保存", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(
                okType, new ButtonType("取消", ButtonBar.ButtonData.CANCEL_CLOSE));

        dialog.showAndWait().ifPresent(result -> {
            if (result != okType) {
                return;
            }

            String savedImageName = null;
            try {
                String name = nameField.getText() == null ? "" : nameField.getText().trim();
                if (name.isEmpty()) {
                    showAlert("食物名称不能为空！");
                    return;
                }
                if (name.length() > 100) {
                    showAlert("食物名称不能超过 100 个字符！");
                    return;
                }

                // 同名校验只在当前账号可见范围内进行（内置 + 本人自定义），不同账号互不影响
                if (foodService.findByName(name, UiSession.getUserId()) != null) {
                    showAlert("食物「" + name + "」已存在，请勿重复添加！");
                    return;
                }

                Food food = new Food();
                food.setFoodName(name);
                food.setCategory(categoryBox.getValue());
                food.setUnit(unitBox.getValue());
                BigDecimal calories = new BigDecimal(caloriesField.getText().trim());
                BigDecimal protein = new BigDecimal(proteinField.getText().trim());
                BigDecimal carbohydrate = new BigDecimal(carbField.getText().trim());
                BigDecimal fat = new BigDecimal(fatField.getText().trim());
                validateNutrition(calories, protein, carbohydrate, fat);
                food.setCalories(calories);
                food.setProtein(protein);
                food.setCarbohydrate(carbohydrate);
                food.setFat(fat);
                // 归属当前账号：只有自己能看到自己添加的食物
                food.setUserId(UiSession.getUserId());

                if (selectedImage[0] != null) {
                    savedImageName = foodImageService.saveCustomImage(UiSession.getUserId(), selectedImage[0]);
                    food.setImageName(savedImageName);
                }

                try {
                    foodService.insert(food);
                } catch (Exception ex) {
                    // 食物写入失败时清理刚保存的图片文件，避免残留
                    FoodImageService.deleteCustomImage(savedImageName);
                    throw ex;
                }
                loadFoods();
            } catch (NumberFormatException e) {
                showAlert("营养数值请输入数字！");
            } catch (IllegalArgumentException e) {
                FoodImageService.deleteCustomImage(savedImageName);
                showAlert(e.getMessage());
            } catch (Exception e) {
                FoodImageService.deleteCustomImage(savedImageName);
                showAlert("保存失败，请检查服务器连接！");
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
