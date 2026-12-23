package dev.huey.stardrift.managers;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.managers.TranslationsManager.Prefix;
import dev.huey.stardrift.utils.Durations;
import dev.huey.stardrift.utils.Effects;
import dev.huey.stardrift.utils.Heads;
import dev.huey.stardrift.utils.Players;
import dev.huey.stardrift.utils.Saves;
import dev.huey.stardrift.utils.Spots;
import dev.huey.stardrift.utils.Trans;
import dev.huey.stardrift.utils.Worlds;
import dev.huey.stardrift.utils.Xp;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.logging.Level;
import java.util.stream.IntStream;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.scheduler.BukkitTask;

/**
 * A grave holds what a player dropped on death. Its items remember their inventory slot, so they can
 * go back where they were. Graves are recorded in graves.yml, which also keeps them over restarts.
 */
public class GraveManager {

  public static class Grave {

    public UUID id;
    public UUID owner;
    public String ownerName;
    /** The owner's skin, as a base64 "textures" value. Null when the server did not know it. */
    public String skin;
    public UUID world;
    public double x;
    public double y;
    public double z;
    /** Where the owner last stood safely in the grave's world before dying. Only valid when hasSafe. */
    public boolean hasSafe;
    public double safeX;
    public double safeY;
    public double safeZ;
    /** Milliseconds since the epoch. */
    public long created;
    /** Milliseconds since the epoch. 0 means it never expires. */
    public long expires;
    /** True from death until the owner respawns: the countdown has not started, so the grave cannot expire. */
    public boolean waiting;
    /** Seconds the countdown will run for once it starts. Only used while waiting. */
    public long lifetime;
    public int xp;
    /** The inventory slots that held an item when the player died, including items not kept here. */
    public Set<Integer> occupied = new HashSet<>();
    /** What is left, by the slot it came from. */
    public Map<Integer, ItemStack> items = new TreeMap<>();

    public int blockX() {
      return (int) Math.floor(x);
    }

    public int blockY() {
      return (int) Math.floor(y);
    }

    public int blockZ() {
      return (int) Math.floor(z);
    }

    public int chunkX() {
      return blockX() >> 4;
    }

    public int chunkZ() {
      return blockZ() >> 4;
    }

    /** The grave's position, or null while its world is not loaded. */
    public Location location() {
      World loaded = Bukkit.getWorld(world);
      return loaded == null ? null : new Location(loaded, x, y, z);
    }

    public boolean isExpired(long now) {
      return expires > 0 && now >= expires;
    }

    /** The first characters of the id, which is enough to pick a grave in commands. */
    public String shortId() {
      return id.toString().substring(0, 8);
    }

    /** The total amount of items, counting every item of a stack. */
    public int itemCount() {
      return items.values().stream().mapToInt(ItemStack::getAmount).sum();
    }

    public Component nameText() {
      return Trans.$("grave.display.name", Placeholder.unparsed("player", ownerName));
    }

    public Component expiryText() {
      if (!waiting && expires <= 0) {
        return Trans.$("grave.expiry.never");
      }
      long seconds = waiting
        ? lifetime
        : Math.max(0, (expires - System.currentTimeMillis() + 999) / 1000);
      return Trans.$("grave.expiry.left", Placeholder.unparsed("time", Durations.format(seconds)));
    }

    public Component countText() {
      return Trans.$("grave.display.count",
        Placeholder.unparsed("items", String.valueOf(itemCount())),
        Placeholder.unparsed("xp", String.valueOf(xp)));
    }
  }

  public static final String recoveryCooldownKey = "recovery";
  public static final int offHandSlot = 40;
  // Items without a free original slot go to the storage slots or the off-hand, never the armor.
  private static final int[] fallbackSlots =
    IntStream.concat(IntStream.range(0, 36), IntStream.of(offHandSlot)).toArray();

  public final File file = new File(Stardrift.inst.getDataFolder(), "graves.yml");
  public final YamlConfiguration data = new YamlConfiguration();
  public final Map<UUID, Grave> graves = new LinkedHashMap<>();
  public BukkitTask task;
  /** Graves whose countdown is paused by an open menu, so they are saved when it resumes. */
  public final Set<UUID> paused = new HashSet<>();
  private long lastTick;
  /** Players who died and got a grave but have not respawned yet. */
  public final Set<UUID> unannounced = new HashSet<>();

  public GraveManager() {
    load();
  }

