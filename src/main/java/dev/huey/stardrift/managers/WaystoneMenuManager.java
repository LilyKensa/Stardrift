package dev.huey.stardrift.managers;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.managers.TranslationsManager.Prefix;
import dev.huey.stardrift.managers.WaystoneManager.Group;
import dev.huey.stardrift.managers.WaystoneManager.Waystone;
import dev.huey.stardrift.utils.Effects;
import dev.huey.stardrift.utils.Players;
import dev.huey.stardrift.utils.Trans;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import xyz.xenondevs.invui.item.Item;
import xyz.xenondevs.invui.item.ItemBuilder;

/**
 * The waystone menus. A menu can be stale by the time it is clicked, so every action checks that
 * its waystone or group is still there.
 */
public class WaystoneMenuManager {

  /** The waystone menu: its groups, plus the options of this waystone for those who may edit it. */
  public void open(Player pl, Waystone waystone) {
    if (!stillThere(pl, waystone)) {
      return;
    }
    WaystoneManager manager = Stardrift.waystoneManager;
    List<Item> content = new ArrayList<>();
    for (Group group : manager.sortedGroups()) {
      content.add(groupButton(pl, waystone, group));
    }
    if (!manager.visibleIn(pl, null).isEmpty() || manager.groups.isEmpty()) {
      content.add(groupButton(pl, waystone, null));
    }

    boolean editable = manager.canEdit(pl, waystone);
    Stardrift.menuManager.openList(
      pl,
      waystone.displayName(),
      content,
      null,
      createGroupButton(pl, waystone),
      Players.isAdmin(pl) ? reorderGroupsButton(pl, waystone) : null,
      null, // infoIcon(waystone),
      editable ? visibilityButton(pl, waystone) : null,
      editable ? protectionButton(pl, waystone) : null,
      editable ? renameButton(pl, waystone) : null,
      editable ? moveButton(pl, waystone) : null);
  }

  /** The waystones of one group; clicking one teleports there. */
  public void openGroup(Player pl, Waystone origin, UUID groupId) {
    Group group = Stardrift.waystoneManager.groups.get(groupId);
    if (groupId != null && group == null) {
      open(pl, origin);
      return;
    }

    List<Item> content = new ArrayList<>();
    for (Waystone waystone : Stardrift.waystoneManager.visibleIn(pl, groupId)) {
      content.add(destinationButton(pl, origin, waystone));
    }
    boolean editable = group != null && Stardrift.waystoneManager.canEdit(pl, group);
    Runnable back = () -> open(pl, origin);
    Stardrift.menuManager.openList(
      pl,
      groupName(group),
      content,
      back,
      Stardrift.menuManager.backButton(back),
      Players.isAdmin(pl) ? reorderWaystonesButton(pl, origin, groupId) : null,
      null,
      null,
      editable ? renameGroupButton(pl, origin, group) : null,
      editable ? groupIconButton(pl, origin, group) : null,
      editable ? deleteGroupButton(pl, origin, group) : null);
  }

  /** The warp scroll menu: like a waystone's, but with no waystone of its own and no options. */
  public void openScroll(Player pl) {
    if (!Stardrift.warpScrollManager.has(pl)) {
      return;
    }
    WaystoneManager manager = Stardrift.waystoneManager;
    List<Item> content = new ArrayList<>();
    for (Group group : manager.sortedGroups()) {
      content.add(groupButton(pl, group, id -> openScrollGroup(pl, id)));
    }
    if (!manager.visibleIn(pl, null).isEmpty() || manager.groups.isEmpty()) {
      content.add(groupButton(pl, null, id -> openScrollGroup(pl, id)));
    }
    Stardrift.menuManager.openList(pl, Trans.$("warp-scroll.menu.title"), content, null);
  }

