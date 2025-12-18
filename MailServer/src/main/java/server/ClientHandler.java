package server;

import common.Email;
import common.Request;
import common.Response;
import common.User;
import server.service.MailService;
import server.service.UserService;

import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.util.List;

public class ClientHandler implements Runnable {
    private Socket socket;
    private UserService userService;
    private MailService mailService;

    public ClientHandler(Socket socket) {
        this.socket = socket;
        this.userService = new UserService();
        this.mailService = new MailService();
    }

    @Override
    public void run() {
        try (
                ObjectOutputStream out = new ObjectOutputStream(socket.getOutputStream());
                ObjectInputStream in = new ObjectInputStream(socket.getInputStream())
        ) {
            while (true) {
                // Đọc request từ Client
                Request req = (Request) in.readObject();
                Response res = null;

                System.out.println("📩 Server nhận lệnh: " + req.type);

                switch (req.type) {
                    // 1. ĐĂNG NHẬP
                    case "LOGIN":
                        User uLog = (User) req.data;
                        User userResult = userService.login(uLog.getUsername(), uLog.getPassword());
                        if (userResult != null) {
                            res = new Response(true, "Đăng nhập thành công!", userResult);
                        } else {
                            res = new Response(false, "Sai tài khoản hoặc mật khẩu!", null);
                        }
                        break;

                    // 2. ĐĂNG KÝ
                    case "REGISTER":
                        User uReg = (User) req.data;
                        boolean isReg = userService.register(uReg);
                        res = new Response(isReg, isReg ? "Đăng ký thành công!" : "Tên đăng nhập đã tồn tại!", null);
                        break;

                    // 3. GỬI THƯ (Sửa lại tên lệnh cho khớp ComposeController)
                    case "SEND_EMAIL":
                        Email mailToSend = (Email) req.data;
                        String status = mailService.sendEmail(mailToSend);

                        if ("OK".equals(status)) {
                            res = new Response(true, "Gửi thư thành công!", null);
                        } else if ("SPAM_DETECTED".equals(status)) {
                            res = new Response(true, "Đã gửi (Cảnh báo: Thư bị AI chặn vào Spam)", null);
                        } else if ("USER_NOT_FOUND".equals(status)) {
                            res = new Response(false, "Gửi thất bại: Người nhận không tồn tại", null);
                        } else {
                            res = new Response(false, "Lỗi Server: " + status, null);
                        }
                        break;

                    // 4. LẤY DANH SÁCH THƯ
                    case "GET_EMAILS":
                        String[] params = (String[]) req.data; // [username, folderName]
                        List<Email> emails = mailService.getEmails(params[0], params[1]);
                        res = new Response(true, "Lấy danh sách thành công", emails);
                        break;

                    // 5. CHUYỂN VÀO THÙNG RÁC (Xóa mềm) - Mới thêm
                    case "MOVE_TO_TRASH":
                        int idTrash = (Integer) req.data;
                        boolean moved = mailService.moveToTrash(idTrash);
                        res = new Response(moved, moved ? "Đã chuyển vào thùng rác" : "Lỗi xử lý", null);
                        break;

                    // 6. XÓA VĨNH VIỄN
                    case "DELETE_MAIL":
                        int idDel = (Integer) req.data;
                        boolean isDeleted = mailService.deleteEmail(idDel);
                        res = new Response(isDeleted, isDeleted ? "Đã xóa vĩnh viễn!" : "Lỗi xóa thư", null);
                        break;

                    // 7. KHÔI PHỤC TỪ SPAM/TRASH (UNSPAM)
                    case "UNSPAM":
                        int idRestore = (Integer) req.data;
                        // Trong MailService, bạn có thể dùng chung hàm restoreEmail hoặc markNotSpam
                        boolean restored = mailService.restoreEmail(idRestore);
                        res = new Response(restored, restored ? "Đã khôi phục về Hộp thư đến!" : "Lỗi khôi phục", null);
                        break;

                    case "EXIT":
                        System.out.println("Client ngắt kết nối.");
                        return;

                    default:
                        res = new Response(false, "Lệnh không hợp lệ: " + req.type, null);
                }

                // Gửi phản hồi về Client
                out.writeObject(res);
                out.flush();
            }
        } catch (Exception e) {
            System.out.println("Client đã ngắt kết nối đột ngột.");
        }
    }
}