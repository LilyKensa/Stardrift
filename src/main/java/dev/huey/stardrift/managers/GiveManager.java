package dev.huey.stardrift.managers;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.bases.ScrollManager;
import dev.huey.stardrift.managers.WaystoneThemeManager.Theme;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Hands out the plugin's items by id, for admins. The ids are the scroll ids and {@code waystone-<theme>}. */
public class GiveManager {

  public static final int maxAmount = 2304;
  public static final String waystonePrefix = "waystone-";

  public List<String> ids() {
    List<String> ids = new ArrayList<>();
    for (ScrollManager scroll : scrolls()) {
      ids.add(scroll.id);
    }
    for (Theme theme : Stardrift.waystoneThemeManager.all()) {
      ids.add(waystonePrefix + theme.id);
    }
    return ids;
  }

  /** One of the item, or null when the id is unknown. */
  public ItemStack create(String id) {
    for (ScrollManager scroll : scrolls()) {
      if (scroll.id.equals(id)) {
        return scroll.createItem();
      }
    }
    if (id.startsWith(waystonePrefix)) {
      Theme theme = Stardrift.waystoneThemeManager.byId(id.substring(waystonePrefix.length()));
      if (theme != null) {
        return Stardrift.waystoneManager.createItem(theme);
      }
    }
    return null;
  }

  /** Fills the inventory first, then drops what does not fit at the player's feet. */
  public void give(Player pl, ItemStack item, int amount) {
    int stack = item.getMaxStackSize();
    for (int left = amount; left > 0; left -= stack) {
      ItemStack part = item.clone();
      part.setAmount(Math.min(left, stack));
      for (ItemStack rest : pl.getInventory().addItem(part).values()) {
        pl.getWorld().dropItem(pl.getLocation(), rest);
      }
    }
  }

  private List<ScrollManager> scrolls() {
    return List.of(
      Stardrift.warpScrollManager,
      Stardrift.recoveryScrollManager,
      Stardrift.rewindScrollManager,
      Stardrift.spawnScrollManager);
  }
}
