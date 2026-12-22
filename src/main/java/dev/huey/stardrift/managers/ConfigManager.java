package dev.huey.stardrift.managers;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.utils.Durations;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

public class ConfigManager {

  public static final String defaultLocale = "en-us";

  /** The features server owners can switch off. {@code key} is the config section. */
  public enum Feature {
    none(null), tpa("tpa"), waystone("waystone"), warpScroll("warp-scroll"), grave("grave"),
    rewindScroll("rewind-scroll"), spawnScroll("spawn-scroll");

    public final String key;

    Feature(String key) {
      this.key = key;
    }
  }

  public FileConfiguration config;

  public ConfigManager() {
    Stardrift.inst.saveDefaultConfig();
    reload();
  }

  public void reload() {
    Stardrift.inst.reloadConfig();
    config = Stardrift.inst.getConfig();
  }

  /** A yml file read straight from the jar, for data that users are not meant to edit. */
  public YamlConfiguration loadBundled(String path) {
    return YamlConfiguration.loadConfiguration(
      new InputStreamReader(Stardrift.inst.getResource(path), StandardCharsets.UTF_8));
  }

  public String getLocale() {
    return config.getString("language", defaultLocale);
  }

  // Single-argument getters fall back to the bundled config.yml when a key is missing.
  public boolean isEnabled(Feature feature) {
    return switch (feature) {
      case none -> true;
      // Scrolls take you to waystones, so they cannot work without them.
      case warpScroll -> config.getBoolean("warp-scroll.enabled") && isEnabled(Feature.waystone);
      default -> config.getBoolean(feature.key + ".enabled");
    };
  }

  public int getTpaTimeout() {
    return Math.max(1, config.getInt("tpa.timeout"));
  }

  public int getTpaCooldown(TpaManager.Type type) {
    return config.getInt("tpa." + type.name() + ".cooldown");
  }

  public TeleportManager.Warmup getTpaWarmup(TpaManager.Type type) {
    return warmup("tpa." + type.name() + ".warmup", "tpa.movement");
  }

  /** Blocks a player may walk away from a waystone before its menu closes. 0 or less never closes it. */
  public double getWaystoneMenuDistance() {
    return config.getDouble("waystone.menu-distance");
  }

  /** Blocks a player may walk away from a grave before its menu closes. 0 or less never closes it. */
  public double getGraveMenuDistance() {
    return config.getDouble("grave.menu-distance");
  }

  public int getWaystoneCooldown() {
    return config.getInt("waystone.cooldown");
  }

  public TeleportManager.Warmup getWaystoneWarmup() {
    return warmup("waystone.warmup", "waystone.movement");
  }

  /** Seconds a grave lasts. 0 means it never expires. */
  public long getGraveExpiry() {
    return Durations.parse(config.getString("grave.expiry"), 1800);
  }

  /** The share of experience kept in a grave, from 0 to 1. Written as a percentage. */
  public double getGraveRetainedXp() {
    String text = config.getString("grave.retain-xp", "80%").trim();
    if (text.endsWith("%")) {
      text = text.substring(0, text.length() - 1).trim();
    }
    try {
      return Math.clamp(Double.parseDouble(text) / 100, 0.0, 1.0);
    } catch (NumberFormatException e) {
      return 0.8;
    }
  }

  public boolean isGravePeekAllowed() {
    return config.getBoolean("grave.peek");
  }

  public boolean isGraveFastPickupAllowed() {
    return config.getBoolean("grave.allow-fast-pickup");
  }

  /** Whether a grave appears where its owner last stood safely, rather than where they died. */
  public boolean isGraveSafePlacement() {
    return config.getBoolean("grave.safe-placement", true);
  }

  /** Whether graves send their owner to where they last stood safely, rather than to the grave. */
  public boolean isGraveSafeTeleport() {
    return config.getBoolean("grave.safe-teleport");
  }

  /** How many places the rewind scroll remembers. */
  public int getRewindHistory() {
    return Math.max(1, config.getInt("rewind-scroll.history"));
  }

  /** The cooldown of a teleporting scroll, which is configured under the scroll's id. */
  public int getScrollCooldown(String id) {
    return config.getInt(id + ".cooldown");
  }

  public TeleportManager.Warmup getScrollWarmup(String id) {
    return warmup(id + ".warmup", id + ".movement");
  }

  public int getRecoveryCooldown() {
    return config.getInt("grave.recovery.cooldown");
  }

  public TeleportManager.Warmup getRecoveryWarmup() {
    return warmup("grave.recovery.warmup", "grave.recovery.movement");
  }

  private TeleportManager.Warmup warmup(String secondsKey, String movementKey) {
    return new TeleportManager.Warmup(
      config.getInt(secondsKey),
      config.getDouble(movementKey + ".restart-distance"),
      config.getDouble(movementKey + ".cancel-distance"));
  }
}
