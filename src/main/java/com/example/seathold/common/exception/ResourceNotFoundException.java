package com.example.seathold.common.exception;

public class ResourceNotFoundException extends AppException {
	public ResourceNotFoundException(String resource, Object id) {
		super(ErrorCode.RESOURCE_NOT_FOUND, resource + " with id " + id + " not found");

	}

	public ResourceNotFoundException(String resource) {
		super(ErrorCode.RESOURCE_NOT_FOUND, resource + "not found");
	}
}
