package dev.huey.stardrift.utils;

import java.util.Set;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;

/** Finding safe places to arrive at. */
public final class Spots {

  private static final Set<Material> unsafeSpace = Set.of(
    Material.FIRE, Material.SOUL_FIRE, Material.POWDER_SNOW, Material.SWEET_BERRY_BUSH,
    Material.WITHER_ROSE, Material.COBWEB, Material.NETHER_PORTAL, Material.END_PORTAL);
  private static final Set<Material> unsafeGround = Set.of(
    Material.MAGMA_BLOCK, Material.CACTUS, Material.CAMPFIRE, Material.SOUL_CAMPFIRE);
  // Nearest first
  private static final int[] heights = {0, -1, 1, -2, 2, -3, 3};

  /** Blocks above the ground that a teleported player arrives at, so they land instead of appearing on it. */
  public static final double landingGap = 0.25;

  private Spots() {}

  /** Whether a player could stand in this block without being hurt or stuck. */
  public static boolean isFree(Block block) {
    return block.isPassable() && !block.isLiquid() && !unsafeSpace.contains(block.getType());
  }

  /** Whether a player could stand with their feet in this block. */
  public static boolean isSafe(Block feet) {
    Block ground = feet.getRelative(BlockFace.DOWN);
    return isFree(feet) && isFree(feet.getRelative(BlockFace.UP))
      && ground.getType().isSolid() && !unsafeGround.contains(ground.getType());
  }

  /** The closest safe place within the radius, searching outwards. Null when there is none. */
  public static Location near(Location origin, int radius) {
    Block center = origin.getBlock();
    for (int ring = 0; ring <= radius; ring++) {
      for (int dx = -ring; dx <= ring; dx++) {
        for (int dz = -ring; dz <= ring; dz++) {
          if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) {
            continue;
          }
          for (int dy : heights) {
            Block feet = center.getRelative(dx, dy, dz);
            if (isSafe(feet)) {
              return feet.getLocation().add(0.5, 0, 0.5);
            }
          }
        }
      }
    }
    return null;
  }
}