  /** Starts the timer that expires graves and keeps their text up to date, twice a second. */
  public void start() {
    stop();
    lastTick = System.currentTimeMillis();
    task = Stardrift.inst.getServer().getScheduler().runTaskTimer(Stardrift.inst, this::tick, 10L, 10L);
  }

  public void stop() {
    if (task != null) {
      task.cancel();
      task = null;
    }
  }

  /**
   * Takes what the server would drop from a dying player and puts it in a grave at their feet.
   * Returns null when there was nothing to keep.
   */
  public Grave create(PlayerDeathEvent ev) {
    Player pl = ev.getEntity();
    Location at = pl.getLocation();
    World world = at.getWorld();

    Grave grave = new Grave();
    grave.id = UUID.randomUUID();
    grave.owner = pl.getUniqueId();
    grave.ownerName = pl.getName();
    grave.skin = Heads.skinOf(pl);
    grave.world = world.getUID();
    // Another world's safe spot is no use: the death spot is the only one this grave has then.
    Location safe = Stardrift.positionManager.lastSafe(pl);
    if (safe != null && !world.equals(safe.getWorld())) {
      safe = null;
    }
    Location place = at;
    if (Stardrift.configManager.isGraveSafePlacement()) {
      // The death spot is used when it is safe (after a fall that is the bottom of the cliff, not the top).
      if (Spots.isSafe(at.getBlock())) {
        safe = at;
      } else if (safe != null) {
        place = safe;
      }
    }
    if (safe != null) {
      grave.hasSafe = true;
      grave.safeX = safe.getX();
      grave.safeY = safe.getY();
      grave.safeZ = safe.getZ();
    }
    grave.x = place.getX();
    grave.y = Math.clamp(place.getY(), world.getMinHeight() + 1, world.getMaxHeight() - 3);
    grave.z = place.getZ();

    ItemStack[] contents = pl.getInventory().getContents();
    for (int slot = 0; slot < contents.length; slot++) {
      ItemStack item = contents[slot];
      if (item == null || item.isEmpty()) {
        continue;
      }
      grave.occupied.add(slot);
      // Only what the server was about to drop goes in, so cursed or soulbound items are left alone.
      if (!ev.getKeepInventory() && ev.getDrops().remove(item)) {
        grave.items.put(slot, item.clone());
      }
    }
    if (!ev.getKeepLevel()) {
      grave.xp = (int) (Xp.total(pl) * Stardrift.configManager.getGraveRetainedXp());
      ev.setDroppedExp(0);
    }
    if (grave.items.isEmpty() && grave.xp <= 0) {
      return null;
    }

    long now = System.currentTimeMillis();
    long lifetime = Stardrift.configManager.getGraveExpiry();
    grave.created = now;
    // The countdown starts when the owner respawns, so a player away from the screen keeps their grave.
    grave.waiting = lifetime > 0;
    grave.lifetime = lifetime;

    graves.put(grave.id, grave);
    store(grave);
    Stardrift.graveDisplayManager.show(grave);
    Effects.graveCreate(new Location(world, grave.x, grave.y, grave.z));
    // Told on respawn, as a message sent now would sit above the death screen.
    unannounced.add(pl.getUniqueId());
    return grave;
  }

  /** Starts the countdown of every grave of this player that is still waiting for them to respawn. */
  public void startCountdown(Player pl) {
    long now = System.currentTimeMillis();
    for (Grave grave : graves.values()) {
      if (grave.waiting && grave.owner.equals(pl.getUniqueId())) {
        grave.waiting = false;
        grave.expires = now + grave.lifetime * 1000;
        store(grave);
        Stardrift.graveDisplayManager.update(grave);
      }
    }
  }

  /** Tells a respawned player where their new grave is. Does nothing when they have none to hear of. */
  public void announce(Player pl) {
    startCountdown(pl);
    if (!unannounced.remove(pl.getUniqueId())) {
      return;
    }
    Grave grave = latest(pl.getUniqueId());
    if (grave == null) {
      return;
    }
    pl.sendMessage(Trans.$(Prefix.grave, "grave.created",
      Placeholder.unparsed("x", String.valueOf(grave.blockX())),
      Placeholder.unparsed("y", String.valueOf(grave.blockY())),
      Placeholder.unparsed("z", String.valueOf(grave.blockZ())),
      Placeholder.component("dimension", Worlds.name(grave.world)),
      Placeholder.component("expiry", grave.expiryText())));
  }

  /** False once the grave has been emptied, destroyed or expired. */
  public boolean exists(Grave grave) {
    return graves.get(grave.id) == grave;
  }

  public List<Grave> newestFirst() {
    return graves.values().stream()
      .sorted(Comparator.comparingLong((Grave grave) -> grave.created).reversed())
      .toList();
  }

