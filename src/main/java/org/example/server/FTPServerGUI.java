package org.example.server;

import java.awt.*;
import java.text.SimpleDateFormat;
import java.util.Date;
import javax.swing.*;

/**
 * Giao diện người dùng cho FTP Server
 */
public class FTPServerGUI extends JFrame {
    private FTPServer server;
    private JTextArea logArea;
    private JButton startButton;
    private JButton stopButton;
    private JTextField portField;
    private JLabel statusLabel;
    private boolean isRunning = false;
    private Thread serverThread;
    
    public FTPServerGUI() {
        initializeGUI();
        // Tự động khởi động server khi mở
        SwingUtilities.invokeLater(() -> {
            startServer();
        });
    }
    
    private void initializeGUI() {
        setTitle("FTP Server - Quản lý");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout());
        
        // Panel cấu hình
        JPanel configPanel = createConfigPanel();
        add(configPanel, BorderLayout.NORTH);
        
        // Panel log
        JPanel logPanel = createLogPanel();
        add(logPanel, BorderLayout.CENTER);
        
        // Panel status
        JPanel statusPanel = createStatusPanel();
        add(statusPanel, BorderLayout.SOUTH);
        
        setSize(800, 600);
        setLocationRelativeTo(null);
    }
    
    private JPanel createConfigPanel() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        panel.setBorder(BorderFactory.createTitledBorder("Cấu hình Server"));
        
        panel.add(new JLabel("Port:"));
        portField = new JTextField("2121", 10);
        panel.add(portField);
        
        startButton = new JButton("Khởi động Server");
        startButton.addActionListener(e -> startServer());
        panel.add(startButton);
        
        stopButton = new JButton("Dừng Server");
        stopButton.setEnabled(false);
        stopButton.addActionListener(e -> stopServer());
        panel.add(stopButton);
        
        return panel;
    }
    
    private JPanel createLogPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createTitledBorder("Log Server"));
        
        logArea = new JTextArea();
        logArea.setEditable(false);
        logArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JScrollPane scrollPane = new JScrollPane(logArea);
        scrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_ALWAYS);
        
        panel.add(scrollPane, BorderLayout.CENTER);
        
        // Nút xóa log
        JButton clearButton = new JButton("Xóa Log");
        clearButton.addActionListener(e -> logArea.setText(""));
        panel.add(clearButton, BorderLayout.SOUTH);
        
        return panel;
    }
    
    private JPanel createStatusPanel() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        statusLabel = new JLabel("Server chưa khởi động");
        statusLabel.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
        panel.add(statusLabel);
        
        return panel;
    }
    
    private void startServer() {
        if (isRunning) {
            showMessage("Server đang chạy", "Thông báo", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        
        int port;
        try {
            port = Integer.parseInt(portField.getText().trim());
            if (port < 1 || port > 65535) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException e) {
            showMessage("Cổng không hợp lệ (1-65535)", "Lỗi", JOptionPane.ERROR_MESSAGE);
            return;
        }
        
        portField.setEnabled(false);
        startButton.setEnabled(false);
        stopButton.setEnabled(true);
        
        server = new FTPServer(port);
        server.setLogCallback(this::log);
        
        serverThread = new Thread(() -> {
            isRunning = true;
            SwingUtilities.invokeLater(() -> {
                statusLabel.setText("Server đang chạy trên cổng " + port);
                statusLabel.setForeground(Color.GREEN);
            });
            server.start();
        });
        serverThread.setDaemon(true);
        serverThread.start();
        
        log("Server đã khởi động trên cổng " + port);
    }
    
    private void stopServer() {
        if (!isRunning || server == null) {
            return;
        }
        
        server.stop();
        isRunning = false;
        
        portField.setEnabled(true);
        startButton.setEnabled(true);
        stopButton.setEnabled(false);
        
        statusLabel.setText("Server đã dừng");
        statusLabel.setForeground(Color.RED);
        log("Server đã dừng");
    }
    
    public void log(String message) {
        SwingUtilities.invokeLater(() -> {
            String timestamp = new SimpleDateFormat("HH:mm:ss").format(new Date());
            logArea.append("[" + timestamp + "] " + message + "\n");
            logArea.setCaretPosition(logArea.getDocument().getLength());
        });
    }
    
    private void showMessage(String message, String title, int type) {
        JOptionPane.showMessageDialog(this, message, title, type);
    }
    
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (ClassNotFoundException | InstantiationException | IllegalAccessException | UnsupportedLookAndFeelException e) {
                // Use default look and feel
            }
            new FTPServerGUI().setVisible(true);
        });
    }
}

