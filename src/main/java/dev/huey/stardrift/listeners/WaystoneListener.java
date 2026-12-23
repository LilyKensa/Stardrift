package dev.huey.stardrift.listeners;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.managers.ConfigManager.Feature;
import dev.huey.stardrift.managers.TranslationsManager.Prefix;
import dev.huey.stardrift.managers.WaystoneManager;
import dev.huey.stardrift.utils.Effects;
import dev.huey.stardrift.utils.Trans;
import java.util.List;
import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.boss.DragonBattle;
import org.bukkit.entity.EnderDragon;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EnderDragonChangePhaseEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.EntitiesLoadEvent;
import org.bukkit.event.world.PortalCreateEvent;
import org.bukkit.inventory.EquipmentSlot;

public class WaystoneListener implements Listener {

  @EventHandler
  public void onEntitiesLoad(EntitiesLoadEvent ev) {
    Chunk chunk = ev.getChunk();
    // A tick later, so nothing is spawned while the chunk's entities are still being added.
    Stardrift.inst.getServer().getScheduler().runTask(Stardrift.inst, () ->
      Stardrift.waystoneDisplayManager.showIn(chunk.getWorld(), chunk.getX(), chunk.getZ()));
  }

  // Runs after protection plugins have had their chance to cancel.
  @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
  public void onPlace(BlockPlaceEvent ev) {
    if (Stardrift.waystoneManager.themeOf(ev.getItemInHand()) == null) {
      return;
    }
    if (!Stardrift.configManager.isEnabled(Feature.waystone)) {
      ev.setCancelled(true);
      Effects.deny(ev.getPlayer());
      ev.getPlayer().sendMessage(Trans.$(Prefix.system, "feature.disabled"));
      return;
    }
    Block base = ev.getBlockPlaced();
    if (!ev.getBlockReplacedState().getBlockData().isReplaceable()
        || !Stardrift.waystoneManager.hasRoom(base)) {
      ev.setCancelled(true);
      Effects.deny(ev.getPlayer());
      ev.getPlayer().sendMessage(Trans.$(Prefix.waystone, "waystone.no-room"));
      return;
    }
    Stardrift.waystoneManager.place(base, ev.getItemInHand(), ev.getPlayer());
  }

  @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
  public void onBreak(BlockBreakEvent ev) {
    Block base = Stardrift.waystoneManager.findBase(ev.getBlock());
    if (base == null) {
      return;
    }
    WaystoneManager.Waystone waystone = Stardrift.waystoneManager.at(base);
    if (waystone.protect && !Stardrift.waystoneManager.canEdit(ev.getPlayer(), waystone)) {
      ev.setCancelled(true);
      Effects.deny(ev.getPlayer());
      ev.getPlayer().sendMessage(Trans.$(Prefix.waystone, "waystone.protected"));
      return;
    }
    ev.setDropItems(false);
    ev.setExpToDrop(0);
    Stardrift.waystoneManager.remove(waystone, base, ev.getBlock());
    base.getWorld().dropItemNaturally(
      base.getLocation().toCenterLocation(),
      Stardrift.waystoneManager.createItem(waystone));
  }

  // The End platform is built over whatever stands there when something enters the End. This runs before
  // the blocks are placed, so waystones are broken properly and give their item back.
  @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
  public void onPortalCreate(PortalCreateEvent ev) {
    if (ev.getReason() != PortalCreateEvent.CreateReason.END_PLATFORM) {
      return;
    }
    Stardrift.waystoneManager.breakAwayAt(ev.getBlocks().stream().map(BlockState::getBlock).toList());
  }

  // The exit portal and its pillar are built over the area when the dragon dies. The game has no event for
  // that, so this acts when the dragon starts dying, a few seconds earlier.
  @EventHandler
  public void onDragonDying(EnderDragonChangePhaseEvent ev) {
    if (ev.getNewPhase() != EnderDragon.Phase.DYING) {
      return;
    }
    World world = ev.getEntity().getWorld();
    DragonBattle battle = world.getEnderDragonBattle();
    Stardrift.waystoneManager.breakAwayNearPodium(
      world, battle == null ? null : battle.getEndPortalLocation());
  }

