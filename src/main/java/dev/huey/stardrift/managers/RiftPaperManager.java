package dev.huey.stardrift.managers;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.bases.ScrollManager;
import dev.huey.stardrift.utils.Items;
import dev.huey.stardrift.utils.Trans;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

/**
 * Paper that does nothing by itself. Every scroll is crafted from it, and its tooltip lists what to
 * combine it with. It can be crafted while any scroll is enabled.
 */
public class RiftPaperManager {

  public static final String id = "rift-paper";

  public final NamespacedKey paperKey = new NamespacedKey(Stardrift.inst, "rift_paper");
  public final NamespacedKey recipeKey = new NamespacedKey(Stardrift.inst, "rift_paper_recipe");

  public RiftPaperManager() {
    registerRecipe();
  }

  public boolean isEnabled() {
    return Items.scrolls().stream().anyMatch(ScrollManager::isEnabled);
  }

  public void registerRecipe() {
    // Also run on reload: replacing the recipe picks up translation changes and the enabled options.
    Bukkit.removeRecipe(recipeKey);
    if (!isEnabled()) {
      return;
    }
    ShapelessRecipe recipe = new ShapelessRecipe(recipeKey, createItem());
    // Plain paper only: RiftPaperListener refuses Rift Paper, which would otherwise match too.
    recipe.addIngredient(Material.PAPER);
    recipe.addIngredient(Material.ENDER_PEARL);
    Bukkit.addRecipe(recipe);
  }

  public ItemStack createItem() {
    ItemStack item = ItemStack.of(Material.PAPER);
    item.editMeta(meta -> {
      meta.itemName(Trans.$(id + ".item-name"));
      meta.lore(lore());
      meta.setEnchantmentGlintOverride(true);
      meta.getPersistentDataContainer().set(paperKey, PersistentDataType.BOOLEAN, true);
    });
    return item;
  }

  public boolean isRiftPaper(ItemStack item) {
    if (item == null || item.isEmpty()) {
      return false;
    }
    ItemMeta meta = item.getItemMeta();
    return meta != null && meta.getPersistentDataContainer().has(paperKey);
  }

  // One line for every scroll that can be crafted right now.
  private List<Component> lore() {
    List<Component> lines = new ArrayList<>();
    lines.add(Trans.$(id + ".lore.intro"));
    for (ScrollManager scroll : Items.scrolls()) {
      if (scroll.isEnabled()) {
        lines.add(Trans.$(id + ".lore.recipe",
          Placeholder.component("item", scroll.ingredientName()),
          Placeholder.component("scroll", Trans.$(scroll.id + ".item-name"))));
      }
    }
    return lines;
  }
}
