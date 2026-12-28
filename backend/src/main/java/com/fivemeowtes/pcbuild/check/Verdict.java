package com.fivemeowtes.pcbuild.check;

/** 가벼운 것부터 적는다. 순서로 어느 쪽이 더 나쁜지 비교한다. API 초안 v0.3 3-1 `verdict`. */
public enum Verdict {
	PASS, WARN, FAIL;

	/** 둘 중 더 나쁜 판정. */
	public Verdict worse(Verdict other) {
		return this.ordinal() >= other.ordinal() ? this : other;
	}
}
