package org.example.common;

/**
 * Định nghĩa các hằng số và mã lệnh cho giao thức FTP
 */
public class FTPProtocol {
    // Mã lệnh
    public static final String CMD_USER = "USER";
    public static final String CMD_PASS = "PASS";
    public static final String CMD_LIST = "LIST";
    public static final String CMD_PWD = "PWD";
    public static final String CMD_CWD = "CWD";
    public static final String CMD_CDUP = "CDUP";
    public static final String CMD_RETR = "RETR";
    public static final String CMD_STOR = "STOR";
    public static final String CMD_DELE = "DELE";
    public static final String CMD_RNFR = "RNFR";
    public static final String CMD_RNTO = "RNTO";
    public static final String CMD_QUIT = "QUIT";
    public static final String CMD_PASV = "PASV";
    public static final String CMD_PORT = "PORT";
    public static final String CMD_TYPE = "TYPE";
    public static final String CMD_SIZE = "SIZE";
    public static final String CMD_MKD = "MKD";
    public static final String CMD_RMD = "RMD";
    public static final String CMD_SEND_TO_USER = "SENDTO";
    public static final String CMD_LIST_RECEIVED = "LISTRECV";
    public static final String CMD_GET_RECEIVED = "GETRECV";
    public static final String CMD_LIST_USERS = "LISTUSERS";
    
    // Mã phản hồi
    public static final int REPLY_READY = 220;
    public static final int REPLY_USER_OK = 331;
    public static final int REPLY_LOGIN_OK = 230;
    public static final int REPLY_LOGOUT = 221;
    public static final int REPLY_FILE_ACTION_OK = 250;
    public static final int REPLY_PATHNAME_CREATED = 257;
    public static final int REPLY_PASSIVE_MODE = 227;
    public static final int REPLY_ENTERING_PASSIVE = 227;
    public static final int REPLY_FILE_STATUS = 150;
    public static final int REPLY_TRANSFER_COMPLETE = 226;
    public static final int REPLY_COMMAND_OK = 200;
    public static final int REPLY_NOT_IMPLEMENTED = 502;
    public static final int REPLY_FILE_NOT_FOUND = 550;
    public static final int REPLY_ACCESS_DENIED = 550;
    public static final int REPLY_INVALID_USER = 530;
    public static final int REPLY_NEED_PASSWORD = 503;
    public static final int REPLY_SYNTAX_ERROR = 500;
    
    // Chế độ truyền
    public static final String TYPE_ASCII = "A";
    public static final String TYPE_BINARY = "I";
    
    // Ký tự phân cách
    public static final String DELIMITER = " ";
    public static final String LINE_END = "\r\n";
    
    private FTPProtocol() {}
}

