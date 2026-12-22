package dev.huey.stardrift.managers;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.managers.ConfigManager.Feature;
import dev.huey.stardrift.utils.Spots;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

/**
 * Remembers where players have been: the last place each stood safely, which a grave can send its
 * owner to, and the places they teleported away from, which the rewind scroll goes back to.
 * Both are kept in memory only.
 */
public class PositionManager {

  public static final long trackInterval = 10L;

  public final Map<UUID, Location> safe = new HashMap<>();
  /** Newest first. */
  public final Map<UUID, Deque<Location>> history = new HashMap<>();
  public BukkitTask task;

  /** Starts the timer that notes where players stand safely. */
  public void start() {
    stop();
    task = Stardrift.inst.getServer().getScheduler().runTaskTimer(
      Stardrift.inst, this::track, trackInterval, trackInterval);
  }

  public void stop() {
    if (task != null) {
      task.cancel();
      task = null;
    }
  }

  /** The last place the player stood safely, or null when none is known. */
  public Location lastSafe(Player pl) {
    Location location = safe.get(pl.getUniqueId());
    return location == null ? null : location.clone();
  }

  /** Adds a place the player teleported away from, dropping the oldest ones past the limit. */
  public void push(Player pl, Location from) {
    if (!Stardrift.configManager.isEnabled(Feature.rewindScroll)) {
      return;
    }
    Deque<Location> places = history.computeIfAbsent(pl.getUniqueId(), id -> new ArrayDeque<>());
    places.addFirst(from.clone());
    while (places.size() > Stardrift.configManager.getRewindHistory()) {
      places.removeLast();
    }
  }

  /** The most recent place in the history, or null when it is empty. */
  public Location latest(Player pl) {
    Deque<Location> places = history.get(pl.getUniqueId());
    return places == null || places.isEmpty() ? null : places.peekFirst().clone();
  }

  /** Removes a place from the history. */
  public void forget(Player pl, Location place) {
    Deque<Location> places = history.get(pl.getUniqueId());
    if (places != null) {
      places.removeFirstOccurrence(place);
    }
  }

  /** The safe position goes when the player leaves; the history stays for when they return. */
  public void leave(Player pl) {
    safe.remove(pl.getUniqueId());
  }

  private void track() {
    if (!Stardrift.configManager.isEnabled(Feature.grave)) {
      safe.clear();
      return;
    }
    for (Player pl : Stardrift.inst.getServer().getOnlinePlayers()) {
      if (pl.isDead() || pl.getGameMode() == GameMode.SPECTATOR || pl.isInsideVehicle()
          || pl.isFlying() || pl.isGliding() || !pl.isOnGround()) {
        continue;
      }
      Location at = pl.getLocation();
      if (Spots.isSafe(at.getBlock())) {
        safe.put(pl.getUniqueId(), at);
      }
    }
  }
}
