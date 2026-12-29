package com.fivemeowtes.pcbuild.owned.domain.model;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.fivemeowtes.pcbuild.common.domain.Kind;
import com.fivemeowtes.pcbuild.owned.domain.model.ReadOutcome.Candidate;
import com.fivemeowtes.pcbuild.owned.domain.model.ReadOutcome.Notice;
import com.fivemeowtes.pcbuild.owned.domain.model.ReadOutcome.PartRead;

/**
 * 읽은 4칸을 판매 목록 · 가진 부품용 목록과 맞춘다 (OWN-3). 규칙은 문서 레포 own3-match.md 1절, API 초안 v0.3 3-9.
 * 읽은 직후 notices는 UNREADABLE · NOT_IN_LIST만 만든다. 제품 고르기 · 램 종류 · 보드 크기 · 파워 · 케이스 · 쿨러는 바꿀 부품이
 * 정해진 뒤 추천의 questions로 묻는다 (12/24 PM 확정).
 */
public final class PartMatcher {

	/** 소켓 → 램 종류 (05 P12). LGA1700은 묻는다 */
	private static final Map<String, String> SOCKET_RAM = Map.of("AM4", "DDR4", "AM5", "DDR5", "LGA1151", "DDR4",
			"LGA1151v2", "DDR4", "LGA1200", "DDR4", "LGA1851", "DDR5");

	/** 보드 칩셋 → 소켓 (12/24 PM 확정). LGA1151(6 · 7세대)은 v2와 따로 적는다 */
	private static final Map<String, List<String>> CHIPSET_SOCKET = linked("AM4",
			List.of("a320", "b350", "x370", "b450", "x470", "a520", "b550", "x570"), "AM5",
			List.of("a620", "b650", "x670", "b850", "x870"), "LGA1151",
			List.of("h110", "b150", "h170", "z170", "b250", "h270", "z270"), "LGA1151v2",
			List.of("h310", "b360", "b365", "h370", "z370", "z390"), "LGA1200",
			List.of("h410", "b460", "h470", "z490", "h510", "b560", "z590"), "LGA1700",
			List.of("h610", "b660", "h670", "z690", "b760", "z790"), "LGA1851", List.of("h810", "b860", "z890"));

	private static final Map<String, String> KOREAN = linked("라이젠", "ryzen ", "코어", "core ", "울트라", "ultra ", "토마호크",
			"tomahawk", "챌린저", "challenger");

	private static final Set<String> DROP_WORDS = Set.of("amd", "intel", "인텔", "멀티팩", "정품", "nvidia", "geforce", "radeon",
			"series", "graphics", "gpu");

	private static final Pattern TOKEN = Pattern.compile("[a-z0-9]+|[가-힣]+");

	private static final Pattern GB = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*gb");

	private static final Pattern CHIPSET_GB = Pattern.compile("(\\d+)GB", Pattern.CASE_INSENSITIVE);

	private static final Pattern DDR4 = Pattern.compile("(?<![a-z0-9])(d4|ddr4)(?![a-z0-9])");

	/** 같은 칩셋 제품은 길이가 긴 것부터. 화면은 고르지 않으면 첫 번째를 assumed로 보낸다 (own3-match.md 1절, #47) */
	private static final Comparator<KnownPart> LONGEST_FIRST = Comparator
		.comparing((KnownPart part) -> part.lengthMm() == null ? Double.NEGATIVE_INFINITY : part.lengthMm())
		.reversed()
		.thenComparingLong(KnownPart::partId);

	private final Map<String, KnownPart> cpus = new HashMap<>();

	private final List<KnownPart> gpus;

	public PartMatcher(List<KnownPart> catalog) {
		// 판매 목록을 먼저 넣고, 없는 것만 가진 부품용으로 채운다
		catalog.stream()
			.filter(part -> part.kind() == Kind.CPU)
			.sorted(Comparator.comparing(part -> !part.sellable()))
			.forEach(part -> {
				CpuKey key = cpuKey(part.name());
				if (key != null) {
					cpus.putIfAbsent(key.text(), part);
				}
			});
		gpus = catalog.stream().filter(part -> part.kind() == Kind.GPU).toList();
	}

