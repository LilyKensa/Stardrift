package dev.huey.stardrift.utils;

import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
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

  /** Waystone block sounds are heard by everyone nearby. */
  public static void waystoneOpen(Player pl, Block base) {
    pl.swingMainHand();
    at(base, Sound.BLOCK_GRINDSTONE_USE, 1f, 1.112f);
  }

  public static void scrollOpen(Player pl) {
    to(pl, Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1f);
  }

  public static void discover(Player pl) {
    to(pl, Sound.BLOCK_BEACON_ACTIVATE, 1f);
  }

  /** A grave appears: a soul slips out. Everyone nearby sees and hears it. */
  public static void graveCreate(Location location) {
    location.getWorld().playSound(location, Sound.PARTICLE_SOUL_ESCAPE, SoundCategory.BLOCKS, 1f, 1f);
    particles(Particle.SOUL, location.clone().add(0, 0.5, 0), 20, 0.02);
  }

  public static void graveOpen(Player pl) {
    pl.swingMainHand();
    to(pl, Sound.BLOCK_ENDER_CHEST_OPEN, 1f);
  }

  /** A grave is emptied or destroyed. */
  public static void graveBreak(Location location) {
    location.getWorld().playSound(location, Sound.BLOCK_BONE_BLOCK_BREAK, SoundCategory.BLOCKS, 1f, 0.8f);
    particles(Particle.SOUL, location.clone().add(0, 0.5, 0), 30, 0.05);
  }

  /** Something was taken out of a grave. */
  public static void take(Player pl) {
    to(pl, Sound.ENTITY_ITEM_PICKUP, 0.5f);
  }

  public static void click(Player pl) {
    to(pl, Sound.UI_BUTTON_CLICK, 0.2f);
  }

  /** A change was saved. */
  public static void success(Player pl) {
    to(pl, Sound.ENTITY_PLAYER_LEVELUP, 1f);
  }

  /** Something was refused. */
  public static void deny(Player pl) {
    to(pl, Sound.ENTITY_VILLAGER_NO, 1f);
  }

  public static void delete(Player pl) {
    to(pl, Sound.ENTITY_ITEM_BREAK, 1f);
  }

  public static void toggle(Player pl, boolean locked) {
    to(pl, locked ? Sound.BLOCK_IRON_TRAPDOOR_CLOSE : Sound.BLOCK_IRON_TRAPDOOR_OPEN, 1f);
  }

  public static void cycle(Player pl) {
    to(pl, Sound.ITEM_BOOK_PAGE_TURN, 1f);
  }

  private static void at(Block block, Sound sound, float volume, float pitch) {
    block.getWorld().playSound(
      block.getLocation().add(0.5, 0.5, 0.5), sound, SoundCategory.BLOCKS, volume, pitch);
  }

  private static void to(Player pl, Sound sound, float volume, float pitch) {
    pl.playSound(pl.getLocation(), sound, SoundCategory.PLAYERS, volume, pitch);
  }

  private static void to(Player pl, Sound sound, float volume) {
    to(pl, sound, volume, 1f);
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
