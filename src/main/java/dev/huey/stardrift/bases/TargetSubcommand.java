package dev.huey.stardrift.bases;

import dev.huey.stardrift.managers.TranslationsManager.Prefix;
import dev.huey.stardrift.utils.Players;
import dev.huey.stardrift.utils.Trans;
import java.util.Collection;
import java.util.List;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** A player-only subcommand taking one online player: {@code /<name> <player>}. */
public abstract class TargetSubcommand extends Subcommand {

  public abstract void run(Player pl, Player target);

  /** Players offered by tab completion. */
  public Collection<? extends Player> candidates(Player pl) {
    return Bukkit.getOnlinePlayers().stream().filter(other -> !other.equals(pl)).toList();
  }

  @Override
  public String arguments() {
    return "<player>";
  }

  @Override
  public void execute(CommandSender sender, String[] args) {
    if (!(sender instanceof Player pl)) {
      sender.sendMessage(Trans.$(Prefix.system, "command.players-only"));
      return;
    }
    if (args.length != 1) {
      pl.sendMessage(Trans.$(Prefix.system, "command.syntax", Placeholder.unparsed("syntax", syntax("stardrift"))));
      return;
    }

    Player target = Players.find(pl, args[0]);
    if (target == null) {
      pl.sendMessage(Trans.$(Prefix.system, "command.player-not-found", Placeholder.unparsed("player", args[0])));
      return;
    }
    run(pl, target);
  }

  @Override
  public List<String> tabComplete(CommandSender sender, String[] args) {
    if (!(sender instanceof Player pl) || args.length > 1) {
      return List.of();
    }
    return Players.suggestNames(pl, candidates(pl), args.length == 0 ? "" : args[0]);
  }
}