  /** The waystones of one group; clicking one teleports there, using up the scroll. */
  public void openScrollGroup(Player pl, UUID groupId) {
    Group group = Stardrift.waystoneManager.groups.get(groupId);
    if (groupId != null && group == null) {
      openScroll(pl);
      return;
    }

    List<Item> content = new ArrayList<>();
    for (Waystone waystone : Stardrift.waystoneManager.visibleIn(pl, groupId)) {
      content.add(scrollDestinationButton(pl, waystone));
    }
    Runnable back = () -> openScroll(pl);
    Stardrift.menuManager.openList(
      pl, groupName(group), content, back, Stardrift.menuManager.backButton(back));
  }

  private Item scrollDestinationButton(Player pl, Waystone destination) {
    return Stardrift.menuManager.button(destinationIcon(destination, false), click -> {
      Stardrift.menuManager.close(pl);
      // It may have been hidden since the menu was opened.
      if (Stardrift.waystoneManager.isVisible(pl, destination)) {
        Stardrift.warpScrollManager.use(pl, destination);
      }
    });
  }

  private Item groupButton(Player pl, Waystone origin, Group group) {
    return groupButton(pl, group, id -> openGroup(pl, origin, id));
  }

  private Item groupButton(Player pl, Group group, Consumer<UUID> onOpen) {
    UUID id = group == null ? null : group.id;
    List<Component> lore = List.of(
      Trans.$("waystone.menu.group.count", Placeholder.unparsed(
        "count", String.valueOf(Stardrift.waystoneManager.visibleIn(pl, id).size()))),
      Trans.$("waystone.menu.group.open"));
    return Stardrift.menuManager.button(groupIcon(group, lore), click -> onOpen.accept(id));
  }

  private Item createGroupButton(Player pl, Waystone origin) {
    return Stardrift.menuManager.button(
      icon(Material.WRITABLE_BOOK, "waystone.menu.create"),
      click -> promptNewGroup(pl, origin, null));
  }

  // Creating takes two steps, a name and then an icon. Going back from the second keeps the name.
  private void promptNewGroup(Player pl, Waystone origin, String typed) {
    Stardrift.menuManager.prompt(
      pl,
      Trans.$("waystone.menu.create"),
      typed == null ? Trans.$("waystone.menu.group-name") : Component.text(typed),
      text -> {
        String name = text.isEmpty() && typed != null ? typed : text;
        if (!checkGroupName(pl, name, null)) {
          open(pl, origin);
          return;
        }
        pickGroupIcon(pl, null, icon -> {
          if (checkGroupName(pl, name, null)) {
            Stardrift.waystoneManager.createGroup(pl, name, icon);
            Effects.success(pl);
          }
          open(pl, origin);
        }, () -> promptNewGroup(pl, origin, name));
      },
      () -> open(pl, origin));
  }

  /** A null icon, given or picked, is the default. */
  private void pickGroupIcon(
    Player pl, ItemStack current, Consumer<ItemStack> onPick, Runnable onBack
  ) {
    Stardrift.menuManager.pickItem(
      pl,
      Trans.$("waystone.menu.icon-title"),
      current,
      picked -> itemIcon(
        picked,
        Material.CHEST,
        Trans.$("waystone.menu.icon-slot"),
        List.of(Trans.$("waystone.menu.icon-hint"), Trans.$("waystone.menu.icon-reset"))),
      onPick,
      onBack);
  }

  /** Tells the player why, when the name cannot be used. */
  private boolean checkGroupName(Player pl, String name, Group renaming) {
    if (name.isEmpty() || name.length() > WaystoneManager.maxGroupNameLength) {
      Effects.deny(pl);
      pl.sendMessage(Trans.$(Prefix.waystone, "waystone.group.invalid", Placeholder.unparsed(
        "max", String.valueOf(WaystoneManager.maxGroupNameLength))));
      return false;
    }
    if (Stardrift.waystoneManager.isGroupNameTaken(name, renaming)) {
      Effects.deny(pl);
      pl.sendMessage(Trans.$(Prefix.waystone, "waystone.group.exists",
        Placeholder.unparsed("group", name)));
      return false;
    }
    return true;
  }

