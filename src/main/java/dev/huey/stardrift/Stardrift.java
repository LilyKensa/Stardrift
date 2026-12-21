package dev.huey.stardrift;

import dev.huey.stardrift.managers.CommandsManager;
import dev.huey.stardrift.managers.ConfigManager;
import dev.huey.stardrift.managers.CooldownManager;
import dev.huey.stardrift.managers.EventsManager;
import dev.huey.stardrift.managers.TeleportManager;
import dev.huey.stardrift.managers.TpaManager;
import dev.huey.stardrift.managers.TranslationsManager;
import org.bukkit.plugin.java.JavaPlugin;

public final class Stardrift extends JavaPlugin {

  public static Stardrift inst;

  public static ConfigManager configManager;
  public static TranslationsManager translationsManager;
  public static CooldownManager cooldownManager;
  public static TeleportManager teleportManager;
  public static TpaManager tpaManager;
  public static EventsManager eventsManager;
  public static CommandsManager commandsManager;

  @Override
  public void onEnable() {
    inst = this;

    // Config must come first: other managers read from it.
    configManager = new ConfigManager();
    translationsManager = new TranslationsManager();
    cooldownManager = new CooldownManager();
    teleportManager = new TeleportManager();
    tpaManager = new TpaManager();
    eventsManager = new EventsManager();
    commandsManager = new CommandsManager();

    getLogger().info("Stardrift has been enabled!");
  }

  @Override
  public void onDisable() {
    commandsManager = null;
    eventsManager = null;
    tpaManager = null;
    teleportManager = null;
    cooldownManager = null;
    translationsManager = null;
    configManager = null;
    inst = null;

    getLogger().info("Stardrift has been disabled!");
  }
}
