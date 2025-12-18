package client.voice;

import org.vosk.Model;
import org.vosk.Recognizer;

public class VoskMicTest {

    public static void main(String[] args) {
        // --- THÊM DÒNG NÀY VÀO ĐẦU TIÊN ---
        // Nó bắt buộc JNA không được dùng thư viện cũ có sẵn trong máy
        System.setProperty("jna.nosys", "true");
        // -----------------------------------

        try {
            System.out.println("Đang load model...");
            // Đảm bảo đường dẫn model đúng
            Model model = new Model("models/vosk-model-vn-0.4");
            System.out.println("Model load xong!");

            AudioCapture capture = new AudioCapture();
            capture.start();
            System.out.println("Micro STARTED!");

            Recognizer recognizer = new Recognizer(model, 16000);

            byte[] buffer = new byte[4096];
            System.out.println("=== BẮT ĐẦU THU ÂM ===");

            long start = System.currentTimeMillis();
            while (System.currentTimeMillis() - start < 10000) { // Test 10 giây
                int n = capture.read(buffer);
                if (n > 0) {
                    if (recognizer.acceptWaveForm(buffer, n)) {
                        System.out.println("[FINAL] " + recognizer.getFinalResult());
                    } else {
                        System.out.println("[PARTIAL] " + recognizer.getPartialResult());
                    }
                }
            }

            capture.stop();
            recognizer.close();
            model.close();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}