package dev.huey.stardrift.managers;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.bases.ScrollManager;
import dev.huey.stardrift.managers.ConfigManager.Feature;
import dev.huey.stardrift.managers.TranslationsManager.Prefix;
import dev.huey.stardrift.managers.WaystoneManager.Waystone;
import dev.huey.stardrift.utils.Effects;
import dev.huey.stardrift.utils.Trans;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ShapelessRecipe;

/** A consumable item that teleports its holder to any waystone they can see. */
public class WarpScrollManager extends ScrollManager {

  public WarpScrollManager() {
    super("warp-scroll", Material.FLOW_BANNER_PATTERN);
    registerRecipe();
  }

  @Override
  public boolean isEnabled() {
    return Stardrift.configManager.isEnabled(Feature.warpScroll);
  }

  @Override
  public Component ingredientName() {
    return Component.translatable(Material.COMPASS);
  }

  @Override
  protected void addIngredients(ShapelessRecipe recipe) {
    recipe.addIngredient(Material.COMPASS);
  }

  /** Teleports to the waystone, using up one scroll on arrival. */
  public void use(Player pl, Waystone waystone) {
    if (!isEnabled()) {
      Effects.deny(pl);
      pl.sendMessage(Trans.$(Prefix.system, "feature.disabled"));
      return;
    }
    if (!has(pl)) {
      Effects.deny(pl);
      pl.sendMessage(Trans.$(Prefix.waystone, "warp-scroll.missing"));
      return;
    }
    // Checked throughout the warmup too, so dropping the scroll cancels the teleport.
    Stardrift.waystoneManager.teleport(pl, waystone, () -> has(pl), () -> consume(pl));
  }
}
