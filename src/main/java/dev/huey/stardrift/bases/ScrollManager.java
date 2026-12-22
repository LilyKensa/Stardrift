package dev.huey.stardrift.bases;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.managers.ConfigManager.Feature;
import dev.huey.stardrift.managers.TeleportManager;
import dev.huey.stardrift.managers.TranslationsManager.Prefix;
import dev.huey.stardrift.utils.Effects;
import dev.huey.stardrift.utils.Items;
import dev.huey.stardrift.utils.Spots;
import dev.huey.stardrift.utils.Trans;
import java.util.List;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

/**
 * A scroll is a banner pattern with a glint that is used up when it works. This holds what every
 * scroll shares: the item, the shapeless recipe and, for scrolls that teleport the holder, the
 * cooldown, warmup and arrival.
 */
public abstract class ScrollManager {

  public static final int maxStackSize = 16;

  /** Names the scroll's lang section, config section and cooldown, like "rewind-scroll". */
  public final String id;
  public final Material material;
  /** Whether the recipe needs a warp scroll. The recipe takes any flow pattern, ScrollListener checks the rest. */
  public final boolean fromWarpScroll;
  public final NamespacedKey scrollKey;
  public final NamespacedKey recipeKey;

  protected ScrollManager(String id, Material material, boolean fromWarpScroll) {
    this.id = id;
    this.material = material;
    this.fromWarpScroll = fromWarpScroll;
    String name = id.replace('-', '_');
    scrollKey = new NamespacedKey(Stardrift.inst, name);
    recipeKey = new NamespacedKey(Stardrift.inst, name + "_recipe");
  }

  public abstract boolean isEnabled();

  /** Adds what the recipe takes besides the warp scroll, if it takes one. */
  protected abstract void addIngredients(ShapelessRecipe recipe);

  public void registerRecipe() {
    // Also run on reload: replacing the recipe picks up translation changes and the enabled options.
    Bukkit.removeRecipe(recipeKey);
    if (!isEnabled() || (fromWarpScroll && !Stardrift.configManager.isEnabled(Feature.warpScroll))) {
      return;
    }

    ShapelessRecipe recipe = new ShapelessRecipe(recipeKey, createItem());
    if (fromWarpScroll) {
      recipe.addIngredient(Material.FLOW_BANNER_PATTERN);
    }
    addIngredients(recipe);
    Bukkit.addRecipe(recipe);
  }

  public ItemStack createItem() {
    ItemStack item = ItemStack.of(material);
    item.editMeta(meta -> {
      meta.itemName(Trans.$(id + ".item-name"));
      meta.lore(List.of(Trans.$(id + ".lore.use"), Trans.$(id + ".lore.consumed")));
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
    return Items.slotOf(pl, this::isScroll) >= 0;
  }

  /** Uses up one scroll, the held one first. */
  public void consume(Player pl) {
    Items.consumeOne(pl, this::isScroll);
  }

  /** For scrolls that teleport: the player must hold one and be past the cooldown. Tells them if not. */
  protected boolean isReady(Player pl) {
    if (!has(pl)) {
      Effects.deny(pl);
      pl.sendMessage(Trans.$(Prefix.scroll, id + ".missing"));
      return false;
    }
    long cooldown = Stardrift.cooldownManager.remainingSeconds(pl.getUniqueId(), id);
    if (cooldown > 0) {
      Effects.deny(pl);
      pl.sendMessage(Trans.$(Prefix.scroll, id + ".cooldown",
        Placeholder.unparsed("seconds", String.valueOf(cooldown))));
      return false;
    }
    return true;
  }

  /**
   * Teleports to a safe place near the target after the scroll's warmup. The teleport is cancelled
   * if the player stops holding a scroll. The cooldown starts and {@code onArrive} runs on arrival.
   *
   * @param record whether the departure is added to the position history
   * @param onBlocked runs when nothing near the target is safe to arrive at
   */
  protected void travel(Player pl, Location target, boolean record, Runnable onBlocked, Runnable onArrive) {
    World world = target.getWorld();
    if (world == null) {
      blocked(pl, onBlocked);
      return;
    }
    world.getChunkAtAsync(target.getBlockX() >> 4, target.getBlockZ() >> 4).thenAcceptAsync(chunk -> {
      if (!pl.isOnline()) {
        return;
      }
      Location spot = Spots.near(target, 3);
      if (spot == null) {
        blocked(pl, onBlocked);
        return;
      }
      spot.setDirection(pl.getLocation().getDirection());
      Stardrift.teleportManager.start(
        pl,
        Prefix.scroll,
        () -> has(pl) ? spot : null,
        Stardrift.configManager.getScrollWarmup(id),
        record,
        result -> {
          if (result == TeleportManager.Result.success) {
            Stardrift.cooldownManager.start(
              pl.getUniqueId(), id, Stardrift.configManager.getScrollCooldown(id));
            onArrive.run();
          }
        });
    }, Stardrift.inst.getServer().getScheduler().getMainThreadExecutor(Stardrift.inst));
  }

  private void blocked(Player pl, Runnable onBlocked) {
    Effects.deny(pl);
    pl.sendMessage(Trans.$(Prefix.scroll, id + ".obstructed"));
    onBlocked.run();
  }
}
