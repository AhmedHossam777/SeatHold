# Exception Handling: Fix Guide

Follow-up to `error-handling-guide.md`. It lists the problems found in the current
`GlobalExceptionHandler` setup and shows how to fix each one, plus how to add DB exceptions.

Files involved (all under `src/main/java/com/example/seathold/`):

| File | Fixes |
|---|---|
| `common/exception/ErrorCode.java` | 3, DB section |
| `common/exception/GlobalExceptionHandler.java` | 1, 2, 3, 4, 5, DB section |
| `common/web/TraceIdFilter.java` | 7 |
| `catalog/CatalogStore.java`, `catalog/SeatMapController.java` | 6 |

Suggested order: **3 → 1 → 4 → 2 → 5 → 6 → 7 → DB section.** Fix 3 comes first because the handler
code in the later fixes uses the new enum constants.

---

## Fix 3: Move every code into `ErrorCode`

**Problem:** `"VALIDATION_FAILED"` and `"INTERNAL_ERROR"` are raw strings in the handler, so the enum is
not the full list of codes.

**Fix:** add them to the enum. The DB codes are for the DB section further down.

```java
public enum ErrorCode {
	// generic
	VALIDATION_FAILED(HttpStatus.BAD_REQUEST),
	INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR),

	// existing
	RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND),
	DUPLICATE_RESOURCE(HttpStatus.CONFLICT),
	INSUFFICIENT_STOCK(HttpStatus.UNPROCESSABLE_CONTENT),
	PAYMENT_FAILED(HttpStatus.UNPROCESSABLE_CONTENT),
	PAYMENT_GATEWAY_UNAVAILABLE(HttpStatus.BAD_GATEWAY),
	INVALID_STATE_TRANSITION(HttpStatus.CONFLICT),

	// database / infrastructure (used in the DB section)
	CONCURRENT_MODIFICATION(HttpStatus.CONFLICT),
	DB_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE);

	private final HttpStatus status;

	ErrorCode(HttpStatus status) {this.status = status;}

	public HttpStatus status() {return status;}
}
```

Rule: once a code name is published to clients, never rename it. Add new ones instead.

---

## Fix 5: `UNPROCESSABLE_ENTITY` → `UNPROCESSABLE_CONTENT`

Already applied in the enum above. Spring 7 deprecated `HttpStatus.UNPROCESSABLE_ENTITY` and the new name
is `UNPROCESSABLE_CONTENT` (the RFC 9110 name). The number is the same, 422. If your compiler shows no
warning for the old name, the rename is optional.

---

## Fix 1: Add `traceId` in one place (and for framework errors too)

**Problem:** `pd.setProperty("traceId", MDC.get("traceId"))` is repeated in four handlers. Errors that
Spring handles itself (404 unknown URL, 405, malformed JSON) never go through those handlers, so they
have no `traceId` and no `code`.

**Fix:**

1. Every handler returns `ResponseEntity<Object>` and builds it with `handleExceptionInternal(...)`.
   That is what routes the response through `createResponseEntity`.
2. Override `createResponseEntity` once and add the common fields there.

```java
@Override
protected ResponseEntity<Object> createResponseEntity(
				Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {

	if (body instanceof ProblemDetail pd) {
		pd.setProperty("traceId", MDC.get("traceId"));

		// framework errors (404 unknown URL, 405, bad JSON...) have no code yet
		if (pd.getProperties() == null || !pd.getProperties().containsKey("code")) {
			HttpStatus known = HttpStatus.resolve(status.value());
			pd.setProperty("code", known != null ? known.name() : "HTTP_" + status.value());
		}
	}
	return super.createResponseEntity(body, headers, status, request);
}
```

Then delete every `pd.setProperty("traceId", ...)` line from the individual handlers (they are
rewritten in Fix 4 and Fix 2).

> **Gotcha:** a handler that returns a bare `ProblemDetail` (like your current `handleAppException`)
> bypasses `createResponseEntity`. This only works if the handlers are converted to
> `ResponseEntity<Object>` + `handleExceptionInternal`. Fix 4 does that.

---

## Fix 4: Log by severity, and share one helper

**Problem:** every `AppException` is logged at `WARN` without a stack trace. That is right for a 404 or
409, but a 502 (`PAYMENT_GATEWAY_UNAVAILABLE`) is an outage and has a `cause` you want to see.

