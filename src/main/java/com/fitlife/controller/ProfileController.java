package com.fitlife.controller;

import com.fitlife.entity.BodyMetric;
import com.fitlife.entity.User;
import com.fitlife.service.AvatarService;
import com.fitlife.service.BackupService;
import com.fitlife.service.BodyMetricService;
import com.fitlife.service.UserService;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.Cursor;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.image.ImageView;
import javafx.scene.layout.GridPane;
import javafx.stage.FileChooser;

import java.io.File;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;

/**
 * 个人中心页控制器：展示用户资料，支持编辑资料、自定义头像、修改密码与退出登录。
 */
public class ProfileController {

    @FXML
    private ImageView profileAvatar;

    @FXML
    private Label profileName;

    @FXML
    private Label profileId;

    @FXML
    private Label heightValue;

    @FXML
    private Label weightValue;

    @FXML
    private Label ageValue;

    @FXML
    private Label genderValue;

    private final UserService userService = new UserService();
    private final BodyMetricService bodyMetricService = new BodyMetricService();
    private final AvatarService avatarService = new AvatarService();
    private final BackupService backupService = new BackupService();

    private User profile;

    // 记住上次选择头像的目录，方便下次打开
    private static File lastAvatarDir;

    @FXML
    private void initialize() {
        setupAvatarActions();
        refresh();
    }

    // 头像交互：左键点击更换，右键菜单可更换或恢复默认
    private void setupAvatarActions() {
        profileAvatar.setCursor(Cursor.HAND);
        Tooltip.install(profileAvatar, new Tooltip("点击更换头像，右键可恢复默认头像"));
        profileAvatar.setOnMouseClicked(event -> {
            if (event.getButton() == javafx.scene.input.MouseButton.PRIMARY) {
                changeAvatar();
            }
        });

        MenuItem changeItem = new MenuItem("更换头像");
        changeItem.setOnAction(e -> changeAvatar());
        MenuItem resetItem = new MenuItem("恢复默认头像");
        resetItem.setOnAction(e -> resetAvatar());
        ContextMenu menu = new ContextMenu(changeItem, resetItem);
        profileAvatar.setOnContextMenuRequested(event ->
                menu.show(profileAvatar, event.getScreenX(), event.getScreenY()));
    }

