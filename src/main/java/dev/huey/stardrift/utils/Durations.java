package dev.huey.stardrift.utils;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Durations {

  private static final Pattern whole = Pattern.compile("(\\d+\\s*[dhms]\\s*)+", Pattern.CASE_INSENSITIVE);
  private static final Pattern part = Pattern.compile("(\\d+)\\s*([dhms])", Pattern.CASE_INSENSITIVE);

  private Durations() {}

  /**
   * Reads text like {@code 1h30m}, {@code 45s}, {@code 2d} or a bare number of seconds.
   * {@code never} is 0. Anything unreadable gives the fallback.
   */
  public static long parse(String text, long fallback) {
    if (text == null) {
      return fallback;
    }
    String trimmed = text.trim();
    if (trimmed.equalsIgnoreCase("never")) {
      return 0;
    }
    try {
      if (trimmed.matches("\\d+")) {
        return Long.parseLong(trimmed);
      }
      if (!whole.matcher(trimmed).matches()) {
        return fallback;
      }
      long total = 0;
      Matcher matcher = part.matcher(trimmed);
      while (matcher.find()) {
        total += Long.parseLong(matcher.group(1)) * unitSeconds(matcher.group(2).toLowerCase());
      }
      return total;
    } catch (NumberFormatException e) {
      return fallback;
    }
  }

  /** Like {@code 1h 5m 3s}, leaving out the parts that are zero. */
  public static String format(long seconds) {
    if (seconds <= 0) {
      return "0s";
    }
    StringBuilder text = new StringBuilder();
    append(text, seconds / 86400, "d");
    append(text, seconds % 86400 / 3600, "h");
    append(text, seconds % 3600 / 60, "m");
    append(text, seconds % 60, "s");
    return text.toString();
  }

  private static void append(StringBuilder text, long amount, String unit) {
    if (amount > 0) {
      if (!text.isEmpty()) {
        text.append(' ');
      }
      text.append(amount).append(unit);
    }
  }

  private static long unitSeconds(String unit) {
    return switch (unit) {
      case "d" -> 86400;
      case "h" -> 3600;
      case "m" -> 60;
      default -> 1;
    };
  }
}
