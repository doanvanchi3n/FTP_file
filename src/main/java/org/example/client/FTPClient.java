package org.example.client;

import java.io.*;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.logging.Logger;
import org.example.common.FTPProtocol;
import org.example.common.FileInfo;

/**
 * FTP Client - xử lý kết nối và giao tiếp với server
 */
public class FTPClient {
    private static final Logger logger = Logger.getLogger(FTPClient.class.getName());
    private Socket controlSocket;
    private Socket dataSocket;
    private BufferedReader reader;
    private PrintWriter writer;
    private String currentDir;
    private boolean connected = false;
    @SuppressWarnings("unused")
    private String transferType = FTPProtocol.TYPE_BINARY;
    
    /**
     * Kết nối đến server
     */
    public boolean connect(String host, int port) {
        try {
            controlSocket = new Socket(host, port);
            reader = new BufferedReader(new InputStreamReader(controlSocket.getInputStream()));
            writer = new PrintWriter(controlSocket.getOutputStream(), true);
            
            // Đọc welcome message
            String response = reader.readLine();
            logger.info("Server: " + response);
            
            if (response != null && response.startsWith("220")) {
                connected = true;
                return true;
            }
        } catch (IOException e) {
            logger.severe("Lỗi kết nối: " + e.getMessage());
        }
        return false;
    }
    
    /**
     * Đăng nhập
     */
    public boolean login(String username, String password) {
        if (!connected) return false;
        
        try {
            sendCommand(FTPProtocol.CMD_USER + " " + username);
            String response = readResponse();
            
            if (response != null && response.startsWith("331")) {
                sendCommand(FTPProtocol.CMD_PASS + " " + password);
                response = readResponse();
                
                if (response != null && response.startsWith("230")) {
                    return true;
                }
            }
        } catch (IOException e) {
            logger.severe("Lỗi đăng nhập: " + e.getMessage());
        }
        return false;
    }
    
    /**
     * Lấy danh sách file/thư mục
     */
    public List<FileInfo> listFiles(String path) throws IOException {
        if (!connected) return new ArrayList<>();
        
        // Thiết lập passive mode
        if (!setupPassiveMode()) {
            throw new IOException("Không thể thiết lập passive mode");
        }
        
        sendCommand(FTPProtocol.CMD_LIST + (path != null ? " " + path : ""));
        String response = readResponse();
        
        if (!response.startsWith("150")) {
            throw new IOException("Lỗi: " + response);
        }
        
        // Đọc danh sách từ data connection
        List<FileInfo> files = new ArrayList<>();
        try (BufferedReader dataReader = new BufferedReader(new InputStreamReader(dataSocket.getInputStream()))) {
            String line;
            
            while ((line = dataReader.readLine()) != null && !line.trim().isEmpty()) {
                // Parse dòng: tên file, size, date
                String[] parts = line.trim().split("\\s+");
                if (parts.length >= 3) {
                    String name = parts[0];
                    String sizeStr = parts[1];
                    String dateStr = parts[2] + " " + (parts.length > 3 ? parts[3] : "");
                    
                    boolean isDir = "<DIR>".equals(sizeStr);
                    long size = isDir ? 0 : Long.parseLong(sizeStr);
                    
                    Date date;
                    try {
                        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
                        date = sdf.parse(dateStr);
                    } catch (Exception e) {
                        date = new Date();
                    }
                    
                    files.add(new FileInfo(name, size, isDir, date));
                }
            }
        }
        
        closeDataConnection();
        
        // Đọc response cuối
        response = readResponse();
        if (!response.startsWith("226")) {
            throw new IOException("Lỗi transfer: " + response);
        }
        
        return files;
    }
    
