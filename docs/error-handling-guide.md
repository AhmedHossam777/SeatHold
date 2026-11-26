# Error & Exception Handling Guide — SeatHold

> Target stack: **Spring Boot 4.2 / Spring Framework 7.1 / Java 17 / Jackson 3**, Spring MVC (servlet).
> Standard for error bodies: **RFC 9457 "Problem Details for HTTP APIs"** (`application/problem+json`).

This guide is both a **set of rules** and a **step-by-step recipe** for this codebase.
Read sections 1–3 once, then use section 4 as the implementation checklist.

---

## Table of contents

1. [Core principles](#1-core-principles)
2. [How Spring MVC turns an exception into a response](#2-how-spring-mvc-turns-an-exception-into-a-response)
3. [The error contract (what clients see)](#3-the-error-contract-what-clients-see)
4. [Implementation, step by step](#4-implementation-step-by-step)
   - 4.1 [Configuration](#41-configuration)
   - 4.2 [Error codes](#42-error-codes)
   - 4.3 [Exception hierarchy](#43-exception-hierarchy)
   - 4.4 [The global handler (`ApiExceptionHandler`)](#44-the-global-handler-apiexceptionhandler)
   - 4.5 [Throwing exceptions from your code](#45-throwing-exceptions-from-your-code)
   - 4.6 [Validation](#46-validation)
5. [Logging rules](#5-logging-rules)
6. [Choosing the right HTTP status](#6-choosing-the-right-http-status)
7. [Errors the advice does NOT see](#7-errors-the-advice-does-not-see)
8. [Transactions, persistence & concurrency](#8-transactions-persistence--concurrency)
9. [Testing error handling](#9-testing-error-handling)
10. [Documenting errors in OpenAPI](#10-documenting-errors-in-openapi)
11. [Internationalising messages (optional)](#11-internationalising-messages-optional)
12. [Anti-patterns](#12-anti-patterns)
13. [Applying this to SeatHold today](#13-applying-this-to-seathold-today)
14. [Final checklist](#14-final-checklist)

---

## 1. Core principles

1. **One error format for the whole API.** Every non-2xx response is a `ProblemDetail`
   (`application/problem+json`), including framework errors (405, 415, malformed JSON, unknown URL).
2. **Handle exceptions in one place.** Controllers and services *throw*; a single
   `@RestControllerAdvice` *translates* to HTTP. No `try/catch` in controllers just to build responses.
3. **Domain code doesn't know about HTTP.** Services/stores throw *domain* exceptions
   (`NotFoundException`, `ConflictException`, …). Only the web layer maps them to status codes.
   (Avoid `ResponseStatusException` outside controllers.)
4. **Use unchecked exceptions** (`RuntimeException`) for business errors. They roll back
   `@Transactional` methods by default and don't pollute method signatures.
5. **Machine-readable + human-readable.** Each error has a stable `code` that clients can switch on,
   and a `detail` sentence humans can read. Clients must never parse `detail`.
6. **Never leak internals.** No stack traces, SQL, class names, file paths, or library messages in
   responses. Unexpected errors return a generic 500 message.
7. **Log once, at the boundary, at the right level.** 4xx = expected → `DEBUG`/`INFO`, no stack trace.
   5xx = bug or outage → `ERROR` with stack trace.
8. **Validate early.** Reject bad input at the edge with Bean Validation; enforce invariants in the
   domain (constructors, compact record constructors — like `BookingProperties` already does).
9. **Preserve the cause.** When wrapping, always pass the original exception as `cause`.
10. **Test the error paths** as seriously as the happy path — the error contract is part of your API.

---

## 2. How Spring MVC turns an exception into a response

```
Controller / Service throws
        │
        ▼
DispatcherServlet ── HandlerExceptionResolvers (in order) ──────────────────────┐
   1. ExceptionHandlerExceptionResolver  → your @RestControllerAdvice methods     │
   2. ResponseStatusExceptionResolver    → @ResponseStatus / ResponseStatusException
   3. DefaultHandlerExceptionResolver    → standard Spring MVC exceptions         │
        │                                                                          │
        ▼ (nothing handled it, or exception thrown outside DispatcherServlet)      │
Servlet container → forwards to /error → Spring Boot BasicErrorController ────────┘
```

Key facts:

- **`ResponseEntityExceptionHandler`** (which `ApiExceptionHandler` already extends) contains
  `@ExceptionHandler` methods for ~20 standard Spring MVC exceptions and renders them all as
  `ProblemDetail`. You customise them by **overriding** its `protected handleXxx(...)` methods.
- **`ErrorResponse` / `ErrorResponseException`**: Spring's own exceptions (and `ResponseStatusException`)
  implement `ErrorResponse`, meaning they already carry a `ProblemDetail` body.
- **Most specific handler wins.** If you add `@ExceptionHandler(Exception.class)`, it will NOT steal
  `MethodArgumentNotValidException` etc. from the base class — the closer match in the hierarchy wins.
- **`instance` is filled in automatically** with the request path if you leave it `null`.
- Since Boot already sees your `ResponseEntityExceptionHandler` bean, its own built-in
  `ProblemDetailsExceptionHandler` backs off — `spring.mvc.problemdetails.enabled` is irrelevant
  once you have your own subclass.
- **Unknown URLs** (`GET /nope`) raise `NoResourceFoundException` → handled by the base class → 404
  ProblemDetail. No extra property needed (the old `throw-exception-if-no-handler-found` is obsolete).

---

## 3. The error contract (what clients see)

### Standard RFC 9457 fields

| Field      | Meaning                                                      | Example                                          |
|------------|--------------------------------------------------------------|--------------------------------------------------|
| `type`     | URI identifying the *kind* of problem (ideally documented)   | `https://seathold.example.com/problems/seat-label-taken` |
| `title`    | Short, fixed summary of the type (same for every occurrence) | `Seat label already exists`                      |
| `status`   | HTTP status code (duplicated for convenience)                | `409`                                            |
| `detail`   | Explanation of *this* occurrence                             | `Seat label 'A-12' already exists for event 7`   |
| `instance` | URI of this occurrence (auto = request path)                 | `/events/7/seats`                                |

### SeatHold extension fields

| Field       | When          | Meaning                                                    |
|-------------|---------------|------------------------------------------------------------|
| `code`      | always        | Stable, UPPER_SNAKE identifier clients can switch on       |
| `timestamp` | always        | When the error occurred (ISO-8601 UTC)                     |
| `errors`    | validation    | List of `{ "field": ..., "message": ... }`                 |

### Examples

**404 – domain not found**
```json
{
  "type": "https://seathold.example.com/problems/resource-not-found",
  "title": "Resource not found",
  "status": 404,
  "detail": "Event 42 does not exist",
  "instance": "/events/42",
  "code": "RESOURCE_NOT_FOUND",
  "timestamp": "2026-11-25T10:15:30Z"
}
```

**400 – validation**
```json
{
  "type": "https://seathold.example.com/problems/validation-failed",
  "title": "Request validation failed",
  "status": 400,
  "detail": "The request contains 2 invalid field(s).",
  "instance": "/events",
  "code": "VALIDATION_FAILED",
  "timestamp": "2026-11-25T10:15:30Z",
  "errors": [
    { "field": "title",    "message": "must not be blank" },
    { "field": "startsAt", "message": "must not be null" }
  ]
}
```

**500 – unexpected**
```json
{
  "type": "https://seathold.example.com/problems/internal-error",
  "title": "Internal server error",
  "status": 500,
  "detail": "An unexpected error occurred. Please try again later.",
  "instance": "/events",
  "code": "INTERNAL_ERROR",
  "timestamp": "2026-11-25T10:15:30Z"
}
```

> **Rule:** once a `code` is published, never rename it. Add new ones instead.
> **Don't** echo back `rejectedValue` for fields by default — it can contain secrets/PII.

---

## 4. Implementation, step by step

Suggested package layout:

```
com.example.seathold.shared.error
 ├── ErrorCode.java              ← enum of stable codes
 ├── SeatHoldException.java      ← abstract base (unchecked)
 ├── NotFoundException.java      ← 404
 ├── ConflictException.java      ← 409
 └── BusinessRuleException.java  ← 422
com.example.seathold.shared.web
 └── ApiExceptionHandler.java    ← the ONLY place that maps exceptions → HTTP
```

Note that `shared.error` has **no** Spring Web imports — it's pure domain.

### 4.1 Configuration

`src/main/resources/application.yaml`:

```yaml
server:
  error:
    # These only affect Boot's fallback /error endpoint (see section 7),
    # but set them explicitly so nothing leaks in production.
    include-stacktrace: never
    include-message: never
    include-binding-errors: never
    include-exception: false
    whitelabel:
      enabled: false
```

In `application-dev.yaml` you *may* loosen `include-message: always` for debugging — never in prod.

### 4.2 Error codes

```java
package com.example.seathold.shared.error;

import java.net.URI;

public enum ErrorCode {

    // generic
    VALIDATION_FAILED("validation-failed", "Request validation failed"),
    RESOURCE_NOT_FOUND("resource-not-found", "Resource not found"),
    INTERNAL_ERROR("internal-error", "Internal server error"),

    // catalog
    SEAT_LABEL_TAKEN("seat-label-taken", "Seat label already exists"),

    // booking
    SEAT_ALREADY_HELD("seat-already-held", "Seat is already held"),
    HOLD_EXPIRED("hold-expired", "Hold has expired");

    private static final String TYPE_BASE = "https://seathold.example.com/problems/";

    private final String slug;
    private final String title;

    ErrorCode(String slug, String title) {
        this.slug = slug;
        this.title = title;
    }

    public URI type()     { return URI.create(TYPE_BASE + slug); }
    public String title() { return title; }
}
```

Why an enum?
- One list of every error the API can return → easy to document and review.
- `title` stays constant per type, exactly as RFC 9457 requires.
- If you don't plan to host documentation at the `type` URIs, that's fine — they are identifiers,
  they don't have to resolve. (Alternatively use `about:blank`, the RFC default, but you lose precision.)

### 4.3 Exception hierarchy

Keep it **small**: a base class + one subclass per *HTTP-meaningful category*. Differentiate specific
cases with `ErrorCode`, not with dozens of classes.

```java
package com.example.seathold.shared.error;

public abstract class SeatHoldException extends RuntimeException {

    private final ErrorCode code;

    protected SeatHoldException(ErrorCode code, String message) {
        super(message);
        this.code = code;
    }

    protected SeatHoldException(ErrorCode code, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
    }

    public ErrorCode code() {
        return code;
    }
}
```

```java
package com.example.seathold.shared.error;

/** The requested resource does not exist → 404. */
public class NotFoundException extends SeatHoldException {

    public NotFoundException(String resource, Object id) {
        super(ErrorCode.RESOURCE_NOT_FOUND, "%s %s does not exist".formatted(resource, id));
    }
}
```

```java
package com.example.seathold.shared.error;

/** The request conflicts with the current state of a resource → 409. */
public class ConflictException extends SeatHoldException {

    public ConflictException(ErrorCode code, String message) {
        super(code, message);
    }
}
```

```java
package com.example.seathold.shared.error;

/** The request is well-formed but violates a business rule → 422. */
public class BusinessRuleException extends SeatHoldException {

    public BusinessRuleException(ErrorCode code, String message) {
        super(code, message);
    }
}
```

**Message rules for exceptions you throw:**
- The message becomes `detail` → write it for an API consumer: specific, short, no internals.
- Include identifiers that help (`Event 42`, `seat 'A-12'`), never secrets or PII.
- Build messages with `formatted(...)` at throw time — not in the handler.

> **Alternative you'll see in the wild:** domain exceptions extending `ErrorResponseException` so
> Spring renders them automatically. It's less code, but couples your domain to Spring Web.
> For a learning project that will grow (booking, holds, payments), prefer the decoupled version above.

### 4.4 The global handler (`ApiExceptionHandler`)

Replace the empty class in `shared/web/ApiExceptionHandler.java`:

```java
package com.example.seathold.shared.web;

import com.example.seathold.shared.error.BusinessRuleException;
import com.example.seathold.shared.error.ConflictException;
import com.example.seathold.shared.error.ErrorCode;
import com.example.seathold.shared.error.NotFoundException;
import com.example.seathold.shared.error.SeatHoldException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;

@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    /** One entry in the "errors" array of a validation problem. */
    public record FieldViolation(String field, String message) {}

    // ------------------------------------------------------------------
    // 1. Domain exceptions (thrown by our own code)
    // ------------------------------------------------------------------

    @ExceptionHandler(NotFoundException.class)
    ResponseEntity<Object> handleNotFound(NotFoundException ex, WebRequest request) {
        return domainProblem(ex, HttpStatus.NOT_FOUND, request);
    }

    @ExceptionHandler(ConflictException.class)
    ResponseEntity<Object> handleConflict(ConflictException ex, WebRequest request) {
        return domainProblem(ex, HttpStatus.CONFLICT, request);
    }

    @ExceptionHandler(BusinessRuleException.class)
    ResponseEntity<Object> handleBusinessRule(BusinessRuleException ex, WebRequest request) {
        return domainProblem(ex, HttpStatus.UNPROCESSABLE_CONTENT, request);
    }

    // ------------------------------------------------------------------
    // 2. Validation (override the base-class hooks)
    // ------------------------------------------------------------------

    /** @Valid @RequestBody failed. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {

        List<FieldViolation> errors = Stream.concat(
                ex.getBindingResult().getFieldErrors().stream()
                        .map(fe -> new FieldViolation(fe.getField(), fe.getDefaultMessage())),
                ex.getBindingResult().getGlobalErrors().stream()
                        .map(ge -> new FieldViolation(ge.getObjectName(), ge.getDefaultMessage())))
                .toList();

        return handleExceptionInternal(ex, validationProblem(status, errors), headers, status, request);
    }

    /** Constraint annotations directly on @RequestParam / @PathVariable / etc. failed. */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException ex, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {

        List<FieldViolation> errors = ex.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream()
                        .map(error -> new FieldViolation(fieldName(result, error), error.getDefaultMessage())))
                .toList();

        return handleExceptionInternal(ex, validationProblem(status, errors), headers, status, request);
    }

    // ------------------------------------------------------------------
    // 3. Safety net — anything we didn't anticipate is a bug → 500
    // ------------------------------------------------------------------

    @ExceptionHandler(Exception.class)
    ResponseEntity<Object> handleUnexpected(Exception ex, WebRequest request) {
        log.error("Unhandled exception for {}", request.getDescription(false), ex);

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "An unexpected error occurred. Please try again later.");  // never ex.getMessage()
        problem.setType(ErrorCode.INTERNAL_ERROR.type());
        problem.setTitle(ErrorCode.INTERNAL_ERROR.title());
        problem.setProperty("code", ErrorCode.INTERNAL_ERROR.name());

        return handleExceptionInternal(ex, problem, new HttpHeaders(),
                HttpStatus.INTERNAL_SERVER_ERROR, request);
    }

    // ------------------------------------------------------------------
    // 4. Single exit point: every response built by this class passes here,
    //    including the 20+ framework exceptions handled by the base class.
    // ------------------------------------------------------------------

    @Override
    protected ResponseEntity<Object> createResponseEntity(
            Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {

        if (body instanceof ProblemDetail problem) {
            problem.setProperty("timestamp", Instant.now());
            if (problem.getProperties() == null || !problem.getProperties().containsKey("code")) {
                // Framework errors (405, 415, bad JSON, ...) get a code derived from the status.
                HttpStatus known = HttpStatus.resolve(status.value());
                problem.setProperty("code", known != null ? known.name() : "HTTP_" + status.value());
            }
        }
        return super.createResponseEntity(body, headers, status, request);
    }

    // ------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------

    private ResponseEntity<Object> domainProblem(SeatHoldException ex, HttpStatus status, WebRequest request) {
        log.debug("Domain error {} -> {}: {}", ex.code(), status.value(), ex.getMessage());

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, ex.getMessage());
        problem.setType(ex.code().type());
        problem.setTitle(ex.code().title());
        problem.setProperty("code", ex.code().name());

        return handleExceptionInternal(ex, problem, new HttpHeaders(), status, request);
    }

    private ProblemDetail validationProblem(HttpStatusCode status, List<FieldViolation> errors) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status,
                "The request contains %d invalid field(s).".formatted(errors.size()));
        problem.setType(ErrorCode.VALIDATION_FAILED.type());
        problem.setTitle(ErrorCode.VALIDATION_FAILED.title());
        problem.setProperty("code", ErrorCode.VALIDATION_FAILED.name());
        problem.setProperty("errors", errors);
        return problem;
    }

    private static String fieldName(ParameterValidationResult result, MessageSourceResolvable error) {
        // For @Valid objects inside method validation the error is a FieldError with the nested path.
        return (error instanceof FieldError fe)
                ? fe.getField()
                : result.getMethodParameter().getParameterName();
    }
}
```

Why it's built this way:

| Decision | Reason |
|---|---|
| Extend `ResponseEntityExceptionHandler` | Free, consistent ProblemDetail rendering for all standard MVC errors. |
| Every handler calls `handleExceptionInternal(...)` | Guarantees the response goes through `createResponseEntity`, so `timestamp`/`code` are added uniformly; also skips writing if the response is already committed. |
| Override `handleMethodArgumentNotValid` / `handleHandlerMethodValidationException` instead of adding new `@ExceptionHandler`s for them | Adding a second `@ExceptionHandler` for an exception the base class already handles causes an **"Ambiguous @ExceptionHandler method"** startup error. |
| Catch-all logs at `ERROR` and hides the message | 500s are bugs; the message may contain SQL, paths, etc. |
| Domain errors logged at `DEBUG` | They're expected outcomes, not failures of the service. |
| Parameter names (`getParameterName()`) | Work because `spring-boot-starter-parent` compiles with `-parameters`. |

> **Gotcha — the catch-all and Spring Security:** if you later add method security (`@PreAuthorize`),
> `AccessDeniedException`/`AuthenticationException` thrown inside controllers would be swallowed into a
> 500 by `handleUnexpected`. Add explicit handlers for them (403/401) or rethrow them so Security's
> `ExceptionTranslationFilter` can handle them.

### 4.5 Throwing exceptions from your code

```java
// ✅ in a store / service: domain exception, no HTTP knowledge
throw new NotFoundException("Event", id);

throw new ConflictException(ErrorCode.SEAT_LABEL_TAKEN,
        "Seat label '%s' already exists for event %d".formatted(label, eventId));

throw new BusinessRuleException(ErrorCode.HOLD_EXPIRED,
        "Hold %s expired at %s".formatted(holdId, expiresAt));
```

```java
// ✅ wrapping a lower-level failure: keep the cause
try {
    paymentClient.charge(...);
} catch (PaymentGatewayTimeout e) {
    throw new PaymentUnavailableException("Payment provider did not respond", e);   // cause kept
}
```

```java
// ❌ don't
throw new ResponseStatusException(HttpStatus.NOT_FOUND, "...");   // HTTP leaking into domain layer
throw new RuntimeException("not found");                          // ends up as a 500
catch (Exception e) { return null; }                              // swallowed error
catch (Exception e) { log.error("x", e); throw e; }               // logged twice
```

**Repositories return `Optional`, services decide.** "Not found" is often a *normal* result for a
lookup; the service that *requires* it turns it into an exception:

```java
Event event = eventRepository.findById(id)
        .orElseThrow(() -> new NotFoundException("Event", id));
```

**`ResponseStatusException` is acceptable** for a quick one-off *inside a controller*; it still renders
as a ProblemDetail (it's an `ErrorResponseException`). But it won't have your `code`/`type`, so prefer
domain exceptions for anything a client may need to react to.

### 4.6 Validation

Two mechanisms, two exceptions — your handler covers both.

| What you annotate | Exception thrown | Status |
|---|---|---|
| `@Valid @RequestBody Input input` (record with `@NotBlank`, …) | `MethodArgumentNotValidException` | 400 |
| Constraints directly on parameters, e.g. `@RequestParam @Max(100) int size` | `HandlerMethodValidationException` | 400 |
| Wrong type, e.g. `GET /events/abc` for a `long id` | `MethodArgumentTypeMismatchException` (base class) | 400 |
| Malformed / unreadable JSON | `HttpMessageNotReadableException` (base class) | 400 |
| Missing required `@RequestParam` | `MissingServletRequestParameterException` (base class) | 400 |

Example — move the pagination check out of `CatalogStore` and into the controller:

```java
@GetMapping
public CatalogStore.Page<Event> list(
        @RequestParam(defaultValue = "0")  @PositiveOrZero int page,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
    return store.page(page, size);
}
```

Spring MVC applies this **built-in method validation automatically** when parameters carry constraint
annotations — you do **not** need `@Validated` on the controller.

> **Gotchas**
> - **Don't** also put `@Validated` on the controller class: that switches to AOP-based validation,
>   which throws `jakarta.validation.ConstraintViolationException` instead (→ would hit your catch-all → 500).
> - When a method has *both* constrained parameters *and* `@Valid @RequestBody`, Spring validates
>   everything in one pass and raises `HandlerMethodValidationException` for **all** of them
>   (not `MethodArgumentNotValidException`). Your handler already covers that case.
> - Bean Validation is for *shape* (not blank, max length, positive). Rules that need state
>   ("seat is already held", "event is in the past relative to the clock") belong in the service as
>   `BusinessRuleException` / `ConflictException`.
> - Custom messages: `@NotBlank(message = "title is required")`, or keys in
>   `ValidationMessages.properties` for i18n.

---

## 5. Logging rules

| Situation | Level | Stack trace? | Where |
|---|---|---|---|
| Validation / 4xx domain errors | `DEBUG` (or `INFO` if you want visibility) | No | Handler |
| Framework 4xx (405, 415, …) | Spring logs at `DEBUG`/`WARN` already | No | Base class |
| Unexpected exception → 500 | `ERROR` | **Yes** | Handler catch-all |
| Recovered failure (retry succeeded, fallback used) | `WARN` | Usually no | Where recovered |
| Background job failure (`@Scheduled`, async) | `ERROR` | Yes | The job (see §7) |

Rules:
- **Log once.** Either handle (and log) or rethrow — never both. The handler is the one place that logs
  request failures.
- Use **parameterised logging** (`log.error("... {}", id, ex)` — exception last, no `{}` for it).
- Never log secrets, tokens, passwords, or full request bodies with personal data.
- Add correlation: once you add Micrometer Tracing, `traceId`/`spanId` are put into the MDC and appear in
  log lines. You can also expose the trace id in the problem body (`problem.setProperty("traceId", ...)`)
  so users can quote it in support requests.

---

## 6. Choosing the right HTTP status

| Status | Use when | SeatHold example | Thrown as |
|---|---|---|---|
| **400** Bad Request | Syntactically/structurally invalid input | blank title, `size=500`, bad JSON | validation (automatic) |
| **401** Unauthorized | Not authenticated | missing/invalid token | Spring Security |
| **403** Forbidden | Authenticated, not allowed | user edits someone else's hold | Spring Security |
| **404** Not Found | Resource doesn't exist (or must be hidden) | `GET /events/999` | `NotFoundException` |
| **405** Method Not Allowed | Wrong HTTP verb | `DELETE /events/1` | automatic |
| **409** Conflict | Clashes with current state; retry after state changes | duplicate seat label, seat already held, optimistic-lock failure | `ConflictException` |
| **415** Unsupported Media Type | Wrong `Content-Type` | sending `text/plain` | automatic |
| **422** Unprocessable Content | Valid shape, but violates a business rule | confirming an expired hold | `BusinessRuleException` |
| **429** Too Many Requests | Rate limited | — | rate limiter |
| **500** Internal Server Error | A bug | NPE, unexpected state | catch-all |
| **503** Service Unavailable | Dependency down, temporary | DB/payment provider unreachable | dedicated exception + `Retry-After` |

Notes:
- `HttpStatus.UNPROCESSABLE_ENTITY` is deprecated in Spring 7 — use `UNPROCESSABLE_CONTENT` (RFC 9110 name).
- Prefer 404 over 403 when revealing that a resource exists would itself be a leak.
- 400 vs 422 is a team convention; the important thing is to be **consistent**. This guide uses
  400 = "the request is malformed", 422 = "the request is fine but the business says no".

---

## 7. Errors the advice does NOT see

`@RestControllerAdvice` only covers exceptions thrown **while a controller method is handling a request
inside the `DispatcherServlet`**. These escape it:

| Source | What happens | What to do |
|---|---|---|
| Servlet **filters** (incl. Spring Security filter chain) | Container → `/error` → Boot's `BasicErrorController` (different JSON shape) | For Security: configure an `AuthenticationEntryPoint` and `AccessDeniedHandler` that write a `ProblemDetail`. For custom filters: catch and write the problem yourself, or don't throw. |
| `@Scheduled` jobs (e.g. hold expiry sweeps) | Exception is logged by the scheduler; next run still happens | `try/catch` around each *unit of work* (each hold) so one bad item doesn't stop the batch; log at `ERROR`. |
| `@Async` methods returning `void` | Goes to `AsyncUncaughtExceptionHandler` (default: log) | Return `CompletableFuture` and handle it, or register a custom `AsyncUncaughtExceptionHandler`. |
| Application startup (`@ConfigurationProperties` validation, bean creation) | App fails to start | Good! Fail fast. Your `BookingProperties` compact constructor is exactly right. |
| Response already committed (e.g. streaming) | Can't change status anymore | `handleExceptionInternal` logs a warning and skips; nothing else to do. |

Configuring Boot's fallback `/error` (section 4.1) ensures that even these paths never leak stack traces.

---

## 8. Transactions, persistence & concurrency

(Relevant once you add JPA for holds/bookings.)

- `@Transactional` **rolls back on `RuntimeException` and `Error` only**. A checked exception commits the
  transaction unless you add `rollbackFor = ...`. Another reason domain exceptions are unchecked.
- **Don't catch exceptions inside a `@Transactional` method and continue** — the transaction may already
  be marked rollback-only, giving you `UnexpectedRollbackException` at commit time.
- Translate persistence exceptions **in the service**, where you know what they mean:

  ```java
  try {
      holdRepository.saveAndFlush(hold);
  } catch (DataIntegrityViolationException e) {           // unique constraint on (event_seat_id)
      throw new ConflictException(ErrorCode.SEAT_ALREADY_HELD,
              "Seat %s is already held".formatted(eventSeatId));
  }
  ```

  Avoid a blanket global handler for `DataIntegrityViolationException` that echoes its message —
  it contains SQL and constraint names.
- `OptimisticLockingFailureException` (from `@Version`) → **409** with a "please retry" detail, or retry
  automatically for idempotent operations.
- Seat holding is a race by nature: rely on a **DB unique constraint** or a lock as the source of truth,
  and turn the violation into `SEAT_ALREADY_HELD`. A "check-then-insert" in Java alone is not enough.

---

## 9. Testing error handling

Boot 4 moved the MVC test slice into its own module. Add to `pom.xml`:

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-webmvc-test</artifactId>
    <scope>test</scope>
</dependency>
```

`@WebMvcTest` loads controllers **and** `@RestControllerAdvice` beans, so the handler is exercised:

```java
package com.example.seathold.catalog;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import static org.assertj.core.api.Assertions.assertThat;

@WebMvcTest
class CatalogErrorHandlingTests {

    @Autowired
    MockMvcTester mvc;

    @Test
    void unknownEventReturns404Problem() {
        assertThat(mvc.get().uri("/events/999"))
                .hasStatus(HttpStatus.NOT_FOUND)
                .hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson()
                .extractingPath("$.code").isEqualTo("RESOURCE_NOT_FOUND");
    }

    @Test
    void invalidBodyReturns400WithFieldErrors() {
        assertThat(mvc.post().uri("/events")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"title": "", "venueId": 1, "startsAt": "2026-01-01T10:00:00Z"}
                        """))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .extractingPath("$.errors[0].field").isEqualTo("title");
    }

    @Test
    void malformedJsonReturns400WithoutLeakingParserDetails() {
        assertThat(mvc.post().uri("/events")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{ not json"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .extractingPath("$.detail").isEqualTo("Failed to read request");
    }

    @Test
    void wrongMethodReturns405Problem() {
        assertThat(mvc.delete().uri("/events/1"))
                .hasStatus(HttpStatus.METHOD_NOT_ALLOWED)
                .bodyJson()
                .extractingPath("$.code").isEqualTo("METHOD_NOT_ALLOWED");
    }
}
```

What to cover, at minimum:
- one test per domain exception type (404 / 409 / 422),
- body validation **and** parameter validation,
- malformed JSON and type mismatch (no internals leaked),
- the catch-all returns the generic 500 body (e.g. a test-only controller that throws `IllegalStateException`),
- unit-test services to assert they throw the right exception + `ErrorCode`
  (`assertThatThrownBy(...).isInstanceOf(ConflictException.class)`).

---

## 10. Documenting errors in OpenAPI

You already have springdoc. Declare the error responses so they show up in Swagger UI:

```java
@ApiResponse(responseCode = "404", description = "Event not found",
        content = @Content(mediaType = "application/problem+json",
                schema = @Schema(implementation = ProblemDetail.class)))
@GetMapping("/{id}")
public Event get(@PathVariable long id) { ... }
```

For many endpoints, prefer a global `OpenApiCustomizer` bean that adds the common 400/500 responses to
every operation instead of repeating annotations. Also document the list of `ErrorCode`s somewhere
(README or the `type` URIs) — that list *is* your error contract.

---

## 11. Internationalising messages (optional)

`ResponseEntityExceptionHandler` is `MessageSourceAware`. For framework exceptions you can override
`title`/`detail` via `src/main/resources/messages.properties` using these key patterns:

```properties
problemDetail.title.org.springframework.web.HttpRequestMethodNotSupportedException=Method not allowed
problemDetail.org.springframework.web.HttpRequestMethodNotSupportedException=Method {0} is not supported. Use one of: {1}
problemDetail.type.org.springframework.web.HttpRequestMethodNotSupportedException=https://seathold.example.com/problems/method-not-allowed
```

For your own `ErrorCode`s you'd resolve titles through `MessageSource` in the handler with the request
`Locale`. Skip this until you actually need more than one language.

---

## 12. Anti-patterns

| ❌ Don't | ✅ Do instead |
|---|---|
| `try/catch` in every controller returning `ResponseEntity.badRequest()` | Throw; let `ApiExceptionHandler` map it |
| `throw new RuntimeException("...")` for expected cases | Throw a typed domain exception with an `ErrorCode` |
| `ResponseStatusException` deep in services/stores | Domain exception; map in the web layer |
| `return ex.getMessage()` for 500s | Generic message, log the real one |
| `catch (Exception e) {}` / `e.printStackTrace()` | Handle meaningfully or let it propagate; use the logger |
| Log and rethrow | Log once, at the boundary |
| Different error JSON shapes per endpoint | One `ProblemDetail` contract everywhere |
| Using exceptions for normal control flow (e.g. `exists()` via catching 404) | `Optional`, boolean checks |
| Checked exceptions for business errors | Unchecked (`RuntimeException`) |
| Wrapping without the cause: `new XException(msg)` | `new XException(msg, cause)` |
| Duplicate `@ExceptionHandler` for an exception the base class handles | Override the base `handleXxx` method |
| `@Validated` on controllers + relying on `MethodArgumentNotValidException` | Built-in MVC method validation (no `@Validated`) |
| Echoing `rejectedValue` / request body in errors | Field name + message only |
| Clients parsing `detail` text | Clients switch on `code` (or `type`) |

---

## 13. Applying this to SeatHold today

Concrete changes for the current code:

1. **`shared/error/`** — create `ErrorCode`, `SeatHoldException`, `NotFoundException`,
   `ConflictException`, `BusinessRuleException` (section 4.2–4.3).
2. **`shared/web/ApiExceptionHandler`** — replace the empty class with section 4.4.
3. **`catalog/CatalogStore`**
   - Give it a resource name so messages are specific:
     ```java
     public class CatalogStore<T> {
         private final String resourceName;
         public CatalogStore(String resourceName) { this.resourceName = resourceName; }
         ...
         public synchronized T get(long id) {
             T value = rows.get(id);
             if (value == null) {
                 throw new NotFoundException(resourceName, id);   // was ResponseStatusException(404)
             }
             return value;
         }
     ```
     and construct with `new CatalogStore<>("Event")`, `new CatalogStore<>("Venue")`, `new CatalogStore<>("Seat")`.
   - Remove the `page/size` check from `page(...)` (or keep it as a defensive `IllegalArgumentException`)
     and validate in the controllers with `@PositiveOrZero` / `@Min(1) @Max(100)` (section 4.6).
4. **`catalog/SeatMapController.reserveLabel`** —
   `throw new ConflictException(ErrorCode.SEAT_LABEL_TAKEN, "Seat label '%s' already exists".formatted(label));`
   instead of `ResponseStatusException(CONFLICT)`.
5. **Booking (upcoming)** — use `ConflictException(SEAT_ALREADY_HELD)` backed by a DB unique constraint,
   `BusinessRuleException(HOLD_EXPIRED)` when confirming an expired hold, and wrap the expiry job's
   per-hold work in `try/catch` + `log.error` (section 7).
6. **`application.yaml`** — add the `server.error.*` block (section 4.1).
7. **Tests** — add `spring-boot-starter-webmvc-test` and the tests from section 9.

---

## 14. Final checklist

Before merging any endpoint, check:

- [ ] Every failure path throws a **typed** exception (or relies on validation), never a bare `RuntimeException`.
- [ ] No `ResponseStatusException` / `HttpStatus` imports outside the web layer.
- [ ] No `try/catch` in controllers whose only job is building an error response.
- [ ] Request DTOs have Bean Validation constraints; parameters have `@Min/@Max/...` where relevant.
- [ ] Every new error case has an `ErrorCode` with a stable name and a constant title.
- [ ] Error `detail` messages are useful to a client and contain no internals/PII.
- [ ] Wrapped exceptions keep their `cause`.
- [ ] 5xx are logged once at `ERROR` with stack trace; 4xx are not logged as errors.
- [ ] Responses are `application/problem+json` with `type`, `title`, `status`, `detail`, `instance`, `code`, `timestamp`.
- [ ] Tests assert the status **and** the `code` for each error path.
- [ ] New error responses are documented in OpenAPI.
