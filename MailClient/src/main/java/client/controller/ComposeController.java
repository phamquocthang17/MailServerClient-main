package client.controller;

import client.SocketClient;
import client.voice.AudioCapture;
import client.voice.VoskService;
import client.voice.VoiceInputListener;
import common.Attachment;
import common.Email;
import common.Request;
import common.Response;
import common.User;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

public class ComposeController {
    @FXML private TextField txtTo, txtSubject;
    @FXML private TextArea txtBody;
    @FXML private Label lblStatus;
    @FXML private Label lblFileName;

    private User currentUser;
    private SocketClient client = new SocketClient();

    // Biến cho Voice
    private boolean micOn = false;
    private AudioCapture capture;
    private VoskService vosk;

    // Biến cho File đính kèm
    private List<File> selectedFiles = new ArrayList<>();

    public void setup(User user) {
        this.currentUser = user;
        setupVoice(); // Tách hàm setup voice ra cho gọn
    }

    // --- ĐÂY LÀ HÀM BẠN ĐANG THIẾU ---
    public void setPreFilledData(String to, String subject, String body) {
        // Điền người nhận (nếu có)
        if (to != null && !to.isEmpty()) {
            txtTo.setText(to);
            // Nếu là Reply thì khóa ô người nhận lại (tùy chọn)
            // txtTo.setDisable(true);
        }

        // Điền tiêu đề
        if (subject != null) {
            txtSubject.setText(subject);
        }

        // Điền nội dung (Thường dùng cho Forward/Reply)
        if (body != null) {
            txtBody.setText("\n\n" + body); // Chừa dòng trống ở trên để viết
            // Đưa con trỏ nháy về đầu dòng
            Platform.runLater(() -> txtBody.positionCaret(0));
        }
    }
    // ------------------------------------

    private void setupVoice() {
        vosk = new VoskService(new VoiceInputListener() {
            @Override
            public void onStatus(String status) {
                Platform.runLater(() -> lblStatus.setText(status));
            }

            @Override
            public void onPartial(String text) {
                Platform.runLater(() -> lblStatus.setText("🎤 " + text));
            }

            @Override
            public void onFinal(String text) {
                Platform.runLater(() -> {
                    txtBody.insertText(txtBody.getCaretPosition(), " " + text + " ");
                    lblStatus.setText("");
                });
            }

            @Override
            public void onError(Exception e) {
                e.printStackTrace();
                Platform.runLater(() -> lblStatus.setText("❌ Lỗi Voice: " + e.getMessage()));
            }
        });
    }

    @FXML
    public void handleAttach() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Chọn file đính kèm");
        List<File> files = fileChooser.showOpenMultipleDialog(txtTo.getScene().getWindow());

        if (files != null) {
            selectedFiles.addAll(files);
            StringBuilder names = new StringBuilder();
            for (File f : selectedFiles) {
                names.append("📎 ").append(f.getName()).append("  ");
            }
            lblFileName.setText(names.toString());
        }
    }

    @FXML
    public void handleVoice() {
        if (!micOn) {
            micOn = true;
            Platform.runLater(() -> lblStatus.setText("🔄 Đang tải model..."));

            new Thread(() -> {
                try {
                    // LƯU Ý: Sửa lại đường dẫn này đúng với máy của bạn
                    String modelPath = "models/vosk-model-vn-0.4";
                    vosk.loadModel(modelPath);

                    capture = new AudioCapture();
                    vosk.startRecognition(capture);
                    Platform.runLater(() -> lblStatus.setText("🎤 Đang nghe..."));
                } catch (Exception e) {
                    e.printStackTrace();
                    micOn = false;
                    Platform.runLater(() -> lblStatus.setText("❌ Lỗi Mic/Model"));
                }
            }).start();
        } else {
            micOn = false;
            try { vosk.stopRecognition(); } catch (Exception ignored) {}
            try { if (capture != null) capture.stop(); } catch (Exception ignored) {}
            Platform.runLater(() -> lblStatus.setText("⏹ Đã dừng."));
        }
    }

    @FXML
    public void handleSend() {
        if (txtTo.getText().trim().isEmpty() || txtSubject.getText().trim().isEmpty()) {
            showAlert("Lỗi", "Thiếu người nhận hoặc chủ đề!");
            return;
        }

        Email email = new Email(
                currentUser.getUsername(),
                txtTo.getText(),
                txtSubject.getText(),
                txtBody.getText()
        );

        // Đính kèm file
        if (!selectedFiles.isEmpty()) {
            for (File file : selectedFiles) {
                try {
                    byte[] fileData = Files.readAllBytes(file.toPath());
                    email.addAttachment(new Attachment(file.getName(), fileData));
                } catch (Exception e) {
                    showAlert("Lỗi", "Không đọc được file: " + file.getName());
                    return;
                }
            }
        }

        Response res = client.sendRequest(new Request("SEND_EMAIL", email));
        if (res.success) {
            showAlert("Thành công", "Đã gửi thư!");
            handleCancel();
        } else {
            showAlert("Thất bại", res.message);
        }
    }

    @FXML
    public void handleCancel() {
        if (micOn) {
            try { vosk.stopRecognition(); if (capture != null) capture.stop(); } catch (Exception ignored) {}
        }
        ((Stage) txtTo.getScene().getWindow()).close();
    }

    private void showAlert(String title, String content) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}