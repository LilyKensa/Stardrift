package dev.huey.stardrift.managers;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.managers.ConfigManager.Feature;
import dev.huey.stardrift.managers.TranslationsManager.Prefix;
import dev.huey.stardrift.managers.WaystoneThemeManager.Theme;
import dev.huey.stardrift.utils.Effects;
import dev.huey.stardrift.utils.Heads;
import dev.huey.stardrift.utils.Items;
import dev.huey.stardrift.utils.Players;
import dev.huey.stardrift.utils.Saves;
import dev.huey.stardrift.utils.Spots;
import dev.huey.stardrift.utils.Trans;
import dev.huey.stardrift.utils.Worlds;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.LodestoneTracker;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.Vector;

/**
 * A waystone is a barrier (the base) with its theme's block on top. Plain blocks cannot
 * carry data, so placed waystones and their groups are recorded in waystones.yml.
 */
public class WaystoneManager {

  public enum Visibility {
    publicly("public"), discoverable("discoverable"), privately("private");

    /** Stored in items and waystones.yml, and used in translation keys. */
    public final String id;

    Visibility(String id) {
      this.id = id;
    }

    public Visibility next() {
      return values()[(ordinal() + 1) % values().length];
    }

    /** Anything unknown or missing is public, the default. */
    public static Visibility byId(String id) {
      for (Visibility visibility : values()) {
        if (visibility.id.equals(id)) {
          return visibility;
        }
      }
      return publicly;
    }
  }

  public static class Waystone {

    public UUID world;
    public int x;
    public int y;
    public int z;
    public Theme theme;
    /** Null for waystones placed before ownership existed. */
    public UUID owner;
    /** Null means the default name. */
    public String name;
    public Visibility visibility = Visibility.publicly;
    /** Null means ungrouped. */
    public UUID group;
    /** What the waystone looks like in menus: the block under it when it was placed, with its data. */
    public ItemStack icon;
    /** Whether only those who may edit it can break it. */
    public boolean protect;
    /** Position in its group's list, lowest first. */
    public int order;
    public Set<UUID> discovered = new HashSet<>();

    public String key() {
      return world + "," + x + "," + y + "," + z;
    }

    /** The middle of the waystone, or null while its world is not loaded. */
    public Location center() {
      World loaded = Bukkit.getWorld(world);
      return loaded == null ? null : new Location(loaded, x + 0.5, y + 1, z + 0.5);
    }

    public Component displayName() {
      if (name != null) {
        return Trans.$("waystone.name", Placeholder.component("name", Component.text(name)));
      }
      return Trans.$("waystone.default-name",
        Placeholder.component("dimension", dimensionName()),
        Placeholder.unparsed("x", String.valueOf(x)),
        Placeholder.unparsed("y", String.valueOf(y)),
        Placeholder.unparsed("z", String.valueOf(z)));
    }

    public Component dimensionName() {
      return Worlds.name(world);
    }
  }

  public static class Group {

    public final UUID id;
    public final UUID creator;
    public String name;
    /** Null means the default icon. */
    public ItemStack icon;
    /** Position in the group list, lowest first. */
    public int order;

    public Group(UUID id, String name, UUID creator) {
      this.id = id;
      this.name = name;
      this.creator = creator;
    }
  }

  public static final String cooldownKey = "waystone";
  public static final int maxNameLength = 50;
  public static final int maxGroupNameLength = 32;

  public final NamespacedKey themeKey = new NamespacedKey(Stardrift.inst, "waystone_theme");
  public final NamespacedKey visibilityKey = new NamespacedKey(Stardrift.inst, "waystone_visibility");
  public final NamespacedKey groupKey = new NamespacedKey(Stardrift.inst, "waystone_group");
  public final NamespacedKey protectKey = new NamespacedKey(Stardrift.inst, "waystone_protect");
  public final NamespacedKey compassKey = new NamespacedKey(Stardrift.inst, "waystone_compass");
  public static final long compassInterval = 20;
  /** Blocks around the dragon fight's exit portal where the game builds over everything. */
  public static final int podiumRadius = 4;
  public static final int podiumHeight = 4;
  public final File file = new File(Stardrift.inst.getDataFolder(), "waystones.yml");
  public final YamlConfiguration data = new YamlConfiguration();

