package server.service;

import common.Attachment;
import common.Email;
import server.DatabaseConnection;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.file.Files;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class MailService {

    // Thư mục lưu file đính kèm trên Server
    private static final String STORAGE_DIR = "server_storage/";

    public MailService() {
        // Tự động tạo thư mục nếu chưa có
        File dir = new File(STORAGE_DIR);
        if (!dir.exists()) {
            dir.mkdirs();
        }
    }

    // --- 1. GỬI EMAIL (LƯU FILE XUỐNG Ổ CỨNG + DB) ---
    public String sendEmail(Email email) {
        // Kiểm tra spam giả lập (hoặc gọi AI thật ở đây)
        boolean isSpam = email.getSubject().toLowerCase().contains("virus") ||
                email.getBody().toLowerCase().contains("trúng thưởng");
        String folder = isSpam ? "SPAM" : "INBOX";

        Connection conn = null;
        PreparedStatement psEmail = null;
        PreparedStatement psFile = null;
        ResultSet rs = null;

        try {
            conn = DatabaseConnection.getConnection();
            conn.setAutoCommit(false); // 🔥 BẮT ĐẦU TRANSACTION

            // A. Insert vào bảng emails
            String sqlEmail = "INSERT INTO emails(sender, receiver, subject, body, folder, created_at) VALUES(?, ?, ?, ?, ?, CURRENT_TIMESTAMP) RETURNING id";
            psEmail = conn.prepareStatement(sqlEmail);
            psEmail.setString(1, email.getSender());
            psEmail.setString(2, email.getReceiver());
            psEmail.setString(3, email.getSubject());
            psEmail.setString(4, email.getBody());
            psEmail.setString(5, folder);

            rs = psEmail.executeQuery();
            int emailId = 0;
            if (rs.next()) {
                emailId = rs.getInt(1);
            }

            // B. Xử lý File đính kèm (Nếu có)
            if (email.getAttachments() != null && !email.getAttachments().isEmpty()) {
                String sqlFile = "INSERT INTO attachments(email_id, file_name, server_file_path) VALUES(?, ?, ?)";
                psFile = conn.prepareStatement(sqlFile);

                for (Attachment att : email.getAttachments()) {
                    // 1. Tạo tên file unique để lưu trên ổ cứng server
                    String savedName = System.currentTimeMillis() + "_" + att.getFileName();
                    File serverFile = new File(STORAGE_DIR + savedName);

                    // 2. Ghi byte[] ra file vật lý
                    try (FileOutputStream fos = new FileOutputStream(serverFile)) {
                        fos.write(att.getFileData());
                    }

                    // 3. Insert thông tin vào bảng attachments
                    psFile.setInt(1, emailId);
                    psFile.setString(2, att.getFileName()); // Tên gốc (hiển thị)
                    psFile.setString(3, savedName);         // Tên lưu trên đĩa
                    psFile.addBatch();
                }
                psFile.executeBatch();
            }

            conn.commit(); // ✅ LƯU THÀNH CÔNG
            return isSpam ? "SPAM_DETECTED" : "OK";

        } catch (Exception e) {
            e.printStackTrace();
            try { if (conn != null) conn.rollback(); } catch (SQLException ex) {} // Hoàn tác nếu lỗi
            return "ERROR: " + e.getMessage();
        } finally {
            closeQuietly(rs, psEmail, psFile, conn);
        }
    }

    // --- 2. LẤY DANH SÁCH EMAIL (KHÔNG LỖI COLUMN NOT FOUND) ---
    public List<Email> getEmails(String username, String folderType) {
        List<Email> list = new ArrayList<>();
        String sql;

        // Xây dựng SQL dựa trên folder
        if ("SENT".equals(folderType)) {
            sql = "SELECT * FROM emails WHERE sender = ? ORDER BY created_at DESC";
        } else if ("TRASH".equals(folderType)) {
            // Thùng rác: Lấy thư người này nhận hoặc gửi mà đang ở folder TRASH
            sql = "SELECT * FROM emails WHERE (receiver = ? OR sender = ?) AND folder = 'TRASH' ORDER BY created_at DESC";
        } else {
            // Inbox, Spam...
            sql = "SELECT * FROM emails WHERE receiver = ? AND folder = ? ORDER BY created_at DESC";
        }

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            if ("TRASH".equals(folderType)) {
                ps.setString(1, username);
                ps.setString(2, username);
            } else if ("SENT".equals(folderType)) {
                ps.setString(1, username);
            } else {
                ps.setString(1, username);
                ps.setString(2, folderType);
            }

            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                Email e = new Email();
                e.setId(rs.getInt("id"));
                e.setSender(rs.getString("sender"));
                e.setReceiver(rs.getString("receiver"));
                e.setSubject(rs.getString("subject"));
                e.setBody(rs.getString("body"));
                e.setFolder(rs.getString("folder"));
                e.setCreatedAt(rs.getString("created_at")); // Lưu ý: Database trả về Timestamp -> String

                e.setAttachments(getAttachmentsForEmail(e.getId()));

                list.add(e);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return list;
    }

    // --- 3. HÀM PHỤ: LẤY FILE ĐÍNH KÈM TỪ BẢNG ATTACHMENTS ---
    private List<Attachment> getAttachmentsForEmail(int emailId) {
        List<Attachment> attachments = new ArrayList<>();
        String sql = "SELECT file_name, server_file_path FROM attachments WHERE email_id = ?";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, emailId);
            ResultSet rs = ps.executeQuery();

            while (rs.next()) {
                String fileName = rs.getString("file_name");
                String serverPath = rs.getString("server_file_path");

                // Đọc file từ ổ cứng Server lên RAM để gửi về Client
                File file = new File(STORAGE_DIR + serverPath);
                byte[] data = null;

                if (file.exists()) {
                    try {
                        data = Files.readAllBytes(file.toPath());
                    } catch (Exception ex) {
                        System.err.println("Lỗi đọc file: " + serverPath);
                    }
                }

                // Giả sử Attachment có constructor (fileName, fileData)
                // Nếu constructor của bạn là (fileName, fileData), hãy dùng dòng dưới:
                attachments.add(new Attachment(fileName, data));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return attachments;
    }

    // --- CÁC HÀM TIỆN ÍCH KHÁC ---
    public boolean deleteEmail(int id) {
        return executeUpdate("DELETE FROM emails WHERE id = ?", id);
    }

    public boolean moveToTrash(int id) {
        return executeUpdate("UPDATE emails SET folder = 'TRASH' WHERE id = ?", id);
    }

    public boolean restoreEmail(int id) {
        // Khôi phục về INBOX
        return executeUpdate("UPDATE emails SET folder = 'INBOX' WHERE id = ?", id);
    }

    private boolean executeUpdate(String sql, int id) {
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    private void closeQuietly(AutoCloseable... resources) {
        for (AutoCloseable res : resources) {
            try { if (res != null) res.close(); } catch (Exception ignored) {}
        }
    }
}