	public ReadOutcome match(ReadText read) {
		List<PartRead> parts = new ArrayList<>();
		KnownPart cpuPart = findCpu(read.cpu());
		String cpuSocket = cpuPart == null ? null : cpuPart.socket();
		parts.add(matchCpu(read.cpu(), cpuPart));
		parts.add(matchBoard(read.board(), cpuSocket));
		parts.add(matchRam(read.ram(), cpuSocket, read.board()));
		parts.add(matchGpu(read));
		List<Notice> notices = new ArrayList<>();
		for (PartRead part : parts) {
			if (part.match() == Match.UNREADABLE) {
				notices.add(new Notice("UNREADABLE", part.kind(), "스크린샷을 읽지 못했어요", "RETAKE"));
			} else if (part.match() == Match.NOT_IN_LIST) {
				notices.add(new Notice("NOT_IN_LIST", part.kind(), "이 부품은 아직 판정할 수 없어요", "ENTER_SPEC"));
			}
		}
		return new ReadOutcome("DESKTOP", List.copyOf(parts), List.copyOf(notices));
	}

	// ---------- CPU ----------

	/** 모델 번호로 찾는다. F 모델은 F 없는 같은 CPU의 값을 쓴다 (12/24 PM 확정) */
	private KnownPart findCpu(String read) {
		CpuKey key = read == null ? null : cpuKey(read);
		if (key == null) {
			return null;
		}
		KnownPart hit = cpus.get(key.text());
		return hit != null ? hit : withoutF(key);
	}

	private static PartRead matchCpu(String read, KnownPart hit) {
		if (read == null) {
			return unreadable(Kind.CPU, null);
		}
		if (hit == null) {
			return notInList(Kind.CPU, read);
		}
		// F 모델을 F 없는 CPU로 찾았으면, 내장 그래픽이 없어 영상 디코더도 없다
		boolean viaF = !cpuKey(read).equals(cpuKey(hit.name()));
		return found(Kind.CPU, read, List.of(hit), viaF ? false : null);
	}

	private KnownPart withoutF(CpuKey key) {
		if (key == null || !key.model().endsWith("f") || key.model().endsWith("kf")) {
			return null;
		}
		return cpus.get(new CpuKey(key.line(), key.model().substring(0, key.model().length() - 1)).text());
	}

	/** ("ryzen", "5600x") / ("core", "12400f") / ("ultra", "250kplus") */
	static CpuKey cpuKey(String name) {
		List<String> words = tokens(name);
		for (int i = 0; i < words.size(); i++) {
			String word = words.get(i);
			if (word.equals("ultra") && i + 2 < words.size()) {
				String plus = i + 3 < words.size() && words.get(i + 3).equals("plus") ? "plus" : "";
				return new CpuKey("ultra", words.get(i + 2) + plus);
			}
			if (word.equals("ryzen") && i + 2 < words.size()) {
				return new CpuKey("ryzen", words.get(i + 2));
			}
			if (word.matches("i[3579]") && i + 1 < words.size()) {
				return new CpuKey("core", words.get(i + 1));
			}
			Matcher joined = Pattern.compile("i[3579](\\d{4,5}[a-z]*)").matcher(word);
			if (joined.matches()) {
				return new CpuKey("core", joined.group(1));
			}
		}
		return null;
	}

	record CpuKey(String line, String model) {

		String text() {
			return line + " " + model;
		}

	}

	// ---------- 보드 ----------

	/** 보드는 목록과 맞추지 않고 이름의 칩셋으로 소켓만 채운다. 칩셋도 모르면 목록에 없음 (12/24 PM 확정) */
	private static PartRead matchBoard(String read, String cpuSocket) {
		if (read == null) {
			return unreadable(Kind.BOARD, null);
		}
		String socket = boardSocket(read);
		if (socket == null) {
			return notInList(Kind.BOARD, read);
		}
		Map<String, Object> spec = new LinkedHashMap<>();
		spec.put("socket", socket);
		spec.put("ramType", ramType(cpuSocket != null ? cpuSocket : socket, read));
		spec.put("formFactor", null);
		return new PartRead(Kind.BOARD, read, Match.SPEC_FOUND, List.of(), spec, null);
	}

