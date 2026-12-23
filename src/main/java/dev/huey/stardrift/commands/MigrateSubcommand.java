package dev.huey.stardrift.commands;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.bases.Migration;
import dev.huey.stardrift.bases.Subcommand;
import dev.huey.stardrift.managers.TranslationsManager.Prefix;
import dev.huey.stardrift.utils.Players;
import dev.huey.stardrift.utils.Trans;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** Admins bring over data from another plugin or data pack, after confirming. */
@Subcommand.Info(name = "migrate")
public class MigrateSubcommand extends Subcommand {

  @Override
  public String arguments() {
    return "<target>";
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
    // The confirmation is a button, which only a player can click.
    if (!(sender instanceof Player)) {
      sender.sendMessage(Trans.$(Prefix.system, "command.players-only"));
      return;
    }
    if (args.length != 1) {
      sender.sendMessage(Trans.$(Prefix.system, "command.syntax",
        Placeholder.unparsed("syntax", syntax("stardrift") + " (" + targets() + ")")));
      return;
    }
    Migration migration = Stardrift.migrationManager.find(args[0]);
    if (migration == null) {
      sender.sendMessage(Trans.$(Prefix.system, "migrate.unknown",
        Placeholder.unparsed("target", args[0]),
        Placeholder.unparsed("targets", targets())));
      return;
    }
    Stardrift.migrationManager.propose(sender, migration);
  }

  @Override
  public List<String> tabComplete(CommandSender sender, String[] args) {
    if (!Players.isAdmin(sender) || args.length > 1) {
      return List.of();
    }
    String typed = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
    return Stardrift.migrationManager.migrations.keySet().stream()
      .filter(id -> id.startsWith(typed)).toList();
  }

  private String targets() {
    return String.join(", ", Stardrift.migrationManager.migrations.keySet());
  }
}
