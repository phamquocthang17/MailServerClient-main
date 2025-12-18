package client.controller;

import client.SocketClient;
import client.ai.SummarizerClient;
import common.Attachment; // Đảm bảo import Attachment
import common.Email;
import common.Request;
import common.Response;
import common.User;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.FlowPane; // Import FlowPane
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser; // Import FileChooser
import javafx.stage.Stage;

import java.io.File;
import java.io.FileOutputStream; // Import FileOutputStream
import java.util.List;

public class DetailController {
    @FXML private Label lblSubject, lblSender, lblTime, lblAiStatus;
    @FXML private TextArea txtContent, txtSummary;

    // --- [MỚI] Component cho file đính kèm ---
    @FXML private VBox containerAttachments; // Box bao ngoài để ẩn hiện
    @FXML private FlowPane boxAttachments;   // Nơi chứa các nút tải file
    // -----------------------------------------

    @FXML private HBox boxSpamActions;
    @FXML private Button btnActionMain;
    @FXML private Button btnRestore;

    private Email email;
    private DashboardController dashboardController;
    private User currentUser;
    private SocketClient client = new SocketClient();

    public void setup(Email email, DashboardController dashboard, User user) {
        this.email = email;
        this.dashboardController = dashboard;
        this.currentUser = user;

        // 1. Hiển thị thông tin
        lblSubject.setText(email.getSubject());
        lblSender.setText(email.getSender());
        lblTime.setText(email.getCreatedAt()); // Đã sửa thành String ở bước trước
        txtContent.setText(email.getBody());

        // 2. --- [MỚI] GỌI HÀM HIỂN THỊ FILE ---
        renderAttachments();

        // 3. Xử lý logic nút bấm
        setupButtons();
    }

    // --- [MỚI] HÀM XỬ LÝ FILE ĐÍNH KÈM ---
    private void renderAttachments() {
        // Xóa các nút cũ (nếu có)
        boxAttachments.getChildren().clear();

        List<Attachment> list = email.getAttachments();

        // Nếu không có file đính kèm -> Ẩn khu vực này đi
        if (list == null || list.isEmpty()) {
            containerAttachments.setVisible(false);
            containerAttachments.setManaged(false); // Không chiếm diện tích
            return;
        }

        // Có file -> Hiện lên
        containerAttachments.setVisible(true);
        containerAttachments.setManaged(true);

        // Duyệt từng file để tạo nút tải xuống
        for (Attachment att : list) {
            // Tạo Hyperlink (giống đường dẫn web) để bấm vào
            Hyperlink link = new Hyperlink("⬇ " + att.getFileName());

            // Style cho đẹp
            link.setStyle("-fx-border-color: #bdc3c7; -fx-border-radius: 5; -fx-padding: 5; -fx-text-fill: #2980b9;");

            // Sự kiện khi bấm vào -> Tải file
            link.setOnAction(e -> downloadFile(att));

            // Thêm vào giao diện
            boxAttachments.getChildren().add(link);
        }
    }

    // --- [MỚI] HÀM TẢI FILE XUỐNG MÁY ---
    private void downloadFile(Attachment att) {
        if (att.getFileData() == null || att.getFileData().length == 0) {
            showAlert("Lỗi: File này bị rỗng hoặc lỗi dữ liệu!");
            return;
        }

        // Mở cửa sổ chọn nơi lưu (Save Dialog)
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Lưu file đính kèm");
        fileChooser.setInitialFileName(att.getFileName()); // Gợi ý tên file gốc

        // Lấy cửa sổ hiện tại để hiển thị Dialog
        Stage stage = (Stage) lblSubject.getScene().getWindow();
        File dest = fileChooser.showSaveDialog(stage);

        if (dest != null) {
            try (FileOutputStream fos = new FileOutputStream(dest)) {
                fos.write(att.getFileData()); // Ghi dữ liệu byte[] ra file thật
                showAlert("✅ Đã tải xuống thành công:\n" + dest.getAbsolutePath());
            } catch (Exception e) {
                e.printStackTrace();
                showAlert("❌ Lỗi khi lưu file: " + e.getMessage());
            }
        }
    }

