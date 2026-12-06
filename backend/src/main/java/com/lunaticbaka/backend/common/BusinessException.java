package com.lunaticbaka.backend.common;

/**
 * 业务异常基类：携带标准 HTTP/业务状态码与可读中文错误信息
 */
public class BusinessException extends RuntimeException {

    private final int code;

    public BusinessException(String message) {
        this(400, message);
    }

    public BusinessException(int code, String message) {
        super(message);
        this.code = code;
    }

    public int getCode() {
        return code;
    }
}
