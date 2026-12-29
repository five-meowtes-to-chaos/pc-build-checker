package com.fivemeowtes.pcbuild.builds.domain.model;

/** 마지막으로 한 간섭 확인. revision은 그때의 견적 번호다. */
public record LastCheck(long id, int revision, boolean failed) {
}