    // 选择本地图片作为头像：自动居中裁剪为正方形并缩放到 256x256
    @FXML
    private void changeAvatar() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("选择头像图片");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter(
                "图片文件（PNG/JPG/JPEG/GIF/BMP）", "*.png", "*.jpg", "*.jpeg", "*.gif", "*.bmp"));

        Path startDir = lastAvatarDir != null
                ? lastAvatarDir.toPath()
                : Paths.get(System.getProperty("user.home"), "Pictures");
        if (Files.isDirectory(startDir)) {
            chooser.setInitialDirectory(startDir.toFile());
        }

        File file = chooser.showOpenDialog(profileAvatar.getScene() == null
                ? null : profileAvatar.getScene().getWindow());
        if (file == null) {
            return;
        }
        lastAvatarDir = file.getParentFile();

        try {
            String avatar = avatarService.saveCustomAvatar(UiSession.getUserId(), file);
            User currentUser = UiSession.getCurrentUser();
            if (currentUser != null) {
                currentUser.setAvatar(avatar);
            }
            refresh();
        } catch (IllegalArgumentException e) {
            showAlert(e.getMessage());
        } catch (Exception e) {
            showAlert("头像保存失败，请检查数据库连接！");
            e.printStackTrace();
        }
    }

    // 恢复默认头像
    @FXML
    private void resetAvatar() {
        try {
            avatarService.resetAvatar(UiSession.getUserId());
            User currentUser = UiSession.getCurrentUser();
            if (currentUser != null) {
                currentUser.setAvatar(null);
            }
            refresh();
        } catch (Exception e) {
            showAlert("恢复默认头像失败，请检查数据库连接！");
            e.printStackTrace();
        }
    }

    private void refresh() {
        profile = null;
        try {
            profile = userService.getById(UiSession.getUserId());
        } catch (Exception e) {
            e.printStackTrace();
        }

        if (profile != null) {
            User currentUser = UiSession.getCurrentUser();
            if (currentUser != null) {
                currentUser.setNickname(profile.getNickname());
                currentUser.setCreateTime(profile.getCreateTime());
                currentUser.setAvatar(profile.getAvatar());
            }
        }

        // 头像来自 user.avatar（支持内置资源与自定义图片），未设置时使用占位头像
        UiUtil.setCircle(profileAvatar, UiUtil.loadAvatar(
                profile == null ? null : profile.getAvatar()));

        profileName.setText(UiSession.getNickname());
        profileId.setText("ID: " + UiSession.getDisplayId());

        // 资料全部来自 user 表，未填写时显示占位文字
        heightValue.setText(profile == null || profile.getHeight() == null
                ? "未填写" : formatNumber(profile.getHeight()) + " cm");
        weightValue.setText(profile == null || profile.getWeight() == null
                ? "未填写" : formatNumber(profile.getWeight()) + " kg");
        ageValue.setText(profile == null || profile.getAge() == null
                ? "未填写" : profile.getAge() + " 岁");
        genderValue.setText(profile == null || profile.getGender() == null
                || profile.getGender().trim().isEmpty() ? "未填写" : profile.getGender());
    }

    private String formatNumber(BigDecimal value) {
        if (value == null) {
            return "";
        }
        return value.stripTrailingZeros().toPlainString();
    }

    @FXML
    private void editProfile() {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("编辑资料");
        dialog.setHeaderText("修改个人资料");
        UiUtil.styleDialog(dialog);

        TextField nicknameField = new TextField(UiSession.getNickname());
        TextField heightField = new TextField(profile == null || profile.getHeight() == null
                ? "" : formatNumber(profile.getHeight()));
        TextField weightField = new TextField(profile == null || profile.getWeight() == null
                ? "" : formatNumber(profile.getWeight()));
        TextField ageField = new TextField(profile == null || profile.getAge() == null
                ? "" : String.valueOf(profile.getAge()));

        // 性别改为下拉选择，避免手输出现非法值
        ComboBox<String> genderBox = new ComboBox<>(
                FXCollections.observableArrayList("女", "男", "其他"));
        String currentGender = profile == null || profile.getGender() == null
                ? "女" : profile.getGender().trim();
        genderBox.setValue(genderBox.getItems().contains(currentGender) ? currentGender : "其他");
        genderBox.setMaxWidth(Double.MAX_VALUE);

        // 体脂率：读取最近一条身体指标，选填
        BigDecimal latestBodyFat = null;
        try {
            BodyMetric latest = bodyMetricService.getLatest(UiSession.getUserId());
            if (latest != null) {
                latestBodyFat = latest.getBodyFat();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        TextField bodyFatField = new TextField(latestBodyFat == null
                ? "" : formatNumber(latestBodyFat));
        bodyFatField.setPromptText("选填，例如 23.9");

        GridPane grid = new GridPane();
        grid.getStyleClass().add("form-grid");
        grid.setHgap(12);
        grid.setVgap(10);
        grid.addRow(0, new Label("昵称"), nicknameField);
        grid.addRow(1, new Label("身高（cm）"), heightField);
        grid.addRow(2, new Label("体重（kg）"), weightField);
        grid.addRow(3, new Label("体脂率（%）"), bodyFatField);
        grid.addRow(4, new Label("年龄"), ageField);
        grid.addRow(5, new Label("性别"), genderBox);

        dialog.getDialogPane().setContent(grid);
        ButtonType okType = new ButtonType("保存", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(
                okType, new ButtonType("取消", ButtonBar.ButtonData.CANCEL_CLOSE));

        dialog.showAndWait().ifPresent(result -> {
            if (result != okType) {
                return;
            }

            try {
                String nickname = nicknameField.getText() == null ? "" : nicknameField.getText().trim();
                BigDecimal height = new BigDecimal(heightField.getText().trim());
                BigDecimal weight = new BigDecimal(weightField.getText().trim());
                String bodyFatText = bodyFatField.getText() == null
                        ? "" : bodyFatField.getText().trim();
                BigDecimal bodyFat = bodyFatText.isEmpty() ? null : new BigDecimal(bodyFatText);
                int age = Integer.parseInt(ageField.getText().trim());
                String gender = genderBox.getValue();

                long userId = UiSession.getUserId();
                userService.updateNickname(userId, nickname);
                userService.updateProfile(userId, height, weight, age, gender);
                // 同步记录今天的体重与体脂率，供首页体重与数据统计折线使用
                bodyMetricService.saveMetric(userId, LocalDate.now(), weight, bodyFat);

                User currentUser = UiSession.getCurrentUser();
                if (currentUser != null) {
                    currentUser.setNickname(nickname);
                }

                refresh();
            } catch (NumberFormatException e) {
                showAlert("身高、体重、体脂率、年龄请输入数字！");
            } catch (IllegalArgumentException e) {
                showAlert(e.getMessage());
            } catch (Exception e) {
                showAlert("保存失败，请检查数据库连接！");
                e.printStackTrace();
            }
        });
    }

    @FXML
    private void changePassword() {
        AccountDialogs.showChangePasswordDialog();
    }

    // 导出当前账号的数据备份（JSON 文件）
    @FXML
    private void exportBackup() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("导出备份");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("FitLife 备份文件（*.json）", "*.json"));
        chooser.setInitialFileName("fitlife-backup-" + UiSession.getUserId() + "-"
                + LocalDate.now() + ".json");
        Path startDir = lastAvatarDir != null
                ? lastAvatarDir.toPath()
                : Paths.get(System.getProperty("user.home"), "Documents");
        if (Files.isDirectory(startDir)) {
            chooser.setInitialDirectory(startDir.toFile());
        }

        File file = chooser.showSaveDialog(profileAvatar.getScene() == null
                ? null : profileAvatar.getScene().getWindow());
        if (file == null) {
            return;
        }
        if (!file.getName().toLowerCase().endsWith(".json")) {
            file = new File(file.getParentFile(), file.getName() + ".json");
        }
        lastAvatarDir = file.getParentFile();
        try {
            String summary = backupService.exportBackup(UiSession.getUserId(), file);
            showAlert("备份导出成功！\n保存位置：" + file.getAbsolutePath() + "\n导出内容：" + summary);
        } catch (IllegalArgumentException e) {
            showAlert(e.getMessage());
        } catch (Exception e) {
            showAlert("导出失败，请检查文件是否可写或数据库连接是否正常！");
            e.printStackTrace();
        }
    }

    // 从 JSON 备份文件恢复当前账号的数据（覆盖当前账号已有数据，不影响其他账号）
    @FXML
    private void importBackup() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("导入恢复备份");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("FitLife 备份文件（*.json）", "*.json"));
        Path startDir = lastAvatarDir != null
                ? lastAvatarDir.toPath()
                : Paths.get(System.getProperty("user.home"), "Documents");
        if (Files.isDirectory(startDir)) {
            chooser.setInitialDirectory(startDir.toFile());
        }

        File file = chooser.showOpenDialog(profileAvatar.getScene() == null
                ? null : profileAvatar.getScene().getWindow());
        if (file == null) {
            return;
        }
        lastAvatarDir = file.getParentFile();

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("导入恢复备份");
        confirm.setHeaderText(null);
        confirm.setContentText("导入备份将覆盖当前账号的饮食记录、运动记录、体重记录、健身目标和自定义食物，"
                + "确定继续吗？\n（其他账号的数据不受影响）");
        UiUtil.styleDialog(confirm);
        ButtonType importType = new ButtonType("导入恢复", ButtonBar.ButtonData.OK_DONE);
        confirm.getButtonTypes().setAll(
                importType, new ButtonType("取消", ButtonBar.ButtonData.CANCEL_CLOSE));
        if (confirm.showAndWait().orElse(null) != importType) {
            return;
        }

        try {
            String summary = backupService.importBackup(UiSession.getUserId(), file);
            refresh();
            showAlert("备份导入成功！\n恢复内容：" + summary);
        } catch (IllegalArgumentException e) {
            showAlert(e.getMessage());
        } catch (Exception e) {
            showAlert("导入失败，请检查备份文件内容或数据库连接！");
            e.printStackTrace();
        }
    }

    @FXML
    private void about() {
        AccountDialogs.showAboutDialog();
    }

    @FXML
    private void logout() {
        AccountDialogs.logout();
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
