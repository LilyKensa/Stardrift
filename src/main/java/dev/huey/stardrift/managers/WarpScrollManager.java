package dev.huey.stardrift.managers;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.managers.TranslationsManager.Prefix;
import dev.huey.stardrift.managers.WaystoneManager.Waystone;
import dev.huey.stardrift.utils.Effects;
import dev.huey.stardrift.utils.Trans;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

/** A consumable item that teleports its holder to any waystone they can see. */
public class WarpScrollManager {

  public static final int maxStackSize = 16;

  public final NamespacedKey scrollKey = new NamespacedKey(Stardrift.inst, "warp_scroll");

  public WarpScrollManager() {
    registerRecipe();
  }

  public void registerRecipe() {
    NamespacedKey key = new NamespacedKey(Stardrift.inst, "warp_scroll_recipe");
    ShapelessRecipe recipe = new ShapelessRecipe(key, createItem());
    recipe.addIngredient(Material.PAPER);
    recipe.addIngredient(Material.ENDER_PEARL);

    // Also run on reload: replacing the recipe picks up translation changes.
    Bukkit.removeRecipe(key);
    Bukkit.addRecipe(recipe);
  }

  public ItemStack createItem() {
    ItemStack item = ItemStack.of(Material.FLOW_BANNER_PATTERN);
    item.editMeta(meta -> {
      meta.itemName(Trans.$("warp-scroll.item-name"));
      meta.lore(List.of(Trans.$("warp-scroll.lore.use"), Trans.$("warp-scroll.lore.consumed")));
      meta.setMaxStackSize(maxStackSize);
      meta.setEnchantmentGlintOverride(true);
      // Keeps the banner pattern's own tooltip out of the way.
      meta.addItemFlags(ItemFlag.values());
      meta.getPersistentDataContainer().set(scrollKey, PersistentDataType.BOOLEAN, true);
    });
    return item;
  }

  public boolean isScroll(ItemStack item) {
    if (item == null || item.isEmpty()) {
      return false;
    }
    ItemMeta meta = item.getItemMeta();
    return meta != null && meta.getPersistentDataContainer().has(scrollKey);
  }

  public boolean has(Player pl) {
    return slotOf(pl) >= 0;
  }

  /** Teleports to the waystone, using up one scroll on arrival. */
  public void use(Player pl, Waystone waystone) {
    if (!has(pl)) {
      Effects.deny(pl);
      pl.sendMessage(Trans.$(Prefix.waystone, "warp-scroll.missing"));
      return;
    }
    // Checked throughout the warmup too, so dropping the scroll cancels the teleport.
    Stardrift.waystoneManager.teleport(pl, waystone, () -> has(pl), () -> consume(pl));
  }

  private void consume(Player pl) {
    int slot = slotOf(pl);
    if (slot < 0) {
      return;
    }
    PlayerInventory inventory = pl.getInventory();
    ItemStack stack = inventory.getItem(slot);
    stack.subtract();
    inventory.setItem(slot, stack);
  }

  // The held scroll comes first, so it is the one used up.
  private int slotOf(Player pl) {
    PlayerInventory inventory = pl.getInventory();
    int held = inventory.getHeldItemSlot();
    if (isScroll(inventory.getItem(held))) {
      return held;
    }
    for (int slot = 0; slot < inventory.getSize(); slot++) {
      if (isScroll(inventory.getItem(slot))) {
        return slot;
      }
    }
    return -1;
  }
}
