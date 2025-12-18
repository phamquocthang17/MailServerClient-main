package common;

import java.io.Serializable;

public class Attachment implements Serializable {
    private static final long serialVersionUID = 1L;

    private String fileName;      // Tên hiển thị
    private String serverFilePath; // Đường dẫn trên server (dùng khi load về)
    private byte[] fileData;      // Dữ liệu file (dùng khi gửi đi)

    // Constructor để gửi đi (Client -> Server)
    public Attachment(String fileName, byte[] fileData) {
        this.fileName = fileName;
        this.fileData = fileData;
    }

    // Constructor để tải về (Server -> Client)
    public Attachment(String fileName, String serverFilePath, byte[] fileData) {
        this.fileName = fileName;
        this.serverFilePath = serverFilePath;
        this.fileData = fileData;
    }

    // Getters
    public String getFileName() { return fileName; }
    public byte[] getFileData() { return fileData; }
    public void setFileData(byte[] data) { this.fileData = data; }
    public String getServerFilePath() { return serverFilePath; }
}