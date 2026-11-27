package com.yihanhui.topic.common;

public final class ErrorCode {
    public static final int BAD_REQUEST = 40001;
    public static final int UNAUTHORIZED = 40101;
    public static final int FORBIDDEN = 40301;
    public static final int NOT_FOUND = 40401;
    public static final int CONFLICT = 40901;
    public static final int UNPROCESSABLE = 42201;
    public static final int TOO_MANY = 42901;
    public static final int SERVER_ERROR = 50000;

    private ErrorCode() {
    }
}
