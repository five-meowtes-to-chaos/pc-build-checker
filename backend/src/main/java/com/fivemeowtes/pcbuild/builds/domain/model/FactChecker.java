package com.fivemeowtes.pcbuild.builds.domain.model;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 설명 문장의 부품명 · 가격 · 숫자를 견적과 코드로 대조한다 (01 5-2 지표 ④, 05 P19).
 * 하나라도 다르면 그 설명은 틀린 것으로 본다(하윤 12/23 제안, PM 확정: 설명 단위로 셈).
 */
public final class FactChecker {

	/** 설명 길이. 화면 한 문단에 들어가게 잡았다 `[제안]` */
	public static final int MAX_LENGTH = 400;

	/** 견적에 없는 부품 이름, 틀린 가격, 판정과 반대되는 문장은 치명 오류로 따로 센다 (01 5-2 ④) */
	public enum Type {

		EMPTY(false), TOO_LONG(false), PART(true), MONEY(true), NUMBER(false), VERDICT(true), LEVEL(true), TEXT(false);

		private final boolean fatal;

		Type(boolean fatal) {
			this.fatal = fatal;
		}

		public boolean fatal() {
			return fatal;
		}

	}

	/** @param text 문장에서 걸린 부분 */
	public record Mismatch(Type type, String text) {
	}

	/** 그래픽카드와 CPU 모델명. 띄어쓰기와 대소문자는 무시하고 비교한다 */
	private static final Pattern MODEL = Pattern.compile(
			"(?i)(?:RTX|GTX)\\s*\\d{3,4}(?:\\s*Ti)?(?:\\s*SUPER)?" + "|RX\\s*\\d{3,4}(?:\\s*(?:XTX|XT|GRE))?"
					+ "|(?:라이젠|Ryzen)\\s*\\d\\s*\\d{4}(?:X3D|XT|X|G|F)?" + "|i[3579]-?\\d{4,5}(?:KF|KS|K|F|T)?"
					+ "|(?:코어\\s*울트라|Core\\s*Ultra|Ultra)\\s*\\d\\s*\\d{3}(?:KF|K|F)?"
					+ "|(?<![\\w-])\\d{4}X3D|(?<![\\w-])\\d{4,5}(?:KF|K)(?![\\w])");

	/** "라이젠7 7800X3D"와 "7800X3D", "i5-14600K"와 "14600K"를 같은 CPU로 본다 */
	private static final Pattern CPU_SERIES = Pattern.compile("^(?:라이젠\\d|I[3579])(\\d{4,5}.*)$");

	/** 286만 2,730원, 286만 원, 28.6만 원 */
	private static final Pattern MAN_WON = Pattern.compile("(\\d[\\d,]*(?:\\.\\d+)?)\\s*만\\s*(?:(\\d[\\d,]*)\\s*)?원");

	/** 2,862,730원 */
	private static final Pattern WON = Pattern.compile("(\\d[\\d,]*)\\s*원");

	private static final Pattern NUMBER = Pattern.compile("\\d[\\d,]*(?:\\.\\d+)?");

	/** "이백일만 팔천 원"처럼 글자로 쓴 숫자. 견적과 대조할 수 없어 틀린 것으로 본다. "추천 원하는"의 "천 원"은 앞 글자를 보고 넘긴다 */
	private static final Pattern HANGUL_NUMBER = Pattern
		.compile("(?<![가-힣])[수몇일이삼사오육칠팔구]*[십백천][일이삼사오육칠팔구십백천]*\\s*(?:만|원|기가|GB|프레임|와트|W|밀리|mm)");

	/** 깨진 말과 새어 나온 지시문 (12/31 예행연습 100개에서 나온 것) */
	private static final List<String> BROKEN = List.of("견 이에요", "만 원 아래를 버");

	/** 판정과 반대되는 말 `[제안]`. 통과인데 "안 맞아요", 불가인데 "문제없어요" 같은 것 */
	private static final Map<String, List<String>> CONTRADICTIONS = Map.of(
			"PASS", List.of("불가", "안 맞", "맞지 않", "들어가지 않", "안 들어가", "간섭이 있"),
			"WARN", List.of("불가", "들어가지 않", "안 들어가"),
			"FAIL", List.of("문제없", "문제 없", "잘 맞", "모두 맞", "간섭 없", "간섭이 없", "모두 통과", "통과했"));

