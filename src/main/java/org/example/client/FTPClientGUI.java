package org.example.client;

import java.awt.*;
import java.io.File;
import java.io.IOException;
import javax.swing.*;

/**
 * Giao diện người dùng đơn giản cho FTP Client
 */
public class FTPClientGUI extends JFrame {
    
    private final FTPClient ftpClient;
    
    // Components
    private JTextField hostField;
    private JTextField portField;
    private JTextField usernameField;
    private JPasswordField passwordField;
    private JButton connectButton;
    private JButton selectFileButton;
    private JButton uploadButton;
    private JTextField recipientField;
    private JButton downloadButton;
    private JButton refreshReceivedButton;
    private JButton selectSaveFolderButton;
    private JLabel selectedFileLabel;
    private JLabel saveFolderLabel;
    private JProgressBar progressBar;
    private JLabel statusLabel;
    private JTextArea logArea;
    private JList<String> receivedFilesList;
    private DefaultListModel<String> receivedFilesModel;
    
    private File selectedFile;
    private File saveFolder;
    private boolean connected = false;
    
    public FTPClientGUI() {
        ftpClient = new FTPClient();
        initializeGUI();
    }
    
    private void initializeGUI() {
        setTitle("FTP Client - Đơn giản");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout());
        
        // Panel đăng nhập
        JPanel loginPanel = createLoginPanel();
        add(loginPanel, BorderLayout.NORTH);
        
        // Panel chọn file và upload
        JPanel filePanel = createFilePanel();
        add(filePanel, BorderLayout.CENTER);
        
        // Panel log và status
        JPanel statusPanel = createStatusPanel();
        add(statusPanel, BorderLayout.SOUTH);
        
