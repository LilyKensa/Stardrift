package dev.huey.stardrift.commands;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.bases.Subcommand;
import dev.huey.stardrift.managers.GraveManager.Grave;
import dev.huey.stardrift.managers.TranslationsManager.Prefix;
import dev.huey.stardrift.utils.Players;
import dev.huey.stardrift.utils.Trans;
import dev.huey.stardrift.utils.Worlds;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** Admins can list every active grave, open one, or go to it. It keeps working with graves off. */
@Subcommand.Info(name = "graves", standalone = true)
public class GravesSubcommand extends Subcommand {

  public static final List<String> actions = List.of("list", "view", "tp");

  @Override
  public String arguments() {
    return "[list|view <id>|tp <id>]";
  }

  @Override
  public boolean isListed(CommandSender sender) {
    return Players.isAdmin(sender);
  }

  @Override
  public void execute(CommandSender sender, String[] args) {
    if (!Players.isAdmin(sender)) {
      sender.sendMessage(Trans.$(Prefix.system, "command.no-permission"));
      return;
    }

    String action = args.length == 0 ? "list" : args[0].toLowerCase(Locale.ROOT);
    switch (action) {
      // Players get the menu, the console a text list.
      case "list" -> {
        if (sender instanceof Player pl) {
          Stardrift.graveAdminMenuManager.open(pl);
        } else {
          list(sender);
        }
      }
      case "view", "tp" -> {
        if (!(sender instanceof Player pl)) {
          sender.sendMessage(Trans.$(Prefix.system, "command.players-only"));
          return;
        }
        if (args.length != 2) {
          sendSyntax(sender);
          return;
        }
        Grave grave = Stardrift.graveManager.find(args[1]);
        if (grave == null) {
          pl.sendMessage(Trans.$(Prefix.grave, "grave.admin.not-found",
            Placeholder.unparsed("id", args[1])));
        } else if (action.equals("view")) {
          Stardrift.graveMenuManager.open(pl, grave);
        } else {
          Stardrift.graveManager.adminTeleport(pl, grave);
        }
      }
      default -> sendSyntax(sender);
    }
  }

  @Override
  public List<String> tabComplete(CommandSender sender, String[] args) {
    if (!Players.isAdmin(sender)) {
      return List.of();
    }
    if (args.length <= 1) {
      String typed = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
      return actions.stream().filter(action -> action.startsWith(typed)).toList();
    }
    if (args.length == 2 && !args[0].equalsIgnoreCase("list")) {
      String typed = args[1].toLowerCase(Locale.ROOT);
      return Stardrift.graveManager.newestFirst().stream()
        .map(Grave::shortId)
        .filter(id -> id.startsWith(typed))
        .toList();
    }
    return List.of();
  }

  private void list(CommandSender sender) {
    List<Grave> graves = Stardrift.graveManager.newestFirst();
    if (graves.isEmpty()) {
      sender.sendMessage(Trans.$(Prefix.grave, "grave.admin.none"));
      return;
    }
    sender.sendMessage(Trans.$("grave.admin.header",
      Placeholder.unparsed("count", String.valueOf(graves.size()))));
    for (Grave grave : graves) {
      sender.sendMessage(Trans.$("grave.admin.entry",
        Placeholder.unparsed("id", grave.shortId()),
        Placeholder.unparsed("owner", grave.ownerName),
        Placeholder.component("dimension", Worlds.name(grave.world)),
        Placeholder.unparsed("x", String.valueOf(grave.blockX())),
        Placeholder.unparsed("y", String.valueOf(grave.blockY())),
        Placeholder.unparsed("z", String.valueOf(grave.blockZ())),
        Placeholder.unparsed("items", String.valueOf(grave.itemCount())),
        Placeholder.unparsed("xp", String.valueOf(grave.xp)),
        Placeholder.component("expiry", grave.expiryText()),
        Placeholder.component("view", button("view", grave)),
        Placeholder.component("tp", button("tp", grave))));
    }
  }

  // A button that runs this command for the grave, as whoever clicks it.
  private Component button(String action, Grave grave) {
    return Trans.$("grave.admin." + action)
      .hoverEvent(Trans.$("grave.admin." + action + "-hover"))
      .clickEvent(ClickEvent.runCommand("/stardrift graves " + action + " " + grave.shortId()));
  }

  private void sendSyntax(CommandSender sender) {
    sender.sendMessage(Trans.$(Prefix.system, "command.syntax",
      Placeholder.unparsed("syntax", syntax("stardrift"))));
  }
}
