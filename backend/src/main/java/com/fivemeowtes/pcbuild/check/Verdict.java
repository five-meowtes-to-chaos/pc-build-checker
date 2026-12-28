package com.fivemeowtes.pcbuild.check;

/** 판정 3단계. API 초안 v0.3 3-1 `verdict`. */
public enum Verdict {
    PASS, WARN, FAIL;

    /** 둘 중 더 나쁜 판정. */
    public Verdict worse(Verdict other) {
        return this.ordinal() >= other.ordinal() ? this : other;
    }
}
