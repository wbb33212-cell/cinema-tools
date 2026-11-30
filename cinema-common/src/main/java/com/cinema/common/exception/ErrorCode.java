package com.cinema.common.exception;

public enum ErrorCode {

    BAD_REQUEST(40000, 400),
    UNAUTHORIZED(40100, 401),
    FORBIDDEN(40300, 403),
    NOT_FOUND(40400, 404),
    CONFLICT(40900, 409),
    TOO_MANY_REQUESTS(42900, 429),
    INTERNAL(50000, 500),
    DEPENDENCY_UNAVAILABLE(50001, 503),

    USERNAME_TAKEN(10001, 409),
    LOGIN_FAILED(10002, 401),
    SEAT_TAKEN(20001, 409),
    SCREENING_UNAVAILABLE(20002, 409),
    ORDER_NOT_FOUND(20003, 404),
    ORDER_STATE_INVALID(20004, 409),
    PAYMENT_SIGN_INVALID(20005, 400),
    PAYMENT_AMOUNT_MISMATCH(20006, 400),
    REFUND_NOT_ALLOWED(20007, 409);

    private final int code;
    private final int httpStatus;

    ErrorCode(int code, int httpStatus) {
        this.code = code;
        this.httpStatus = httpStatus;
    }

    public int getCode() {
        return code;
    }

    public int getHttpStatus() {
        return httpStatus;
    }
}
