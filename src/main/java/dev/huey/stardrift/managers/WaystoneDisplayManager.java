package dev.huey.stardrift.managers;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.managers.WaystoneManager.Waystone;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The item displays around placed waystones. They are never saved with the world, but spawned again
 * whenever their chunk loads, so none are left behind and layout changes reach every waystone.
 */
public class WaystoneDisplayManager {

  /** The displays of each waystone, spawned at three anchors (base, middle, top) so each is lit by its own block. */
  public final Map<String, List<ItemDisplay>> shown = new HashMap<>();
  public int particleInterval = 10;
  public int particleCount = 2;
  public BukkitTask particleTask;

  /** Replaces the waystone's displays. Does nothing while its chunk is not loaded. */
  public void show(Waystone waystone) {
    hide(waystone);

    World world = Bukkit.getWorld(waystone.world);
    int chunkX = waystone.x >> 4;
    int chunkZ = waystone.z >> 4;
    if (world == null || !world.isChunkLoaded(chunkX, chunkZ)
        || !world.getChunkAt(chunkX, chunkZ).isEntitiesLoaded()) {
      return;
    }
    Block base = world.getBlockAt(waystone.x, waystone.y, waystone.z);
    if (base.getType() != Material.BARRIER) {
      return;
    }
    // A plugin update may have changed which block goes on top.
    Block top = base.getRelative(BlockFace.UP);
    if (!top.getType().isAir() && top.getType() != waystone.theme.block) {
      top.setType(waystone.theme.block);
    }

    List<ItemDisplay> displays = new ArrayList<>();
    for (WaystoneThemeManager.Part part : Stardrift.waystoneThemeManager.layout) {
      if (!waystone.theme.display.containsKey(part.key())) {
        continue;
      }
      // Spawned in the middle of its anchor block's column, on its lower edge. The transformation
      // carries the rest of the offset, so the look is the same as spawning every part at the corner.
      Location anchor = new Location(world, waystone.x + 0.5, waystone.y + part.anchor(), waystone.z + 0.5);
      displays.add(world.spawn(anchor, ItemDisplay.class, spawned -> {
        spawned.setPersistent(false);
        spawned.setItemStack(waystone.theme.display.get(part.key()));
        spawned.setTransformation(new Transformation(
          new Vector3f(part.offset()).sub(0.5f, part.anchor(), 0.5f),
          new Quaternionf(),
          new Vector3f(part.scale()),
          new Quaternionf()));
      }));
    }
    if (!displays.isEmpty()) {
      shown.put(waystone.key(), displays);
    }
  }

  public void hide(Waystone waystone) {
    remove(shown.remove(waystone.key()));
  }

  private void remove(List<ItemDisplay> displays) {
    if (displays != null) {
      displays.forEach(Entity::remove);
    }
  }

  /** Starts the sparkles. Each waystone gets a few enchanting table particles on every pass. */
  public void startParticles() {
    stopParticles();
    particleTask = Stardrift.inst.getServer().getScheduler().runTaskTimer(
      Stardrift.inst, this::sparkle, particleInterval, particleInterval);
  }

  public void stopParticles() {
    if (particleTask != null) {
      particleTask.cancel();
      particleTask = null;
    }
  }

  private void sparkle() {
    ThreadLocalRandom random = ThreadLocalRandom.current();
    for (List<ItemDisplay> displays : shown.values()) {
      // The first part sits on the base anchor, so its position is the base block's center column.
      ItemDisplay main = displays.getFirst();
      if (!main.isValid()) {
        continue;
      }
      // Like an enchanting table: the particle is placed at the end point and starts at the
      // velocity's offset from it, so it flies in towards the top of the waystone.
      Location top = main.getLocation().add(0, 2.3, 0);
      for (int i = 0; i < particleCount; i++) {
        Particle.ENCHANT.builder()
          .location(top)
          .count(0)
          .offset(random.nextDouble(-1.2, 1.2), -random.nextDouble(0.5, 2.0), random.nextDouble(-1.2, 1.2))
          .extra(1)
          .force(false)
          .spawn();
      }
    }
  }

  public void showIn(World world, int chunkX, int chunkZ) {
    Stardrift.waystoneManager.waystones.values().stream()
      .filter(waystone -> waystone.world.equals(world.getUID())
        && waystone.x >> 4 == chunkX && waystone.z >> 4 == chunkZ)
      .forEach(this::show);
  }

  public void showAll() {
    Stardrift.waystoneManager.waystones.values().forEach(this::show);
  }

  public void hideAll() {
    stopParticles();
    shown.values().forEach(this::remove);
    shown.clear();
  }
}
