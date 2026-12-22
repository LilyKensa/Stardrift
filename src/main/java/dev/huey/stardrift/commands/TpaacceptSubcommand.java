package dev.huey.stardrift.commands;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.bases.Subcommand;
import dev.huey.stardrift.bases.TargetSubcommand;
import dev.huey.stardrift.managers.ConfigManager.Feature;
import java.util.Collection;
import org.bukkit.entity.Player;

@Subcommand.Info(name = "tpaaccept", standalone = true, feature = Feature.tpa)
public class TpaacceptSubcommand extends TargetSubcommand {

  @Override
  public void run(Player pl, Player target) {
    Stardrift.tpaManager.answer(pl, target, true);
  }

  @Override
  public Collection<? extends Player> candidates(Player pl) {
    return Stardrift.tpaManager.requesters(pl);
  }
}
