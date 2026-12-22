package dev.huey.stardrift;

import dev.huey.stardrift.managers.CommandsManager;
import dev.huey.stardrift.managers.ConfigManager;
import dev.huey.stardrift.managers.CooldownManager;
import dev.huey.stardrift.managers.EventsManager;
import dev.huey.stardrift.managers.MenuManager;
import dev.huey.stardrift.managers.TeleportManager;
import dev.huey.stardrift.managers.TpaManager;
import dev.huey.stardrift.managers.TranslationsManager;
import dev.huey.stardrift.managers.WarpScrollManager;
import dev.huey.stardrift.managers.WaystoneDisplayManager;
import dev.huey.stardrift.managers.WaystoneManager;
import dev.huey.stardrift.managers.WaystoneMenuManager;
import dev.huey.stardrift.managers.WaystoneThemeManager;
import org.bukkit.plugin.java.JavaPlugin;
import xyz.xenondevs.invui.InvUI;

public final class Stardrift extends JavaPlugin {

  public static Stardrift inst;

  public static ConfigManager configManager;
  public static TranslationsManager translationsManager;
  public static CooldownManager cooldownManager;
  public static TeleportManager teleportManager;
  public static TpaManager tpaManager;
  public static WaystoneThemeManager waystoneThemeManager;
  public static WaystoneManager waystoneManager;
  public static WarpScrollManager warpScrollManager;
  public static WaystoneDisplayManager waystoneDisplayManager;
  public static MenuManager menuManager;
  public static WaystoneMenuManager waystoneMenuManager;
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
    // Themes come first, as waystones are loaded by theme id.
    waystoneThemeManager = new WaystoneThemeManager();
    waystoneManager = new WaystoneManager();
    warpScrollManager = new WarpScrollManager();
    waystoneDisplayManager = new WaystoneDisplayManager();
    waystoneDisplayManager.showAll();
    InvUI.getInstance().setPlugin(this);
    menuManager = new MenuManager();
    waystoneMenuManager = new WaystoneMenuManager();
    eventsManager = new EventsManager();
    commandsManager = new CommandsManager();

    getLogger().info("Stardrift has been enabled!");
  }

  @Override
  public void onDisable() {
    commandsManager = null;
    eventsManager = null;
    waystoneMenuManager = null;
    menuManager = null;
    // Null when enabling failed part way.
    if (waystoneDisplayManager != null) {
      waystoneDisplayManager.hideAll();
    }
    waystoneDisplayManager = null;
    warpScrollManager = null;
    waystoneManager = null;
    waystoneThemeManager = null;
    tpaManager = null;
    teleportManager = null;
    cooldownManager = null;
    translationsManager = null;
    configManager = null;
    inst = null;

    getLogger().info("Stardrift has been disabled!");
  }
}
