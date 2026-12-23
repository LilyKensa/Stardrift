package dev.huey.stardrift.listeners;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.bases.ScrollManager;
import dev.huey.stardrift.utils.Items;
import java.util.Arrays;
import org.bukkit.Keyed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.ItemStack;

/**
 * The recipes take any paper, so this makes sure the paper is the right kind: scrolls need Rift Paper
 * and Rift Paper itself needs plain paper.
 */
public class RiftPaperListener implements Listener {

  @EventHandler
  public void onPrepare(PrepareItemCraftEvent ev) {
    if (!(ev.getRecipe() instanceof Keyed keyed)) {
      return;
    }
    boolean hasRiftPaper = Arrays.stream(ev.getInventory().getMatrix())
      .anyMatch(Stardrift.riftPaperManager::isRiftPaper);
    boolean makesRiftPaper = keyed.getKey().equals(Stardrift.riftPaperManager.recipeKey);
    boolean makesScroll = Items.scrolls().stream()
      .map(scroll -> scroll.recipeKey)
      .anyMatch(keyed.getKey()::equals);
    if ((makesRiftPaper && hasRiftPaper) || (makesScroll && !hasRiftPaper)) {
      ev.getInventory().setResult(null);
    }
  }
}
