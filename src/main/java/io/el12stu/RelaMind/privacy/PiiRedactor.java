package io.el12stu.RelaMind.privacy;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.UUID;

/**
 * Conservative, local text masking for common identifiers before model egress.
 * This is data minimization, not a guarantee that every personal detail is detected.
 */
public final class PiiRedactor {

    private static final Pattern CHINESE_ID = Pattern.compile(
            "(?<![0-9A-Za-z])[1-9][0-9]{5}(?:18|19|20)[0-9]{2}"
                    + "(?:0[1-9]|1[0-2])(?:0[1-9]|[12][0-9]|3[01])[0-9]{3}[0-9Xx]"
                    + "(?![0-9A-Za-z])");
    private static final Pattern EMAIL = Pattern.compile(
            "(?<![A-Za-z0-9.!#$%&'*+/=?^_`{|}~-])"
                    + "[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)+");
    private static final Pattern BANK_CARD_CANDIDATE = Pattern.compile(
            "(?<![0-9])(?:[0-9][ -]?){14,18}[0-9](?![0-9])");
    private static final Pattern MOBILE = Pattern.compile(
            "(?<![0-9])(?:\\+?86[ -]?)?1[3-9](?:[ -]?[0-9]){9}(?![0-9])");
    private static final Pattern LABELED_NAME = Pattern.compile(
            "(?:我叫|我的名字是|姓名[：:\\s]*|联系人[：:\\s]*)"
                    + "([\\u4e00-\\u9fff]{2,4})(?![\\u4e00-\\u9fff])");
    private static final int[] ID_WEIGHTS = {
            7, 9, 10, 5, 8, 4, 2, 1, 6, 3, 7, 9, 10, 5, 8, 4, 2
    };
    private static final char[] ID_CHECKSUM = "10X98765432".toCharArray();

    private final List<Pattern> exactNamePatterns;

    public PiiRedactor(String configuredNames) {
        this.exactNamePatterns = parseNames(configuredNames).stream()
                .map(name -> Pattern.compile(
                        Pattern.quote(name)
                                + "(?=$|[^\\u4e00-\\u9fff]|的|说|来|问|和|与|在|称|把|给|向|跟|是|"
                                + "不|很|还|也|就|已|曾|从|对|让|一|今|等)"))
                .toList();
    }

    public Session newSession() {
        return new Session();
    }

    public RedactedText redact(String text) {
        return newSession().redact(text);
    }

    private static List<String> parseNames(String configuredNames) {
        if (configuredNames == null || configuredNames.isBlank()) {
            return List.of();
        }
        List<String> names = new ArrayList<>();
        for (String item : configuredNames.split("[,\\r\\n]")) {
            String name = item.trim();
            if (name.length() >= 2 && name.length() <= 20 && !names.contains(name)) {
                names.add(name);
            }
        }
        names.sort(Comparator.comparingInt(String::length).reversed());
        return List.copyOf(names);
    }

    private static boolean isValidChineseId(String value) {
        if (value == null || value.length() != 18) {
            return false;
        }
        int sum = 0;
        for (int index = 0; index < ID_WEIGHTS.length; index++) {
            sum += Character.digit(value.charAt(index), 10) * ID_WEIGHTS[index];
        }
        return Character.toUpperCase(value.charAt(17)) == ID_CHECKSUM[sum % 11];
    }

    private static boolean passesLuhn(String value) {
        String digits = value.replaceAll("[ -]", "");
        if (digits.length() < 15 || digits.length() > 19) {
            return false;
        }
        int sum = 0;
        boolean doubleDigit = false;
        for (int index = digits.length() - 1; index >= 0; index--) {
            int digit = digits.charAt(index) - '0';
            if (doubleDigit) {
                digit *= 2;
                if (digit > 9) {
                    digit -= 9;
                }
            }
            sum += digit;
            doubleDigit = !doubleDigit;
        }
        return sum % 10 == 0;
    }

    public enum Category {
        PERSON,
        CHINESE_ID,
        BANK_CARD,
        MOBILE,
        EMAIL
    }

    public record RedactedText(String text, Set<Category> categories, int replacements) {
        public RedactedText {
            categories = Set.copyOf(categories);
        }
    }

    public final class Session {

        private final Map<Key, String> placeholders = new LinkedHashMap<>();
        private final Map<Category, Integer> nextIndex = new LinkedHashMap<>();
        private int replacements;

        private Session() {}

        public synchronized RedactedText redact(String text) {
            if (text == null || text.isEmpty()) {
                return new RedactedText(text, Set.of(), 0);
            }
            int before = replacements;
            Set<Category> detected = new LinkedHashSet<>();
            String redacted = replace(text, CHINESE_ID, 0, Category.CHINESE_ID,
                    PiiRedactor::isValidChineseId, detected);
            redacted = replace(redacted, EMAIL, 0, Category.EMAIL, ignored -> true, detected);
            redacted = replace(redacted, BANK_CARD_CANDIDATE, 0, Category.BANK_CARD,
                    PiiRedactor::passesLuhn, detected);
            redacted = replace(redacted, MOBILE, 0, Category.MOBILE, ignored -> true, detected);
            redacted = replace(redacted, LABELED_NAME, 1, Category.PERSON, ignored -> true, detected);
            for (Pattern exactName : exactNamePatterns) {
                redacted = replace(redacted, exactName, 0, Category.PERSON, ignored -> true, detected);
            }
            return new RedactedText(redacted, detected, replacements - before);
        }

        public synchronized String restore(String text) {
            if (text == null || text.isEmpty()) {
                return text;
            }
            String restored = text;
            for (Map.Entry<Key, String> entry : placeholders.entrySet().stream()
                    .sorted(Map.Entry.<Key, String>comparingByValue(
                            Comparator.comparingInt(String::length).reversed()))
                    .toList()) {
                restored = restored.replace(entry.getValue(), entry.getKey().value());
            }
            return restored;
        }

        public synchronized Set<String> placeholderTokens() {
            return Set.copyOf(placeholders.values());
        }

        private String replace(
                String text,
                Pattern pattern,
                int group,
                Category category,
                Predicate<String> validator,
                Set<Category> detected) {
            Matcher matcher = pattern.matcher(text);
            StringBuilder result = new StringBuilder(text.length());
            int copiedThrough = 0;
            boolean changed = false;
            while (matcher.find()) {
                String value = matcher.group(group);
                if (!validator.test(value)) {
                    continue;
                }
                int start = matcher.start(group);
                int end = matcher.end(group);
                result.append(text, copiedThrough, start)
                        .append(placeholder(category, value));
                copiedThrough = end;
                replacements++;
                detected.add(category);
                changed = true;
            }
            if (!changed) {
                return text;
            }
            return result.append(text, copiedThrough, text.length()).toString();
        }

        private String placeholder(Category category, String value) {
            Key key = new Key(category, value);
            return placeholders.computeIfAbsent(key, ignored -> {
                int index = nextIndex.merge(category, 1, Integer::sum);
                return "[[RM_PII_" + UUID.randomUUID() + "_" + category.name() + "_" + index + "]]";
            });
        }
    }

    private record Key(Category category, String value) {}
}
