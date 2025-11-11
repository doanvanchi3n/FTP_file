package org.example.server;

import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.logging.Logger;
import org.example.common.FTPProtocol;
import org.example.server.UserManager.InboxFile;

/**
 * Xử lý kết nối từ một client
 */
public class ClientHandler implements Runnable {
    private static final Logger logger = Logger.getLogger(ClientHandler.class.getName());
    private final Socket controlSocket;
    private BufferedReader reader;
    private PrintWriter writer;
    private String currentUser;
    private String currentDir;
    private String transferType = FTPProtocol.TYPE_BINARY;
    private Socket dataSocket;
    private ServerSocket dataServerSocket;
    private Consumer<String> logCallback;
    
    public ClientHandler(Socket socket) {
        this.controlSocket = socket;
    }
    
    public void setLogCallback(Consumer<String> callback) {
        this.logCallback = callback;
    }
    
    private void log(String message) {
        logger.info(message);
        if (logCallback != null) {
            logCallback.accept(message);
        }
    }
    
    @Override
    public void run() {
        try {
            reader = new BufferedReader(new InputStreamReader(controlSocket.getInputStream()));
            writer = new PrintWriter(controlSocket.getOutputStream(), true);
            
            // Gửi welcome message
            sendResponse(FTPProtocol.REPLY_READY, "FTP Server Ready");
            
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                
                String[] parts = line.split("\\s+", 2);
                String command = parts[0].toUpperCase();
                String argument = parts.length > 1 ? parts[1] : "";
                
                logger.info("Nhận lệnh: " + command + " " + argument);
                
                switch (command) {
                    case FTPProtocol.CMD_USER:
                        handleUser(argument);
                        break;
                    case FTPProtocol.CMD_PASS:
                        handlePass(argument);
                        break;
                    case FTPProtocol.CMD_LIST:
                        handleList(argument);
                        break;
                    case FTPProtocol.CMD_PWD:
                        handlePwd();
                        break;
                    case FTPProtocol.CMD_CWD:
                        handleCwd(argument);
                        break;
                    case FTPProtocol.CMD_CDUP:
                        handleCdup();
                        break;
                    case FTPProtocol.CMD_RETR:
                        handleRetr(argument);
                        break;
                    case FTPProtocol.CMD_STOR:
                        handleStor(argument);
                        break;
                    case FTPProtocol.CMD_DELE:
                        handleDele(argument);
                        break;
                    case FTPProtocol.CMD_RNFR:
                        handleRnfr(argument);
                        break;
                    case FTPProtocol.CMD_RNTO:
                        handleRnto(argument);
                        break;
                    case FTPProtocol.CMD_TYPE:
                        handleType(argument);
                        break;
                    case FTPProtocol.CMD_PASV:
                        handlePasv();
                        break;
                    case FTPProtocol.CMD_QUIT:
                        handleQuit();
                        return;
                    case FTPProtocol.CMD_SEND_TO_USER:
                        handleSendToUser(argument);
                        break;
                    case FTPProtocol.CMD_LIST_RECEIVED:
                        handleListReceived();
                        break;
                    case FTPProtocol.CMD_GET_RECEIVED:
                        handleGetReceived(argument);
                        break;
                    case FTPProtocol.CMD_LIST_USERS:
                        handleListUsers();
                        break;
                    default:
                        sendResponse(FTPProtocol.REPLY_NOT_IMPLEMENTED, "Command not implemented");
                }
            }
        } catch (IOException e) {
            logger.warning("Lỗi xử lý client: " + e.getMessage());
        } finally {
            closeConnection();
        }
    }
    
    private void handleUser(String username) {
        // Luôn chấp nhận username (authenticate sẽ tự động tạo user mới nếu cần)
        currentUser = username;
        sendResponse(FTPProtocol.REPLY_USER_OK, "User name okay, need password");
    }
    
    private void handlePass(String password) {
        if (currentUser == null) {
            sendResponse(FTPProtocol.REPLY_NEED_PASSWORD, "Need username first");
            return;
        }
        
        if (UserManager.authenticate(currentUser, password)) {
            currentDir = UserManager.getUserHomeDir(currentUser);
            // Tạo thư mục nếu chưa tồn tại
            try {
                Files.createDirectories(Paths.get(currentDir));
            } catch (IOException e) {
                logger.warning("Không thể tạo thư mục home: " + e.getMessage());
            }
            UserManager.userLogin(currentUser);
            log("User " + currentUser + " đã đăng nhập");
            sendResponse(FTPProtocol.REPLY_LOGIN_OK, "Login successful");
        } else {
            sendResponse(FTPProtocol.REPLY_INVALID_USER, "Invalid username or password");
            currentUser = null;
        }
    }
    
    private void handleList(String argument) {
        if (!isAuthenticated()) return;
        
        try {
            Path dirPath = Paths.get(currentDir);
            if (argument != null && !argument.isEmpty()) {
                dirPath = resolvePath(argument);
            }
            
            if (!Files.exists(dirPath) || !Files.isDirectory(dirPath)) {
                sendResponse(FTPProtocol.REPLY_FILE_NOT_FOUND, "Directory not found");
                return;
            }
            
            sendResponse(FTPProtocol.REPLY_FILE_STATUS, "Opening ASCII mode data connection");
            
            // Gửi danh sách file
            StringBuilder list = new StringBuilder();
            File[] files = dirPath.toFile().listFiles();
            if (files != null) {
                SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
                for (File file : files) {
                    String name = file.getName();
                    String size = file.isDirectory() ? "<DIR>" : String.valueOf(file.length());
                    String date = sdf.format(new Date(file.lastModified()));
                    list.append(String.format("%-20s %15s %s\r\n", name, size, date));
                }
            }
            
            sendData(list.toString().getBytes());
            sendResponse(FTPProtocol.REPLY_TRANSFER_COMPLETE, "Transfer complete");
            
        } catch (IOException e) {
            sendResponse(FTPProtocol.REPLY_FILE_NOT_FOUND, "Error listing directory");
        }
    }
    
    private void handlePwd() {
        if (!isAuthenticated()) return;
        sendResponse(FTPProtocol.REPLY_PATHNAME_CREATED, "\"" + currentDir + "\"");
    }
    
    private void handleCwd(String path) {
        if (!isAuthenticated()) return;
        
        Path newPath = resolvePath(path);
        if (Files.exists(newPath) && Files.isDirectory(newPath)) {
            currentDir = newPath.toString();
            sendResponse(FTPProtocol.REPLY_FILE_ACTION_OK, "Directory changed");
        } else {
            sendResponse(FTPProtocol.REPLY_FILE_NOT_FOUND, "Directory not found");
        }
    }
    
    private void handleCdup() {
        if (!isAuthenticated()) return;
        
        Path parent = Paths.get(currentDir).getParent();
        if (parent != null) {
            currentDir = parent.toString();
            sendResponse(FTPProtocol.REPLY_FILE_ACTION_OK, "Directory changed");
        } else {
            sendResponse(FTPProtocol.REPLY_FILE_NOT_FOUND, "Cannot go up");
        }
    }
    
    private void handleRetr(String filename) {
        if (!isAuthenticated()) return;
        
        try {
            Path filePath = resolvePath(filename);
            File file = filePath.toFile();
            
            if (!file.exists() || file.isDirectory()) {
                sendResponse(FTPProtocol.REPLY_FILE_NOT_FOUND, "File not found");
                return;
            }
            
            sendResponse(FTPProtocol.REPLY_FILE_STATUS, "Opening " + transferType + " mode data connection");
            
            // Đọc và gửi file
            byte[] fileData = Files.readAllBytes(filePath);
            sendData(fileData);
            
            sendResponse(FTPProtocol.REPLY_TRANSFER_COMPLETE, "Transfer complete");
            
        } catch (IOException e) {
            sendResponse(FTPProtocol.REPLY_FILE_NOT_FOUND, "Error reading file");
        }
    }
    
    private void handleStor(String filename) {
        if (!isAuthenticated()) return;
        
        try {
            Path filePath = resolvePath(filename);
            
            sendResponse(FTPProtocol.REPLY_FILE_STATUS, "Opening " + transferType + " mode data connection");
            
            // Nhận và lưu file
            byte[] fileData = receiveData();
            Files.write(filePath, fileData);
            
            sendResponse(FTPProtocol.REPLY_TRANSFER_COMPLETE, "Transfer complete");
            
        } catch (IOException e) {
            sendResponse(FTPProtocol.REPLY_FILE_NOT_FOUND, "Error writing file");
        }
    }
    
    private void handleDele(String filename) {
        if (!isAuthenticated()) return;
        
        try {
            Path filePath = resolvePath(filename);
            File file = filePath.toFile();
            
            if (!file.exists() || file.isDirectory()) {
                sendResponse(FTPProtocol.REPLY_FILE_NOT_FOUND, "File not found");
                return;
            }
            
            if (file.delete()) {
                sendResponse(FTPProtocol.REPLY_FILE_ACTION_OK, "File deleted");
            } else {
                sendResponse(FTPProtocol.REPLY_ACCESS_DENIED, "Cannot delete file");
            }
            
        } catch (Exception e) {
            sendResponse(FTPProtocol.REPLY_FILE_NOT_FOUND, "Error deleting file");
        }
    }
    
    private String renameFrom;
    
    private void handleRnfr(String filename) {
        if (!isAuthenticated()) return;
        
        Path filePath = resolvePath(filename);
        if (Files.exists(filePath)) {
            renameFrom = filePath.toString();
            sendResponse(FTPProtocol.REPLY_FILE_ACTION_OK, "File exists, ready for destination name");
        } else {
            sendResponse(FTPProtocol.REPLY_FILE_NOT_FOUND, "File not found");
        }
    }
    
    private void handleRnto(String filename) {
        if (!isAuthenticated()) return;
        
        if (renameFrom == null) {
            sendResponse(FTPProtocol.REPLY_SYNTAX_ERROR, "RNFR required first");
            return;
        }
        
        try {
            Path fromPath = Paths.get(renameFrom);
            Path toPath = resolvePath(filename);
            
            Files.move(fromPath, toPath);
            sendResponse(FTPProtocol.REPLY_FILE_ACTION_OK, "File renamed");
            renameFrom = null;
            
        } catch (IOException e) {
            sendResponse(FTPProtocol.REPLY_FILE_NOT_FOUND, "Error renaming file");
        }
    }
    
    private void handleType(String type) {
        if (type.equalsIgnoreCase("A") || type.equalsIgnoreCase("ASCII")) {
            transferType = FTPProtocol.TYPE_ASCII;
            sendResponse(FTPProtocol.REPLY_COMMAND_OK, "Type set to ASCII");
        } else if (type.equalsIgnoreCase("I") || type.equalsIgnoreCase("BINARY")) {
            transferType = FTPProtocol.TYPE_BINARY;
            sendResponse(FTPProtocol.REPLY_COMMAND_OK, "Type set to Binary");
        } else {
            sendResponse(FTPProtocol.REPLY_SYNTAX_ERROR, "Invalid type");
        }
    }
    
    private void handlePasv() {
        if (!isAuthenticated()) return;
        
        try {
            if (dataServerSocket != null && !dataServerSocket.isClosed()) {
                dataServerSocket.close();
            }
            
            dataServerSocket = new ServerSocket(0);
            int port = dataServerSocket.getLocalPort();
            String host = controlSocket.getLocalAddress().getHostAddress();
            
            // Format: h1,h2,h3,h4,p1,p2
            String[] hostParts = host.split("\\.");
            int p1 = port / 256;
            int p2 = port % 256;
            
            String pasvResponse = String.format("(%s,%s,%s,%s,%d,%d)", 
                hostParts[0], hostParts[1], hostParts[2], hostParts[3], p1, p2);
            
            sendResponse(FTPProtocol.REPLY_ENTERING_PASSIVE, "Entering Passive Mode " + pasvResponse);
            
            // Chấp nhận kết nối data
            dataSocket = dataServerSocket.accept();
            
        } catch (IOException e) {
            sendResponse(FTPProtocol.REPLY_SYNTAX_ERROR, "Error entering passive mode");
        }
    }
    
    private void handleQuit() {
        if (currentUser != null) {
            UserManager.userLogout(currentUser);
            log("User " + currentUser + " đã đăng xuất");
        }
        sendResponse(FTPProtocol.REPLY_LOGOUT, "Goodbye");
        closeConnection();
    }
    
    private void handleSendToUser(String argument) {
        if (!isAuthenticated()) return;
        
        // Format: SENDTO recipient:filename
        String[] parts = argument.split(":", 2);
        if (parts.length != 2) {
            sendResponse(FTPProtocol.REPLY_SYNTAX_ERROR, "Syntax: SENDTO recipient:filename");
            return;
        }
        
        String recipient = parts[0].trim();
        String filename = parts[1].trim();
        
        if (!UserManager.isUserOnline(recipient)) {
            sendResponse(FTPProtocol.REPLY_FILE_NOT_FOUND, "User " + recipient + " is not online");
            return;
        }
        
        try {
            String inboxDir = UserManager.getUserInboxDir(recipient);
            Path targetPath = Paths.get(inboxDir, filename);
            
            sendResponse(FTPProtocol.REPLY_FILE_STATUS, "Opening " + transferType + " mode data connection");
            
            // Nhận file từ data connection
            byte[] fileData = receiveData();
            Files.write(targetPath, fileData);
            
            // Thêm vào inbox
            UserManager.addToInbox(recipient, filename, currentUser);
            
            log("User " + currentUser + " đã gửi file " + filename + " cho " + recipient);
            sendResponse(FTPProtocol.REPLY_TRANSFER_COMPLETE, "File sent to " + recipient);
            
        } catch (IOException e) {
            sendResponse(FTPProtocol.REPLY_FILE_NOT_FOUND, "Error sending file: " + e.getMessage());
        }
    }
    
    private void handleListReceived() {
        if (!isAuthenticated()) return;
        
        try {
            List<InboxFile> inboxFiles = UserManager.getInboxFiles(currentUser);
            
            sendResponse(FTPProtocol.REPLY_FILE_STATUS, "Opening ASCII mode data connection");
            
            // Gửi danh sách file
            StringBuilder list = new StringBuilder();
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            for (InboxFile file : inboxFiles) {
                list.append(String.format("%-30s %-20s %s\r\n", 
                    file.getFilename(), 
                    "From: " + file.getSender(),
                    sdf.format(file.getReceivedDate())));
            }
            
            sendData(list.toString().getBytes());
            sendResponse(FTPProtocol.REPLY_TRANSFER_COMPLETE, "Transfer complete");
            
        } catch (IOException e) {
            sendResponse(FTPProtocol.REPLY_FILE_NOT_FOUND, "Error listing received files");
        }
    }
    
    private void handleGetReceived(String filename) {
        if (!isAuthenticated()) return;
        
        try {
            String inboxDir = UserManager.getUserInboxDir(currentUser);
            Path filePath = Paths.get(inboxDir, filename);
            File file = filePath.toFile();
            
            if (!file.exists() || file.isDirectory()) {
                sendResponse(FTPProtocol.REPLY_FILE_NOT_FOUND, "File not found in inbox");
                return;
            }
            
            sendResponse(FTPProtocol.REPLY_FILE_STATUS, "Opening " + transferType + " mode data connection");
            
            // Đọc và gửi file
            byte[] fileData = Files.readAllBytes(filePath);
            sendData(fileData);
            
            log("User " + currentUser + " đã tải file " + filename + " từ inbox");
            sendResponse(FTPProtocol.REPLY_TRANSFER_COMPLETE, "Transfer complete");
            
        } catch (IOException e) {
            sendResponse(FTPProtocol.REPLY_FILE_NOT_FOUND, "Error reading file");
        }
    }
    
    private void handleListUsers() {
        if (!isAuthenticated()) return;
        
        try {
            Set<String> onlineUsers = UserManager.getOnlineUsers();
            
            sendResponse(FTPProtocol.REPLY_FILE_STATUS, "Opening ASCII mode data connection");
            
            // Gửi danh sách user
            StringBuilder list = new StringBuilder();
            for (String user : onlineUsers) {
                if (!user.equals(currentUser)) {
                    list.append(user).append("\r\n");
                }
            }
            
            sendData(list.toString().getBytes());
            sendResponse(FTPProtocol.REPLY_TRANSFER_COMPLETE, "Transfer complete");
            
        } catch (IOException e) {
            sendResponse(FTPProtocol.REPLY_FILE_NOT_FOUND, "Error listing users");
        }
    }
    
    private void sendData(byte[] data) throws IOException {
        if (dataSocket == null || dataSocket.isClosed()) {
            throw new IOException("Data connection not established");
        }
        
        OutputStream out = dataSocket.getOutputStream();
        out.write(data);
        out.flush();
        closeDataConnection();
    }
    
    private byte[] receiveData() throws IOException {
        if (dataSocket == null || dataSocket.isClosed()) {
            throw new IOException("Data connection not established");
        }
        
        InputStream in = dataSocket.getInputStream();
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] data = new byte[8192];
        int bytesRead;
        
        while ((bytesRead = in.read(data)) != -1) {
            buffer.write(data, 0, bytesRead);
        }
        
        closeDataConnection();
        return buffer.toByteArray();
    }
    
    private void closeDataConnection() {
        try {
            if (dataSocket != null && !dataSocket.isClosed()) {
                dataSocket.close();
            }
            if (dataServerSocket != null && !dataServerSocket.isClosed()) {
                dataServerSocket.close();
            }
        } catch (IOException e) {
            logger.warning("Lỗi đóng data connection: " + e.getMessage());
        }
        dataSocket = null;
        dataServerSocket = null;
    }
    
    private Path resolvePath(String path) {
        Path filePath = Paths.get(path);
        if (filePath.isAbsolute()) {
            // Kiểm tra xem path có nằm trong thư mục home không (bảo mật)
            String homeDir = UserManager.getUserHomeDir(currentUser);
            String absPath = filePath.normalize().toString();
            if (!absPath.startsWith(homeDir)) {
                return Paths.get(currentDir, path).normalize();
            }
            return filePath.normalize();
        }
        return Paths.get(currentDir, path).normalize();
    }
    
    private boolean isAuthenticated() {
        if (currentUser == null || currentDir == null) {
            sendResponse(FTPProtocol.REPLY_INVALID_USER, "Not logged in");
            return false;
        }
        return true;
    }
    
    private void sendResponse(int code, String message) {
        writer.println(code + " " + message);
        logger.info("Gửi: " + code + " " + message);
    }
    
    private void closeConnection() {
        try {
            closeDataConnection();
            if (reader != null) reader.close();
            if (writer != null) writer.close();
            if (controlSocket != null && !controlSocket.isClosed()) {
                controlSocket.close();
            }
        } catch (IOException e) {
            logger.warning("Lỗi đóng connection: " + e.getMessage());
        }
    }
}

