package dev.huey.stardrift.utils;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.Player;

public final class Effects {

  private Effects() {}

  /** A ding only this player hears. */
  public static void ding(Player pl) {
    pl.playSound(pl.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 1f, 1f);
  }

  /** Sound and particles everyone nearby can see and hear. */
  public static void teleport(Location location) {
    World world = location.getWorld();
    Location body = location.clone().add(0, 1, 0);
    world.playSound(location, Sound.ENTITY_ENDERMAN_TELEPORT, SoundCategory.PLAYERS, 1f, 1f);
    particles(Particle.PORTAL, body, 60, 0.5);
    particles(Particle.WHITE_SMOKE, body, 30, 0.02);
  }

  /** A body-sized cloud. */
  private static void particles(Particle particle, Location center, int count, double speed) {
    particle.builder()
      .location(center)
      .count(count)
      .offset(0.3, 0.6, 0.3)
      .extra(speed)
      .force(false) // the builder forces by default, ignoring client particle settings
      .spawn();
  }
}
