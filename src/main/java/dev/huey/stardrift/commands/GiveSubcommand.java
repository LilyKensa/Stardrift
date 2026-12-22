package dev.huey.stardrift.commands;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.bases.Subcommand;
import dev.huey.stardrift.managers.GiveManager;
import dev.huey.stardrift.managers.TranslationsManager.Prefix;
import dev.huey.stardrift.utils.Players;
import dev.huey.stardrift.utils.Trans;
import java.util.List;
import java.util.Locale;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Admins give themselves any of the plugin's items without crafting. */
@Subcommand.Info(name = "give")
public class GiveSubcommand extends Subcommand {

  public static final List<String> amounts = List.of("1", "16", "64");

  @Override
  public String arguments() {
    return "<id> [amount]";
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
    if (!(sender instanceof Player pl)) {
      sender.sendMessage(Trans.$(Prefix.system, "command.players-only"));
      return;
    }
    if (args.length < 1 || args.length > 2) {
      sendSyntax(sender);
      return;
    }

    ItemStack item = Stardrift.giveManager.create(args[0].toLowerCase(Locale.ROOT));
    if (item == null) {
      sender.sendMessage(Trans.$(Prefix.system, "command.give.unknown",
        Placeholder.unparsed("id", args[0])));
      return;
    }

    int amount = 1;
    if (args.length == 2) {
      try {
        amount = Integer.parseInt(args[1]);
      } catch (NumberFormatException e) {
        amount = 0;
      }
      if (amount < 1 || amount > GiveManager.maxAmount) {
        sender.sendMessage(Trans.$(Prefix.system, "command.give.invalid-amount",
          Placeholder.unparsed("max", String.valueOf(GiveManager.maxAmount))));
        return;
      }
    }

    Stardrift.giveManager.give(pl, item, amount);
    pl.sendMessage(Trans.$(Prefix.system, "command.give.success",
      Placeholder.unparsed("amount", String.valueOf(amount)),
      Placeholder.component("item", item.getItemMeta().itemName())));
  }

  @Override
  public List<String> tabComplete(CommandSender sender, String[] args) {
    if (!Players.isAdmin(sender)) {
      return List.of();
    }
    if (args.length <= 1) {
      String typed = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
      return Stardrift.giveManager.ids().stream().filter(id -> id.startsWith(typed)).toList();
    }
    if (args.length == 2) {
      return amounts.stream().filter(amount -> amount.startsWith(args[1])).toList();
    }
    return List.of();
  }

  private void sendSyntax(CommandSender sender) {
    sender.sendMessage(Trans.$(Prefix.system, "command.syntax",
      Placeholder.unparsed("syntax", syntax("stardrift"))));
  }
}
