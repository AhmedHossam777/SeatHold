package com.example.seathold.catalog.availability;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.function.Supplier;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class AvailabilityService {
	private final AvailabilityRepository repo;
	private final StringRedisTemplate redis;

	public String summary(long eventId) {
		try {
			var snapshot = repo.snapshot(eventId);
			String key = "seathold:m5:v2:SUMMARY:" + eventId + ":" + snapshot.summaryRevision();
			return cachedOrLoad(key, snapshot.now(), () -> repo.summary(eventId));
		} catch (EmptyResultDataAccessException missing) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Event does not exist");
		}
	}

	public String seats(long eventId) {
		try {
			var snapshot = repo.snapshot(eventId);
			String key = "seathold:m5:v2:SEATS:" + eventId + ":" + snapshot.seatRevision();
			return cachedOrLoad(key, snapshot.now(), () -> repo.seats(eventId, snapshot.now()));
		} catch (EmptyResultDataAccessException missing) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Event does not exist");
		}
	}

	private String cachedOrLoad(String key, Instant now, Supplier<AvailabilityRepository.Document> load) {
		String cached = readCache(key, now);
		if (cached != null) return cached;

		var document = load.get();
		writeCache(key, now, document);
		return document.json();
	}

	private String readCache(String key, Instant now) {
		String value;
		try {
			value = redis.opsForValue().get(key);
		} catch (DataAccessException unavailable) {
			return null;
		}
		if (value == null) return null;

		int split = value.indexOf('\n');
		if (split <= 0 || !Instant.parse(value.substring(0, split)).isAfter(now)) return null;
		return value.substring(split + 1);
	}

	private void writeCache(String key, Instant now, AvailabilityRepository.Document document) {
		Instant end = now.plusSeconds(60);
		if (document.deadline() != null && document.deadline().isBefore(end)) {
			end = document.deadline();
		}
		try {
			redis.opsForValue().set(key, end + "\n" + document.json(), Duration.between(now, end));
		} catch (DataAccessException unavailable) {
			// The caller can still use the database result.
		}
	}
}
