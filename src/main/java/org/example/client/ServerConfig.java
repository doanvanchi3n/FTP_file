package org.example.client;

import java.io.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Lưu trữ và quản lý thông tin server đã kết nối
 */
public class ServerConfig implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String host;
    private final int port;
    private final String username;
    private final String password; // Lưu dạng plain text (trong thực tế nên mã hóa)
    
    public ServerConfig(String host, int port, String username, String password) {
        this.host = host;
        this.port = port;
        this.username = username;
        this.password = password;
    }
    
    public String getHost() {
        return host;
    }
    
    public int getPort() {
        return port;
    }
    
    public String getUsername() {
        return username;
    }
    
    public String getPassword() {
        return password;
    }
    
    @Override
    public String toString() {
        return host + ":" + port + " (" + username + ")";
    }
    
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ServerConfig that = (ServerConfig) o;
        return port == that.port && Objects.equals(host, that.host) && Objects.equals(username, that.username);
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(host, port, username);
    }
    
    /**
     * Lưu danh sách config vào file
     */
    public static void saveConfigs(List<ServerConfig> configs, String filename) {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(filename))) {
            oos.writeObject(configs);
        } catch (IOException e) {
            System.err.println("Lỗi lưu config: " + e.getMessage());
        }
    }
    
    /**
     * Đọc danh sách config từ file
     */
    @SuppressWarnings("unchecked")
    public static List<ServerConfig> loadConfigs(String filename) {
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(filename))) {
            return (List<ServerConfig>) ois.readObject();
        } catch (FileNotFoundException e) {
            return new ArrayList<>();
        } catch (IOException e) {
            System.err.println("Lỗi đọc config: " + e.getMessage());
            return new ArrayList<>();
        } catch (ClassNotFoundException e) {
            System.err.println("Lỗi đọc config: " + e.getMessage());
            return new ArrayList<>();
        }
    }
}

