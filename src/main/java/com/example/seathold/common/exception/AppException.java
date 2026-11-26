package com.example.seathold.common.exception;

public class AppException extends RuntimeException {
	private final ErrorCode errorCode;

	public AppException(ErrorCode code, String msg) {
		super(msg);
		this.errorCode = code;
	}

	public AppException(ErrorCode code, String msg, Throwable cause) {
		super(msg, cause);
		this.errorCode = code;
	}

	public ErrorCode getErrorCode() {
		return errorCode;
	}
}
