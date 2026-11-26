package com.example.seathold.common.exception;

import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.slf4j.MDC;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.*;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

	// our own exception
	@ExceptionHandler(AppException.class)
	ProblemDetail handleAppException(AppException ex) {
		HttpStatus status = ex.getErrorCode().status();
		log.warn("Business error [{}]: {}", ex.getErrorCode(), ex.getMessage());

		ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, ex.getMessage());
		pd.setTitle(status.getReasonPhrase());
		pd.setProperty("code", ex.getErrorCode().name());

		return pd;
	}

	// validation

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

	// this is for the framework error
	@Override
	protected ResponseEntity<Object> createResponseEntity(@Nullable Object body, HttpHeaders headers,
	                                                      HttpStatusCode statusCode, WebRequest request) {
		if (body instanceof ProblemDetail pd) {
			pd.setProperty("traceId", MDC.get("traceId"));
			if (pd.getProperties() == null || !pd.getProperties().containsKey("code")) {
				HttpStatus known = HttpStatus.resolve(statusCode.value());
				pd.setProperty("code", known != null ? known.name() : "HTTP_" + statusCode.value());
			}

		}

		return super.createResponseEntity(body, headers, statusCode, request);
	}

	@ExceptionHandler(Exception.class)
	ProblemDetail handleUnexpected(Exception ex) {
		log.error("Unhandled exception", ex);          // full stack trace, once
		ProblemDetail pd = ProblemDetail.forStatusAndDetail(
						HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred");
		pd.setProperty("code", "INTERNAL_ERROR");
		return pd;
	}

}
