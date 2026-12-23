package dev.huey.stardrift.commands;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.bases.Subcommand;
import dev.huey.stardrift.managers.TranslationsManager.Prefix;
import dev.huey.stardrift.utils.Players;
import dev.huey.stardrift.utils.Recipes;
import dev.huey.stardrift.utils.Trans;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;

@Subcommand.Info(name = "reload")
public class ReloadSubcommand extends Subcommand {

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

    Stardrift.configManager.reload();
    Stardrift.translationsManager.reload();
    Stardrift.waystoneManager.registerRecipes();
    Stardrift.warpScrollManager.registerRecipe();
    Stardrift.recoveryScrollManager.registerRecipe();
    Stardrift.rewindScrollManager.registerRecipe();
    Stardrift.spawnScrollManager.registerRecipe();
    Stardrift.riftPaperManager.registerRecipe();
    Recipes.unlockAll();
    sender.sendMessage(Trans.$(Prefix.system, "command.reload.success",
      Placeholder.unparsed("locale", Stardrift.configManager.getLocale())));
  }
}
