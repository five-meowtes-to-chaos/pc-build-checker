package com.fivemeowtes.pcbuild.common;

import org.springframework.http.HttpStatus;

/** 화면에 돌려줄 오류. 이름과 상태는 API 초안 3-11 표를 따른다. */
public class ApiException extends RuntimeException {

	private final HttpStatus status;
	private final String error;

	public ApiException(HttpStatus status, String error, String message) {
		super(message);
		this.status = status;
		this.error = error;
	}

	public static ApiException badInput(String message) {
		return new ApiException(HttpStatus.BAD_REQUEST, "BAD_INPUT", message);
	}

	public static ApiException notFound(String message) {
		return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", message);
	}

	public HttpStatus status() {
		return status;
	}

	public String error() {
		return error;
	}

}
