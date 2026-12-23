package dev.huey.stardrift.managers;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.bases.ScrollManager;
import dev.huey.stardrift.managers.ConfigManager.Feature;
import dev.huey.stardrift.managers.TranslationsManager.Prefix;
import dev.huey.stardrift.utils.Effects;
import dev.huey.stardrift.utils.Trans;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ShapelessRecipe;

/** A consumable item that teleports its holder back to where their last teleport started. */
public class RewindScrollManager extends ScrollManager {

  public RewindScrollManager() {
    super("rewind-scroll", Material.BORDURE_INDENTED_BANNER_PATTERN);
    registerRecipe();
  }

  @Override
  public boolean isEnabled() {
    return Stardrift.configManager.isEnabled(Feature.rewindScroll);
  }

  @Override
  public Component ingredientName() {
    return Component.translatable(Material.CLOCK);
  }

  @Override
  protected void addIngredients(ShapelessRecipe recipe) {
    recipe.addIngredient(Material.CLOCK);
  }

  /**
   * Goes back to the latest place in the player's history. The place is only taken off the history
   * on arrival, and the rewind itself is not added to it, so scrolls walk further back each time.
   */
  public void use(Player pl) {
    if (!isReady(pl)) {
      return;
    }
    Location target = Stardrift.positionManager.latest(pl);
    if (target == null) {
      Effects.deny(pl);
      pl.sendMessage(Trans.$(Prefix.scroll, "rewind-scroll.empty"));
      return;
    }
    travel(pl, target, false,
      // A place that cannot be reached would block every older one, so it is forgotten.
      () -> Stardrift.positionManager.forget(pl, target),
      () -> {
        Stardrift.positionManager.forget(pl, target);
        consume(pl);
      });
  }
}