  private Item renameGroupButton(Player pl, Waystone origin, Group group) {
    Runnable back = () -> openGroup(pl, origin, group.id);
    return Stardrift.menuManager.button(
      icon(Material.NAME_TAG, "waystone.menu.group.rename"),
      click -> Stardrift.menuManager.prompt(
        pl,
        Trans.$("waystone.menu.group.rename"),
        Component.text(group.name),
        text -> {
          if (!text.isEmpty() && stillEditable(pl, group) && checkGroupName(pl, text, group)) {
            group.name = text;
            Stardrift.waystoneManager.storeGroup(group);
            Effects.success(pl);
          }
          back.run();
        },
        back));
  }

  private Item groupIconButton(Player pl, Waystone origin, Group group) {
    Runnable back = () -> openGroup(pl, origin, group.id);
    return Stardrift.menuManager.button(
      icon(Material.ITEM_FRAME, "waystone.menu.group.icon"),
      click -> pickGroupIcon(pl, group.icon, icon -> {
        if (stillEditable(pl, group)) {
          group.icon = icon;
          Stardrift.waystoneManager.storeGroup(group);
          Effects.success(pl);
        }
        back.run();
      }, back));
  }

  private Item deleteGroupButton(Player pl, Waystone origin, Group group) {
    return Stardrift.menuManager.button(
      icon(Material.BARRIER, "waystone.menu.group.remove"),
      click -> Stardrift.menuManager.confirm(
        pl,
        Trans.$("waystone.menu.delete-title", Placeholder.unparsed("group", group.name)),
        () -> {
          if (stillEditable(pl, group)) {
            Stardrift.waystoneManager.deleteGroup(group);
            Effects.delete(pl);
          }
          open(pl, origin);
        },
        () -> openGroup(pl, origin, group.id)));
  }

  private Item reorderGroupsButton(Player pl, Waystone origin) {
    return Stardrift.menuManager.button(
      icon(Material.COMPARATOR, "waystone.menu.reorder-groups"),
      click -> Stardrift.menuManager.openReorder(
        pl,
        Trans.$("waystone.menu.reorder-groups"),
        () -> Stardrift.waystoneManager.sortedGroups(),
        group -> groupIcon(group, List.of()),
        (moved, target) -> {
          if (Players.isAdmin(pl) && Stardrift.waystoneManager.groups.get(moved.id) == moved) {
            Stardrift.waystoneManager.reorder(moved, target);
          }
        },
        () -> open(pl, origin)));
  }

  private Item reorderWaystonesButton(Player pl, Waystone origin, UUID groupId) {
    return Stardrift.menuManager.button(
      icon(Material.COMPARATOR, "waystone.menu.reorder-waystones"),
      click -> Stardrift.menuManager.openReorder(
        pl,
        Trans.$("waystone.menu.reorder-waystones"),
        () -> Stardrift.waystoneManager.inGroup(groupId),
        waystone -> waystoneIcon(waystone, waystoneName(waystone), details(waystone)),
        (moved, target) -> {
          if (Players.isAdmin(pl) && Stardrift.waystoneManager.exists(moved)) {
            Stardrift.waystoneManager.reorder(moved, target);
          }
        },
        () -> openGroup(pl, origin, groupId)));
  }

  private Item renameButton(Player pl, Waystone waystone) {
    return Stardrift.menuManager.button(
      icon(Material.NAME_TAG, "waystone.menu.rename-title", "waystone.menu.rename"),
      click -> Stardrift.menuManager.prompt(
        pl,
        Trans.$("waystone.menu.rename-title"),
        waystone.displayName(),
        text -> {
          if (!text.isEmpty() && stillEditable(pl, waystone)) {
            waystone.name =
              text.substring(0, Math.min(text.length(), WaystoneManager.maxNameLength));
            Stardrift.waystoneManager.store(waystone);
            Effects.success(pl);
          }
          open(pl, waystone);
        },
        () -> open(pl, waystone)));
  }