  public final Map<String, Waystone> waystones = new HashMap<>();
  public final Map<UUID, Group> groups = new LinkedHashMap<>();

  public WaystoneManager() {
    load();
    registerRecipes();
    startCompassCheck();
  }

  public void registerRecipes() {
    boolean enabled = Stardrift.configManager.isEnabled(Feature.waystone);
    for (Theme theme : Stardrift.waystoneThemeManager.all()) {
      NamespacedKey key = new NamespacedKey(Stardrift.inst, "waystone_" + theme.id);
      // Also run on reload: replacing the recipe picks up translation changes and the enabled option.
      Bukkit.removeRecipe(key);
      if (!enabled) {
        continue;
      }

      ShapedRecipe recipe = new ShapedRecipe(key, createItem(theme));
      recipe.shape(" E ", " L ", "XXX");
      recipe.setIngredient('E', Material.ENDER_EYE);
      recipe.setIngredient('L', Material.LODESTONE);
      recipe.setIngredient('X', theme.ingredient);
      Bukkit.addRecipe(recipe);
    }
  }

  public ItemStack createItem(Theme theme) {
    ItemStack item = ItemStack.of(Material.PLAYER_HEAD);
    item.editMeta(SkullMeta.class, meta -> {
      if (!theme.skin.isEmpty()) {
        Heads.setSkin(meta, "stardrift:waystone:" + theme.id, theme.skin);
      }
      Component name = Trans.$("waystone.item-name." + theme.id);
      meta.itemName(name);
      meta.customName(name);
      meta.getPersistentDataContainer().set(themeKey, PersistentDataType.STRING, theme.id);
    });
    return item;
  }

  /** The item a broken waystone drops, carrying its options. Defaults are left off so it stacks. */
  public ItemStack createItem(Waystone waystone) {
    ItemStack item = createItem(waystone.theme);
    item.editMeta(meta -> {
      if (waystone.name != null) {
        meta.customName(Component.text(waystone.name));
      }
      PersistentDataContainer container = meta.getPersistentDataContainer();
      if (waystone.visibility != Visibility.publicly) {
        container.set(visibilityKey, PersistentDataType.STRING, waystone.visibility.id);
      }
      if (waystone.group != null) {
        container.set(groupKey, PersistentDataType.STRING, waystone.group.toString());
      }
      if (waystone.protect) {
        container.set(protectKey, PersistentDataType.BOOLEAN, true);
      }
    });
    return item;
  }

  /** Returns null when the item is not a waystone. */
  public Theme themeOf(ItemStack item) {
    ItemMeta meta = item.getItemMeta();
    if (meta == null) {
      return null;
    }
    return Stardrift.waystoneThemeManager.byId(
      meta.getPersistentDataContainer().get(themeKey, PersistentDataType.STRING));
  }

  /** The base of the waystone this block belongs to, or null. */
  public Block findBase(Block block) {
    if (at(block) != null) return block;
    Block below = block.getRelative(BlockFace.DOWN);
    if (at(below) != null) return below;
    return null;
  }

  public boolean isPart(Block block) {
    return findBase(block) != null;
  }

  /** The waystone recorded at this base block, or null. */
  public Waystone at(Block base) {
    return waystones.get(
      base.getWorld().getUID() + "," + base.getX() + "," + base.getY() + "," + base.getZ());
  }

  /** False once the waystone has been broken, even if another now stands in its place. */
  public boolean exists(Waystone waystone) {
    return waystones.get(waystone.key()) == waystone;
  }

  /** Whether the space above the base is free, and nobody would be stuck inside the waystone. */
  public boolean hasRoom(Block base) {
    Block top = base.getRelative(BlockFace.UP);
    if (top.getY() >= base.getWorld().getMaxHeight() || !top.isReplaceable()) {
      return false;
    }
    BoundingBox space = new BoundingBox(
      base.getX(), base.getY(), base.getZ(),
      base.getX() + 1, base.getY() + 2, base.getZ() + 1);
    return base.getWorld().getNearbyEntities(space, entity -> entity instanceof LivingEntity
      && !(entity instanceof Player pl && pl.getGameMode() == GameMode.SPECTATOR)).isEmpty();
  }

