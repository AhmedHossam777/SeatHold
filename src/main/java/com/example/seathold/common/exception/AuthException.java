package com.example.seathold.common.exception;

public class AuthException {
	public static class UnAuthorizedException extends AppException {
		public UnAuthorizedException(String msg) {
			super(ErrorCode.UNAUTHORIZED, msg);
		}
	}

	public static class ForbiddenException extends AppException {
		public ForbiddenException(String msg) {
			super(ErrorCode.FORBIDDEN, msg);
		}
	}
}
