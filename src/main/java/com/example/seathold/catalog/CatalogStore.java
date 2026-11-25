package com.example.seathold.catalog;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.TreeMap;
import java.util.function.LongFunction;

public class CatalogStore<T> {
	private final TreeMap<Long, T> rows = new TreeMap<>();
	private long nextId = 1;

	public synchronized T create(LongFunction<T> build) {
		long id = nextId++;
		T value = build.apply(id);
		rows.put(id, value);
		return value;
	}

	public synchronized T get(long id) {
		T value = rows.get(id);
		if (value == null) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Catalog entry does not exist");
		}
		return value;
	}

	public synchronized T replace(long id, T value) {
		get(id);
		rows.put(id, value);
		return value;
	}

	public synchronized Page<T> page(int page, int size) {
		if (page < 0 || size < 1 || size > 100) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
							"page must be at least 0 and size must be between 1 and 100");
		}
		List<T> items = rows.values().stream().skip((long) page * size).limit(size).toList();
		return new Page<>(items, page, size, rows.size());
	}

	public record Page<T>(List<T> items, int page, int size, int total) {}
}