**Fix:** one private helper builds the problem, picks the log level from the status, and returns through
`handleExceptionInternal`. All the handlers then reduce to one line.

```java
private ResponseEntity<Object> problem(
				ErrorCode code, String detail, Exception ex, WebRequest request) {

	HttpStatus status = code.status();

	if (status.is5xxServerError()) {
		log.error("[{}] {}", code, detail, ex);      // stack trace, exception last
	} else {
		log.warn("[{}] {}", code, detail);           // expected 4xx, no stack trace
	}

	ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detail);
	pd.setTitle(status.getReasonPhrase());
	pd.setProperty("code", code.name());

	return handleExceptionInternal(ex, pd, new HttpHeaders(), status, request);
}
```

Rewrite the handlers to use it:

```java
@ExceptionHandler(AppException.class)
ResponseEntity<Object> handleAppException(AppException ex, WebRequest request) {
	return problem(ex.getErrorCode(), ex.getMessage(), ex, request);
}

@ExceptionHandler(Exception.class)
ResponseEntity<Object> handleUnexpected(Exception ex, WebRequest request) {
	// never put ex.getMessage() in the response; it can contain SQL, paths, etc.
	return problem(ErrorCode.INTERNAL_ERROR, "An unexpected error occurred", ex, request);
}
```

The catch-all no longer needs its own `log.error(...)` line. The helper does it because
`INTERNAL_ERROR` is a 5xx.

---

## Fix 2: Cover `HandlerMethodValidationException` and clean up validation

**Problem:**

- `@RequestParam @Min(1) int size` (constraints directly on parameters) throws
  `HandlerMethodValidationException`. You don't override it, so the base class answers with a plain 400
  that has no `code: VALIDATION_FAILED` and no `errors`.
- `ConstraintViolationException` is only thrown if you put `@Validated` on a class. With Spring's
  built-in method validation it won't normally fire.

**Fix:** override the missing hook, and make the existing two validation handlers use a shared builder.

```java
// imports to add:
// org.springframework.context.MessageSourceResolvable
// org.springframework.validation.FieldError
// org.springframework.validation.method.ParameterValidationResult
// org.springframework.web.method.annotation.HandlerMethodValidationException

/** @Valid @RequestBody failed */
@Override
protected ResponseEntity<Object> handleMethodArgumentNotValid(
				MethodArgumentNotValidException ex, HttpHeaders headers,
				HttpStatusCode status, WebRequest request) {

	Map<String, List<String>> errors = new LinkedHashMap<>();
	ex.getBindingResult().getFieldErrors().forEach(fe ->
					errors.computeIfAbsent(fe.getField(), k -> new ArrayList<>())
					      .add(fe.getDefaultMessage()));

	return validationProblem(ex, errors, request);
}

/** Constraints directly on @RequestParam / @PathVariable failed */
@Override
protected ResponseEntity<Object> handleHandlerMethodValidationException(
				HandlerMethodValidationException ex, HttpHeaders headers,
				HttpStatusCode status, WebRequest request) {

	Map<String, List<String>> errors = new LinkedHashMap<>();
	for (ParameterValidationResult result : ex.getParameterValidationResults()) {
		for (MessageSourceResolvable error : result.getResolvableErrors()) {
			String field = (error instanceof FieldError fe)
							? fe.getField()
							: result.getMethodParameter().getParameterName();
			errors.computeIfAbsent(field, k -> new ArrayList<>())
			      .add(error.getDefaultMessage());
		}
	}
	return validationProblem(ex, errors, request);
}

/** Only fires with @Validated on a class; keep it as a safety net */
@ExceptionHandler(ConstraintViolationException.class)
ResponseEntity<Object> handleConstraintViolation(
				ConstraintViolationException ex, WebRequest request) {

	Map<String, List<String>> errors = new LinkedHashMap<>();
	ex.getConstraintViolations().forEach(v ->
					errors.computeIfAbsent(v.getPropertyPath().toString(), k -> new ArrayList<>())
					      .add(v.getMessage()));
	return validationProblem(ex, errors, request);
}

private ResponseEntity<Object> validationProblem(
				Exception ex, Map<String, List<String>> errors, WebRequest request) {

	ProblemDetail pd = ProblemDetail.forStatusAndDetail(
					HttpStatus.BAD_REQUEST, "Validation failed");
	pd.setTitle(HttpStatus.BAD_REQUEST.getReasonPhrase());
	pd.setProperty("code", ErrorCode.VALIDATION_FAILED.name());
	pd.setProperty("errors", errors);

	return handleExceptionInternal(ex, pd, new HttpHeaders(), HttpStatus.BAD_REQUEST, request);
}
```