    /**
     * Tải file từ server
     */
    public boolean downloadFile(String remoteFile, String localPath, ProgressCallback callback) throws IOException {
        if (!connected) return false;
        
        if (!setupPassiveMode()) {
            throw new IOException("Không thể thiết lập passive mode");
        }
        
        sendCommand(FTPProtocol.CMD_RETR + " " + remoteFile);
        String response = readResponse();
        
        if (!response.startsWith("150")) {
            throw new IOException("Lỗi: " + response);
        }
        
        // Đọc file từ data connection
        long fileSize = getFileSize(remoteFile);
        
        try (InputStream dataIn = dataSocket.getInputStream();
             FileOutputStream fileOut = new FileOutputStream(localPath)) {
            
            byte[] buffer = new byte[8192];
            long totalBytes = 0;
            int bytesRead;
            
            while ((bytesRead = dataIn.read(buffer)) != -1) {
                fileOut.write(buffer, 0, bytesRead);
                totalBytes += bytesRead;
                
                if (callback != null && fileSize > 0) {
                    int progress = (int) ((totalBytes * 100) / fileSize);
                    callback.onProgress(progress, totalBytes, fileSize);
                }
            }
        }
        
        closeDataConnection();
        
        response = readResponse();
        return response.startsWith("226");
    }
    
    /**
     * Gửi file cho user khác
     */
    public boolean sendFileToUser(String localFile, String recipient, String filename, ProgressCallback callback) throws IOException {
        if (!connected) return false;
        
        Path filePath = Paths.get(localFile);
        if (!Files.exists(filePath)) {
            throw new IOException("File không tồn tại: " + localFile);
        }
        
        if (!setupPassiveMode()) {
            throw new IOException("Không thể thiết lập passive mode");
        }
        
        sendCommand(FTPProtocol.CMD_SEND_TO_USER + " " + recipient + ":" + filename);
        String response = readResponse();
        
        if (!response.startsWith("150")) {
            throw new IOException("Lỗi: " + response);
        }
        
        // Gửi file qua data connection
        long fileSize = Files.size(filePath);
        
        try (FileInputStream fileIn = new FileInputStream(localFile);
             OutputStream dataOut = dataSocket.getOutputStream()) {
            
            byte[] buffer = new byte[8192];
            long totalBytes = 0;
            int bytesRead;
            
            while ((bytesRead = fileIn.read(buffer)) != -1) {
                dataOut.write(buffer, 0, bytesRead);
                totalBytes += bytesRead;
                
                if (callback != null) {
                    int progress = (int) ((totalBytes * 100) / fileSize);
                    callback.onProgress(progress, totalBytes, fileSize);
                }
            }
            
            dataOut.flush();
        }
        
        closeDataConnection();
        
        response = readResponse();
        return response.startsWith("226");
    }
    
    /**
     * Lấy danh sách file đã nhận
     */
    public List<FileInfo> listReceivedFiles() throws IOException {
        if (!connected) return new ArrayList<>();
        
        if (!setupPassiveMode()) {
            throw new IOException("Không thể thiết lập passive mode");
        }
        
        sendCommand(FTPProtocol.CMD_LIST_RECEIVED);
        String response = readResponse();
        
        if (!response.startsWith("150")) {
            throw new IOException("Lỗi: " + response);
        }
        
        // Đọc danh sách từ data connection
        List<FileInfo> files = new ArrayList<>();
        try (BufferedReader dataReader = new BufferedReader(new InputStreamReader(dataSocket.getInputStream()))) {
            String line;
            
            while ((line = dataReader.readLine()) != null && !line.trim().isEmpty()) {
                // Parse dòng: filename, From: sender, date
                String[] parts = line.trim().split("\\s+");
                if (parts.length >= 1) {
                    String name = parts[0];
                    files.add(new FileInfo(name, 0, false, new Date()));
                }
            }
        }
        
        closeDataConnection();
        
        response = readResponse();
        if (!response.startsWith("226")) {
            throw new IOException("Lỗi transfer: " + response);
        }
        
        return files;
    }
    
