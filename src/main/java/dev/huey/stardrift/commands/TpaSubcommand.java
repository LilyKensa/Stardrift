package dev.huey.stardrift.commands;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.bases.Subcommand;
import dev.huey.stardrift.bases.TargetSubcommand;
import dev.huey.stardrift.managers.ConfigManager.Feature;
import dev.huey.stardrift.managers.TpaManager;
import org.bukkit.entity.Player;

@Subcommand.Info(name = "tpa", standalone = true, feature = Feature.tpa)
public class TpaSubcommand extends TargetSubcommand {

  @Override
  public void run(Player pl, Player target) {
    Stardrift.tpaManager.send(TpaManager.Type.tpa, pl, target);
  }
}