Notes:

- The three methods now share one response shape. Before, `errors` was a `Map<String, List<String>>` in
  one handler and a `Map<String, String>` in the other.
- Don't also put `@Validated` on controllers. That switches to AOP validation and throws
  `ConstraintViolationException` instead of `HandlerMethodValidationException`.
- Never echo `rejectedValue`. Field name and message only.

---

## Fix 6: Replace `ResponseStatusException` with your own exceptions

**Problem:** three places still throw `ResponseStatusException`. It renders as a `ProblemDetail`, but
without your `code`, and it puts HTTP knowledge into the domain layer.

| Where | Now | Replace with |
|---|---|---|
| `SeatMapController.java:32` | `ResponseStatusException(CONFLICT, "Seat label already exists")` | `new DuplicateResourceException("Seat", "label", label)` |
| `CatalogStore.java:24` | `ResponseStatusException(NOT_FOUND, "Catalog entry does not exist")` | `new ResourceNotFoundException(resourceName, id)` |
| `CatalogStore.java:37` | `ResponseStatusException(BAD_REQUEST, ...)` (page/size check) | validate in the controller (see below) |

**Make the not-found message specific.** Give `CatalogStore` a resource name:

```java
public class CatalogStore<T> {
	private final String resourceName;

	public CatalogStore(String resourceName) {this.resourceName = resourceName;}

	public synchronized T get(long id) {
		T value = rows.get(id);
		if (value == null) {
			throw new ResourceNotFoundException(resourceName, id);   // "Event with id 42 not found"
		}
		return value;
	}
}
```

Construct it with `new CatalogStore<>("Event")`, `new CatalogStore<>("Venue")`, and
`new CatalogStore<>("Seat")`.

**Move pagination validation to the controller**, so it is handled by Fix 2:

```java
@GetMapping
public CatalogStore.Page<Event> list(
				@RequestParam(defaultValue = "0")  @PositiveOrZero int page,
				@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
	return store.page(page, size);
}
```

Then remove the check from `CatalogStore.page(...)`, or keep a defensive `IllegalArgumentException`
there. (The line numbers above are from when this guide was written; adjust if the files have changed.)

---

## Fix 7: Sanitize `X-Trace-Id` in `TraceIdFilter`

**Problem:** any value the client sends goes straight into your logs and response header. It can be huge
or contain odd characters.

**Fix:** accept it only if it looks like an ID, otherwise generate your own.

```java
private static final Pattern VALID_TRACE_ID = Pattern.compile("^[A-Za-z0-9-]{1,64}$");

@Override
protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
				FilterChain filterChain) throws ServletException, IOException {

	String incoming = request.getHeader("X-Trace-Id");
	String traceId = (incoming != null && VALID_TRACE_ID.matcher(incoming).matches())
					? incoming
					: UUID.randomUUID().toString().substring(0, 8);

	MDC.put("traceId", traceId);
	response.setHeader("X-Trace-Id", traceId);

	try {
		filterChain.doFilter(request, response);
	} finally {
		MDC.remove("traceId");
	}
}
```

(Add `import java.util.regex.Pattern;` and remove the now-unused `Optional` import.)

---

## DB exceptions

Two layers, with different jobs.

### Layer 1: translate in the service, where you know what the error means

`DataIntegrityViolationException` covers unique, NOT NULL, and foreign-key violations. Only the code
that did the insert knows which one it expects.

```java
@Transactional
public Hold createHold(Long eventSeatId, ...) {
	try {
		return holdRepository.saveAndFlush(hold);   // flush so the violation surfaces here
	} catch (DataIntegrityViolationException e) {
		// unique constraint on the seat
		throw new AppException(ErrorCode.DUPLICATE_RESOURCE,
						"Seat " + eventSeatId + " is already held", e);   // keep the cause
	}
}
```

- Use `saveAndFlush`, not `save`. Otherwise the violation may only surface at commit, outside your
  `try/catch`.
- Pass `e` as the cause so it appears in the logs when the exception is logged.
- Don't catch an exception inside a `@Transactional` method and carry on. The transaction may already be
  marked rollback-only.