	static String boardSocket(String read) {
		String compact = String.join("", tokens(boardModel(read).replaceAll("\\([^)]*\\)", " ")));
		return CHIPSET_SOCKET.entrySet()
			.stream()
			.filter(entry -> entry.getValue().stream().anyMatch(compact::contains))
			.map(Map.Entry::getKey)
			.findFirst()
			.orElse(null);
	}

	/** "Micro-Star International Co., Ltd. PRO B650M-B (MS-7E27)" → "PRO B650M-B" */
	private static String boardModel(String read) {
		String text = read.replaceAll("\\([^)]*\\)", " ");
		Matcher company = Pattern.compile("(?:ltd\\.?|inc\\.?|corporation)\\s+(.*)$", Pattern.CASE_INSENSITIVE).matcher(text);
		if (company.find()) {
			return company.group(1);
		}
		String[] split = text.strip().split("\\s+", 2);
		return split.length > 1 ? split[1] : text;
	}

	/** 소켓으로 램 종류. LGA1700은 보드 이름에 D4 · DDR4가 있으면 DDR4, 없으면 모름(null) → 나중에 묻는다 */
	static String ramType(String socket, String boardRead) {
		if ("LGA1700".equals(socket)) {
			return boardRead != null && DDR4.matcher(boardRead.toLowerCase(Locale.ROOT)).find() ? "DDR4" : null;
		}
		return socket == null ? null : SOCKET_RAM.get(socket);
	}

	// ---------- 램 ----------

	/** 램은 목록에서 고르지 않고 시스템 정보의 총 용량만. 종류는 CPU 소켓, CPU를 모르면 보드 칩셋으로 (12/24 PM 확정) */
	private static PartRead matchRam(String read, String cpuSocket, String boardRead) {
		Matcher gb = GB.matcher(read == null ? "" : read.toLowerCase(Locale.ROOT));
		if (!gb.find()) {
			return unreadable(Kind.RAM, read);
		}
		String socket = cpuSocket != null ? cpuSocket : boardRead == null ? null : boardSocket(boardRead);
		Map<String, Object> spec = new LinkedHashMap<>();
		spec.put("ramType", ramType(socket, boardRead));
		spec.put("totalGb", (int) Math.round(Double.parseDouble(gb.group(1))));
		return new PartRead(Kind.RAM, read, Match.SPEC_FOUND, List.of(), spec, null);
	}

	// ---------- 그래픽카드 ----------

	private PartRead matchGpu(ReadText read) {
		if (read.gpu() == null) {
			return unreadable(Kind.GPU, null);
		}
		if (read.integratedOnly()) {
			// 내장 그래픽만: 그래픽카드가 없는 것으로 보고 새로 사는 부품에 넣는다 (12/24 PM 확정)
			return new PartRead(Kind.GPU, read.gpu(), Match.INTEGRATED, List.of(), null, null);
		}
		String key = chipKey(read.gpu(), false);
		Double memory = read.gpuMemoryGb();
		List<String> sellChipsets = gpus.stream()
			.filter(KnownPart::sellable)
			.map(KnownPart::chipset)
			.filter(chipset -> chipset != null && chipKey(chipset, false).equals(key))
			.distinct()
			.toList();
		if (sellChipsets.size() > 1 || (!sellChipsets.isEmpty() && CHIPSET_GB.matcher(sellChipsets.get(0)).find())) {
			// 이름이 같고 메모리만 다른 칩셋은 작업 관리자의 전용 메모리로 구분한다 (12/24 PM 확정)
			if (memory != null) {
				List<String> exact = sellChipsets.stream().filter(chipset -> sameMemory(chipset, memory)).toList();
				if (!exact.isEmpty()) {
					sellChipsets = exact;
				} else {
					// 판매 목록에 없는 메모리(예: RTX 5060 Ti 8GB)는 가진 부품용에서 찾는다
					return ownedByMemory(read.gpu(), key, memory);
				}
			}
		}
		if (!sellChipsets.isEmpty()) {
			// 판매 칩셋: 제품마다 길이가 달라 내 제품을 고른다 (05 P10)
			List<String> chosen = sellChipsets;
			List<KnownPart> products = gpus.stream()
				.filter(part -> part.sellable() && chosen.contains(part.chipset()))
				.sorted(LONGEST_FIRST)
				.toList();
			return new PartRead(Kind.GPU, read.gpu(), Match.PICK_PRODUCT, candidates(products), null, null);
		}
		List<KnownPart> owned = gpus.stream()
			.filter(part -> !part.sellable() && chipKey(part.name(), false).equals(key))
			.sorted(LONGEST_FIRST)
			.toList();
		if (owned.size() > 1) {
			// 구형인데 메모리만 다른 같은 이름(예: RX 570 4GB · 8GB): 전용 메모리로, 모르면 고르게 한다
			if (memory != null) {
				PartRead byMemory = ownedByMemory(read.gpu(), key, memory);
				if (byMemory.match() == Match.FOUND) {
					return byMemory;
				}
			}
			return new PartRead(Kind.GPU, read.gpu(), Match.PICK_PRODUCT, candidates(owned), null, null);
		}
		if (!owned.isEmpty()) {
			// 구형: 칩셋마다 가장 긴 제품 길이로 보므로 고르지 않는다 (01 5-1 v2.38)
			return found(Kind.GPU, read.gpu(), owned, null);
		}
		return notInList(Kind.GPU, read.gpu());
	}