  /** The player's most recent grave, or null. */
  public Grave latest(UUID owner) {
    return graves.values().stream()
      .filter(grave -> grave.owner.equals(owner))
      .max(Comparator.comparingLong(grave -> grave.created))
      .orElse(null);
  }

  /** The grave whose id starts with the text, or null when none or several do. */
  public Grave find(String idStart) {
    String lower = idStart.toLowerCase(Locale.ROOT);
    List<Grave> matches = graves.values().stream()
      .filter(grave -> grave.id.toString().startsWith(lower))
      .toList();
    return matches.size() == 1 ? matches.get(0) : null;
  }

  /** The owner and admins may take things out of a grave. */
  public boolean canTake(Player pl, Grave grave) {
    return Players.isAdmin(pl) || pl.getUniqueId().equals(grave.owner);
  }

  public boolean canPeek(Player pl, Grave grave) {
    return canTake(pl, grave) || Stardrift.configManager.isGravePeekAllowed();
  }

  /**
   * Moves one stack to the player, into its original slot if that is free. Returns false when the
   * inventory has no room.
   */
  public boolean take(Player pl, Grave grave, int slot) {
    ItemStack item = grave.items.get(slot);
    if (item == null) {
      return false;
    }
    int target = freeSlot(pl.getInventory(), grave, slot);
    if (target < 0) {
      return false;
    }
    pl.getInventory().setItem(target, item);
    grave.items.remove(slot);
    settle(pl, grave);
    return true;
  }

  /**
   * Gives the player everything that fits, and the experience. Items go back to their original
   * slot first, then to slots that were empty before death, then to any free slot. What does not
   * fit stays in the grave. Returns how many stacks stayed.
   */
  public int takeAll(Player pl, Grave grave) {
    PlayerInventory inventory = pl.getInventory();
    // Original slots first for every item, so none of them is taken by an item moved elsewhere.
    for (Iterator<Map.Entry<Integer, ItemStack>> it = grave.items.entrySet().iterator(); it.hasNext();) {
      Map.Entry<Integer, ItemStack> entry = it.next();
      if (isEmpty(inventory, entry.getKey())) {
        inventory.setItem(entry.getKey(), entry.getValue());
        it.remove();
      }
    }
    for (Iterator<Map.Entry<Integer, ItemStack>> it = grave.items.entrySet().iterator(); it.hasNext();) {
      Map.Entry<Integer, ItemStack> entry = it.next();
      int target = freeSlot(inventory, grave, entry.getKey());
      if (target >= 0) {
        inventory.setItem(target, entry.getValue());
        it.remove();
      }
    }
    claimXp(pl, grave);
    int left = grave.items.size();
    settle(pl, grave);
    return left;
  }

  /** Gives the player only the experience. Returns false when there is none. */
  public boolean takeXp(Player pl, Grave grave) {
    if (grave.xp <= 0) {
      return false;
    }
    claimXp(pl, grave);
    settle(pl, grave);
    return true;
  }

  /**
   * Pushes the expiry back. A grave that never expires is left alone, and false is returned.
   */
  public boolean delay(Grave grave, long seconds) {
    if (grave.waiting) {
      grave.lifetime += seconds;
    } else if (grave.expires > 0) {
      grave.expires += seconds * 1000;
    } else {
      return false;
    }
    store(grave);
    Stardrift.graveDisplayManager.refresh(grave);
    return true;
  }

  /** Breaks every grave, dropping what is in them. Returns how many there were. */
  public int destroyAll() {
    List<Grave> all = new ArrayList<>(graves.values());
    all.forEach(this::destroy);
    return all.size();
  }

  /** Breaks the grave and pops its contents out. */
  public void destroy(Grave grave) {
    World world = Bukkit.getWorld(grave.world);
    if (world != null) {
      Location location = new Location(world, grave.x, grave.y, grave.z);
      Location above = location.clone().add(0, 0.5, 0);
      grave.items.values().forEach(item -> world.dropItemNaturally(above, item));
      if (grave.xp > 0) {
        world.spawn(above, ExperienceOrb.class, orb -> orb.setExperience(grave.xp));
      }
      Effects.graveBreak(location);
    }
    remove(grave);
  }

  public void expire(Grave grave) {
    destroy(grave);
    Player owner = Bukkit.getPlayer(grave.owner);
    if (owner != null) {
      owner.sendMessage(Trans.$(Prefix.grave, "grave.expired",
        Placeholder.unparsed("x", String.valueOf(grave.blockX())),
        Placeholder.unparsed("y", String.valueOf(grave.blockY())),
        Placeholder.unparsed("z", String.valueOf(grave.blockZ())),
        Placeholder.component("dimension", Worlds.name(grave.world))));
    }
  }

