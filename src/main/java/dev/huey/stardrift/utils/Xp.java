package dev.huey.stardrift.utils;

import org.bukkit.entity.Player;

public final class Xp {

  private Xp() {}

  /** The player's total experience points: all their levels plus the progress to the next. */
  public static int total(Player pl) {
    return pointsToReach(pl.getLevel()) + Math.round(pl.getExp() * pointsForLevel(pl.getLevel()));
  }

  // Vanilla's formulas, as they are not in the API.
  private static int pointsToReach(int level) {
    if (level <= 16) {
      return level * level + 6 * level;
    }
    if (level <= 31) {
      return (int) (2.5 * level * level - 40.5 * level + 360);
    }
    return (int) (4.5 * level * level - 162.5 * level + 2220);
  }

  private static int pointsForLevel(int level) {
    if (level <= 15) {
      return 2 * level + 7;
    }
    if (level <= 30) {
      return 5 * level - 38;
    }
    return 9 * level - 158;
  }
}
