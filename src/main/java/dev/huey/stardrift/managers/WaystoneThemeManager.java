package dev.huey.stardrift.managers;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.utils.Heads;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.joml.Vector3f;

/** Waystone themes and the layout of their decorations, both read from yml files. */
public class WaystoneThemeManager {

  public static class Theme {

    /** Stored in items and waystones.yml. */
    public final String id;
    public final Material ingredient;
    public final Material block;
    /** Texture value of the item head, may be empty. */
    public final String skin;
    /** What each part of the layout shows. Parts without an entry are left out. */
    public final Map<String, ItemStack> display = new LinkedHashMap<>();

    public Theme(String id, Material ingredient, Material block, String skin) {
      this.id = id;
      this.ingredient = ingredient;
      this.block = block;
      this.skin = skin;
    }
  }

  /**
   * One item display. The offset is from the lower corner of the base block. The anchor is how many
   * blocks above the base the entity itself is spawned (0 base, 1 middle, 2 top), which decides its light.
   */
  public record Part(String key, Vector3f offset, float scale, float anchor) {
  }

  public static final String themesFile = "waystone-themes.yml";
  public static final String layoutFile = "waystone-display.yml";

  public final Map<String, Theme> themes = new LinkedHashMap<>();
  public final List<Part> layout = new ArrayList<>();

  public WaystoneThemeManager() {
    loadThemes();
    loadLayout();
  }

  public Collection<Theme> all() {
    return themes.values();
  }

  /** Returns null for unknown or missing ids. */
  public Theme byId(String id) {
    return themes.get(id);
  }

  private void loadThemes() {
    YamlConfiguration yaml = Stardrift.configManager.loadBundled(themesFile);

    for (String id : keys(yaml, "themes")) {
      Theme theme = readTheme(yaml, id);
      if (theme != null) {
        themes.put(id, theme);
      }
    }
  }

  private Theme readTheme(YamlConfiguration yaml, String id) {
    String path = "themes." + id;
    Material ingredient = Material.matchMaterial(text(yaml, path + ".ingredient"));
    Material block = Material.matchMaterial(text(yaml, path + ".block"));
    // The id becomes part of the recipe key, which limits its characters.
    if (!id.matches("[a-z0-9_-]+")
        || ingredient == null || !ingredient.isItem()
        || block == null || !block.isBlock()) {
      warn("Skipping waystone theme '" + id + "': check its id, ingredient and block");
      return null;
    }

    Theme theme = new Theme(id, ingredient, block, text(yaml, path + ".skin"));
    for (String key : keys(yaml, path + ".display")) {
      ItemStack item = displayItem(text(yaml, path + ".display." + key));
      if (item != null) {
        theme.display.put(key, item);
      }
    }
    return theme;
  }

  // An item id, or else the texture value of a head.
  private ItemStack displayItem(String value) {
    if (value.isEmpty()) {
      return null;
    }
    Material material = Material.matchMaterial(value);
    if (material != null && material.isItem() && !material.isAir()) {
      return ItemStack.of(material);
    }
    // Texture values always have capitals, so this is a mistyped item id.
    if (value.matches("[a-z0-9_:]+")) {
      warn("Unknown item in " + themesFile + ": " + value);
      return null;
    }
    return Heads.fromValue(value);
  }

  private Set<String> keys(YamlConfiguration yaml, String path) {
    ConfigurationSection section = yaml.getConfigurationSection(path);
    return section == null ? Set.of() : section.getKeys(false);
  }

  private String text(YamlConfiguration yaml, String path) {
    return yaml.getString(path, "").trim();
  }

  private void loadLayout() {
    YamlConfiguration yaml = Stardrift.configManager.loadBundled(layoutFile);

    for (Map<?, ?> entry : yaml.getMapList("parts")) {
      if (entry.get("key") instanceof String key
          && entry.get("offset") instanceof List<?> offset && offset.size() == 3
          && offset.stream().allMatch(value -> value instanceof Number)
          && entry.get("scale") instanceof Number scale) {
        layout.add(new Part(
          key,
          new Vector3f(
            ((Number) offset.get(0)).floatValue(),
            ((Number) offset.get(1)).floatValue(),
            ((Number) offset.get(2)).floatValue()),
          scale.floatValue(),
          entry.get("anchor") instanceof Number anchor ? anchor.floatValue() : 0));
      } else {
        warn("Skipping a malformed part in " + layoutFile + ": " + entry);
      }
    }
  }

  private void warn(String message) {
    Stardrift.inst.getLogger().warning(message);
  }
}
