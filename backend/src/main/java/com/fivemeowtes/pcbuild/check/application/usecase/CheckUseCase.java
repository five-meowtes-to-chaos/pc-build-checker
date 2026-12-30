package com.fivemeowtes.pcbuild.check.application.usecase;

import java.util.List;
import java.util.function.Function;

import com.fivemeowtes.pcbuild.common.domain.Kind;

/** 부품끼리 맞는지 묻는 문. 다른 컨텍스트도 판정은 여기로만 한다. */
public interface CheckUseCase {

	/**
	 * 걸린 검사마다 고칠 부품까지 찾는다.
	 *
	 * @param onSale 그 종류에서 오늘 살 수 있는 부품. 걸린 종류만 한 번씩 묻는다
	 */
	JudgementView judge(CheckTarget target, Function<Kind, List<CheckTarget.Part>> onSale);

	/** 견적 전체의 판정만 본다. 맞춰 볼 부품이 없으면 null */
	String findVerdict(CheckTarget target);

	/** 걸린 검사만 준다. 고칠 부품은 찾지 않는다. */
	List<JudgementView.Issue> findIssues(CheckTarget target);

}
