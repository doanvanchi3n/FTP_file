package org.example.server;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.logging.Logger;

/**
 * FTP Server chính - hỗ trợ multi-threading
 */
public class FTPServer {
    private static final Logger logger = Logger.getLogger(FTPServer.class.getName());
    private ServerSocket serverSocket;
    private final ExecutorService threadPool;
    private boolean isRunning = false;
    private final int port;
    private Consumer<String> logCallback;
    
    public FTPServer(int port) {
        this.port = port;
        this.threadPool = Executors.newCachedThreadPool();
    }
    
    public void setLogCallback(Consumer<String> callback) {
        this.logCallback = callback;
    }
    
    private void log(String message) {
        logger.info(message);
        System.out.println(message);
        if (logCallback != null) {
            logCallback.accept(message);
        }
    }
    
    public void start() {
        try {
            serverSocket = new ServerSocket(port);
            isRunning = true;
            log("FTP Server đã khởi động trên cổng " + port);
            log("Đang chờ kết nối từ client...");
            
            while (isRunning) {
                try {
                    Socket clientSocket = serverSocket.accept();
                    String clientInfo = "Client kết nối từ: " + clientSocket.getRemoteSocketAddress();
                    logger.info(clientInfo);
                    log(clientInfo);
                    
                    // Xử lý mỗi client trong một thread riêng
                    ClientHandler handler = new ClientHandler(clientSocket);
                    handler.setLogCallback(this::log);
                    threadPool.execute(handler);
                } catch (IOException e) {
                    if (isRunning) {
                        String errorMsg = "Lỗi chấp nhận kết nối: " + e.getMessage();
                        logger.warning(errorMsg);
                        log(errorMsg);
                    }
                }
            }
        } catch (IOException e) {
            String errorMsg = "Lỗi khởi động server trên cổng " + port + ": " + e.getMessage();
            logger.severe(errorMsg);
            log(errorMsg);
            if (port < 1024) {
                log("Lưu ý: Cổng < 1024 yêu cầu quyền quản trị. Hãy thử cổng khác (ví dụ: 2121)");
            }
            e.printStackTrace();
            isRunning = false;
        }
    }
    
    public void stop() {
        isRunning = false;
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
            threadPool.shutdown();
            log("FTP Server đã dừng");
        } catch (IOException e) {
            String errorMsg = "Lỗi khi dừng server: " + e.getMessage();
            logger.severe(errorMsg);
            log(errorMsg);
        }
    }
    
    public static void main(String[] args) {
        int port = 2121; // Đổi mặc định sang 2121 để tránh cần quyền admin
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                System.out.println("Cổng không hợp lệ, sử dụng cổng mặc định: 2121");
            }
        }
        
        FTPServer server = new FTPServer(port);
        
        // Thêm shutdown hook để dừng server đúng cách
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("\nĐang dừng server...");
            server.stop();
        }));
        
        server.start();
    }
}

