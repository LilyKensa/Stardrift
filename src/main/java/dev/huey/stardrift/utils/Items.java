package dev.huey.stardrift.utils;

import dev.huey.stardrift.Stardrift;
import java.util.function.Predicate;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

public final class Items {

  private Items() {}

  /** Whether the item is a scroll of any kind. */
  public static boolean isAnyScroll(ItemStack item) {
    return Stardrift.warpScrollManager.isScroll(item)
      || Stardrift.recoveryScrollManager.isScroll(item)
      || Stardrift.rewindScrollManager.isScroll(item)
      || Stardrift.spawnScrollManager.isScroll(item);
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
