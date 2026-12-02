package com.example.seathold.common.exception;

public class UnauthorizedException extends AppException {
	public UnauthorizedException(String message) {
		super(ErrorCode.UNAUTHORIZED, message);
	}
}