  public Waystone place(Block base, ItemStack item, Player owner) {
    ItemMeta meta = item.getItemMeta();
    PersistentDataContainer container = meta.getPersistentDataContainer();

    Waystone waystone = new Waystone();
    waystone.world = base.getWorld().getUID();
    waystone.x = base.getX();
    waystone.y = base.getY();
    waystone.z = base.getZ();
    waystone.theme = themeOf(item);
    waystone.owner = owner.getUniqueId();
    waystone.name = renamedTo(meta);
    waystone.visibility =
      Visibility.byId(container.get(visibilityKey, PersistentDataType.STRING));
    UUID group = parseId(container.get(groupKey, PersistentDataType.STRING));
    waystone.group = groups.containsKey(group) ? group : null;
    waystone.protect = container.getOrDefault(protectKey, PersistentDataType.BOOLEAN, false);
    return register(waystone);
  }

  /**
   * Builds the waystone's blocks in place of whatever is there and records it, last in its list. Takes a
   * waystone with everything set but its order and icon. Used for placing, and for migrating from elsewhere.
   */
  public Waystone register(Waystone waystone) {
    Block base = Bukkit.getWorld(waystone.world).getBlockAt(waystone.x, waystone.y, waystone.z);
    waystone.order = nextWaystoneOrder();
    // Captured now: later changes to the block below must not change the icon.
    ItemStack below = Items.ofBlock(base.getRelative(BlockFace.DOWN));
    waystone.icon = below != null ? below : ItemStack.of(waystone.theme.block);

    base.setType(Material.BARRIER);
    base.getRelative(BlockFace.UP).setType(waystone.theme.block);
    waystones.put(waystone.key(), waystone);
    store(waystone);
    Stardrift.waystoneDisplayManager.show(waystone);
    return waystone;
  }

  /** Unregisters the waystone and clears its blocks, except the one already being broken. */
  public void remove(Waystone waystone, Block base, Block broken) {
    Block top = base.getRelative(BlockFace.UP);
    if (top.getType() == waystone.theme.block && !top.equals(broken)) {
      top.setType(Material.AIR);
    }
    if (!base.equals(broken)) {
      base.setType(Material.AIR);
    }
    forget(waystone);
  }

  /** Breaks a waystone that the game is about to overwrite, giving its item back like a player breaking it. */
  public void breakAway(Waystone waystone) {
    World world = Bukkit.getWorld(waystone.world);
    if (world == null) {
      return;
    }
    Block base = world.getBlockAt(waystone.x, waystone.y, waystone.z);
    ItemStack item = createItem(waystone);
    remove(waystone, base, null);
    world.dropItemNaturally(base.getLocation().toCenterLocation(), item);
  }

  /** Breaks every waystone that has one of the blocks, for the game placing something over them. */
  public void breakAwayAt(Collection<Block> blocks) {
    blocks.stream()
      .map(this::findBase)
      .filter(Objects::nonNull)
      .map(this::at)
      .distinct()
      .forEach(this::breakAway);
  }

  /**
   * Breaks the waystones the exit portal and its pillar will replace, around where the dragon fight puts
   * them. The area is a little larger than what the game builds. With no known portal, every height
   * around the middle of the End counts.
   *
   * @param portal the exit portal's position, or null
   */
  public void breakAwayNearPodium(World world, Location portal) {
    int centerX = portal == null ? 0 : portal.getBlockX();
    int centerZ = portal == null ? 0 : portal.getBlockZ();
    for (Waystone waystone : new ArrayList<>(waystones.values())) {
      boolean inside = waystone.world.equals(world.getUID())
        && Math.abs(waystone.x - centerX) <= podiumRadius
        && Math.abs(waystone.z - centerZ) <= podiumRadius
        && (portal == null
          || (waystone.y + 1 >= portal.getBlockY() - 1 && waystone.y <= portal.getBlockY() + podiumHeight));
      if (inside) {
        breakAway(waystone);
      }
    }
  }

