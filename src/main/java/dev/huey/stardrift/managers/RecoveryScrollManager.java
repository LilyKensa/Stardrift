package dev.huey.stardrift.managers;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.bases.ScrollManager;
import dev.huey.stardrift.managers.ConfigManager.Feature;
import dev.huey.stardrift.managers.GraveManager.Grave;
import dev.huey.stardrift.managers.TranslationsManager.Prefix;
import dev.huey.stardrift.utils.Effects;
import dev.huey.stardrift.utils.Trans;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ShapelessRecipe;

/** A consumable item that teleports its holder to their most recent grave. */
public class RecoveryScrollManager extends ScrollManager {

  public RecoveryScrollManager() {
    super("recovery-scroll", Material.SKULL_BANNER_PATTERN);
    registerRecipe();
  }

  @Override
  public boolean isEnabled() {
    return Stardrift.configManager.isEnabled(Feature.recoveryScroll);
  }

  @Override
  public Component ingredientName() {
    return Component.translatable(Material.RECOVERY_COMPASS);
  }

  @Override
  protected void addIngredients(ShapelessRecipe recipe) {
    recipe.addIngredient(Material.RECOVERY_COMPASS);
  }

  /** Teleports to the player's latest grave, using up one scroll on arrival. */
  public void use(Player pl) {
    if (!has(pl)) {
      Effects.deny(pl);
      pl.sendMessage(Trans.$(Prefix.grave, "recovery-scroll.missing"));
      return;
    }
    Grave grave = Stardrift.graveManager.latest(pl.getUniqueId());
    if (grave == null) {
      Effects.deny(pl);
      pl.sendMessage(Trans.$(Prefix.grave, "grave.none"));
      return;
    }
    // Checked throughout the warmup too, so dropping the scroll cancels the teleport.
    Stardrift.graveManager.recover(pl, grave, () -> has(pl), () -> consume(pl));
  }
}
