package com.example.seathold.common.dto;

import com.example.seathold.common.exception.AppException;
import com.example.seathold.common.exception.ErrorCode;
import org.springframework.data.domain.*;

import java.util.List;

public record PageDto<T>(List<T> items, int page, int size, long total) {
	public static Pageable request(int page, int size) {
		if ((long) page * size > Integer.MAX_VALUE) {
			throw new AppException(ErrorCode.VALIDATION_FAILED, "Page offset is too large");
		}
		return PageRequest.of(page, size, Sort.by("id"));
	}

	public static <T> PageDto<T> from(Page<T> page) {
		return new PageDto<>(page.getContent(), page.getNumber(), page.getSize(), page.getTotalElements());
	}
}
