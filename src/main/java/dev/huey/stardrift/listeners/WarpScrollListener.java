package dev.huey.stardrift.listeners;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.utils.Effects;
import org.bukkit.GameMode;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

public class WarpScrollListener implements Listener {

  @EventHandler(priority = EventPriority.HIGH)
  public void onInteract(PlayerInteractEvent ev) {
    Action action = ev.getAction();
    Player pl = ev.getPlayer();
    if ((action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK)
        || ev.useItemInHand() == Event.Result.DENY
        || pl.getGameMode() == GameMode.SPECTATOR
        || !Stardrift.warpScrollManager.isScroll(ev.getItem())) {
      return;
    }
    // Both hands fire an event; the main hand's scroll wins.
    if (ev.getHand() == EquipmentSlot.OFF_HAND
        && Stardrift.warpScrollManager.isScroll(pl.getInventory().getItemInMainHand())) {
      return;
    }

    Block clicked = ev.getClickedBlock();
    if (clicked != null) {
      // Waystones open their own menu, and things like looms and chests keep working,
      // unless the player sneaks.
      boolean usable = clicked.getType().isInteractable() && !pl.isSneaking();
      if (usable || Stardrift.waystoneManager.isPart(clicked)) {
        return;
      }
    }
    ev.setCancelled(true);
    Effects.scrollOpen(pl);
    Stardrift.waystoneMenuManager.openScroll(pl);
  }
}
