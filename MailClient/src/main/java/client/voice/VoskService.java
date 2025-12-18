package client.voice;

import org.vosk.Model;
import org.vosk.Recognizer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class VoskService {

    private Recognizer recognizer;
    private Model model;
    private final VoiceInputListener listener;
    private volatile boolean running = false;
    private Thread captureThread;

    public VoskService(VoiceInputListener listener) {
        this.listener = listener;
    }

    public void loadModel(String path) {
        try {
            listener.onStatus("🔄 Đang tải Model...");
            // Lưu ý: Đảm bảo path đúng (ví dụ: "models/vosk-model-vn-0.4")
            model = new Model(path);
            listener.onStatus("✅ Model OK.");
        } catch (Exception e) {
            listener.onError(e);
        }
    }

    public void startRecognition(AudioCapture capture) {
        if (model == null) {
            listener.onStatus("❌ Chưa load Model!");
            return;
        }

        try {
            capture.start();
            // Tạo recognizer VỚI TỐC ĐỘ 16000 (Khớp với AudioCapture)
            recognizer = new Recognizer(model, 16000);

            running = true;
            listener.onStatus("🎤 Đang nghe...");

            captureThread = new Thread(() -> {
                byte[] buffer = new byte[4096];

                try {
                    while (running) {
                        int n = capture.read(buffer);

                        if (n > 0) {
                            // Truyền âm thanh vào Vosk
                            boolean isFinal = recognizer.acceptWaveForm(buffer, n);

                            if (isFinal) {
                                String result = recognizer.getFinalResult();
                                String text = parse(result);
                                if (!text.isEmpty()) listener.onFinal(text);
                            } else {
                                String partial = recognizer.getPartialResult();
                                String text = parse(partial);
                                if (!text.isEmpty()) listener.onPartial(text);
                            }
                        }
                    }
                } catch (Exception e) {
                    if (running) { // Chỉ báo lỗi nếu không phải do người dùng bấm tắt
                        e.printStackTrace();
                        listener.onError(e);
                    }
                }
            });

            captureThread.setDaemon(true);
            captureThread.start();

        } catch (Exception e) {
            listener.onError(e);
        }
    }

    public void stopRecognition() {
        running = false;
        listener.onStatus("⏹ Đã dừng.");

        // Đóng dọn dẹp
        try {
            if (recognizer != null) {
                recognizer.close();
                recognizer = null;
            }
        } catch (Exception ignored) {}
    }

    // Regex tối ưu để lấy nội dung text
    private String parse(String json) {
        if (json == null) return "";
        // Tìm pattern: "text" : "nội dung" HOẶC "partial" : "nội dung"
        Pattern p = Pattern.compile("\"(?:text|partial)\"\\s*:\\s*\"(.*?)\"");
        Matcher m = p.matcher(json);
        if (m.find()) {
            return m.group(1);
        }
        return "";
    }
}