    /**
     * Tải file đã nhận từ inbox
     */
    public boolean downloadReceivedFile(String filename, String localPath, ProgressCallback callback) throws IOException {
        if (!connected) return false;
        
        if (!setupPassiveMode()) {
            throw new IOException("Không thể thiết lập passive mode");
        }
        
        sendCommand(FTPProtocol.CMD_GET_RECEIVED + " " + filename);
        String response = readResponse();
        
        if (!response.startsWith("150")) {
            throw new IOException("Lỗi: " + response);
        }
        
        // Đọc file từ data connection
        try (InputStream dataIn = dataSocket.getInputStream();
             FileOutputStream fileOut = new FileOutputStream(localPath)) {
            
            byte[] buffer = new byte[8192];
            long totalBytes = 0;
            int bytesRead;
            
            while ((bytesRead = dataIn.read(buffer)) != -1) {
                fileOut.write(buffer, 0, bytesRead);
                totalBytes += bytesRead;
                
                if (callback != null) {
                    // Không có file size trước, chỉ hiển thị bytes đã tải
                    callback.onProgress(0, totalBytes, 0);
                }
            }
        }
        
        closeDataConnection();
        
        response = readResponse();
        return response.startsWith("226");
    }
    
    /**
     * Lấy danh sách user đang online
     */
    public List<String> listOnlineUsers() throws IOException {
        if (!connected) return new ArrayList<>();
        
        if (!setupPassiveMode()) {
            throw new IOException("Không thể thiết lập passive mode");
        }
        
        sendCommand(FTPProtocol.CMD_LIST_USERS);
        String response = readResponse();
        
        if (!response.startsWith("150")) {
            throw new IOException("Lỗi: " + response);
        }
        
        // Đọc danh sách từ data connection
        List<String> users = new ArrayList<>();
        try (BufferedReader dataReader = new BufferedReader(new InputStreamReader(dataSocket.getInputStream()))) {
            String line;
            
            while ((line = dataReader.readLine()) != null && !line.trim().isEmpty()) {
                users.add(line.trim());
            }
        }
        
        closeDataConnection();
        
        response = readResponse();
        if (!response.startsWith("226")) {
            throw new IOException("Lỗi transfer: " + response);
        }
        
        return users;
    }
    
    /**
     * Upload file lên server
     */
    public boolean uploadFile(String localFile, String remoteFile, ProgressCallback callback) throws IOException {
        if (!connected) return false;
        
        Path filePath = Paths.get(localFile);
        if (!Files.exists(filePath)) {
            throw new IOException("File không tồn tại: " + localFile);
        }
        
        if (!setupPassiveMode()) {
            throw new IOException("Không thể thiết lập passive mode");
        }
        
        sendCommand(FTPProtocol.CMD_STOR + " " + remoteFile);
        String response = readResponse();
        
        if (!response.startsWith("150")) {
            throw new IOException("Lỗi: " + response);
        }
        
        // Gửi file qua data connection
        long fileSize = Files.size(filePath);
        
        try (FileInputStream fileIn = new FileInputStream(localFile);
             OutputStream dataOut = dataSocket.getOutputStream()) {
            
            byte[] buffer = new byte[8192];
            long totalBytes = 0;
            int bytesRead;
            
            while ((bytesRead = fileIn.read(buffer)) != -1) {
                dataOut.write(buffer, 0, bytesRead);
                totalBytes += bytesRead;
                
                if (callback != null) {
                    int progress = (int) ((totalBytes * 100) / fileSize);
                    callback.onProgress(progress, totalBytes, fileSize);
                }
            }
            
            dataOut.flush();
        }
        
        closeDataConnection();
        
        response = readResponse();
        return response.startsWith("226");
    }
    
    /**
     * Xóa file trên server
     */
    public boolean deleteFile(String filename) throws IOException {
        if (!connected) return false;
        
        sendCommand(FTPProtocol.CMD_DELE + " " + filename);
        String response = readResponse();
        return response.startsWith("250");
    }
    
    /**
     * Đổi tên file trên server
     */
    public boolean renameFile(String oldName, String newName) throws IOException {
        if (!connected) return false;
        
        sendCommand(FTPProtocol.CMD_RNFR + " " + oldName);
        String response = readResponse();
        if (!response.startsWith("250")) {
            return false;
        }
        
        sendCommand(FTPProtocol.CMD_RNTO + " " + newName);
        response = readResponse();
        return response.startsWith("250");
    }
    
