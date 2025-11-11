package org.example.common;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * Lớp chứa thông tin về file/thư mục
 */
public class FileInfo {
    private String name;
    private long size;
    private boolean isDirectory;
    private Date lastModified;
    private String permissions;
    
    public FileInfo(String name, long size, boolean isDirectory, Date lastModified) {
        this.name = name;
        this.size = size;
        this.isDirectory = isDirectory;
        this.lastModified = lastModified;
    }
    
    public FileInfo(File file) {
        this.name = file.getName();
        this.size = file.length();
        this.isDirectory = file.isDirectory();
        this.lastModified = new Date(file.lastModified());
    }
    
    public String getName() {
        return name;
    }
    
    public void setName(String name) {
        this.name = name;
    }
    
    public long getSize() {
        return size;
    }
    
    public void setSize(long size) {
        this.size = size;
    }
    
    public boolean isDirectory() {
        return isDirectory;
    }
    
    public void setDirectory(boolean directory) {
        isDirectory = directory;
    }
    
    public Date getLastModified() {
        return lastModified;
    }
    
    public void setLastModified(Date lastModified) {
        this.lastModified = lastModified;
    }
    
    public String getPermissions() {
        return permissions;
    }
    
    public void setPermissions(String permissions) {
        this.permissions = permissions;
    }
    
    public String getFormattedSize() {
        if (isDirectory) {
            return "<DIR>";
        }
        if (size < 1024) {
            return size + " B";
        } else if (size < 1024 * 1024) {
            return String.format("%.2f KB", size / 1024.0);
        } else {
            return String.format("%.2f MB", size / (1024.0 * 1024.0));
        }
    }
    
    public String getFormattedDate() {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        return sdf.format(lastModified);
    }
    
    @Override
    public String toString() {
        return name + (isDirectory ? "/" : "");
    }
}