  public boolean canEdit(Player pl, Waystone waystone) {
    return Players.isAdmin(pl) || pl.getUniqueId().equals(waystone.owner);
  }

  /**
   * Owners see their own waystones. Admins see everything only in creative mode, so they can play
   * like anyone else otherwise.
   */
  public boolean isVisible(Player pl, Waystone waystone) {
    if (pl.getUniqueId().equals(waystone.owner)) {
      return true;
    }
    boolean seesAll = Players.isAdmin(pl) && pl.getGameMode() == GameMode.CREATIVE;
    return switch (waystone.visibility) {
      case publicly -> true;
      case discoverable -> seesAll || waystone.discovered.contains(pl.getUniqueId());
      case privately -> seesAll;
    };
  }

  /** Remembers that the player has touched the waystone, whatever its visibility is for now. */
  public void discover(Player pl, Waystone waystone) {
    if (pl.getUniqueId().equals(waystone.owner) || !waystone.discovered.add(pl.getUniqueId())) {
      return;
    }
    store(waystone);
    if (waystone.visibility == Visibility.discoverable) {
      Effects.discover(pl);
      pl.sendMessage(Trans.$(Prefix.waystone, "waystone.discovered",
        Placeholder.component("name", waystone.displayName())));
    }
  }

  /** Every waystone of one group (null for ungrouped), in list order. */
  public List<Waystone> inGroup(UUID group) {
    return waystones.values().stream()
      .filter(waystone -> Objects.equals(waystone.group, group))
      .sorted(Comparator.comparingInt(waystone -> waystone.order))
      .toList();
  }

  /** The waystones of one group that the player may see and travel to. */
  public List<Waystone> visibleIn(Player pl, UUID group) {
    return inGroup(group).stream()
      .filter(waystone -> Bukkit.getWorld(waystone.world) != null && isVisible(pl, waystone))
      .toList();
  }

  public List<Group> sortedGroups() {
    return groups.values().stream()
      .sorted(Comparator.comparingInt(group -> group.order))
      .toList();
  }

  /** Whether a group other than the given one (which may be null) already has this name. */
  public boolean isGroupNameTaken(String name, Group except) {
    return groups.values().stream()
      .anyMatch(group -> group != except && group.name.equalsIgnoreCase(name));
  }

  public Group createGroup(Player pl, String name, ItemStack icon) {
    Group group = new Group(UUID.randomUUID(), name, pl.getUniqueId());
    group.icon = icon;
    group.order = groups.values().stream().mapToInt(other -> other.order + 1).max().orElse(0);
    groups.put(group.id, group);
    storeGroup(group);
    return group;
  }

  /** Writes a group's current state to disk. */
  public void storeGroup(Group group) {
    String path = "groups." + group.id;
    data.set(path + ".name", group.name);
    data.set(path + ".creator", group.creator == null ? null : group.creator.toString());
    data.set(path + ".icon", group.icon);
    data.set(path + ".order", group.order);
    save();
  }

  public boolean canEdit(Player pl, Group group) {
    return Players.isAdmin(pl) || pl.getUniqueId().equals(group.creator);
  }

  /** Its waystones become ungrouped, joining the back of that list. */
  public void deleteGroup(Group group) {
    for (Waystone waystone : inGroup(group.id)) {
      waystone.group = null;
      waystone.order = nextWaystoneOrder();
      write(waystone);
    }
    groups.remove(group.id);
    data.set("groups." + group.id, null);
    save();
  }

  /** Puts the waystone at the back of another group (null for ungrouped). */
  public void moveToGroup(Waystone waystone, UUID group) {
    if (Objects.equals(waystone.group, group)) {
      return;
    }
    waystone.group = group;
    waystone.order = nextWaystoneOrder();
    store(waystone);
  }

  /** Moves a waystone in front of another of its group, or to the back when the target is null. */
  public void reorder(Waystone moved, Waystone target) {
    List<Waystone> list = moveBefore(inGroup(moved.group), moved, target);
    for (int i = 0; i < list.size(); i++) {
      list.get(i).order = i;
      write(list.get(i));
    }
    save();
  }