  // Either click discovers a waystone; a right click also opens its menu.
  @EventHandler(priority = EventPriority.HIGH)
  public void onInteract(PlayerInteractEvent ev) {
    Action action = ev.getAction();
    Player pl = ev.getPlayer();
    // Cancelled clicks on a block are those a protection plugin refused.
    if (!Stardrift.configManager.isEnabled(Feature.waystone)
        || (action != Action.LEFT_CLICK_BLOCK && action != Action.RIGHT_CLICK_BLOCK)
        || ev.useInteractedBlock() == Event.Result.DENY
        || pl.getGameMode() == GameMode.SPECTATOR) {
      return;
    }
    Block base = Stardrift.waystoneManager.findBase(ev.getClickedBlock());
    if (base == null) {
      return;
    }
    WaystoneManager.Waystone waystone = Stardrift.waystoneManager.at(base);
    Stardrift.waystoneManager.discover(pl, waystone);

    // Sneaking with an item keeps the vanilla behavior, so players can build against a waystone.
    if (action != Action.RIGHT_CLICK_BLOCK || (pl.isSneaking() && ev.getItem() != null)) {
      return;
    }
    ev.setCancelled(true);
    if (ev.getItem() != null && ev.getItem().getType() == Material.COMPASS) {
      Stardrift.waystoneManager.linkCompass(pl, ev.getHand(), waystone);
      return;
    }
    if (ev.getHand() == EquipmentSlot.HAND) {
      Effects.waystoneOpen(pl, base);
      Stardrift.waystoneMenuManager.open(pl, waystone);
      Stardrift.menuManager.watch(
        pl, waystone.key(), waystone.center(), Stardrift.configManager.getWaystoneMenuDistance());
    }
  }

  @EventHandler(ignoreCancelled = true)
  public void onEntityExplode(EntityExplodeEvent ev) {
    protectFromExplosion(ev.blockList());
  }

  @EventHandler(ignoreCancelled = true)
  public void onBlockExplode(BlockExplodeEvent ev) {
    protectFromExplosion(ev.blockList());
  }

  @EventHandler(ignoreCancelled = true)
  public void onPistonExtend(BlockPistonExtendEvent ev) {
    if (ev.getBlocks().stream().anyMatch(Stardrift.waystoneManager::isPart)) {
      ev.setCancelled(true);
    }
  }

  @EventHandler(ignoreCancelled = true)
  public void onPistonRetract(BlockPistonRetractEvent ev) {
    if (ev.getBlocks().stream().anyMatch(Stardrift.waystoneManager::isPart)) {
      ev.setCancelled(true);
    }
  }

  @EventHandler(ignoreCancelled = true)
  public void onFlow(BlockFromToEvent ev) {
    protect(ev, ev.getToBlock());
  }

  @EventHandler(ignoreCancelled = true)
  public void onBucketEmpty(PlayerBucketEmptyEvent ev) {
    protect(ev, ev.getBlock());
  }

  @EventHandler(ignoreCancelled = true)
  public void onBurn(BlockBurnEvent ev) {
    protect(ev, ev.getBlock());
  }

  // Also covers axes scraping the wax off the copper theme.
  @EventHandler(ignoreCancelled = true)
  public void onEntityChangeBlock(EntityChangeBlockEvent ev) {
    protect(ev, ev.getBlock());
  }

  private void protect(Cancellable ev, Block block) {
    if (Stardrift.waystoneManager.isPart(block)) {
      ev.setCancelled(true);
    }
  }

  private void protectFromExplosion(List<Block> blocks) {
    blocks.removeIf(Stardrift.waystoneManager::isPart);
  }
}
