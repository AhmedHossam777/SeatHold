package com.example.seathold.catalog.controller;

import com.example.seathold.common.exception.ResourceNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.TreeMap;
import java.util.function.LongFunction;

public class CatalogStore<T> {
	private final TreeMap<Long, T> rows = new TreeMap<>();
	private final String resourceName;
	private long nextId = 1;

	public CatalogStore(String resourceName) {this.resourceName = resourceName;}

	public synchronized T create(LongFunction<T> build) {
		long id = nextId++;
		T value = build.apply(id);
		rows.put(id, value);
		return value;
	}

	public synchronized T get(long id) {
		T value = rows.get(id);
		if (value == null) {
			throw new ResourceNotFoundException(resourceName, id);
		}
		return value;
	}

	public synchronized T replace(long id, T value) {
		get(id);
		rows.put(id, value);
		return value;
	}

	public synchronized Page<T> page(int page, int size) {
		List<T> items = rows.values().stream().skip((long) page * size).limit(size).toList();
		return new Page<>(items, page, size, rows.size());
	}

	public record Page<T>(List<T> items, int page, int size, int total) {}
}