  /** Moves a group in front of another, or to the back when the target is null. */
  public void reorder(Group moved, Group target) {
    List<Group> list = moveBefore(sortedGroups(), moved, target);
    for (int i = 0; i < list.size(); i++) {
      list.get(i).order = i;
      data.set("groups." + list.get(i).id + ".order", i);
    }
    save();
  }

  // Leaves the list as it was if either entry is no longer in it.
  private <T> List<T> moveBefore(List<T> list, T moved, T target) {
    List<T> result = new ArrayList<>(list);
    if (moved == target || (target != null && !result.contains(target)) || !result.remove(moved)) {
      return list;
    }
    result.add(target == null ? result.size() : result.indexOf(target), moved);
    return result;
  }

  private int nextWaystoneOrder() {
    return waystones.values().stream().mapToInt(waystone -> waystone.order + 1).max().orElse(0);
  }

  /** Writes a waystone's current state to disk. */
  public void store(Waystone waystone) {
    write(waystone);
    save();
  }

  private ItemStack materialIcon(String name) {
    Material material = Material.getMaterial(name);
    return material == null || !material.isItem() ? null : ItemStack.of(material);
  }

  // Updates the data without saving, for changes that touch many waystones at once.
  private void write(Waystone waystone) {
    String path = "waystones." + waystone.key();
    data.set(path, null);
    ConfigurationSection section = data.createSection(path);
    section.set("theme", waystone.theme.id);
    section.set("owner", waystone.owner == null ? null : waystone.owner.toString());
    section.set("name", waystone.name);
    section.set("visibility", waystone.visibility.id);
    section.set("group", waystone.group == null ? null : waystone.group.toString());
    section.set("icon", waystone.icon);
    section.set("protect", waystone.protect);
    section.set("order", waystone.order);
    section.set("discovered", waystone.discovered.stream().map(UUID::toString).toList());
  }

  public void teleport(Player pl, Waystone waystone) {
    teleport(pl, waystone, () -> true, () -> {});
  }

  /**
   * @param allowed checked throughout the warmup; the teleport is cancelled once it is false
   * @param onSuccess runs after the player has arrived
   */
  public void teleport(
    Player pl, Waystone waystone, BooleanSupplier allowed, Runnable onSuccess
  ) {
    if (!Stardrift.configManager.isEnabled(Feature.waystone)) {
      Effects.deny(pl);
      pl.sendMessage(Trans.$(Prefix.system, "feature.disabled"));
      return;
    }
    long cooldown = Stardrift.cooldownManager.remainingSeconds(pl.getUniqueId(), cooldownKey);
    if (cooldown > 0) {
      Effects.deny(pl);
      pl.sendMessage(Trans.$(Prefix.waystone, "waystone.cooldown",
        Placeholder.unparsed("seconds", String.valueOf(cooldown))));
      return;
    }
    World world = Bukkit.getWorld(waystone.world);
    if (world == null) {
      Effects.deny(pl);
      pl.sendMessage(Trans.$(Prefix.waystone, "waystone.gone"));
      return;
    }
    world.getChunkAtAsync(waystone.x >> 4, waystone.z >> 4)
      .thenAcceptAsync(chunk -> depart(pl, waystone, world, allowed, onSuccess),
        Stardrift.inst.getServer().getScheduler().getMainThreadExecutor(Stardrift.inst));
  }

  // Runs once the destination chunk is loaded, so its blocks can be inspected.
  private void depart(
    Player pl, Waystone waystone, World world, BooleanSupplier allowed, Runnable onSuccess
  ) {
    if (!pl.isOnline()) {
      return;
    }
    Block base = world.getBlockAt(waystone.x, waystone.y, waystone.z);
    if (!exists(waystone) || base.getType() != Material.BARRIER) {
      // Admin tools can remove the blocks without any event, leaving a stale record.
      if (exists(waystone)) {
        forget(waystone);
      }
      Effects.deny(pl);
      pl.sendMessage(Trans.$(Prefix.waystone, "waystone.gone"));
      return;
    }
    Location spot = landingSpot(base, pl.getLocation().getDirection());
    if (spot == null) {
      Effects.deny(pl);
      pl.sendMessage(Trans.$(Prefix.waystone, "waystone.obstructed"));
      return;
    }
    Stardrift.teleportManager.start(
      pl,
      Prefix.waystone,
      () -> exists(waystone) && allowed.getAsBoolean() ? spot : null,
      Stardrift.configManager.getWaystoneWarmup(),
      result -> {
        if (result == TeleportManager.Result.success) {
          Stardrift.cooldownManager.start(
            pl.getUniqueId(), cooldownKey, Stardrift.configManager.getWaystoneCooldown());
          onSuccess.run();
        }
      });
  }