	private PartRead ownedByMemory(String read, String key, double memory) {
		String withMemory = key + " " + Math.round(memory) + "gb";
		return gpus.stream()
			.filter(part -> !part.sellable() && chipKey(part.name(), true).equals(withMemory))
			.findFirst()
			.map(part -> found(Kind.GPU, read, List.of(part), null))
			.orElseGet(() -> notInList(Kind.GPU, read));
	}

	private static boolean sameMemory(String chipset, double memory) {
		Matcher gb = CHIPSET_GB.matcher(chipset);
		return gb.find() && Math.abs(Integer.parseInt(gb.group(1)) - memory) < 1.5;
	}

	/** 메모리(8gb 같은 낱말)와 laptop을 뺀 칩셋 이름 */
	static String chipKey(String name, boolean keepMemory) {
		return String.join(" ",
				tokens(name).stream().filter(word -> (keepMemory || !word.matches("\\d+gb")) && !word.equals("laptop")).toList());
	}

	// ---------- 도우미 ----------

	static List<String> tokens(String text) {
		String lower = text == null ? "" : text.toLowerCase(Locale.ROOT);
		for (Map.Entry<String, String> entry : KOREAN.entrySet()) {
			lower = lower.replace(entry.getKey(), entry.getValue());
		}
		lower = lower.replaceAll("\\((r|tm|c)\\)|®|™", " ");
		List<String> words = new ArrayList<>();
		Matcher matcher = TOKEN.matcher(lower);
		while (matcher.find()) {
			if (!DROP_WORDS.contains(matcher.group())) {
				words.add(matcher.group());
			}
		}
		return words;
	}

	private static PartRead found(Kind kind, String read, List<KnownPart> parts, Boolean has422Decode) {
		return new PartRead(kind, read, Match.FOUND, candidates(parts), null, has422Decode);
	}

	private static PartRead notInList(Kind kind, String read) {
		return new PartRead(kind, read, Match.NOT_IN_LIST, List.of(), null, null);
	}

	private static PartRead unreadable(Kind kind, String read) {
		return new PartRead(kind, read, Match.UNREADABLE, List.of(), null, null);
	}

	private static List<Candidate> candidates(List<KnownPart> parts) {
		return parts.stream().map(part -> new Candidate(part.partId(), part.name())).toList();
	}

	@SuppressWarnings("unchecked")
	private static <V> Map<String, V> linked(Object... pairs) {
		Map<String, V> map = new LinkedHashMap<>();
		for (int i = 0; i < pairs.length; i += 2) {
			map.put((String) pairs[i], (V) pairs[i + 1]);
		}
		return map;
	}

}