	/** 예상 성능이 목표에 모자란데 목표를 채웠다고 하는 말. "목표를 넘어요", "목표 60프레임을 넘어요" */
	private static final Pattern GOAL_MET = Pattern
		.compile("목표(?:치|인|로 한)?(?:\\s*\\d+\\s*프레임| 프레임| 성능)?(?:[을를은는도]) (?:여유 있게 |\\S+ )?(?:넘|충족|채[우워]|달성)");

	/** 채웠다는 말과 같은 마디에 있으면 맞는 말이다. "목표를 넘지 못해요", "목표를 달성하기 위해 골랐어요" */
	private static final Pattern GOAL_NOT_MET = Pattern.compile("못|않|(?<!\\S)안 |수 없|어려|어렵|기에|기엔|기 위|는 데|도록|려고|려면");

	/** 채웠다는 말 앞에 있으면 지금이 아니라 바꾼 뒤의 이야기다. "옵션을 낮추면". "업스케일링 없이도", "낮추지 않아도"는 지금 이야기다 */
	private static final Pattern IF_CHANGED = Pattern
		.compile("낮추(?!지)|낮춰|(?<!안 )켜(?!지)|업스케일링(?!\\S* ?(?:없|안 |켜지|쓰지|사용하지))");

	/** 간섭이 아니라 성능 이야기를 하는 마디. "영상 재생이 불가해요"는 간섭 판정과 상관없다 (12/31 예행연습 T076) */
	private static final Pattern PERFORMANCE = Pattern.compile("재생|성능|목표|조건|요구|작업|메모리|용량|프레임");

	private static final Pattern FIT = Pattern.compile("간섭|조립|장착|호환|판정");

	/** 문장과 "~고", "~며", "~지만"으로 이은 마디 */
	private static final Pattern CLAUSE = Pattern.compile("[.!?,]|(?<=고|며|지만) ");

	/** "276만 원의 예산", "예산은 276만 원" */
	private static final Pattern BUDGET = Pattern
		.compile("예산(?:은|이|을)?\\s*(?:약\\s*)?(\\d[\\d,]*)\\s*만\\s*원|(\\d[\\d,]*)\\s*만\\s*원(?:대)?(?:의)?\\s예산(?! 안)");

	/** "예산이 13만 원 남았어요", "예산을 6만 원 넘었어요"처럼 예산과 총액의 차이를 말하는 뒷말 */
	private static final Pattern LEFT = Pattern.compile("^\\S*\\s*(?:\\S+ )?(?:남|여유|아[끼꼈])");

	private static final Pattern OVER = Pattern.compile("^\\S*\\s*(?:\\S+ )?(?:넘|초과)");

	private static final Set<String> SHORT_LEVELS = Set.of("가능", "버거움");

	/** 해상도 이름에 딸린 숫자 */
	private static final Map<String, List<Double>> RESOLUTIONS = Map.of("FHD", List.of(1080.0, 1920.0), "QHD",
			List.of(1440.0, 2560.0), "UHD", List.of(2160.0, 3840.0, 4.0), "4K", List.of(2160.0, 3840.0, 4.0));

	private FactChecker() {
	}

	public static List<Mismatch> check(String body, ExplanationFacts facts) {
		List<Mismatch> found = new ArrayList<>();
		if (body == null || body.isBlank()) {
			found.add(new Mismatch(Type.EMPTY, ""));
			return found;
		}
		if (body.length() > MAX_LENGTH) {
			found.add(new Mismatch(Type.TOO_LONG, body.length() + "자"));
		}
		String rest = checkModels(body, facts, found);
		rest = checkMoney(rest, facts, found);
		checkNumbers(rest, facts, found);
		checkBudget(body, facts, found);
		checkVerdict(body, facts, found);
		checkLevel(body, facts, found);
		checkText(body, found);
		return found;
	}

	/** 견적에 없는 모델명을 찾고, 숫자 검사에서 빠지게 모델명을 지운 문장을 돌려준다 */
	private static String checkModels(String body, ExplanationFacts facts, List<Mismatch> found) {
		Set<String> known = new HashSet<>();
		for (String text : factTexts(facts)) {
			Matcher matcher = MODEL.matcher(text);
			while (matcher.find()) {
				known.add(normalize(matcher.group()));
			}
		}
		Matcher matcher = MODEL.matcher(body);
		StringBuilder rest = new StringBuilder();
		while (matcher.find()) {
			if (!known.contains(normalize(matcher.group()))) {
				found.add(new Mismatch(Type.PART, matcher.group().strip()));
			}
			matcher.appendReplacement(rest, " ");
		}
		matcher.appendTail(rest);
		return rest.toString();
	}

