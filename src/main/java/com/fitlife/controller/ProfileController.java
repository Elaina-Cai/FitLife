package com.fitlife.controller;

import com.fitlife.entity.BodyMetric;
import com.fitlife.entity.User;
import com.fitlife.service.BodyMetricService;
import com.fitlife.service.UserService;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.scene.layout.GridPane;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 个人中心页控制器：展示用户资料，支持编辑资料、修改密码与退出登录。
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

    private User profile;

    @FXML
    private void initialize() {
        refresh();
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
            }
        }

        // 头像来自 user.avatar，未设置时使用占位头像
        UiUtil.setCircle(profileAvatar, UiUtil.avatarFile(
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
