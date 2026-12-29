package com.fivemeowtes.pcbuild.recommend.domain.model;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 카메라로 찍은 4:2:2 영상을 하드웨어로 푸는 부품 (05 P27, rec34-work-rules.md 1절). RTX 50 그래픽카드가 있으면 RTX_50,
 * 없고 11세대 이상 인텔에 내장 그래픽이 있으면 QUICK_SYNC, 둘 다 없으면 NONE이다.
 */
public enum Decoder {
	RTX_50, QUICK_SYNC, NONE;

	private static final Pattern RTX_50_NAME = Pattern.compile("\\bRTX\\s*50\\d0", Pattern.CASE_INSENSITIVE);

	private static final Pattern ULTRA = Pattern.compile("ultra\\s*\\d\\s*(\\d{3})([a-z]*)");

	private static final Pattern CORE_I = Pattern.compile("i[3579]-?\\s*(\\d{4,5})([a-z]*)");

	public static Decoder of(String cpuName, String gpuName) {
		if (isRtx50(gpuName)) return RTX_50;
		return hasQuickSync(cpuName) ? QUICK_SYNC : NONE;
	}

	static boolean isRtx50(String gpuName) {
		return gpuName != null && RTX_50_NAME.matcher(gpuName).find();
	}

	/** 11세대 이상 인텔이고 F·KF가 아니면 있다. 코어 울트라는 11세대 뒤로 본다 (석민 12/28) */
	static boolean hasQuickSync(String cpuName) {
		String name = (cpuName == null ? "" : cpuName).toLowerCase(Locale.ROOT).replace("코어", "core ").replace("울트라", "ultra ");
		if (!(name.contains("intel") || name.contains("인텔") || name.contains("core"))) return false;
		String suffix;
		if (name.contains("ultra")) {
			Matcher ultra = ULTRA.matcher(name);
			suffix = ultra.find() ? ultra.group(2) : "";
		}
		else {
			Matcher core = CORE_I.matcher(name);
			if (!core.find()) return false;
			String number = core.group(1);
			int generation = number.length() == 5 ? Integer.parseInt(number.substring(0, 2)) : number.charAt(0) - '0';
			if (generation < 11) return false;
			suffix = core.group(2);
		}
		return !suffix.endsWith("f");
	}

}
