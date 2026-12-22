package dev.huey.stardrift.managers;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.managers.GraveManager.Grave;
import dev.huey.stardrift.utils.Heads;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.TextDisplay;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * What stands in the world for a grave: an item display showing the owner's head, an invisible
 * interaction box to click on, and three lines of text above. Like the waystone displays, they are never
 * saved with the world but spawned again whenever their chunk loads.
 */
public class GraveDisplayManager {

  public static class Parts {

    public ItemDisplay head;
    public Interaction hitbox;
    public TextDisplay name;
    public TextDisplay expiry;
    public TextDisplay count;
    /** The head's current turn. Each step is multiplied on, so the turn never flips the short way round. */
    public Quaternionf rotation = new Quaternionf();
  }

  // Heights above the grave's position.
  public static final double headHeight = 0.8125;
  public static final float headScale = 1.2f;
  // The three lines are spawned at one point, the turning center of the whole group, and each is moved
  // up or down from it by its translation. That is applied after the billboard turn, so they turn together.
  public static final double textHeight = 1.35;
  public static final float countOffset = -0.3f;
  public static final float expiryOffset = 0f;
  public static final float nameOffset = 0.3f;
  // The box that takes clicks, from just below the head to just under the text.
  public static final double hitboxBottom = -0.1;
  public static final float hitboxWidth = 0.9f;
  public static final float hitboxHeight = 1.3f;

  public final NamespacedKey graveKey = new NamespacedKey(Stardrift.inst, "grave");
  public final Map<UUID, Parts> shown = new HashMap<>();
  /** Degrees turned every {@code turnInterval} ticks. Keep it under 180, or the turn would go backwards. */
  public float turnStep = 90f;
  /** The client smooths each step over this many ticks, so a step is one steady sweep. */
  public int turnInterval = 20;
  public BukkitTask task;

  /** Replaces the grave's displays. Does nothing while its chunk is not loaded. */
  public void show(Grave grave) {
    hide(grave);

    World world = Bukkit.getWorld(grave.world);
    if (world == null || !world.isChunkLoaded(grave.chunkX(), grave.chunkZ())
        || !world.getChunkAt(grave.chunkX(), grave.chunkZ()).isEntitiesLoaded()) {
      return;
    }

    Location base = new Location(world, grave.x, grave.y, grave.z);
    Parts parts = new Parts();
    parts.head = world.spawn(base.clone().add(0, headHeight, 0), ItemDisplay.class, display -> {
      tag(display, grave);
      display.setItemStack(Heads.ofPlayer(grave.owner, grave.skin));
      display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.HEAD);
      display.setTransformation(headTransformation(parts.rotation));
      display.setInterpolationDuration(turnInterval);
    });
    parts.hitbox = world.spawn(base.clone().add(0, hitboxBottom, 0), Interaction.class, box -> {
      tag(box, grave);
      box.setInteractionWidth(hitboxWidth);
      box.setInteractionHeight(hitboxHeight);
    });
    // Only the name shows through walls, so players can find a grave from afar.
    parts.name = text(base, nameOffset, grave, grave.nameText(), true);
    parts.expiry = text(base, expiryOffset, grave, grave.expiryText(), false);
    parts.count = text(base, countOffset, grave, grave.countText(), false);
    shown.put(grave.id, parts);
  }

  public void hide(Grave grave) {
    Parts parts = shown.remove(grave.id);
    if (parts != null) {
      remove(parts);
    }
  }

  /** Brings the text up to date. */
  public void update(Grave grave) {
    Parts parts = shown.get(grave.id);
    if (parts == null) {
      return;
    }
    if (parts.expiry.isValid()) {
      parts.expiry.text(grave.expiryText());
    }
    if (parts.count.isValid()) {
      parts.count.text(grave.countText());
    }
  }

  /** Updates the text, and spawns the displays again if they have been lost, say to a /kill. */
  public void refresh(Grave grave) {
    Parts parts = shown.get(grave.id);
    if (parts == null || !parts.head.isValid() || !parts.hitbox.isValid()) {
      show(grave);
    } else {
      update(grave);
    }
  }

  /** The grave an entity belongs to, or null when it is not part of one. */
  public Grave graveOf(Entity entity) {
    String id = entity.getPersistentDataContainer().get(graveKey, PersistentDataType.STRING);
    return id == null ? null : Stardrift.graveManager.graves.get(UUID.fromString(id));
  }

  /** Starts turning the heads. */
  public void start() {
    stop();
    task = Stardrift.inst.getServer().getScheduler().runTaskTimer(
      Stardrift.inst, this::turn, turnInterval, turnInterval);
  }

  public void stop() {
    if (task != null) {
      task.cancel();
      task = null;
    }
  }

  public void showIn(World world, int chunkX, int chunkZ) {
    Stardrift.graveManager.graves.values().stream()
      .filter(grave -> grave.world.equals(world.getUID())
        && grave.chunkX() == chunkX && grave.chunkZ() == chunkZ)
      .forEach(this::show);
  }

  public void showAll() {
    Stardrift.graveManager.graves.values().forEach(this::show);
  }

  public void hideAll() {
    stop();
    shown.values().forEach(this::remove);
    shown.clear();
  }

  // Sets the next step and lets the client slide there over the whole interval, with no delay.
  private void turn() {
    Quaternionf step = new Quaternionf().rotateY((float) Math.toRadians(turnStep));
    for (Parts parts : shown.values()) {
      if (parts.head.isValid()) {
        parts.rotation.mul(step).normalize();
        parts.head.setInterpolationDelay(0);
        parts.head.setInterpolationDuration(turnInterval);
        parts.head.setTransformation(headTransformation(parts.rotation));
      }
    }
  }

  private Transformation headTransformation(Quaternionf rotation) {
    return new Transformation(
      new Vector3f(),
      new Quaternionf(rotation),
      new Vector3f(headScale),
      new Quaternionf());
  }

  private TextDisplay text(Location base, float offset, Grave grave, Component text, boolean seeThrough) {
    return base.getWorld().spawn(base.clone().add(0, textHeight, 0), TextDisplay.class, display -> {
      tag(display, grave);
      display.setTransformation(new Transformation(
        new Vector3f(0, offset, 0), new Quaternionf(), new Vector3f(1, 1, 1), new Quaternionf()));
      display.setSeeThrough(seeThrough);
      display.setBillboard(Display.Billboard.CENTER);
      display.setAlignment(TextDisplay.TextAlignment.CENTER);
      display.text(text);
    });
  }

  // Marks the entity, so clicks and damage on it can be traced to the grave.
  private void tag(Entity entity, Grave grave) {
    entity.setPersistent(false);
    entity.getPersistentDataContainer().set(graveKey, PersistentDataType.STRING, grave.id.toString());
  }

  private void remove(Parts parts) {
    parts.head.remove();
    parts.hitbox.remove();
    parts.name.remove();
    parts.expiry.remove();
    parts.count.remove();
  }
}
