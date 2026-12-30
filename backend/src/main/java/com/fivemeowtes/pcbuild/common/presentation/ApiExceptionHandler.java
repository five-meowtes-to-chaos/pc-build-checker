package com.fivemeowtes.pcbuild.common.presentation;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import com.fivemeowtes.pcbuild.common.domain.DomainException;

/** 오류를 모두 { "error", "message" } 모양으로 돌려준다 (API 초안 3-11). */
@RestControllerAdvice
class ApiExceptionHandler {

	record ErrorBody(String error, String message) {
	}

	@ExceptionHandler
	ResponseEntity<ErrorBody> handle(DomainException e) {
		HttpStatus status = switch (e.type()) {
			case BAD_INPUT -> HttpStatus.BAD_REQUEST;
			case NOT_FOUND -> HttpStatus.NOT_FOUND;
			case CONFLICT -> HttpStatus.CONFLICT;
			case UNAVAILABLE -> HttpStatus.SERVICE_UNAVAILABLE;
		};
		return ResponseEntity.status(status).body(new ErrorBody(e.error(), e.getMessage()));
	}

	/** 깨진 JSON, 빠진 값, 없는 kind처럼 스프링이 먼저 걸러 낸 입력 */
	@ExceptionHandler({ HttpMessageNotReadableException.class, MissingServletRequestParameterException.class,
			MethodArgumentTypeMismatchException.class, BindException.class })
	ResponseEntity<ErrorBody> handleUnreadable(Exception e) {
		return handle(DomainException.badInput("보낸 값의 모양이 맞지 않아요"));
	}

}
