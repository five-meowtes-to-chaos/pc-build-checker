package com.fivemeowtes.pcbuild.owned.domain.model;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Gemini가 스크린샷 2장에서 그대로 옮겨 적은 값. 모르는 칸은 null이다. 칸 이름은 own2-gemini-read.md 3절과 같다.
 *
 * @param systemReadable 시스템 정보 그림을 읽을 수 있었나
 * @param taskReadable   작업 관리자 그림을 읽을 수 있었나
 * @param gpuNames       작업 관리자 왼쪽 목록의 그래픽카드 이름. 긴 이름은 "..."로 잘려 있을 수 있다
 */
public record ScreenRead(boolean systemReadable, String processor, String baseboardManufacturer, String baseboardProduct,
		String platformRole, String installedRam, boolean taskReadable, List<String> gpuNames, String headerGpuName,
		String dedicatedGpuMemory, String memoryHeader, String memoryFormFactor) {

	/** 외장 그래픽카드 이름 (own2-gemini-read.md 4절) */
	private static final Pattern DISCRETE = Pattern.compile(
			"geforce|\\brtx\\b|\\bgtx\\b|radeon\\s*(rx|pro)|\\barc\\s*\\(tm\\)\\s*[ab]\\d|\\barc\\s+[ab]\\d",
			Pattern.CASE_INSENSITIVE);

	private static final Pattern NUMBER = Pattern.compile("(\\d+(?:\\.\\d+)?)");

	public ScreenRead {
		gpuNames = gpuNames == null ? List.of() : List.copyOf(gpuNames.stream().filter(name -> name != null).toList());
	}

	/** 두 그림 다 못 읽었거나, 읽었어도 부품 칸이 하나도 없다 (P18 다시 읽을 대상) */
	public boolean isUnreadable() {
		ReadText text = readText();
		return (!systemReadable && !taskReadable)
				|| (text.cpu() == null && text.board() == null && text.ram() == null && text.gpu() == null);
	}

	/** 플랫폼 역할 '모바일', 메모리 폼 팩터 '칩 행', 그래픽카드 이름 'Laptop' 중 하나라도 보이면 노트북 (05 P8, s4 경우 1) */
	public boolean isLaptop() {
		String role = lower(platformRole);
		String formFactor = lower(memoryFormFactor);
		String names = lower(String.join(" ", gpuNames) + " " + (headerGpuName == null ? "" : headerGpuName));
		return role.contains("모바일") || role.contains("mobile") || formFactor.contains("칩 행")
				|| formFactor.contains("row of chips") || names.contains("laptop");
	}

	/** 맞추기에 쓸 4칸. 코드 규칙은 own2-gemini-read.md 4절 */
	public ReadText readText() {
		List<String> names = new ArrayList<>(gpuNames);
		if (headerGpuName != null) {
			names.add(headerGpuName);
		}
		// 왼쪽 목록에서 "..."로 잘린 이름은, 같은 앞부분의 온전한 이름이 있으면 뺀다
		List<String> full = names.stream().filter(name -> !isCut(name)).toList();
		LinkedHashSet<String> kept = new LinkedHashSet<>();
		for (String name : names) {
			String head = name.strip().replaceAll("[.…\\s]+$", "");
			if (!isCut(name) || full.stream().noneMatch(other -> other.startsWith(head))) {
				kept.add(name);
			}
		}
		String discrete = kept.stream().filter(name -> DISCRETE.matcher(name).find()).findFirst().orElse(null);
		boolean integratedOnly = discrete == null && !kept.isEmpty();
		String board = join(baseboardManufacturer, baseboardProduct);
		String gpu = discrete != null ? discrete : kept.stream().findFirst().orElse(null);
		return new ReadText(processor, board, installedRam != null ? installedRam : memoryFromHeader(), gpu,
				integratedOnly, integratedOnly ? null : totalGb(dedicatedGpuMemory));
	}

	private static boolean isCut(String name) {
		String stripped = name.stripTrailing();
		return stripped.endsWith("...") || stripped.endsWith("…");
	}

	/** GPU 화면의 "공유 GPU 메모리 8.0/31.4GB" 같은 사용량을 램으로 읽지 않게 "/"가 있으면 버린다 */
	private String memoryFromHeader() {
		return memoryHeader == null || memoryHeader.contains("/") ? null : memoryHeader;
	}

	/** "1.2/8.0GB" → 8.0. 이름이 같고 메모리만 다른 그래픽카드를 구분할 때 쓴다 */
	static Double totalGb(String text) {
		if (text == null) {
			return null;
		}
		Matcher matcher = NUMBER.matcher(text);
		String last = null;
		while (matcher.find()) {
			last = matcher.group(1);
		}
		return last == null ? null : Double.valueOf(last);
	}

	private static String join(String first, String second) {
		String joined = ((first == null ? "" : first) + " " + (second == null ? "" : second)).strip();
		return joined.isEmpty() ? null : joined;
	}

	private static String lower(String text) {
		return text == null ? "" : text.toLowerCase(Locale.ROOT);
	}

}
