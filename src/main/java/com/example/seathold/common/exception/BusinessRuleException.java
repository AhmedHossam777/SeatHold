package com.example.seathold.common.exception;

public class BusinessRuleException extends AppException {
	public BusinessRuleException(ErrorCode code, String msg) {
		super(code, msg);
	}
}
