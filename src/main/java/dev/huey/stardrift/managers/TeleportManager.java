package dev.huey.stardrift.managers;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.managers.TranslationsManager.Prefix;
import dev.huey.stardrift.utils.Effects;
import dev.huey.stardrift.utils.Trans;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.scheduler.BukkitTask;

/** Delayed teleports that require standing still, shared by every travel feature. */
public class TeleportManager {

  public enum Result { success, movedTooFar, unavailable, replaced }

  public record Warmup(int seconds, double restartDistance, double cancelDistance) {}

  public static class Pending {

    public Player pl;
    public Prefix prefix;
    public Supplier<Location> destination;
    public Warmup warmup;
    /** Whether the place left behind is added to the player's position history. */
    public boolean record;
    public Consumer<Result> onEnd;
    public Location origin;
    public Location restingSpot;
    public long ticksLeft;
    public BukkitTask task;
  }

  public static final long checkInterval = 2L;

  public final Map<UUID, Pending> pending = new HashMap<>();

  /**
   * @param prefix the feature this teleport's messages are labelled with
   * @param destination read again when the warmup ends; returns null once it is no longer reachable
   * @param onEnd called exactly once with the outcome
   */
  public void start(
    Player pl, Prefix prefix, Supplier<Location> destination, Warmup warmup, Consumer<Result> onEnd
  ) {
    start(pl, prefix, destination, warmup, true, onEnd);
  }

  /** @param record false for teleports that must not be rewound, like the rewind scroll's own */
  public void start(
    Player pl, Prefix prefix, Supplier<Location> destination, Warmup warmup, boolean record,
    Consumer<Result> onEnd
  ) {
    cancel(pl, Result.replaced);

    Pending teleport = new Pending();
    teleport.pl = pl;
    teleport.prefix = prefix;
    teleport.destination = destination;
    teleport.warmup = warmup;
    teleport.record = record;
    teleport.onEnd = onEnd;
    teleport.origin = pl.getLocation();
    teleport.restingSpot = teleport.origin;
    teleport.ticksLeft = warmup.seconds() * 20L;
    pending.put(pl.getUniqueId(), teleport);

    if (teleport.ticksLeft <= 0) {
      complete(teleport);
      return;
    }

    pl.sendMessage(Trans.$(prefix, "teleport.warmup",
      Placeholder.unparsed("seconds", String.valueOf(warmup.seconds()))));
    showSeconds(pl, "teleport.countdown", warmup.seconds());
    teleport.task = Stardrift.inst.getServer().getScheduler().runTaskTimer(
      Stardrift.inst, () -> tick(teleport), checkInterval, checkInterval);
  }

  public void cancel(Player pl, Result reason) {
    Pending teleport = pending.get(pl.getUniqueId());
    if (teleport != null) {
      finish(teleport, reason);
    }
  }

  private void tick(Pending teleport) {
    Player pl = teleport.pl;
    if (!pl.isOnline() || pl.isDead() || teleport.destination.get() == null) {
      finish(teleport, Result.unavailable);
      return;
    }

    Location now = pl.getLocation();
    if (!now.getWorld().equals(teleport.origin.getWorld())
      || now.distance(teleport.origin) > teleport.warmup.cancelDistance()) {
      finish(teleport, Result.movedTooFar);
      return;
    }

    if (now.distance(teleport.restingSpot) > teleport.warmup.restartDistance()) {
      teleport.restingSpot = now;
      teleport.ticksLeft = teleport.warmup.seconds() * 20L;
      showSeconds(pl, "teleport.restarted", teleport.warmup.seconds());
      return;
    }

    teleport.ticksLeft -= checkInterval;
    if (teleport.ticksLeft <= 0) {
      complete(teleport);
    } else if (teleport.ticksLeft % 20 == 0) {
      showSeconds(pl, "teleport.countdown", teleport.ticksLeft / 20);
    }
  }

  private void showSeconds(Player pl, String key, long seconds) {
    pl.sendActionBar(Trans.$(key, Placeholder.unparsed("seconds", String.valueOf(seconds))));
  }

  private void complete(Pending teleport) {
    Location location = teleport.destination.get();
    if (location == null) {
      finish(teleport, Result.unavailable);
      return;
    }

    remove(teleport);
    Location departure = teleport.pl.getLocation();
    teleport.pl.teleportAsync(location, PlayerTeleportEvent.TeleportCause.COMMAND)
      .thenAccept(teleported -> {
        if (teleported) {
          if (teleport.record) {
            Stardrift.positionManager.push(teleport.pl, departure);
          }
          Effects.teleport(departure);
          Effects.teleport(location);
        }
        report(teleport, teleported ? Result.success : Result.unavailable);
      });
  }

  private void finish(Pending teleport, Result result) {
    remove(teleport);
    report(teleport, result);
  }

  private void remove(Pending teleport) {
    pending.remove(teleport.pl.getUniqueId());
    if (teleport.task != null) {
      teleport.task.cancel();
    }
  }

  private void report(Pending teleport, Result result) {
    String key = switch (result) {
      case success -> "teleport.success";
      case movedTooFar -> "teleport.moved";
      case unavailable -> "teleport.unavailable";
      case replaced -> "teleport.replaced";
    };
    teleport.pl.sendMessage(Trans.$(teleport.prefix, key));
    teleport.onEnd.accept(result);
  }
}
