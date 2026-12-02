package com.example.seathold.common.exception;

import org.springframework.http.HttpStatus;

public enum ErrorCode {
	VALIDATION_FAILED(HttpStatus.BAD_REQUEST),
	INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR),

	RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND),
	DUPLICATE_RESOURCE(HttpStatus.CONFLICT),
	RESOURCE_IN_USE(HttpStatus.CONFLICT),
	DATA_CONFLICT(HttpStatus.CONFLICT),
	INSUFFICIENT_STOCK(HttpStatus.UNPROCESSABLE_CONTENT),
	PAYMENT_FAILED(HttpStatus.UNPROCESSABLE_CONTENT),
	PAYMENT_GATEWAY_UNAVAILABLE(HttpStatus.BAD_GATEWAY),
	INVALID_STATE_TRANSITION(HttpStatus.CONFLICT),

	CONCURRENT_MODIFICATION(HttpStatus.CONFLICT),
	DB_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE),

	UNAUTHORIZED(HttpStatus.UNAUTHORIZED),
	FORBIDDEN(HttpStatus.FORBIDDEN);

	private final HttpStatus status;

	ErrorCode(HttpStatus status) {this.status = status;}

	public HttpStatus status() {return status;}
}