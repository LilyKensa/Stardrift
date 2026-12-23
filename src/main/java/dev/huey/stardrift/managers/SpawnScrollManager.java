package dev.huey.stardrift.managers;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.bases.ScrollManager;
import dev.huey.stardrift.managers.ConfigManager.Feature;
import dev.huey.stardrift.utils.Trans;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.Tag;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ShapelessRecipe;

/** A consumable item that teleports its holder to where they would respawn. */
public class SpawnScrollManager extends ScrollManager {

  public SpawnScrollManager() {
    super("spawn-scroll", Material.FLOWER_BANNER_PATTERN);
    registerRecipe();
  }

  @Override
  public boolean isEnabled() {
    return Stardrift.configManager.isEnabled(Feature.spawnScroll);
  }

  @Override
  public Component ingredientName() {
    return Trans.$("rift-paper.any-bed");
  }

  @Override
  protected void addIngredients(ShapelessRecipe recipe) {
    recipe.addIngredient(new RecipeChoice.MaterialChoice(Tag.BEDS));
  }

  /** Teleports to the player's bed or respawn anchor, or else the world spawn, using up one scroll on arrival. */
  public void use(Player pl) {
    if (!isReady(pl)) {
      return;
    }
    travel(pl, spawnOf(pl), true, () -> {}, () -> consume(pl));
  }

  private Location spawnOf(Player pl) {
    Location spawn = pl.getRespawnLocation();
    return spawn != null ? spawn : Bukkit.getWorlds().get(0).getSpawnLocation();
  }
}
