package dev.huey.stardrift.managers;

import dev.huey.stardrift.Stardrift;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

public class ConfigManager {

  public static final String defaultLocale = "en-us";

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
  public int getTpaTimeout() {
    return Math.max(1, config.getInt("tpa.timeout"));
  }

  public int getTpaCooldown(TpaManager.Type type) {
    return config.getInt("tpa." + type.name() + ".cooldown");
  }

  public TeleportManager.Warmup getTpaWarmup(TpaManager.Type type) {
    return warmup("tpa." + type.name() + ".warmup", "tpa.movement");
  }

  public int getWaystoneCooldown() {
    return config.getInt("waystone.cooldown");
  }

  public TeleportManager.Warmup getWaystoneWarmup() {
    return warmup("waystone.warmup", "waystone.movement");
  }

  private TeleportManager.Warmup warmup(String secondsKey, String movementKey) {
    return new TeleportManager.Warmup(
      config.getInt(secondsKey),
      config.getDouble(movementKey + ".restart-distance"),
      config.getDouble(movementKey + ".cancel-distance"));
  }
}
