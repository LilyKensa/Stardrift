package dev.huey.stardrift.utils;

import dev.huey.stardrift.Stardrift;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import org.bukkit.Bukkit;
import org.bukkit.GameRules;
import org.bukkit.World;
import org.bukkit.command.CommandSender;

/** Running commands, for the things only a command can do. */
public final class Commands {

  /** Ticks to wait for a command to report back before carrying on without it. */
  public static final long feedbackTimeout = 100;

  private static final Map<World, Boolean> feedbackBefore = new LinkedHashMap<>();
  private static final Map<World, Boolean> broadcastBefore = new LinkedHashMap<>();
  private static int muted;

  private Commands() {}

  /**
   * Runs the command as a sender with all permissions, without telling the ops online what it did.
   * Command feedback and the admin broadcast are game rules, so they are switched off in every world
   * until the command is done and then put back to what they were.
   *
   * The command may keep working after it returns (saving the game does), so this waits for its
   * feedback, which is sent when it finishes, or for {@link #feedbackTimeout}.
   *
   * @param onDone runs on the main thread when the command is done, with whether it could be run
   */
  public static void runQuietly(String command, Consumer<Boolean> onDone) {
    mute();
    AtomicBoolean finished = new AtomicBoolean();
    Consumer<Boolean> finish = ran -> {
      if (finished.compareAndSet(false, true)) {
        unmute();
        onDone.accept(ran);
      }
    };
    // The feedback may come from another thread.
    CommandSender sender = Bukkit.createCommandSender(feedback ->
      Bukkit.getScheduler().runTask(Stardrift.inst, () -> finish.accept(true)));
    boolean ran;
    try {
      ran = Bukkit.dispatchCommand(sender, command);
    } catch (RuntimeException e) {
      ran = false;
    }
    if (!ran) {
      finish.accept(false);
      return;
    }
    Bukkit.getScheduler().runTaskLater(Stardrift.inst, () -> finish.accept(true), feedbackTimeout);
  }

  /** Like the other, for commands nobody needs to wait for. */
  public static void runQuietly(String command) {
    runQuietly(command, ran -> {});
  }

  // Commands may overlap, so the original values are kept from the first and put back by the last.
  private static void mute() {
    if (muted++ > 0) {
      return;
    }
    for (World world : Bukkit.getWorlds()) {
      feedbackBefore.put(world, world.getGameRuleValue(GameRules.SEND_COMMAND_FEEDBACK));
      broadcastBefore.put(world, world.getGameRuleValue(GameRules.LOG_ADMIN_COMMANDS));
      world.setGameRule(GameRules.SEND_COMMAND_FEEDBACK, false);
      world.setGameRule(GameRules.LOG_ADMIN_COMMANDS, false);
    }
  }

  private static void unmute() {
    if (--muted > 0) {
      return;
    }
    // A rule that could not be read was never changed to something we know, so it is left alone.
    feedbackBefore.forEach((world, value) -> {
      if (value != null) {
        world.setGameRule(GameRules.SEND_COMMAND_FEEDBACK, value);
      }
    });
    broadcastBefore.forEach((world, value) -> {
      if (value != null) {
        world.setGameRule(GameRules.LOG_ADMIN_COMMANDS, value);
      }
    });
    feedbackBefore.clear();
    broadcastBefore.clear();
  }
}