    /**
     * Thay đổi thư mục
     */
    public boolean changeDirectory(String path) throws IOException {
        if (!connected) return false;
        
        sendCommand(FTPProtocol.CMD_CWD + " " + path);
        String response = readResponse();
        if (response.startsWith("250")) {
            currentDir = path;
            return true;
        }
        return false;
    }
    
    /**
     * Lên thư mục cha
     */
    public boolean changeToParentDirectory() throws IOException {
        if (!connected) return false;
        
        sendCommand(FTPProtocol.CMD_CDUP);
        String response = readResponse();
        return response.startsWith("250");
    }
    
    /**
     * Lấy thư mục hiện tại
     */
    public String getCurrentDirectory() throws IOException {
        if (!connected) return null;
        
        sendCommand(FTPProtocol.CMD_PWD);
        String response = readResponse();
        if (response.startsWith("257")) {
            // Parse "257 "/path/to/dir""
            int start = response.indexOf('"');
            int end = response.lastIndexOf('"');
            if (start != -1 && end != -1) {
                return response.substring(start + 1, end);
            }
        }
        return currentDir;
    }
    
    /**
     * Thiết lập chế độ truyền
     */
    public void setTransferType(String type) throws IOException {
        sendCommand(FTPProtocol.CMD_TYPE + " " + type);
        readResponse();
        transferType = type;
    }
    
    /**
     * Ngắt kết nối
     */
    public void disconnect() {
        try {
            if (connected && writer != null) {
                sendCommand(FTPProtocol.CMD_QUIT);
                readResponse();
            }
        } catch (IOException e) {
            logger.warning("Lỗi khi disconnect: " + e.getMessage());
        } finally {
            closeDataConnection();
            try {
                if (reader != null) reader.close();
                if (writer != null) writer.close();
                if (controlSocket != null && !controlSocket.isClosed()) {
                    controlSocket.close();
                }
            } catch (IOException e) {
                logger.warning("Lỗi đóng connection: " + e.getMessage());
            }
            connected = false;
        }
    }
    
    private boolean setupPassiveMode() {
        try {
            sendCommand(FTPProtocol.CMD_PASV);
            String response = readResponse();
            
            if (!response.startsWith("227")) {
                return false;
            }
            
            // Parse passive mode response: 227 Entering Passive Mode (h1,h2,h3,h4,p1,p2)
            int start = response.indexOf('(');
            int end = response.indexOf(')');
            if (start == -1 || end == -1) {
                return false;
            }
            
            String[] parts = response.substring(start + 1, end).split(",");
            String host = parts[0] + "." + parts[1] + "." + parts[2] + "." + parts[3];
            int port = Integer.parseInt(parts[4]) * 256 + Integer.parseInt(parts[5]);
            
            dataSocket = new Socket(host, port);
            return true;
            
        } catch (Exception e) {
            logger.severe("Lỗi setup passive mode: " + e.getMessage());
            return false;
        }
    }
    
    private long getFileSize(String filename) {
        try {
            sendCommand(FTPProtocol.CMD_SIZE + " " + filename);
            String response = readResponse();
            if (response.startsWith("213")) {
                return Long.parseLong(response.substring(4).trim());
            }
        } catch (Exception e) {
            // Ignore
        }
        return 0;
    }
    
    private void sendCommand(String command) {
        writer.println(command);
        logger.info("Gửi: " + command);
    }
    
    private String readResponse() throws IOException {
        String response = reader.readLine();
        logger.info("Nhận: " + response);
        return response;
    }
    
    private void closeDataConnection() {
        try {
            if (dataSocket != null && !dataSocket.isClosed()) {
                dataSocket.close();
            }
        } catch (IOException e) {
            logger.warning("Lỗi đóng data connection: " + e.getMessage());
        }
        dataSocket = null;
    }
    
    public boolean isConnected() {
        return connected;
    }
    
    /**
     * Callback interface cho progress tracking
     */
    public interface ProgressCallback {
        void onProgress(int percent, long bytesTransferred, long totalBytes);
    }
}

