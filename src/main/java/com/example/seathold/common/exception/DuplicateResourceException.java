package com.example.seathold.common.exception;

public class DuplicateResourceException extends AppException {
	public DuplicateResourceException(String resource, String field, Object value) {
		super(ErrorCode.DUPLICATE_RESOURCE,
						resource + " with " + field + " '" + value + "' already exists");
	}
}