	private static String checkMoney(String text, ExplanationFacts facts, List<Mismatch> found) {
		Set<Integer> money = moneyFacts(facts);
		StringBuilder rest = new StringBuilder();
		Matcher matcher = MAN_WON.matcher(text);
		while (matcher.find()) {
			double man = parse(matcher.group(1));
			long amount = Math.round(man * 10_000) + (matcher.group(2) == null ? 0 : Math.round(parse(matcher.group(2))));
			// "286만 원"은 만 원 아래를 버리거나 반올림한 값, "28.6만 원"은 천 원 아래를 버리거나 반올림한 값
			long unit = matcher.group(2) != null ? 1 : man == Math.floor(man) ? 10_000 : 1_000;
			if (!matches(amount, unit, money)) {
				found.add(new Mismatch(Type.MONEY, matcher.group().strip()));
			}
			matcher.appendReplacement(rest, " ");
		}
		matcher.appendTail(rest);
		matcher = WON.matcher(rest.toString());
		StringBuilder rest2 = new StringBuilder();
		while (matcher.find()) {
			long amount = Math.round(parse(matcher.group(1)));
			long unit = amount % 1_000 == 0 ? 1_000 : 1;
			if (!matches(amount, unit, money)) {
				found.add(new Mismatch(Type.MONEY, matcher.group().strip()));
			}
			matcher.appendReplacement(rest2, " ");
		}
		matcher.appendTail(rest2);
		return rest2.toString();
	}

	/** 견적의 가격을 unit 아래에서 버리거나 반올림한 값과 같아야 한다. 올린 값(2,862,730원 → 287만 원)은 틀린 것이다 */
	private static boolean matches(long amount, long unit, Set<Integer> money) {
		return money.stream()
			.anyMatch(fact -> amount == fact || amount == Math.floorDiv(fact, unit) * unit
					|| amount == Math.round(fact / (double) unit) * unit);
	}

	/** 남은 숫자는 견적의 글자와 값에 있는 숫자여야 한다. 1~10은 개수나 순서로 흔히 쓰여 넘긴다 */
	private static void checkNumbers(String text, ExplanationFacts facts, List<Mismatch> found) {
		Set<Double> allowed = numberFacts(facts);
		Matcher matcher = NUMBER.matcher(text);
		while (matcher.find()) {
			double value = parse(matcher.group());
			boolean small = value >= 1 && value <= 10 && value == Math.floor(value);
			// 소수점을 버린 프레임(78.6 → 78)은 맞는 값이다. 반올림(79)은 쓰지 않는다 (API 초안 3-3)
			boolean known = allowed.stream().anyMatch(fact -> fact == value || Math.floor(fact) == value);
			if (!small && !known) {
				found.add(new Mismatch(Type.NUMBER, matcher.group()));
			}
		}
	}

	private static void checkVerdict(String body, ExplanationFacts facts, List<Mismatch> found) {
		if (facts.verdict() == null) {
			return;
		}
		// 불가인 견적에 "문제없어요"라고 하면 무엇을 두고 한 말이든 잘못 읽힐 수 있어 글 전체를 본다
		List<String> clauses = "FAIL".equals(facts.verdict()) ? List.of(body)
				: CLAUSE.splitAsStream(body).filter(clause -> !PERFORMANCE.matcher(clause).find() || FIT.matcher(clause).find()).toList();
		for (String word : CONTRADICTIONS.getOrDefault(facts.verdict(), List.of())) {
			if (clauses.stream().anyMatch(clause -> clause.contains(word))) {
				found.add(new Mismatch(Type.VERDICT, word));
			}
		}
	}

	/** 총액을 예산이라고 쓰면 숫자는 견적에 있어도 틀린 말이다 */
	private static void checkBudget(String body, ExplanationFacts facts, List<Mismatch> found) {
		if (facts.budget() == null) {
			return;
		}
		Matcher matcher = BUDGET.matcher(body);
		while (matcher.find()) {
			double man = parse(matcher.group(1) != null ? matcher.group(1) : matcher.group(2));
			long amount = Math.round(man * 10_000);
			if (!matches(amount, 10_000, Set.of(facts.budget()))
					&& !isBudgetGap(amount, body.substring(matcher.end()), facts.budget() - facts.total())) {
				found.add(new Mismatch(Type.MONEY, matcher.group()));
			}
		}
	}

	/** @param left 예산에서 총액을 뺀 값. 남았으면 양수, 넘었으면 음수라 "남았다"와 "넘었다"를 바꿔 쓴 것도 걸린다 */
	private static boolean isBudgetGap(long amount, String after, int left) {
		return (left > 0 ? LEFT : OVER).matcher(after).find() && matches(amount, 10_000, Set.of(Math.abs(left)));
	}