    // --- HÀM LOGIC NÚT BẤM (TÁCH RA CHO GỌN) ---
    private void setupButtons() {
        boxSpamActions.setVisible(true);
        if (btnRestore != null) btnRestore.setVisible(false);

        String currentFolder = email.getFolder();

        if ("TRASH".equals(currentFolder)) {
            btnActionMain.setText("🗑️ Xóa vĩnh viễn");
            btnActionMain.setStyle("-fx-background-color: #c0392b; -fx-text-fill: white;");
            if (btnRestore != null) btnRestore.setVisible(true);

        } else if ("SENT".equals(dashboardController.getCurrentFolder())) {
            btnActionMain.setText("🗑️ Xóa");
            btnActionMain.setStyle("-fx-background-color: #e74c3c; -fx-text-fill: white;");

        } else {
            btnActionMain.setText("🗑️ Chuyển vào thùng rác");
            btnActionMain.setStyle("-fx-background-color: #e67e22; -fx-text-fill: white;");
        }
    }

    // --- CÁC HÀM CŨ GIỮ NGUYÊN ---
    @FXML
    public void handleReply() {
        String originalSender = email.getSender();
        String newSubject = "Re: " + email.getSubject();
        String quotedBody = "\n\n--- Vào lúc " + email.getCreatedAt() + ", " + originalSender + " đã viết: ---\n" + email.getBody();
        openComposeWindow(originalSender, newSubject, quotedBody);
    }

    @FXML
    public void handleForward() {
        String newSubject = "Fwd: " + email.getSubject();
        String quotedBody = "\n\n--- Thư chuyển tiếp từ " + email.getSender() + " ---\n" + email.getBody();
        openComposeWindow("", newSubject, quotedBody);
    }

    private void openComposeWindow(String to, String sub, String body) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/view/compose.fxml"));
            Parent root = loader.load();
            ComposeController ctrl = loader.getController();
            ctrl.setup(currentUser);
            ctrl.setPreFilledData(to, sub, body);
            Stage stage = new Stage();
            stage.setScene(new Scene(root));
            stage.setTitle(sub);
            stage.show();
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Lỗi: Không mở được cửa sổ soạn thảo.");
        }
    }

    @FXML
    public void handleDelete() {
        String currentFolder = email.getFolder();
        if ("TRASH".equals(currentFolder) || "SENT".equals(currentFolder)) {
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION, "Bạn chắc chắn muốn xóa vĩnh viễn?", ButtonType.YES, ButtonType.NO);
            confirm.showAndWait();
            if (confirm.getResult() == ButtonType.YES) {
                Response res = client.sendRequest(new Request("DELETE_MAIL", email.getId()));
                showAlertAndClose(res.message);
            }
        } else {
            Response res = client.sendRequest(new Request("MOVE_TO_TRASH", email.getId()));
            showAlertAndClose(res.message);
        }
    }

    @FXML public void handleRestore() {
        Response res = client.sendRequest(new Request("UNSPAM", email.getId()));
        showAlertAndClose("Đã khôi phục thư về Inbox!");
    }

    @FXML public void handleSummarize() {
        lblAiStatus.setText("🤖 AI đang đọc...");
        txtSummary.clear();
        new Thread(() -> {
            String result = SummarizerClient.summarize(email.getBody());
            Platform.runLater(() -> {
                txtSummary.setText(result);
                lblAiStatus.setText("✅ Hoàn tất!");
            });
        }).start();
    }

    private void showAlertAndClose(String msg) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, msg);
        alert.showAndWait();
        if (dashboardController != null) dashboardController.refreshTable();
        ((Stage) lblSubject.getScene().getWindow()).close();
    }

    private void showAlert(String msg) {
        new Alert(Alert.AlertType.INFORMATION, msg).showAndWait();
    }
}