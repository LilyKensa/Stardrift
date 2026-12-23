package dev.huey.stardrift.utils;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public final class Durations {

  private record Unit(String suffix, long seconds) {}

  private static final List<Unit> UNITS = List.of(
    new Unit("d", 86400L),
    new Unit("h", 3600L),
    new Unit("m", 60L),
    new Unit("s", 1L)
  );

  private static final Map<String, Long> SECONDS_BY_SUFFIX = UNITS.stream()
    .collect(Collectors.toUnmodifiableMap(Unit::suffix, Unit::seconds));

  private static final Pattern TOKEN =
    Pattern.compile("\\s*(\\d+)\\s*([dhms])?", Pattern.CASE_INSENSITIVE);

  /**
   * Reads text like {@code 1h30m}, {@code 45s}, {@code 2d} or a bare number of seconds.
   * {@code never} is 0. Anything unreadable or overflowing gives the fallback.
   */
  public static long parse(String text, long fallback) {
    if (text == null) {
      return fallback;
    }
    String trimmed = text.trim();
    if (trimmed.isEmpty()) {
      return fallback;
    }
    if (trimmed.equalsIgnoreCase("never")) {
      return 0L;
    }

    Matcher matcher = TOKEN.matcher(trimmed);
    long total = 0L;
    int pos = 0;

    while (pos < trimmed.length()) {
      if (!matcher.region(pos, trimmed.length()).lookingAt()) {
        return fallback;
      }

      String unit = matcher.group(2);
      // Bare seconds are only allowed as the entire input.
      if (unit == null && (pos != 0 || matcher.end() != trimmed.length())) {
        return fallback;
      }

      try {
        long value = Long.parseLong(matcher.group(1));
        long scale = unit == null ? 1L : SECONDS_BY_SUFFIX.get(unit.toLowerCase(Locale.ROOT));
        total = Math.addExact(total, Math.multiplyExact(value, scale));
      } catch (ArithmeticException | NumberFormatException e) {
        return fallback;
      }

      pos = matcher.end();
    }

    return total;
  }

  /** Like {@code 1h 05m 03s}, only the start isn't padded. */
  public static String format(long seconds) {
    if (seconds <= 0) {
      return "0s";
    }

    StringBuilder out = new StringBuilder();
    long remaining = seconds;

    for (Unit unit : UNITS) {
      long amount = remaining / unit.seconds();
      remaining %= unit.seconds();

      if (out.isEmpty()) {
        if (amount == 0) continue;
      }
      else {
        out.append(' ');
      }
      out.append(out.isEmpty() ? amount : "%02d".formatted(amount))
        .append(unit.suffix());
    }

    return out.toString();
  }
}