# AvailabilityService

Both public methods return JSON and run in a read-only, repeatable-read transaction. That keeps the version lookup and the data query on the same database snapshot. If a query finds no event, the public method reports HTTP 404.

## Event summary

```java
public String summary(long eventId) {
	try {
		var snapshot = repo.snapshot(eventId);
		String key = "seathold:m5:v2:SUMMARY:" + eventId + ":" + snapshot.summaryRevision();
		return cachedOrLoad(key, snapshot.now(), () -> repo.summary(eventId));
	} catch (EmptyResultDataAccessException missing) {
		throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Event does not exist");
	}
}
```

The snapshot contains the database time and version numbers. The summary version goes into the Redis key. The expression `() -> repo.summary(eventId)` tells the helper how to fetch the event ID, title and start time if it needs them.

## Seat availability

```java
public String seats(long eventId) {
	try {
		var snapshot = repo.snapshot(eventId);
		String key = "seathold:m5:v2:SEATS:" + eventId + ":" + snapshot.seatRevision();
		return cachedOrLoad(key, snapshot.now(), () -> repo.seats(eventId, snapshot.now()));
	} catch (EmptyResultDataAccessException missing) {
		throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Event does not exist");
	}
}
```

Seats have their own version number. The seat query uses the snapshot time to decide whether each hold is still active. It returns each seat’s ID, label and state.

## Use the cache or load from PostgreSQL

```java
private String cachedOrLoad(String key, Instant now, Supplier<AvailabilityRepository.Document> load) {
	String cached = readCache(key, now);
	if (cached != null) return cached;

	var document = load.get();
	writeCache(key, now, document);
	return document.json();
}
```

A cache hit returns the saved JSON immediately. On a miss, the helper runs the query supplied by summary or seats, saves the result in Redis if possible, and returns the JSON.

## Read a cache entry

```java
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
```

The first line of a saved entry holds its expiry time. The rest is JSON. A missing entry, an expired entry or a Redis read failure gives the caller null so it can load fresh data.

## Save a cache entry

```java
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
```

Entries last up to 60 seconds. If seat A1 has a hold expiring in 10 seconds, the seat list can be reused for at most 10 seconds. A Redis write failure still lets the caller return the database result.
