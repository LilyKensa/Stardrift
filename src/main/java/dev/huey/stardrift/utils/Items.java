package dev.huey.stardrift.utils;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.bases.ScrollManager;
import java.util.List;
import java.util.function.Predicate;
import org.bukkit.Material;
import org.bukkit.block.Banner;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Skull;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.BannerMeta;
import org.bukkit.inventory.meta.SkullMeta;

public final class Items {

  private Items() {}

  /** Every kind of scroll. */
  public static List<ScrollManager> scrolls() {
    return List.of(
      Stardrift.warpScrollManager,
      Stardrift.recoveryScrollManager,
      Stardrift.rewindScrollManager,
      Stardrift.spawnScrollManager);
  }

  /**
   * The block as an item, keeping what makes it look different: the skin of a player head and the
   * patterns of a banner. Wall versions give the normal item. Null when the block has no item.
   */
  public static ItemStack ofBlock(Block block) {
    Material type = block.getType();
    if (!type.isItem()) {
      type = Material.matchMaterial(type.name().replace("WALL_", ""));
    }
    if (type == null || !type.isItem() || type.isAir()) {
      return null;
    }
    ItemStack item = ItemStack.of(type);
    BlockState state = block.getState();
    if (state instanceof Skull skull && skull.getPlayerProfile() != null) {
      item.editMeta(SkullMeta.class, meta -> meta.setPlayerProfile(skull.getPlayerProfile()));
    } else if (state instanceof Banner banner) {
      item.editMeta(BannerMeta.class, meta -> meta.setPatterns(banner.getPatterns()));
    }
    return item;
  }

  /** Whether the item is a scroll of any kind. */
  public static boolean isAnyScroll(ItemStack item) {
    return scrolls().stream().anyMatch(scroll -> scroll.isScroll(item));
  }

  /** The slot of a matching item, trying the held one first. -1 when there is none. */
  public static int slotOf(Player pl, Predicate<ItemStack> matches) {
    PlayerInventory inventory = pl.getInventory();
    int held = inventory.getHeldItemSlot();
    if (matches.test(inventory.getItem(held))) {
      return held;
    }
    for (int slot = 0; slot < inventory.getSize(); slot++) {
      if (matches.test(inventory.getItem(slot))) {
        return slot;
      }
    }
    return -1;
  }

  /** Uses up one matching item, the held one first. */
  public static void consumeOne(Player pl, Predicate<ItemStack> matches) {
    int slot = slotOf(pl, matches);
    if (slot < 0) {
      return;
    }
    PlayerInventory inventory = pl.getInventory();
    ItemStack stack = inventory.getItem(slot);
    stack.subtract();
    inventory.setItem(slot, stack);
  }
}
