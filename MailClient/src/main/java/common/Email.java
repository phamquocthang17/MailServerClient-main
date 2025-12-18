package common;

import java.io.Serializable;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

public class Email implements Serializable {
    private static final long serialVersionUID = 1L;

    private int id;
    private String sender;
    private String receiver;
    private String subject;
    private String body;
    private String folder; // INBOX, SENT, SPAM, TRASH
    private String createdAt;

    // --- MỚI THÊM: Danh sách file đính kèm ---
    // Khởi tạo sẵn ArrayList để không bị Null
    private List<Attachment> attachments = new ArrayList<>();

    public Email() {}

    public Email(String sender, String receiver, String subject, String body) {
        this.sender = sender;
        this.receiver = receiver;
        this.subject = subject;
        this.body = body;
    }

    // --- CÁC HÀM GETTER & SETTER ---

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getSender() { return sender; }
    public void setSender(String sender) { this.sender = sender; }

    public String getReceiver() { return receiver; }
    public void setReceiver(String receiver) { this.receiver = receiver; }

    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }

    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }

    public String getFolder() { return folder; }
    public void setFolder(String folder) { this.folder = folder; }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }
    // --- CÁC HÀM XỬ LÝ FILE ĐÍNH KÈM (MỚI) ---

    public List<Attachment> getAttachments() {
        return attachments;
    }

    public void setAttachments(List<Attachment> attachments) {
        this.attachments = attachments;
    }

    // Hàm tiện ích để thêm nhanh 1 file vào danh sách
    public void addAttachment(Attachment attachment) {
        if (this.attachments == null) {
            this.attachments = new ArrayList<>();
        }
        this.attachments.add(attachment);
    }

    @Override
    public String toString() {
        int fileCount = (attachments != null) ? attachments.size() : 0;
        return "[" + id + "] Từ: " + sender + " | " + subject + " (📎 " + fileCount + ")";
    }
}