  /**
   * The first of the four sides next to the waystone with room for a player, facing the waystone and a
   * little above the ground so they land gently. Safety is not checked, only that nothing blocks them.
   * Sides are tried from the one the player will face the same way they did when they left: facing
   * north, they arrive on the south side, looking north at the waystone. Null when all four are blocked.
   */
  private Location landingSpot(Block base, Vector facing) {
    int[][] sides = { {0, 1}, {1, 0}, {0, -1}, {-1, 0} };
    return Arrays.stream(sides)
      .sorted(Comparator.comparingDouble(side -> side[0] * facing.getX() + side[1] * facing.getZ()))
      .map(side -> base.getRelative(side[0], 0, side[1]))
      .filter(feet -> feet.isPassable() && feet.getRelative(BlockFace.UP).isPassable())
      .findFirst()
      .map(feet -> {
        Location spot = feet.getLocation().add(0.5, Spots.landingGap, 0.5);
        Location waystoneCenter = base.getLocation().add(0.5, 0, 0.5);
        return spot.setDirection(waystoneCenter.subtract(spot).toVector().setY(0));
      })
      .orElse(null);
  }

  /** Starts the task that makes compasses spin once their waystone is gone. */
  public void startCompassCheck() {
    Bukkit.getScheduler().runTaskTimer(Stardrift.inst, this::checkCompasses, compassInterval, compassInterval);
  }

  private void checkCompasses() {
    for (Player pl : Bukkit.getOnlinePlayers()) {
      ItemStack[] contents = pl.getInventory().getContents();
      for (int slot = 0; slot < contents.length; slot++) {
        ItemStack item = contents[slot];
        if (item == null || item.getType() != Material.COMPASS) {
          continue;
        }
        String id = item.getItemMeta().getPersistentDataContainer()
          .get(compassKey, PersistentDataType.STRING);
        if (id != null && !waystones.containsKey(id)) {
          pl.getInventory().setItem(slot, loseCompass(item));
        }
      }
    }
  }

  /** Clears the target, so the compass spins randomly like a lodestone compass whose lodestone is gone. */
  private ItemStack loseCompass(ItemStack compass) {
    compass.setData(DataComponentTypes.LODESTONE_TRACKER,
      LodestoneTracker.lodestoneTracker().tracked(false).build());
    compass.editMeta(meta -> {
      meta.lore(List.of(Trans.$("waystone.compass.lost-lore").decoration(TextDecoration.ITALIC, false)));
      meta.getPersistentDataContainer().remove(compassKey);
    });
    return compass;
  }

  /**
   * Points one compass from the given hand at the waystone, like a lodestone compass.
   * It is not tied to a lodestone block, so it keeps pointing until the waystone is removed
   * and {@link #checkCompasses} makes it spin.
   */
  public void linkCompass(Player pl, EquipmentSlot hand, Waystone waystone) {
    Location target = waystone.center();
    ItemStack held = pl.getInventory().getItem(hand);
    if (target == null || held.getType() != Material.COMPASS) {
      return;
    }
    pl.swingHand(hand);
    ItemStack compass = held.asOne();
    compass.setData(DataComponentTypes.LODESTONE_TRACKER,
      LodestoneTracker.lodestoneTracker().location(target).tracked(false).build());
    compass.editMeta(meta -> {
      // A tracked compass is always called "Lodestone Compass" unless it has a custom name.
      meta.customName(Trans.$("waystone.compass.name").decoration(TextDecoration.ITALIC, false));
      meta.lore(List.of(Trans.$("waystone.compass.lore",
        Placeholder.component("name", waystone.displayName()))
        .decoration(TextDecoration.ITALIC, false)));
      meta.getPersistentDataContainer().set(compassKey, PersistentDataType.STRING, waystone.key());
    });

    if (held.getAmount() <= 1) {
      pl.getInventory().setItem(hand, compass);
    } else {
      held.subtract();
      pl.getInventory().addItem(compass).values().forEach(
        left -> pl.getWorld().dropItemNaturally(pl.getLocation(), left));
    }
    Effects.success(pl);
    pl.sendMessage(Trans.$(Prefix.waystone, "waystone.compass.linked",
      Placeholder.component("name", waystone.displayName())));
  }

