package dev.huey.stardrift.utils;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class Players {

  public static final String adminPermission = "stardrift.admin";

  private Players() {}

  public static boolean isAdmin(Player pl) {
    return pl.hasPermission(adminPermission);
  }

  /** Also covers the console, which is not a {@link Player}. */
  public static boolean isAdmin(CommandSender sender) {
    return sender.hasPermission(adminPermission);
  }

  /** Works for offline players too. Returns null when the server does not know the name. */
  public static String nameOf(UUID id) {
    return Bukkit.getOfflinePlayer(id).getName();
  }

  /** Returns null when offline or hidden from the viewer. */
  public static Player find(Player viewer, String name) {
    Player pl = Bukkit.getPlayerExact(name);
    return pl != null && viewer.canSee(pl) ? pl : null;
  }

  public static List<String> suggestNames(Player viewer, Collection<? extends Player> players, String prefix) {
    String lower = prefix.toLowerCase(Locale.ROOT);
    return players.stream()
      .filter(viewer::canSee)
      .map(Player::getName)
      .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(lower))
      .toList();
  }

  /** The player's name, colored by whether it is the viewer's own. */
  public static TagResolver placeholder(String tag, Player pl, Player viewer) {
    String key = pl.equals(viewer) ? "player.self" : "player.other";
    return Placeholder.component(tag, Trans.$(key, Placeholder.unparsed("player", pl.getName())));
  }
}