        setSize(600, 500);
        setLocationRelativeTo(null);
    }
    
    private JPanel createLoginPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        panel.setBorder(BorderFactory.createTitledBorder("Đăng nhập"));
        
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.anchor = GridBagConstraints.WEST;
        
        // IP/Host
        gbc.gridx = 0; gbc.gridy = 0;
        panel.add(new JLabel("IP/Host:"), gbc);
        gbc.gridx = 1;
        hostField = new JTextField("localhost", 15);
        panel.add(hostField, gbc);
        
        // Port
        gbc.gridx = 2;
        panel.add(new JLabel("Port:"), gbc);
        gbc.gridx = 3;
        portField = new JTextField("2121", 5);
        panel.add(portField, gbc);
        
        // Username
        gbc.gridx = 0; gbc.gridy = 1;
        panel.add(new JLabel("Username:"), gbc);
        gbc.gridx = 1;
        usernameField = new JTextField("admin", 15);
        panel.add(usernameField, gbc);
        
        // Password
        gbc.gridx = 2;
        panel.add(new JLabel("Password:"), gbc);
        gbc.gridx = 3;
        passwordField = new JPasswordField("admin", 15);
        panel.add(passwordField, gbc);
        
        // Connect button
        gbc.gridx = 4; gbc.gridy = 0;
        gbc.gridheight = 2;
        connectButton = new JButton("Kết nối");
        connectButton.addActionListener(e -> connectToServer());
        panel.add(connectButton, gbc);
        
        return panel;
    }
    
    private JPanel createFilePanel() {
        JPanel panel = new JPanel(new GridLayout(2, 1, 5, 5));
        
        // Panel Upload
        JPanel uploadPanel = new JPanel(new BorderLayout());
        uploadPanel.setBorder(BorderFactory.createTitledBorder("Gửi file cho user khác"));
        
        JPanel uploadInputPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        uploadInputPanel.add(new JLabel("Người nhận:"));
        recipientField = new JTextField(15);
        recipientField.setEnabled(false);
        uploadInputPanel.add(recipientField);
        
        selectFileButton = new JButton("Chọn file");
        selectFileButton.setEnabled(false);
        selectFileButton.addActionListener(e -> selectFile());
        uploadInputPanel.add(selectFileButton);
        
        uploadButton = new JButton("Gửi file");
        uploadButton.setEnabled(false);
        uploadButton.addActionListener(e -> sendFileToUser());
        uploadInputPanel.add(uploadButton);
        
        uploadPanel.add(uploadInputPanel, BorderLayout.NORTH);
        
        selectedFileLabel = new JLabel("Chưa chọn file");
        selectedFileLabel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        uploadPanel.add(selectedFileLabel, BorderLayout.CENTER);
        
        // Panel Download - File đã nhận
        JPanel downloadPanel = new JPanel(new BorderLayout());
        downloadPanel.setBorder(BorderFactory.createTitledBorder("File đã nhận"));
        
        JPanel downloadButtonPanel = new JPanel(new FlowLayout());
        refreshReceivedButton = new JButton("Làm mới");
        refreshReceivedButton.setEnabled(false);
        refreshReceivedButton.addActionListener(e -> refreshReceivedFiles());
        downloadButtonPanel.add(refreshReceivedButton);
        
        selectSaveFolderButton = new JButton("Chọn thư mục lưu");
        selectSaveFolderButton.setEnabled(false);
        selectSaveFolderButton.addActionListener(e -> selectSaveFolder());
        downloadButtonPanel.add(selectSaveFolderButton);
        
        downloadButton = new JButton("Tải file đã chọn");
        downloadButton.setEnabled(false);
        downloadButton.addActionListener(e -> downloadReceivedFile());
        downloadButtonPanel.add(downloadButton);
        
        downloadPanel.add(downloadButtonPanel, BorderLayout.NORTH);
        
        // Danh sách file đã nhận
        receivedFilesModel = new DefaultListModel<>();
        receivedFilesList = new JList<>(receivedFilesModel);
        receivedFilesList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        JScrollPane receivedScroll = new JScrollPane(receivedFilesList);
        receivedScroll.setPreferredSize(new Dimension(0, 150));
        downloadPanel.add(receivedScroll, BorderLayout.CENTER);
        
        saveFolderLabel = new JLabel("Chưa chọn thư mục lưu");
        saveFolderLabel.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));
        downloadPanel.add(saveFolderLabel, BorderLayout.SOUTH);
        
        panel.add(uploadPanel);
        panel.add(downloadPanel);
        
        return panel;
    }
    
    private JPanel createStatusPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        
        // Status label
        statusLabel = new JLabel("Chưa kết nối");
        panel.add(statusLabel, BorderLayout.NORTH);
        
        // Progress bar
        progressBar = new JProgressBar(0, 100);
        progressBar.setStringPainted(true);
        progressBar.setString("Sẵn sàng");
        panel.add(progressBar, BorderLayout.CENTER);
        
        // Log area
        logArea = new JTextArea(3, 40);
        logArea.setEditable(false);
        JScrollPane logScroll = new JScrollPane(logArea);
        panel.add(new JLabel("Log:"), BorderLayout.WEST);
        panel.add(logScroll, BorderLayout.SOUTH);
        
        return panel;
    }
    
    private void connectToServer() {
        String host = hostField.getText().trim();
        String portStr = portField.getText().trim();
        String username = usernameField.getText().trim();
        String password = new String(passwordField.getPassword());
        
        if (host.isEmpty() || portStr.isEmpty() || username.isEmpty()) {
            showMessage("Vui lòng điền đầy đủ thông tin", "Lỗi", JOptionPane.ERROR_MESSAGE);
            return;
        }
        
        int port;
        try {
            port = Integer.parseInt(portStr);
        } catch (NumberFormatException e) {
            showMessage("Cổng không hợp lệ", "Lỗi", JOptionPane.ERROR_MESSAGE);
            return;
        }
        
        connectButton.setEnabled(false);
        statusLabel.setText("Đang kết nối...");
        
        new Thread(() -> {
            try {
                if (ftpClient.connect(host, port)) {
                    if (ftpClient.login(username, password)) {
                        SwingUtilities.invokeLater(() -> {
                            connected = true;
                            statusLabel.setText("Đã kết nối");
                            connectButton.setEnabled(false);
                            selectFileButton.setEnabled(true);
                            recipientField.setEnabled(true);
                            selectSaveFolderButton.setEnabled(true);
                            refreshReceivedButton.setEnabled(true);
                            log("Kết nối thành công");
                            refreshReceivedFiles();
                        });
                    } else {
                        SwingUtilities.invokeLater(() -> {
                            statusLabel.setText("Đăng nhập thất bại");
                            connectButton.setEnabled(true);
                            showMessage("Sai username hoặc password", "Lỗi", JOptionPane.ERROR_MESSAGE);
                            log("Đăng nhập thất bại");
                        });
                    }
                } else {
                    SwingUtilities.invokeLater(() -> {
                        statusLabel.setText("Kết nối thất bại");
                        connectButton.setEnabled(true);
                        showMessage("Không thể kết nối đến server", "Lỗi", JOptionPane.ERROR_MESSAGE);
                        log("Kết nối thất bại");
                    });
                }
            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> {
                    statusLabel.setText("Lỗi: " + e.getMessage());
                    connectButton.setEnabled(true);
                    showMessage("Lỗi: " + e.getMessage(), "Lỗi", JOptionPane.ERROR_MESSAGE);
                    log("Lỗi: " + e.getMessage());
                });
            }
        }).start();
    }
    
    private void selectFile() {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
        
        int result = fileChooser.showOpenDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            selectedFile = fileChooser.getSelectedFile();
            selectedFileLabel.setText("File đã chọn: " + selectedFile.getName());
            uploadButton.setEnabled(true);
            log("Đã chọn file: " + selectedFile.getName());
        }
    }
    
    private void sendFileToUser() {
        String recipient = recipientField.getText().trim();
        if (recipient.isEmpty()) {
            showMessage("Vui lòng nhập tên người nhận", "Thông báo", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        
        if (selectedFile == null || !connected) {
            showMessage("Vui lòng chọn file và đảm bảo đã kết nối", "Thông báo", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        
        String fileName = selectedFile.getName();
        
        new Thread(() -> {
            try {
                SwingUtilities.invokeLater(() -> {
                    statusLabel.setText("Đang gửi: " + fileName + " cho " + recipient);
                    progressBar.setValue(0);
                    uploadButton.setEnabled(false);
                });
                
                ftpClient.sendFileToUser(selectedFile.getAbsolutePath(), recipient, fileName,
                    (percent, bytesTransferred, totalBytes) -> {
                        SwingUtilities.invokeLater(() -> {
                            progressBar.setValue(percent);
                            progressBar.setString(percent + "% - " +
                                formatBytes(bytesTransferred) + " / " + formatBytes(totalBytes));
                        });
                    });
                
                SwingUtilities.invokeLater(() -> {
                    statusLabel.setText("Gửi thành công: " + fileName + " cho " + recipient);
                    progressBar.setValue(100);
                    progressBar.setString("Hoàn thành");
                    uploadButton.setEnabled(true);
                    log("Đã gửi file: " + fileName + " cho " + recipient);
                });
            } catch (IOException e) {
                SwingUtilities.invokeLater(() -> {
                    statusLabel.setText("Lỗi gửi file");
                    uploadButton.setEnabled(true);
                    showMessage("Lỗi: " + e.getMessage(), "Lỗi", JOptionPane.ERROR_MESSAGE);
                    log("Lỗi: " + e.getMessage());
                });
            }
        }).start();
    }
    
    private void refreshReceivedFiles() {
        if (!connected) return;
        
        new Thread(() -> {
            try {
                var files = ftpClient.listReceivedFiles();
                SwingUtilities.invokeLater(() -> {
                    receivedFilesModel.clear();
                    for (var file : files) {
                        receivedFilesModel.addElement(file.getName());
                    }
                    log("Đã làm mới danh sách file đã nhận: " + files.size() + " file");
                });
            } catch (IOException e) {
                SwingUtilities.invokeLater(() -> {
                    showMessage("Lỗi: " + e.getMessage(), "Lỗi", JOptionPane.ERROR_MESSAGE);
                    log("Lỗi làm mới: " + e.getMessage());
                });
            }
        }).start();
    }
    
    private void selectSaveFolder() {
        JFileChooser folderChooser = new JFileChooser();
        folderChooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        
        if (saveFolder != null) {
            folderChooser.setCurrentDirectory(saveFolder);
        }
        
        int result = folderChooser.showOpenDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            saveFolder = folderChooser.getSelectedFile();
            saveFolderLabel.setText("Thư mục lưu: " + saveFolder.getAbsolutePath());
            downloadButton.setEnabled(true);
            log("Đã chọn thư mục lưu: " + saveFolder.getAbsolutePath());
        }
    }
    
    private void downloadReceivedFile() {
        String selected = receivedFilesList.getSelectedValue();
        if (selected == null) {
            showMessage("Vui lòng chọn file cần tải", "Thông báo", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        
        if (saveFolder == null || !connected) {
            showMessage("Vui lòng chọn thư mục lưu và đảm bảo đã kết nối", "Thông báo", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        
        File saveFile = new File(saveFolder, selected);
        
        // Kiểm tra file đã tồn tại
        if (saveFile.exists()) {
            int confirm = JOptionPane.showConfirmDialog(this,
                "File đã tồn tại. Bạn có muốn ghi đè không?",
                "Xác nhận", JOptionPane.YES_NO_OPTION);
            if (confirm != JOptionPane.YES_OPTION) {
                return;
            }
        }
        
        new Thread(() -> {
            try {
                SwingUtilities.invokeLater(() -> {
                    statusLabel.setText("Đang tải: " + selected);
                    progressBar.setValue(0);
                    downloadButton.setEnabled(false);
                });
                
                ftpClient.downloadReceivedFile(selected, saveFile.getAbsolutePath(),
                    (percent, bytesTransferred, totalBytes) -> {
                        SwingUtilities.invokeLater(() -> {
                            if (totalBytes > 0) {
                                progressBar.setValue(percent);
                                progressBar.setString(percent + "% - " +
                                    formatBytes(bytesTransferred) + " / " + formatBytes(totalBytes));
                            } else {
                                progressBar.setString(formatBytes(bytesTransferred) + " đã tải");
                            }
                        });
                    });
                
                SwingUtilities.invokeLater(() -> {
                    statusLabel.setText("Tải thành công: " + selected);
                    progressBar.setValue(100);
                    progressBar.setString("Hoàn thành");
                    downloadButton.setEnabled(true);
                    log("Đã tải file: " + selected + " -> " + saveFile.getAbsolutePath());
                });
            } catch (IOException e) {
                SwingUtilities.invokeLater(() -> {
                    statusLabel.setText("Lỗi tải file");
                    downloadButton.setEnabled(true);
                    showMessage("Lỗi: " + e.getMessage(), "Lỗi", JOptionPane.ERROR_MESSAGE);
                    log("Lỗi: " + e.getMessage());
                });
            }
        }).start();
    }
    
    private void log(String message) {
        logArea.append("[" + new java.text.SimpleDateFormat("HH:mm:ss").format(new java.util.Date()) + "] " + message + "\n");
        logArea.setCaretPosition(logArea.getDocument().getLength());
    }
    
    private void showMessage(String message, String title, int type) {
        JOptionPane.showMessageDialog(this, message, title, type);
    }
    
    private String formatBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.2f KB", bytes / 1024.0);
        return String.format("%.2f MB", bytes / (1024.0 * 1024.0));
    }
    
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (ClassNotFoundException | InstantiationException | IllegalAccessException | UnsupportedLookAndFeelException e) {
                // Use default look and feel
            }
            new FTPClientGUI().setVisible(true);
        });
    }
}