  /** The name given to the item, or null when it has none. Longer names are cut off. */
  private String renamedTo(ItemMeta meta) {
    if (!meta.hasCustomName()) {
      return null;
    }
    String text = plain(meta.customName()).trim();
    // Heads carry their default name as a custom name too, which does not count as renaming.
    if (text.isEmpty() || meta.hasItemName() && text.equals(plain(meta.itemName()).trim())) {
      return null;
    }
    return text.substring(0, Math.min(text.length(), maxNameLength));
  }

  public String plain(Component component) {
    return PlainTextComponentSerializer.plainText().serialize(component);
  }

  private void forget(Waystone waystone) {
    Stardrift.menuManager.closeFor(waystone.key());
    Stardrift.waystoneDisplayManager.hide(waystone);
    waystones.remove(waystone.key());
    data.set("waystones." + waystone.key(), null);
    save();
  }

  private UUID parseId(String id) {
    return id == null ? null : UUID.fromString(id);
  }

  private void load() {
    if (!file.exists()) {
      return;
    }
    try {
      data.load(file);
    } catch (IOException | InvalidConfigurationException e) {
      // Carrying on with no data would overwrite every saved waystone on the next save.
      throw new IllegalStateException("Could not read " + file.getName(), e);
    }
    loadGroups();
    loadWaystones();
  }

  private void loadGroups() {
    ConfigurationSection section = data.getConfigurationSection("groups");
    if (section == null) {
      return;
    }
    for (String key : section.getKeys(false)) {
      UUID id = UUID.fromString(key);
      Group group = new Group(
        id, section.getString(key + ".name"), parseId(section.getString(key + ".creator")));
      group.icon = section.getItemStack(key + ".icon");
      // Groups saved before ordering existed are in the file in the order they were created.
      group.order = section.getInt(key + ".order", groups.size());
      groups.put(id, group);
    }
  }

  private void loadWaystones() {
    ConfigurationSection section = data.getConfigurationSection("waystones");
    if (section == null) {
      return;
    }
    for (String key : section.getKeys(false)) {
      // Earlier versions saved only the theme id as the value.
      ConfigurationSection entry = section.getConfigurationSection(key);
      Theme theme = Stardrift.waystoneThemeManager.byId(
        entry == null ? section.getString(key) : entry.getString("theme"));
      if (theme == null) {
        continue;
      }

      String[] position = key.split(",");
      Waystone waystone = new Waystone();
      waystone.world = UUID.fromString(position[0]);
      waystone.x = Integer.parseInt(position[1]);
      waystone.y = Integer.parseInt(position[2]);
      waystone.z = Integer.parseInt(position[3]);
      waystone.theme = theme;
      waystone.icon = ItemStack.of(theme.block);
      // Waystones saved before ordering existed keep the order they have in the file.
      waystone.order = entry == null
        ? waystones.size()
        : entry.getInt("order", waystones.size());
      if (entry != null) {
        waystone.protect = entry.getBoolean("protect");
        waystone.owner = parseId(entry.getString("owner"));
        waystone.name = entry.getString("name");
        waystone.visibility = Visibility.byId(entry.getString("visibility"));
        waystone.group = parseId(entry.getString("group"));
        // Older saves hold only the material name.
        ItemStack icon = entry.isItemStack("icon")
          ? entry.getItemStack("icon")
          : materialIcon(entry.getString("icon", ""));
        waystone.icon = icon != null ? icon : ItemStack.of(theme.block);
        entry.getStringList("discovered").forEach(id -> waystone.discovered.add(UUID.fromString(id)));
      }
      waystones.put(key, waystone);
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
