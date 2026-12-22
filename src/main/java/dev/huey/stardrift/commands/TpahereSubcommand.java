package dev.huey.stardrift.commands;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.bases.Subcommand;
import dev.huey.stardrift.bases.TargetSubcommand;
import dev.huey.stardrift.managers.ConfigManager.Feature;
import dev.huey.stardrift.managers.TpaManager;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

@Subcommand.Info(name = "tpahere", standalone = true, feature = Feature.tpa)
public class TpahereSubcommand extends TargetSubcommand {

  public static final String everyone = "*";

  @Override
  public void run(Player pl, Player target) {
    Stardrift.tpaManager.send(TpaManager.Type.tpahere, pl, target);
  }

  @Override
  public String arguments() {
    return "<player|" + everyone + ">";
  }

  @Override
  public void execute(CommandSender sender, String[] args) {
    if (sender instanceof Player pl && args.length == 1 && args[0].equals(everyone)) {
      Stardrift.tpaManager.sendAll(TpaManager.Type.tpahere, pl);
      return;
    }
    super.execute(sender, args);
  }

  @Override
  public List<String> tabComplete(CommandSender sender, String[] args) {
    List<String> suggestions = new ArrayList<>(super.tabComplete(sender, args));
    String typed = args.length == 0 ? "" : args[0];
    if (sender instanceof Player && args.length <= 1 && everyone.startsWith(typed)) {
      suggestions.add(everyone);
    }
    return suggestions;
  }
}