  private Item visibilityButton(Player pl, Waystone waystone) {
    Material material = switch (waystone.visibility) {
      case publicly -> Material.ENDER_EYE;
      case discoverable -> Material.ENDER_PEARL;
      case privately -> Material.FIREWORK_STAR;
    };
    ItemBuilder icon = Stardrift.menuManager.icon(
      material,
      Trans.$("waystone.menu.visibility", visibility(waystone)),
      List.of(
        Trans.$("waystone.visibility." + waystone.visibility.id + ".description"),
        Trans.$("waystone.menu.visibility-change")));
    return Stardrift.menuManager.button(icon, click -> {
      if (stillEditable(pl, waystone)) {
        waystone.visibility = waystone.visibility.next();
        Stardrift.waystoneManager.store(waystone);
        Effects.cycle(pl);
      }
      open(pl, waystone);
    });
  }

  private Item protectionButton(Player pl, Waystone waystone) {
    String key = "waystone.protection." + (waystone.protect ? "protected" : "unprotected");
    ItemBuilder icon = Stardrift.menuManager.icon(
      waystone.protect ? Material.GLOWSTONE_DUST : Material.GUNPOWDER,
      Trans.$("waystone.menu.protection",
        Placeholder.component("state", Trans.$(key + ".name"))),
      List.of(Trans.$(key + ".description"), Trans.$("waystone.menu.protection-change")));
    return Stardrift.menuManager.button(icon, click -> {
      if (stillEditable(pl, waystone)) {
        waystone.protect = !waystone.protect;
        Stardrift.waystoneManager.store(waystone);
        Effects.toggle(pl, waystone.protect);
      }
      open(pl, waystone);
    });
  }

  private Item moveButton(Player pl, Waystone waystone) {
    return Stardrift.menuManager.button(
      icon(Material.HOPPER, "waystone.menu.move-title", "waystone.menu.move"),
      click -> openGroupPicker(pl, waystone));
  }

  private void openGroupPicker(Player pl, Waystone waystone) {
    List<Item> content = new ArrayList<>();
    for (Group group : Stardrift.waystoneManager.sortedGroups()) {
      content.add(pickButton(pl, waystone, group));
    }
    content.add(pickButton(pl, waystone, null));
    Runnable back = () -> open(pl, waystone);
    Stardrift.menuManager.openList(
      pl,
      Trans.$("waystone.menu.move-title"),
      content,
      back,
      Stardrift.menuManager.backButton(back));
  }

  private Item pickButton(Player pl, Waystone waystone, Group group) {
    UUID id = group == null ? null : group.id;
    ItemBuilder icon = groupIcon(group, List.of()).setGlint(Objects.equals(waystone.group, id));
    return Stardrift.menuManager.button(icon, click -> {
      boolean groupExists = id == null || Stardrift.waystoneManager.groups.containsKey(id);
      if (groupExists && stillEditable(pl, waystone)) {
        Stardrift.waystoneManager.moveToGroup(waystone, id);
        Effects.success(pl);
      }
      open(pl, waystone);
    });
  }

  private Item destinationButton(Player pl, Waystone origin, Waystone destination) {
    boolean here = destination == origin;
    return Stardrift.menuManager.button(destinationIcon(destination, here), click -> {
      if (here) {
        return;
      }
      Stardrift.menuManager.close(pl);
      // It may have been hidden since the menu was opened.
      if (Stardrift.waystoneManager.isVisible(pl, destination)) {
        Stardrift.waystoneManager.teleport(pl, destination);
      }
    });
  }

  private ItemBuilder destinationIcon(Waystone destination, boolean here) {
    List<Component> lore = new ArrayList<>(details(destination));
    lore.add(Trans.$(here ? "waystone.menu.here" : "waystone.menu.teleport"));
    return waystoneIcon(destination, waystoneName(destination), lore).setGlint(here);
  }

