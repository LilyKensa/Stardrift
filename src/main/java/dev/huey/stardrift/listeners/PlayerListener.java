package dev.huey.stardrift.listeners;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.managers.TeleportManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

public class PlayerListener implements Listener {

  @EventHandler
  public void onQuit(PlayerQuitEvent ev) {
    Player pl = ev.getPlayer();
    Stardrift.teleportManager.cancel(pl, TeleportManager.Result.unavailable);
    Stardrift.tpaManager.removeAll(pl);
  }
}
