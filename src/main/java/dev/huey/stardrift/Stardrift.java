package dev.huey.stardrift;

import dev.huey.stardrift.managers.CommandsManager;
import dev.huey.stardrift.managers.ConfigManager;
import dev.huey.stardrift.managers.CooldownManager;
import dev.huey.stardrift.managers.EventsManager;
import dev.huey.stardrift.managers.GiveManager;
import dev.huey.stardrift.managers.GraveAdminMenuManager;
import dev.huey.stardrift.managers.GraveDisplayManager;
import dev.huey.stardrift.managers.GraveManager;
import dev.huey.stardrift.managers.GraveMenuManager;
import dev.huey.stardrift.managers.MenuManager;
import dev.huey.stardrift.managers.MigrationManager;
import dev.huey.stardrift.managers.PositionManager;
import dev.huey.stardrift.managers.RecoveryScrollManager;
import dev.huey.stardrift.managers.RewindScrollManager;
import dev.huey.stardrift.managers.RiftPaperManager;
import dev.huey.stardrift.managers.SpawnScrollManager;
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
  public static PositionManager positionManager;
  public static TeleportManager teleportManager;
  public static TpaManager tpaManager;
  public static WaystoneThemeManager waystoneThemeManager;
  public static WaystoneManager waystoneManager;
  public static RiftPaperManager riftPaperManager;
  public static WarpScrollManager warpScrollManager;
  public static RecoveryScrollManager recoveryScrollManager;
  public static RewindScrollManager rewindScrollManager;
  public static SpawnScrollManager spawnScrollManager;
  public static GiveManager giveManager;
  public static MigrationManager migrationManager;
  public static WaystoneDisplayManager waystoneDisplayManager;
  public static GraveManager graveManager;
  public static GraveDisplayManager graveDisplayManager;
  public static MenuManager menuManager;
  public static WaystoneMenuManager waystoneMenuManager;
  public static GraveMenuManager graveMenuManager;
  public static GraveAdminMenuManager graveAdminMenuManager;
  public static EventsManager eventsManager;
  public static CommandsManager commandsManager;

  @Override
  public void onEnable() {
    inst = this;

    // Config must come first: other managers read from it.
    configManager = new ConfigManager();
    translationsManager = new TranslationsManager();
    cooldownManager = new CooldownManager();
    positionManager = new PositionManager();
    positionManager.start();
    teleportManager = new TeleportManager();
    tpaManager = new TpaManager();
    // Themes come first, as waystones are loaded by theme id.
    waystoneThemeManager = new WaystoneThemeManager();
    waystoneManager = new WaystoneManager();
    warpScrollManager = new WarpScrollManager();
    recoveryScrollManager = new RecoveryScrollManager();
    rewindScrollManager = new RewindScrollManager();
    spawnScrollManager = new SpawnScrollManager();
    // After the scrolls: its recipe and tooltip depend on which of them are enabled.
    riftPaperManager = new RiftPaperManager();
    giveManager = new GiveManager();
    migrationManager = new MigrationManager();
    waystoneDisplayManager = new WaystoneDisplayManager();
    waystoneDisplayManager.showAll();
    waystoneDisplayManager.startParticles();
    // Graves are loaded before their displays, which read them.
    graveManager = new GraveManager();
    graveDisplayManager = new GraveDisplayManager();
    graveDisplayManager.showAll();
    graveDisplayManager.start();
    graveManager.start();
    InvUI.getInstance().setPlugin(this);
    menuManager = new MenuManager();
    waystoneMenuManager = new WaystoneMenuManager();
    graveMenuManager = new GraveMenuManager();
    graveAdminMenuManager = new GraveAdminMenuManager();
    eventsManager = new EventsManager();
    commandsManager = new CommandsManager();

    getLogger().info("Stardrift has been enabled!");
  }

  @Override
  public void onDisable() {
    commandsManager = null;
    eventsManager = null;
    graveAdminMenuManager = null;
    graveMenuManager = null;
    waystoneMenuManager = null;
    menuManager = null;
    // Null when enabling failed part way.
    if (graveManager != null) {
      graveManager.stop();
    }
    if (graveDisplayManager != null) {
      graveDisplayManager.hideAll();
    }
    graveDisplayManager = null;
    graveManager = null;
    if (waystoneDisplayManager != null) {
      waystoneDisplayManager.hideAll();
    }
    waystoneDisplayManager = null;
    migrationManager = null;
    giveManager = null;
    riftPaperManager = null;
    spawnScrollManager = null;
    rewindScrollManager = null;
    recoveryScrollManager = null;
    warpScrollManager = null;
    waystoneManager = null;
    waystoneThemeManager = null;
    tpaManager = null;
    teleportManager = null;
    // Null when enabling failed part way.
    if (positionManager != null) {
      positionManager.stop();
    }
    positionManager = null;
    cooldownManager = null;
    translationsManager = null;
    configManager = null;
    inst = null;

    getLogger().info("Stardrift has been disabled!");
  }
}
