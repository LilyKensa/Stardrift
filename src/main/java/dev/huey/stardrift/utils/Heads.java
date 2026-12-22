package dev.huey.stardrift.utils;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

/** Player heads with custom skins. */
public final class Heads {

  private Heads() {
  }

  /**
   * Gives a head its skin. No profile name is set, as it would override the item name.
   *
   * @param seed decides the profile id, so heads with the same seed can stack
   * @param value the base64 "textures" value of the skin
   */
  public static void setSkin(SkullMeta meta, String seed, String value) {
    PlayerProfile profile = Bukkit.createProfile(
      UUID.nameUUIDFromBytes(seed.getBytes(StandardCharsets.UTF_8)));
    profile.setProperty(new ProfileProperty("textures", value));
    meta.setPlayerProfile(profile);
  }

  /** The base64 "textures" value of the player's skin, or null when the server has none. */
  public static String skinOf(Player pl) {
    for (ProfileProperty property : pl.getPlayerProfile().getProperties()) {
      if (property.getName().equals("textures")) {
        return property.getValue();
      }
    }
    return null;
  }

  /** A head wearing a player's skin. Without a known skin it is looked up by the player's id. */
  public static ItemStack ofPlayer(UUID id, String skin) {
    if (skin != null) {
      return fromValue(skin);
    }
    ItemStack item = ItemStack.of(Material.PLAYER_HEAD);
    item.editMeta(SkullMeta.class, meta -> meta.setOwningPlayer(Bukkit.getOfflinePlayer(id)));
    return item;
  }

  /** A head wearing the skin at textures.minecraft.net/texture/(hash). */
  public static ItemStack fromHash(String hash) {
    String json = "{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/"
      + hash + "\"}}}";
    String value = Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));

    return fromValue(value);
  }

  /** A head wearing the skin of a base64 "textures" value. */
  public static ItemStack fromValue(String value) {
    ItemStack item = ItemStack.of(Material.PLAYER_HEAD);
    item.editMeta(SkullMeta.class, meta -> setSkin(meta, "stardrift:head:" + value, value));
    return item;
  }
}