	private static void checkLevel(String body, ExplanationFacts facts, List<Mismatch> found) {
		Object level = facts.performance() == null ? null : facts.performance().get("level");
		if (level == null || !SHORT_LEVELS.contains(level)) {
			return;
		}
		for (String sentence : body.split("[.!?]")) {
			Matcher matcher = GOAL_MET.matcher(sentence);
			while (matcher.find()) {
				String claim = matcher.group() + CLAUSE.split(sentence.substring(matcher.end()), 2)[0];
				String before = sentence.substring(0, matcher.start());
				if (!GOAL_NOT_MET.matcher(claim).find() && !IF_CHANGED.matcher(before).find()) {
					found.add(new Mismatch(Type.LEVEL, matcher.group()));
				}
			}
		}
	}

	private static void checkText(String body, List<Mismatch> found) {
		Matcher matcher = HANGUL_NUMBER.matcher(body);
		while (matcher.find()) {
			found.add(new Mismatch(Type.NUMBER, matcher.group()));
		}
		BROKEN.stream().filter(body::contains).forEach(text -> found.add(new Mismatch(Type.TEXT, text)));
	}

	/** 견적의 가격. 합계, 예산, 예산과의 차이, 고칠 부품의 가격 차이도 쓸 수 있다 */
	private static Set<Integer> moneyFacts(ExplanationFacts facts) {
		Set<Integer> money = new HashSet<>();
		money.add(facts.total());
		if (facts.budget() != null) {
			money.add(facts.budget());
			money.add(Math.abs(facts.budget() - facts.total()));
		}
		facts.items().stream().map(ExplanationFacts.Line::price).filter(Objects::nonNull).forEach(money::add);
		facts.issues().forEach(issue -> issue.priceDiffs().forEach(diff -> money.add(Math.abs(diff))));
		return money;
	}

	private static Set<Double> numberFacts(ExplanationFacts facts) {
		Set<Double> numbers = new HashSet<>();
		for (String text : factTexts(facts)) {
			Matcher matcher = NUMBER.matcher(text);
			while (matcher.find()) {
				numbers.add(parse(matcher.group()));
			}
		}
		facts.items().forEach(item -> numbers.add((double) item.quantity()));
		for (ExplanationFacts.Issue issue : facts.issues()) {
			for (Double value : new Double[] { issue.actual(), issue.limit(), issue.over() }) {
				if (value != null) {
					numbers.add(value);
				}
			}
		}
		addValues(facts.conditions(), numbers);
		addValues(facts.performance(), numbers);
		return numbers;
	}

	/** 조건과 예상 성능의 숫자, 안내 문구에 있는 숫자, 해상도 이름에 딸린 숫자 */
	private static void addValues(Object value, Set<Double> numbers) {
		if (value instanceof Number number) {
			numbers.add(number.doubleValue());
		}
		else if (value instanceof String text && RESOLUTIONS.containsKey(text.toUpperCase(Locale.ROOT))) {
			numbers.addAll(RESOLUTIONS.get(text.toUpperCase(Locale.ROOT)));
		}
		else if (value instanceof String text) {
			Matcher matcher = NUMBER.matcher(text);
			while (matcher.find()) {
				numbers.add(parse(matcher.group()));
			}
		}
		else if (value instanceof Map<?, ?> map) {
			map.values().forEach(inner -> addValues(inner, numbers));
		}
		else if (value instanceof List<?> list) {
			list.forEach(inner -> addValues(inner, numbers));
		}
	}

	/** 부품 이름과 검사 문구 */
	private static List<String> factTexts(ExplanationFacts facts) {
		List<String> texts = new ArrayList<>();
		facts.items().stream().map(ExplanationFacts.Line::name).filter(Objects::nonNull).forEach(texts::add);
		facts.issues().stream().map(ExplanationFacts.Issue::message).filter(Objects::nonNull).forEach(texts::add);
		return texts;
	}

	private static String normalize(String model) {
		String key = model.replaceAll("\\s|-", "").toUpperCase(Locale.ROOT).replace("RYZEN", "라이젠").replace("COREULTRA", "ULTRA")
			.replace("코어울트라", "ULTRA");
		Matcher cpu = CPU_SERIES.matcher(key);
		return cpu.matches() ? cpu.group(1) : key;
	}

	private static double parse(String number) {
		return Double.parseDouble(number.replace(",", ""));
	}

}
