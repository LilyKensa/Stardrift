package dev.huey.stardrift.listeners;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.managers.ConfigManager.Feature;
import dev.huey.stardrift.managers.GraveManager.Grave;
import org.bukkit.Chunk;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.inventory.EquipmentSlot;

public class GraveListener implements Listener {

  // Last, so the drops are what other plugins have left of them.
  @EventHandler(priority = EventPriority.HIGHEST)
  public void onDeath(PlayerDeathEvent ev) {
    if (Stardrift.configManager.isEnabled(Feature.grave)) {
      Stardrift.graveManager.create(ev);
    }
  }

  @EventHandler
  public void onRespawn(PlayerRespawnEvent ev) {
    Player pl = ev.getPlayer();
    // A tick later, once the player is back in the world and can read chat.
    Stardrift.inst.getServer().getScheduler().runTask(Stardrift.inst, () -> {
      if (pl.isOnline()) {
        Stardrift.graveManager.announce(pl);
      }
    });
  }

  @EventHandler
  public void onEntitiesLoad(EntitiesLoadEvent ev) {
    Chunk chunk = ev.getChunk();
    // A tick later, so nothing is spawned while the chunk's entities are still being added.
    Stardrift.inst.getServer().getScheduler().runTask(Stardrift.inst, () ->
      Stardrift.graveDisplayManager.showIn(chunk.getWorld(), chunk.getX(), chunk.getZ()));
  }

  @EventHandler(priority = EventPriority.HIGH)
  public void onInteract(PlayerInteractAtEntityEvent ev) {
    Grave grave = Stardrift.graveDisplayManager.graveOf(ev.getRightClicked());
    if (grave == null) {
      return;
    }
    // Both hands fire an event, so only the main hand opens anything.
    ev.setCancelled(true);
    if (ev.getHand() != EquipmentSlot.HAND) {
      return;
    }
    Player pl = ev.getPlayer();
    // Whoever cannot take things sneaks into the menu instead, to look.
    if (pl.isSneaking() && Stardrift.configManager.isGraveFastPickupAllowed()
        && Stardrift.graveManager.canTake(pl, grave)) {
      Stardrift.graveMenuManager.fastPickup(pl, grave);
    } else {
      Stardrift.graveMenuManager.open(pl, grave);
      Stardrift.menuManager.watch(
        pl, grave.id, grave.location(), Stardrift.configManager.getGraveMenuDistance());
    }
  }

}