  private Item infoIcon(Waystone waystone) {
    return Item.simple(waystoneIcon(waystone, waystoneName(waystone), details(waystone)));
  }

  private List<Component> details(Waystone waystone) {
    String owner = waystone.owner == null ? null : Players.nameOf(waystone.owner);
    return List.of(
      Trans.$("waystone.menu.dimension",
        Placeholder.component("dimension", waystone.dimensionName())),
      Trans.$("waystone.menu.position",
        Placeholder.unparsed("x", String.valueOf(waystone.x)),
        Placeholder.unparsed("y", String.valueOf(waystone.y)),
        Placeholder.unparsed("z", String.valueOf(waystone.z))),
      Trans.$("waystone.menu.owner", Placeholder.component("owner",
        owner == null ? Trans.$("waystone.menu.no-owner") : Component.text(owner))),
      Trans.$("waystone.menu.visibility", visibility(waystone)));
  }

  private TagResolver visibility(Waystone waystone) {
    return Placeholder.component(
      "visibility", Trans.$("waystone.visibility." + waystone.visibility.id + ".name"));
  }

  private Component waystoneName(Waystone waystone) {
    return Trans.$("waystone.menu.entry", Placeholder.component("name", waystone.displayName()));
  }

  private Component groupName(Group group) {
    return group == null
      ? Trans.$("waystone.group.ungrouped")
      : Trans.$("waystone.group.name", Placeholder.unparsed("group", group.name));
  }

  /** A null group is Ungrouped. */
  private ItemBuilder groupIcon(Group group, List<Component> lore) {
    return group == null
      ? itemIcon(null, Material.BARREL, groupName(null), lore)
      : itemIcon(group.icon, Material.CHEST, groupName(group), lore);
  }

  private ItemBuilder waystoneIcon(Waystone waystone, Component name, List<Component> lore) {
    return itemIcon(waystone.icon, waystone.theme.block, name, lore);
  }

  /** An icon looking like a copy of the item, or the fallback material when there is none. */
  private ItemBuilder itemIcon(
    ItemStack copied, Material fallback, Component name, List<Component> lore
  ) {
    if (copied == null) {
      return Stardrift.menuManager.icon(fallback, name, lore);
    }
    ItemStack item = copied.clone();
    // Keeps the copied item's enchantments and the like out of the tooltip.
    item.editMeta(meta -> meta.addItemFlags(ItemFlag.values()));
    // A custom name, because heads ignore the item name.
    return new ItemBuilder(item).setCustomName(name).setLore(lore).setGlint(false);
  }

  private ItemBuilder icon(Material material, String key) {
    return Stardrift.menuManager.icon(material, Trans.$(key), List.of());
  }

  // The title doubles as the window title, so the longer text goes in the lore.
  private ItemBuilder icon(Material material, String titleKey, String descriptionKey) {
    return Stardrift.menuManager.icon(
      material, Trans.$(titleKey), List.of(Trans.$(descriptionKey)));
  }

  private boolean stillThere(Player pl, Waystone waystone) {
    boolean there = Stardrift.waystoneManager.exists(waystone);
    if (!there) {
      Stardrift.menuManager.close(pl);
      Effects.deny(pl);
      pl.sendMessage(Trans.$(Prefix.waystone, "waystone.gone"));
    }
    return there;
  }

  // The caller reopens the menu, which reports a waystone that has gone.
  private boolean stillEditable(Player pl, Waystone waystone) {
    return Stardrift.waystoneManager.exists(waystone)
      && Stardrift.waystoneManager.canEdit(pl, waystone);
  }

  private boolean stillEditable(Player pl, Group group) {
    return Stardrift.waystoneManager.groups.get(group.id) == group
      && Stardrift.waystoneManager.canEdit(pl, group);
  }
}
