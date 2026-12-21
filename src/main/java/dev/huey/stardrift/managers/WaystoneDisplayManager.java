package dev.huey.stardrift.managers;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.managers.WaystoneManager.Waystone;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The item displays around placed waystones. They are never saved with the world, but spawned again
 * whenever their chunk loads, so none are left behind and layout changes reach every waystone.
 */
public class WaystoneDisplayManager {

  public final Map<String, List<ItemDisplay>> shown = new HashMap<>();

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

    Location corner = new Location(world, waystone.x, waystone.y, waystone.z);
    List<ItemDisplay> displays = new ArrayList<>();
    for (WaystoneThemeManager.Part part : Stardrift.waystoneThemeManager.layout) {
      if (!waystone.theme.display.containsKey(part.key())) {
        continue;
      }
      displays.add(world.spawn(corner, ItemDisplay.class, display -> {
        display.setPersistent(false);
        display.setItemStack(waystone.theme.display.get(part.key()));
        display.setTransformation(new Transformation(
          new Vector3f(part.offset()),
          new Quaternionf(),
          new Vector3f(part.scale()),
          new Quaternionf()));
      }));
    }
    shown.put(waystone.key(), displays);
  }

  public void hide(Waystone waystone) {
    List<ItemDisplay> displays = shown.remove(waystone.key());
    if (displays != null) {
      displays.forEach(ItemDisplay::remove);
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
    shown.values().forEach(displays -> displays.forEach(ItemDisplay::remove));
    shown.clear();
  }
}