  /** Forgets the grave and its displays, without dropping anything. */
  public void remove(Grave grave) {
    Stardrift.menuManager.closeFor(grave.id);
    Stardrift.graveDisplayManager.hide(grave);
    graves.remove(grave.id);
    data.set("graves." + grave.id, null);
    save();
  }

  /** The recovery scroll's teleport, with its own cooldown and warmup. */
  public void recover(Player pl, Grave grave, BooleanSupplier allowed, Runnable onSuccess) {
    long cooldown = Stardrift.cooldownManager.remainingSeconds(pl.getUniqueId(), recoveryCooldownKey);
    if (cooldown > 0) {
      Effects.deny(pl);
      pl.sendMessage(Trans.$(Prefix.grave, "grave.cooldown",
        Placeholder.unparsed("seconds", String.valueOf(cooldown))));
      return;
    }
    travel(pl, grave, Stardrift.configManager.getRecoveryWarmup(), allowed, () -> {
      Stardrift.cooldownManager.start(
        pl.getUniqueId(), recoveryCooldownKey, Stardrift.configManager.getRecoveryCooldown());
      onSuccess.run();
    });
  }

  /** Straight away, with no cooldown: for admins. */
  public void adminTeleport(Player pl, Grave grave) {
    travel(pl, grave, new TeleportManager.Warmup(0, 0, 0), () -> true, () -> {});
  }

  private void travel(
    Player pl, Grave grave, TeleportManager.Warmup warmup, BooleanSupplier allowed, Runnable onSuccess
  ) {
    World world = Bukkit.getWorld(grave.world);
    if (world == null) {
      Effects.deny(pl);
      pl.sendMessage(Trans.$(Prefix.grave, "grave.gone"));
      return;
    }
    Location death = new Location(world, grave.x, grave.y, grave.z);
    boolean useSafe = grave.hasSafe && Stardrift.configManager.isRecoverySafeTeleport();
    Location target = useSafe ? new Location(world, grave.safeX, grave.safeY, grave.safeZ) : death;
    world.getChunkAtAsync(target.getBlockX() >> 4, target.getBlockZ() >> 4).thenAcceptAsync(chunk -> {
      if (!pl.isOnline()) {
        return;
      }
      // The death spot may be in lava or a wall, so arrive somewhere safe next to it. A safe spot
      // that has since been built over falls back to the death spot, which loads its chunk if needed.
      Location found = Spots.near(target, 3);
      if (found == null && useSafe) {
        found = Spots.near(death, 3);
      }
      if (found == null) {
        Effects.deny(pl);
        pl.sendMessage(Trans.$(Prefix.grave, "grave.obstructed"));
        return;
      }
      Location spot = found;
      spot.add(0, Spots.landingGap, 0).setDirection(pl.getLocation().getDirection());
      Stardrift.teleportManager.start(
        pl,
        Prefix.grave,
        () -> exists(grave) && allowed.getAsBoolean() ? spot : null,
        warmup,
        result -> {
          if (result == TeleportManager.Result.success) {
            onSuccess.run();
          }
        });
    }, Stardrift.inst.getServer().getScheduler().getMainThreadExecutor(Stardrift.inst));
  }

  // Runs twice a second, so the shown countdown is never more than half a second behind. A grave in an
  // unloaded chunk waits, as dropping items would load the chunk.
  private void tick() {
    long now = System.currentTimeMillis();
    long elapsed = now - lastTick;
    lastTick = now;
    boolean pause = Stardrift.configManager.isGravePausedWhileOpen();
    for (Grave grave : new ArrayList<>(graves.values())) {
      boolean holding = pause && grave.expires > 0 && Stardrift.menuManager.isOpen(grave.id);
      if (holding) {
        // Pushing the expiry back by the time that passed keeps the time left the same. It is saved once
        // the menu closes, to avoid writing the file twice a second.
        grave.expires += elapsed;
        paused.add(grave.id);
      } else if (paused.remove(grave.id)) {
        store(grave);
      }
      if (grave.isExpired(now) && isLoaded(grave)) {
        expire(grave);
      } else {
        Stardrift.graveDisplayManager.refresh(grave);
      }
    }
  }

  private boolean isLoaded(Grave grave) {
    World world = Bukkit.getWorld(grave.world);
    return world != null && world.isChunkLoaded(grave.chunkX(), grave.chunkZ());
  }