- For holds, the DB unique constraint is the source of truth. A "check, then insert" in Java alone is a
  race.

### Layer 2: the global handler covers infrastructure failures

These need no domain context. Add them to `GlobalExceptionHandler` using the `problem(...)` helper from
Fix 4:

```java
// two requests changed the same row (@Version) -> client can retry
@ExceptionHandler(OptimisticLockingFailureException.class)
ResponseEntity<Object> handleOptimisticLock(
				OptimisticLockingFailureException ex, WebRequest request) {
	return problem(ErrorCode.CONCURRENT_MODIFICATION,
					"The resource was modified by another request. Please retry.", ex, request);
}

// DB down, connection pool exhausted, query timeout -> temporary, 503
@ExceptionHandler({
				DataAccessResourceFailureException.class,
				CannotGetJdbcConnectionException.class,
				QueryTimeoutException.class})
ResponseEntity<Object> handleDbUnavailable(DataAccessException ex, WebRequest request) {
	return problem(ErrorCode.DB_UNAVAILABLE,
					"The service is temporarily unavailable. Please try again later.", ex, request);
}
```

Imports come from `org.springframework.dao.*` and `org.springframework.jdbc.CannotGetJdbcConnectionException`.

Notes:

- **No handler is needed for plain `DataAccessException`.** The catch-all already turns it into a generic
  500 and logs the stack trace. Add one only if you want a distinct code.
- **Don't add a global `DataIntegrityViolationException` handler that says "duplicate".** It would
  mislabel NOT NULL and foreign-key errors, and `ex.getMessage()` contains SQL and constraint names.
- **Never put a DB exception's message in the response `detail`.** Use fixed text like the above. The
  real message goes to the log.
- Both of the handlers above are 409 or 503. `problem(...)` logs the 503 at `ERROR` with the stack trace
  and the 409 at `WARN`, with no extra code.
- Spring picks the most specific `@ExceptionHandler`, so these win over `Exception.class`.

---

## Final result: what the handler looks like

After all fixes, `GlobalExceptionHandler` contains:

| Part | Purpose |
|---|---|
| `handleAppException` | all your own exceptions, via `problem(...)` |
| `handleMethodArgumentNotValid` | `@Valid @RequestBody` failures |
| `handleHandlerMethodValidationException` | constraints on `@RequestParam` / `@PathVariable` |
| `handleConstraintViolation` | safety net for `@Validated` classes |
| `handleOptimisticLock`, `handleDbUnavailable` | DB / infrastructure failures |
| `handleUnexpected` | catch-all 500, generic message |
| `createResponseEntity` | adds `traceId` and a fallback `code` to every response |
| `problem`, `validationProblem` | the two shared builders |

---

## Verify

1. `mvn test` (or build in the IDE) and check there are no deprecation warnings left.
2. Call the API and confirm every error has `code` and `traceId`:
   - `GET /events/99999` → 404, `RESOURCE_NOT_FOUND`
   - `GET /no-such-url` → 404 with `code` and `traceId` (this was missing before Fix 1)
   - `DELETE /events/1` → 405 with `code` and `traceId`
   - `POST /events` with `{ not json` → 400, no parser details in `detail`
   - `GET /events?size=500` → 400, `VALIDATION_FAILED` with an `errors` map (Fix 2)
3. Check the logs: 4xx at `WARN` with no stack trace, 5xx at `ERROR` with a stack trace, and each error
   logged once.
4. Add tests that assert both the **status** and the **`code`** for each error path
   (see section 9 of `error-handling-guide.md`).

## Checklist

- [ ] `ErrorCode` has `VALIDATION_FAILED`, `INTERNAL_ERROR`, `CONCURRENT_MODIFICATION`, `DB_UNAVAILABLE`
- [ ] No raw code strings left in the handler
- [ ] Every handler returns `ResponseEntity<Object>` through `handleExceptionInternal`
- [ ] `traceId` set only in `createResponseEntity`
- [ ] 5xx logged at `ERROR` with the exception, 4xx at `WARN` without it
- [ ] `handleHandlerMethodValidationException` overridden
- [ ] No `ResponseStatusException` in `catalog/`
- [ ] `TraceIdFilter` validates `X-Trace-Id`
- [ ] DB constraint violations translated in services; infrastructure failures handled globally
- [ ] No exception message from the DB ever reaches a response body
