package dev.huey.stardrift.managers;

import dev.huey.stardrift.bases.Migration;
import dev.huey.stardrift.managers.TranslationsManager.Prefix;
import dev.huey.stardrift.migrations.KawamoodsWaystonesMigration;
import dev.huey.stardrift.utils.Players;
import dev.huey.stardrift.utils.Trans;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;

/**
 * The places admins can migrate from. Add a {@link Migration} to the constructor to support another.
 * Migrating shows what was found and waits for a click before changing anything.
 */
public class MigrationManager {

  public static final int confirmMinutes = 5;

  public final Map<String, Migration> migrations = new LinkedHashMap<>();
  private boolean running;

  public MigrationManager() {
    register(new KawamoodsWaystonesMigration());
  }

  public void register(Migration migration) {
    migrations.put(migration.id, migration);
  }

  public Migration find(String id) {
    return migrations.get(id.toLowerCase(Locale.ROOT));
  }

  /** Reads the source and asks the sender to confirm. Nothing changes until they click. */
  public void propose(CommandSender sender, Migration migration) {
    migration.preview(
      count -> propose(sender, migration, count),
      failure -> fail(sender, failure));
  }

  private void propose(CommandSender sender, Migration migration, int count) {
    if (count == 0) {
      sender.sendMessage(Trans.$(Prefix.system, "migrate.nothing",
        Placeholder.component("source", migration.name())));
      return;
    }
    sender.sendMessage(Trans.$(Prefix.system, "migrate.found",
      Placeholder.unparsed("count", String.valueOf(count)),
      Placeholder.component("source", migration.name())));
    sender.sendMessage(Trans.$(Prefix.system, "migrate.warning." + migration.id));
    sender.sendMessage(Trans.$(Prefix.system, "migrate.warning.undo"));
    sender.sendMessage(Trans.$(Prefix.system, "migrate.warning.backup"));
    Component button = Trans.$("migrate.button.confirm")
      .hoverEvent(Trans.$("migrate.button.confirm-hover"))
      .clickEvent(ClickEvent.callback(
        audience -> confirm(audience, migration),
        options -> options.uses(1).lifetime(Duration.ofMinutes(confirmMinutes))));
    sender.sendMessage(Trans.$(Prefix.system, "migrate.confirm",
      Placeholder.component("confirm", button)));
  }

  private void confirm(Audience audience, Migration migration) {
    // The message can be clicked by anyone it was shown to, and long after it was sent.
    if (!(audience instanceof CommandSender sender) || !Players.isAdmin(sender)) {
      audience.sendMessage(Trans.$(Prefix.system, "command.no-permission"));
      return;
    }
    if (running) {
      sender.sendMessage(Trans.$(Prefix.system, "migrate.busy"));
      return;
    }
    running = true;
    migration.migrate(
      result -> {
        running = false;
        report(sender, migration, result);
      },
      failure -> {
        running = false;
        fail(sender, failure);
      });
  }

  private void report(CommandSender sender, Migration migration, Migration.Result result) {
    sender.sendMessage(Trans.$(Prefix.system, "migrate.done",
      Placeholder.unparsed("migrated", String.valueOf(result.migrated())),
      Placeholder.component("source", migration.name())));
    if (result.alreadyDone() > 0) {
      sender.sendMessage(Trans.$(Prefix.system, "migrate.done-already",
        Placeholder.unparsed("count", String.valueOf(result.alreadyDone()))));
    }
    if (result.skipped() > 0) {
      sender.sendMessage(Trans.$(Prefix.system, "migrate.done-skipped",
        Placeholder.unparsed("count", String.valueOf(result.skipped()))));
    }
  }

  private void fail(CommandSender sender, Migration.Failure failure) {
    sender.sendMessage(Trans.$(Prefix.system, failure.key, failure.resolvers));
  }
}
