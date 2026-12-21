package dev.huey.stardrift.managers;

import dev.huey.stardrift.Stardrift;
import org.bukkit.configuration.file.FileConfiguration;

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
    return new TeleportManager.Warmup(
      config.getInt("tpa." + type.name() + ".warmup"),
      config.getDouble("tpa.movement.restart-distance"),
      config.getDouble("tpa.movement.cancel-distance"));
  }
}
