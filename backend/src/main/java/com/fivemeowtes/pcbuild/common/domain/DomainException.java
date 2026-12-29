package com.fivemeowtes.pcbuild.common.domain;

/** 규칙에 맞지 않아 화면에 돌려줄 오류. HTTP 상태로 바꾸는 일은 ApiExceptionHandler가 한다. */
public class DomainException extends RuntimeException {

	public enum Type {

		BAD_INPUT, NOT_FOUND, CONFLICT, UNAVAILABLE

	}

	private final Type type;

	private final String error;

	private DomainException(Type type, String error, String message) {
		super(message);
		this.type = type;
		this.error = error;
	}

	public static DomainException badInput(String message) {
		return new DomainException(Type.BAD_INPUT, "BAD_INPUT", message);
	}

	public static DomainException notFound(String message) {
		return new DomainException(Type.NOT_FOUND, "NOT_FOUND", message);
	}

	/** @param error 지금 상태에서 할 수 없는 까닭. 이름은 API 초안 3-11 표를 따른다 */
	public static DomainException conflict(String error, String message) {
		return new DomainException(Type.CONFLICT, error, message);
	}

	/** @param error 밖의 서비스(Gemini 등)가 답하지 않을 때. 이름은 API 초안 3-11 표를 따른다 */
	public static DomainException unavailable(String error, String message) {
		return new DomainException(Type.UNAVAILABLE, error, message);
	}

	public Type type() {
		return type;
	}

	public String error() {
		return error;
	}

}
