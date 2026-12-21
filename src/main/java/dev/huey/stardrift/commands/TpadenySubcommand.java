package dev.huey.stardrift.commands;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.bases.Subcommand;
import dev.huey.stardrift.bases.TargetSubcommand;
import java.util.Collection;
import org.bukkit.entity.Player;

@Subcommand.Info(name = "tpadeny", standalone = true)
public class TpadenySubcommand extends TargetSubcommand {

  @Override
  public void run(Player pl, Player target) {
    Stardrift.tpaManager.answer(pl, target, false);
  }

  @Override
  public Collection<? extends Player> candidates(Player pl) {
    return Stardrift.tpaManager.requesters(pl);
  }
}
