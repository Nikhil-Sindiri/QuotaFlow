package com.quotaflow.core;

public class BackupFormatException extends RuntimeException {
    public BackupFormatException(String message) {
        super(message);
    }

    public BackupFormatException(String message, Throwable cause) {
        super(message, cause);
    }
}
