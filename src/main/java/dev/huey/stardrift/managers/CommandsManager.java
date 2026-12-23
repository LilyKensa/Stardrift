package dev.huey.stardrift.managers;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.LiteralCommandNode;
import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.bases.Subcommand;
import dev.huey.stardrift.commands.GiveSubcommand;
import dev.huey.stardrift.commands.GravesSubcommand;
import dev.huey.stardrift.commands.MigrateSubcommand;
import dev.huey.stardrift.commands.ReloadSubcommand;
import dev.huey.stardrift.commands.TpaSubcommand;
import dev.huey.stardrift.commands.TpacancelSubcommand;
import dev.huey.stardrift.commands.TpaacceptSubcommand;
import dev.huey.stardrift.commands.TpadenySubcommand;
import dev.huey.stardrift.commands.TpahereSubcommand;
import dev.huey.stardrift.managers.TranslationsManager.Prefix;
import dev.huey.stardrift.utils.Trans;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.configuration.PluginMeta;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.logging.Level;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;

public class CommandsManager {

  public final Map<String, Subcommand> subcommands = new LinkedHashMap<>();

  public CommandsManager() {
    register(new ReloadSubcommand());
    register(new GravesSubcommand());
    register(new GiveSubcommand());
    register(new MigrateSubcommand());
    register(new TpaSubcommand());
    register(new TpahereSubcommand());
    register(new TpaacceptSubcommand());
    register(new TpadenySubcommand());
    register(new TpacancelSubcommand());

    Stardrift.inst.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS,
      ev -> registerCommands(ev.registrar()));
  }

  public void register(Subcommand subcommand) {
    subcommands.put(subcommand.name.toLowerCase(Locale.ROOT), subcommand);
  }

  public void registerCommands(Commands registrar) {
    for (String label : List.of("stardrift", "sd")) {
      registrar.register(
        buildCommand(label, (sender, args) -> route(sender, label, args), this::suggest),
        "Stardrift main command");
    }

    for (Subcommand subcommand : subcommands.values()) {
      if (subcommand.standalone) {
        registrar.register(buildCommand(
          subcommand.name,
          (sender, args) -> execute(subcommand, sender, args),
          (sender, args) -> subcommand.isEnabled() ? subcommand.tabComplete(sender, args) : List.of()));
      }
    }
  }

  // All arguments are one greedy string, so subcommands can work with a plain String[].
  public LiteralCommandNode<CommandSourceStack> buildCommand(
    String label,
    BiConsumer<CommandSender, String[]> executor,
    BiFunction<CommandSender, String[], List<String>> completer
  ) {
    return Commands.literal(label)
      .executes(context -> {
        run(executor, context.getSource().getSender(), new String[0]);
        return Command.SINGLE_SUCCESS;
      })
      .then(Commands.argument("args", StringArgumentType.greedyString())
        .suggests((context, builder) -> {
          String typed = builder.getRemaining();
          // Keeps the trailing empty argument, and replaces only the last one.
          String[] args = typed.split(" ", -1);
          SuggestionsBuilder lastArg = builder.createOffset(builder.getStart() + typed.lastIndexOf(' ') + 1);
          completer.apply(context.getSource().getSender(), args).forEach(lastArg::suggest);
          return lastArg.buildFuture();
        })
        .executes(context -> {
          String[] args = StringArgumentType.getString(context, "args").split(" ");
          run(executor, context.getSource().getSender(), args);
          return Command.SINGLE_SUCCESS;
        }))
      .build();
  }

  // Replaces the server's generic error message with ours.
  public void run(BiConsumer<CommandSender, String[]> executor, CommandSender sender, String[] args) {
    try {
      executor.accept(sender, args);
    } catch (Exception e) {
      Stardrift.inst.getLogger().log(Level.SEVERE, "Command failed", e);
      sender.sendMessage(Trans.$(Prefix.system, "command.error"));
    }
  }

  public void sendHelp(CommandSender sender, String label) {
    PluginMeta meta = Stardrift.inst.getPluginMeta();
    sender.sendMessage(Component.empty());
    sender.sendMessage(Trans.$("help.header",
      Placeholder.unparsed("version", meta.getVersion()),
      Placeholder.unparsed("authors", String.join(", ", meta.getAuthors()))));

    for (Subcommand subcommand : subcommands.values()) {
      if (subcommand.isEnabled() && subcommand.isListed(sender)) {
        sender.sendMessage(Trans.$("help.entry",
          Placeholder.unparsed("syntax", subcommand.syntax(label)),
          Placeholder.component("description", Trans.$("help.commands." + subcommand.name))));
      }
    }
    sender.sendMessage(Component.empty());
  }

  public void route(CommandSender sender, String label, String[] args) {
    if (args.length == 0) {
      sendHelp(sender, label);
      return;
    }

    Subcommand subcommand = subcommands.get(args[0].toLowerCase(Locale.ROOT));
    if (subcommand == null) {
      sender.sendMessage(Trans.$(Prefix.system, "command.unknown",
        Placeholder.unparsed("action", args[0]), Placeholder.unparsed("label", label)));
      return;
    }

    execute(subcommand, sender, Arrays.copyOfRange(args, 1, args.length));
  }

  // A subcommand of a disabled feature says so instead of running.
  public void execute(Subcommand subcommand, CommandSender sender, String[] args) {
    if (!subcommand.isEnabled()) {
      sender.sendMessage(Trans.$(Prefix.system, "feature.disabled"));
      return;
    }
    subcommand.execute(sender, args);
  }

  public List<String> suggest(CommandSender sender, String[] args) {
    if (args.length <= 1) {
      String prefix = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
      List<String> names = new ArrayList<>();
      for (Subcommand subcommand : subcommands.values()) {
        if (subcommand.isEnabled() && subcommand.name.toLowerCase(Locale.ROOT).startsWith(prefix)) {
          names.add(subcommand.name);
        }
      }
      return names;
    }

    Subcommand subcommand = subcommands.get(args[0].toLowerCase(Locale.ROOT));
    if (subcommand == null || !subcommand.isEnabled()) {
      return List.of();
    }
    return subcommand.tabComplete(sender, Arrays.copyOfRange(args, 1, args.length));
  }
}
