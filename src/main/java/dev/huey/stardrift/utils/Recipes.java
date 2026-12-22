package dev.huey.stardrift.utils;

import dev.huey.stardrift.Stardrift;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Recipe;

public final class Recipes {

  private Recipes() {}

  /** Every recipe the plugin has registered right now, found by its namespace. */
  public static List<NamespacedKey> keys() {
    String namespace = new NamespacedKey(Stardrift.inst, "recipe").getNamespace();
    List<NamespacedKey> keys = new ArrayList<>();
    Iterator<Recipe> recipes = Bukkit.recipeIterator();
    while (recipes.hasNext()) {
      if (recipes.next() instanceof Keyed keyed && keyed.getKey().getNamespace().equals(namespace)) {
        keys.add(keyed.getKey());
      }
    }
    return keys;
  }

  /** Adds the plugin's recipes to the player's recipe book, so they show up without crafting first. */
  public static void unlock(Player pl) {
    pl.discoverRecipes(keys());
  }

  public static void unlockAll() {
    List<NamespacedKey> keys = keys();
    for (Player pl : Bukkit.getOnlinePlayers()) {
      pl.discoverRecipes(keys);
    }
  }
}