  // The original slot, then a slot that was empty before death, then any free slot. -1 when full.
  private int freeSlot(PlayerInventory inventory, Grave grave, int original) {
    if (isEmpty(inventory, original)) {
      return original;
    }
    for (int slot : fallbackSlots) {
      if (!grave.occupied.contains(slot) && isEmpty(inventory, slot)) {
        return slot;
      }
    }
    for (int slot : fallbackSlots) {
      if (isEmpty(inventory, slot)) {
        return slot;
      }
    }
    return -1;
  }

  private boolean isEmpty(PlayerInventory inventory, int slot) {
    ItemStack item = inventory.getItem(slot);
    return item == null || item.isEmpty();
  }

  private void claimXp(Player pl, Grave grave) {
    if (grave.xp > 0) {
      pl.giveExp(grave.xp);
      grave.xp = 0;
    }
  }

  // An emptied grave is gone, and hands over whatever experience is left.
  private void settle(Player pl, Grave grave) {
    if (grave.items.isEmpty()) {
      claimXp(pl, grave);
      World world = Bukkit.getWorld(grave.world);
      if (world != null) {
        Effects.graveBreak(new Location(world, grave.x, grave.y, grave.z));
      }
      remove(grave);
    } else {
      store(grave);
      Stardrift.graveDisplayManager.update(grave);
    }
  }

  /** Writes a grave's current state to disk. */
  public void store(Grave grave) {
    String path = "graves." + grave.id;
    data.set(path, null);
    ConfigurationSection section = data.createSection(path);
    section.set("owner", grave.owner.toString());
    section.set("owner-name", grave.ownerName);
    section.set("skin", grave.skin);
    section.set("world", grave.world.toString());
    section.set("x", grave.x);
    section.set("y", grave.y);
    section.set("z", grave.z);
    if (grave.hasSafe) {
      section.set("safe.x", grave.safeX);
      section.set("safe.y", grave.safeY);
      section.set("safe.z", grave.safeZ);
    }
    section.set("created", grave.created);
    section.set("expires", grave.expires);
    section.set("waiting", grave.waiting);
    section.set("lifetime", grave.lifetime);
    section.set("xp", grave.xp);
    section.set("occupied", new ArrayList<>(grave.occupied));
    grave.items.forEach((slot, item) -> section.set("items." + slot, item));
    save();
  }

  private void load() {
    if (!file.exists()) {
      return;
    }
    try {
      data.load(file);
    } catch (IOException | InvalidConfigurationException e) {
      // Carrying on with no data would overwrite every saved grave on the next save.
      throw new IllegalStateException("Could not read " + file.getName(), e);
    }
    ConfigurationSection section = data.getConfigurationSection("graves");
    if (section == null) {
      return;
    }
    for (String key : section.getKeys(false)) {
      ConfigurationSection entry = section.getConfigurationSection(key);
      if (entry == null) {
        continue;
      }
      Grave grave = new Grave();
      grave.id = UUID.fromString(key);
      grave.owner = UUID.fromString(entry.getString("owner"));
      grave.ownerName = entry.getString("owner-name", "?");
      grave.skin = entry.getString("skin");
      grave.world = UUID.fromString(entry.getString("world"));
      grave.x = entry.getDouble("x");
      grave.y = entry.getDouble("y");
      grave.z = entry.getDouble("z");
      // Older graves have no safe spot.
      grave.hasSafe = entry.isConfigurationSection("safe");
      grave.safeX = entry.getDouble("safe.x");
      grave.safeY = entry.getDouble("safe.y");
      grave.safeZ = entry.getDouble("safe.z");
      grave.created = entry.getLong("created");
      grave.expires = entry.getLong("expires");
      grave.waiting = entry.getBoolean("waiting");
      grave.lifetime = entry.getLong("lifetime");
      grave.xp = entry.getInt("xp");
      grave.occupied.addAll(entry.getIntegerList("occupied"));
      ConfigurationSection items = entry.getConfigurationSection("items");
      if (items != null) {
        for (String slot : items.getKeys(false)) {
          ItemStack item = items.getItemStack(slot);
          if (item != null) {
            grave.items.put(Integer.parseInt(slot), item);
          }
        }
      }
      graves.put(grave.id, grave);
    }
  }

  private void save() {
    try {
      Saves.write(data, file);
    } catch (IOException e) {
      Stardrift.inst.getLogger().log(Level.SEVERE, "Could not save " + file.getName(), e);
    }
  }
}
