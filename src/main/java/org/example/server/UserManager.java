package org.example.server;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Quản lý người dùng và xác thực
 */
public class UserManager {
    private static final Map<String, String> users = new HashMap<>();
    private static final Map<String, String> userHomeDirs = new HashMap<>();
    private static final Set<String> onlineUsers = ConcurrentHashMap.newKeySet();
    private static final Map<String, List<InboxFile>> userInboxes = new ConcurrentHashMap<>();
    
    static {
        // User mặc định đơn giản
        users.put("admin", "admin");
        users.put("user", "user");
        
        // Thiết lập thư mục home cho mỗi user
        userHomeDirs.put("admin", System.getProperty("user.home") + "/ftp_server/admin");
        userHomeDirs.put("user", System.getProperty("user.home") + "/ftp_server/user");
    }
    
    /**
     * Xác thực người dùng - cho phép tạo user tự động nếu chưa tồn tại
     */
    public static boolean authenticate(String username, String password) {
        if (username == null || username.trim().isEmpty()) {
            return false;
        }
        
        // Nếu user chưa tồn tại, tự động tạo với password được cung cấp
        if (!users.containsKey(username)) {
            users.put(username, password);
            userHomeDirs.put(username, System.getProperty("user.home") + "/ftp_server/" + username);
            try {
                java.nio.file.Files.createDirectories(java.nio.file.Paths.get(userHomeDirs.get(username)));
            } catch (Exception e) {
                // Ignore
            }
        }
        
        String storedPassword = users.get(username);
        return storedPassword != null && storedPassword.equals(password);
    }
    
    /**
     * Lấy thư mục home của user
     */
    public static String getUserHomeDir(String username) {
        return userHomeDirs.getOrDefault(username, System.getProperty("user.home") + "/ftp_server");
    }
    
    /**
     * Thêm user mới
     */
    public static void addUser(String username, String password, String homeDir) {
        users.put(username, password);
        if (homeDir != null && !homeDir.isEmpty()) {
            userHomeDirs.put(username, homeDir);
        }
    }
    
    /**
     * Kiểm tra user có tồn tại không
     */
    public static boolean userExists(String username) {
        return users.containsKey(username);
    }
    
    /**
     * Đăng ký user đang online
     */
    public static void userLogin(String username) {
        onlineUsers.add(username);
        // Tạo thư mục inbox nếu chưa có
        String inboxDir = getUserInboxDir(username);
        try {
            Files.createDirectories(Paths.get(inboxDir));
        } catch (Exception e) {
            // Ignore
        }
    }
    
    /**
     * Đăng xuất user
     */
    public static void userLogout(String username) {
        onlineUsers.remove(username);
    }
    
    /**
     * Lấy danh sách user đang online
     */
    public static Set<String> getOnlineUsers() {
        return new HashSet<>(onlineUsers);
    }
    
    /**
     * Kiểm tra user có đang online không
     */
    public static boolean isUserOnline(String username) {
        return onlineUsers.contains(username);
    }
    
    /**
     * Lấy thư mục inbox của user
     */
    public static String getUserInboxDir(String username) {
        return getUserHomeDir(username) + "/inbox";
    }
    
    /**
     * Thêm file vào inbox của user
     */
    public static void addToInbox(String recipient, String filename, String sender) {
        String inboxDir = getUserInboxDir(recipient);
        try {
            Files.createDirectories(Paths.get(inboxDir));
            if (!userInboxes.containsKey(recipient)) {
                userInboxes.put(recipient, new ArrayList<>());
            }
            userInboxes.get(recipient).add(new InboxFile(filename, sender, new Date()));
        } catch (Exception e) {
            // Ignore
        }
    }
    
    /**
     * Lấy danh sách file trong inbox
     */
    public static List<InboxFile> getInboxFiles(String username) {
        List<InboxFile> files = userInboxes.getOrDefault(username, new ArrayList<>());
        // Cập nhật từ thư mục thực tế
        String inboxDir = getUserInboxDir(username);
        try {
            Path inboxPath = Paths.get(inboxDir);
            if (Files.exists(inboxPath)) {
                File[] actualFiles = inboxPath.toFile().listFiles();
                if (actualFiles != null) {
                    List<InboxFile> actualList = new ArrayList<>();
                    for (File file : actualFiles) {
                        if (file.isFile()) {
                            // Tìm sender từ tên file hoặc metadata
                            String sender = "Unknown";
                            for (InboxFile inboxFile : files) {
                                if (inboxFile.getFilename().equals(file.getName())) {
                                    sender = inboxFile.getSender();
                                    break;
                                }
                            }
                            actualList.add(new InboxFile(file.getName(), sender, new Date(file.lastModified())));
                        }
                    }
                    userInboxes.put(username, actualList);
                    return actualList;
                }
            }
        } catch (Exception e) {
            // Ignore
        }
        return files;
    }
    
    /**
     * Lớp đại diện cho file trong inbox
     */
    public static class InboxFile {
        private String filename;
        private String sender;
        private Date receivedDate;
        
        public InboxFile(String filename, String sender, Date receivedDate) {
            this.filename = filename;
            this.sender = sender;
            this.receivedDate = receivedDate;
        }
        
        public String getFilename() {
            return filename;
        }
        
        public String getSender() {
            return sender;
        }
        
        public Date getReceivedDate() {
            return receivedDate;
        }
    }
}

