package dev.huey.stardrift.bases;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.managers.ConfigManager.Feature;
import dev.huey.stardrift.utils.Items;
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

/** A scroll is an item that does something when right-clicked, in the air or on a plain block. */
public abstract class ScrollListener implements Listener {

  public abstract ScrollManager manager();

  /** Runs once the click is accepted and cancelled. */
  public abstract void activate(Player pl);

  @EventHandler(priority = EventPriority.HIGH)
  public void onInteract(PlayerInteractEvent ev) {
    Action action = ev.getAction();
    Player pl = ev.getPlayer();
    if ((action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK)
        || ev.useItemInHand() == Event.Result.DENY
        || pl.getGameMode() == GameMode.SPECTATOR
        || !manager().isScroll(ev.getItem())
        || !manager().isEnabled()) {
      return;
    }
    // Both hands fire an event; the main hand's scroll wins, whichever kind it is.
    if (ev.getHand() == EquipmentSlot.OFF_HAND && Items.isAnyScroll(pl.getInventory().getItemInMainHand())) {
      return;
    }

    Block clicked = ev.getClickedBlock();
    if (clicked != null) {
      // Waystones open their own menu, and things like looms and chests keep working,
      // unless the player sneaks.
      boolean usable = clicked.getType().isInteractable() && !pl.isSneaking();
      boolean waystone = Stardrift.configManager.isEnabled(Feature.waystone)
        && Stardrift.waystoneManager.isPart(clicked);
      if (usable || waystone) {
        return;
      }
    }
    ev.setCancelled(true);
    pl.swingHand(ev.getHand());
    activate(pl);
  }
}
