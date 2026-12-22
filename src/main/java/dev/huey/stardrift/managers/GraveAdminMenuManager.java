package dev.huey.stardrift.managers;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.managers.GraveManager.Grave;
import dev.huey.stardrift.managers.TranslationsManager.Prefix;
import dev.huey.stardrift.utils.Durations;
import dev.huey.stardrift.utils.Effects;
import dev.huey.stardrift.utils.Heads;
import dev.huey.stardrift.utils.Players;
import dev.huey.stardrift.utils.Trans;
import dev.huey.stardrift.utils.Worlds;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import xyz.xenondevs.invui.gui.Gui;
import xyz.xenondevs.invui.item.Item;
import xyz.xenondevs.invui.item.ItemBuilder;

/**
 * The admin's view of every grave: a list, and per grave a screen to view, visit, delay or destroy it.
 * Menus can be stale when clicked, so each action checks the permission and the grave again.
 */
public class GraveAdminMenuManager {

  /** Seconds added by a left and a right click on the delay button. */
  public static final long shortDelay = 600;
  public static final long longDelay = 3600;

  public void open(Player pl) {
    if (!allowed(pl)) {
      return;
    }
    List<Item> content = new ArrayList<>();
    for (Grave grave : Stardrift.graveManager.newestFirst()) {
      content.add(entry(pl, grave));
    }
    Stardrift.menuManager.openList(
      pl, Trans.$("grave.admin.menu.title"), content, null, destroyAllButton(pl));
  }

  public void openOptions(Player pl, Grave grave) {
    if (!allowed(pl) || !stillThere(pl, grave)) {
      return;
    }
    Runnable back = () -> open(pl);
    Gui gui = Gui.builder()
      .setStructure(
        "# # # # # # # # #",
        "# v # t # e # x #",
        "# # # # b # # # #")
      .addIngredient('#', Stardrift.menuManager.filler())
      .addIngredient('v', viewButton(pl, grave))
      .addIngredient('t', teleportButton(pl, grave))
      .addIngredient('e', delayButton(pl, grave))
      .addIngredient('x', destroyButton(pl, grave))
      .addIngredient('b', Stardrift.menuManager.backButton(back))
      .build();
    Stardrift.menuManager.openGui(
      pl,
      Trans.$("grave.admin.menu.options-title", Placeholder.unparsed("id", grave.shortId())),
      gui,
      back);
  }

  private Item entry(Player pl, Grave grave) {
    List<Component> lore = List.of(
      Trans.$("grave.admin.menu.id", Placeholder.unparsed("id", grave.shortId())),
      Trans.$("grave.admin.menu.location",
        Placeholder.component("dimension", Worlds.name(grave.world)),
        Placeholder.unparsed("x", String.valueOf(grave.blockX())),
        Placeholder.unparsed("y", String.valueOf(grave.blockY())),
        Placeholder.unparsed("z", String.valueOf(grave.blockZ()))),
      grave.countText(),
      grave.expiryText(),
      Trans.$("grave.admin.menu.open"));
    ItemBuilder icon = new ItemBuilder(Heads.ofPlayer(grave.owner, grave.skin))
      .setCustomName(Trans.$("grave.admin.menu.entry", Placeholder.unparsed("player", grave.ownerName)))
      .setLore(lore);
    return Stardrift.menuManager.button(icon, click -> openOptions(pl, grave));
  }

  private Item viewButton(Player pl, Grave grave) {
    return Stardrift.menuManager.button(
      icon(Material.CHEST, "view"),
      click -> Stardrift.graveMenuManager.open(pl, grave, () -> openOptions(pl, grave)));
  }

  private Item teleportButton(Player pl, Grave grave) {
    return Stardrift.menuManager.button(icon(Material.ENDER_PEARL, "teleport"), click -> {
      if (allowed(pl) && stillThere(pl, grave)) {
        Stardrift.menuManager.close(pl);
        Stardrift.graveManager.adminTeleport(pl, grave);
      }
    });
  }

  // Left click adds a short while, right click a long one. The icon shows the new time.
  private Item delayButton(Player pl, Grave grave) {
    return Item.builder()
      .setItemProvider((Player viewer) -> Stardrift.menuManager.icon(
        Material.CLOCK,
        Trans.$("grave.admin.menu.delay"),
        List.of(
          grave.expiryText(),
          Trans.$("grave.admin.menu.delay-description", delayPlaceholders()))))
      .addClickHandler((item, click) -> {
        long seconds = switch (click.clickType()) {
          case LEFT -> shortDelay;
          case RIGHT -> longDelay;
          default -> 0;
        };
        if (seconds == 0 || !allowed(pl) || !stillThere(pl, grave)) {
          return;
        }
        Effects.click(pl);
        if (Stardrift.graveManager.delay(grave, seconds)) {
          Effects.success(pl);
        } else {
          Effects.deny(pl);
          pl.sendMessage(Trans.$(Prefix.grave, "grave.admin.never-expires"));
        }
        item.notifyWindows();
      })
      .build();
  }

  private Item destroyButton(Player pl, Grave grave) {
    return Stardrift.menuManager.button(
      icon(Material.BARRIER, "destroy"),
      click -> Stardrift.menuManager.confirm(
        pl,
        Trans.$("grave.admin.menu.destroy-title"),
        () -> {
          if (allowed(pl) && stillThere(pl, grave)) {
            Stardrift.graveManager.destroy(grave);
            Effects.delete(pl);
            pl.sendMessage(Trans.$(Prefix.grave, "grave.destroyed"));
            open(pl);
          }
        },
        () -> openOptions(pl, grave)));
  }

  private Item destroyAllButton(Player pl) {
    return Stardrift.menuManager.button(
      icon(Material.TNT, "destroy-all"),
      click -> Stardrift.menuManager.confirm(
        pl,
        Trans.$("grave.admin.menu.destroy-all-title"),
        () -> {
          if (allowed(pl)) {
            int count = Stardrift.graveManager.destroyAll();
            Effects.delete(pl);
            pl.sendMessage(Trans.$(Prefix.grave, "grave.admin.destroyed-all",
              Placeholder.unparsed("count", String.valueOf(count))));
            open(pl);
          }
        },
        () -> open(pl)));
  }

  private TagResolver[] delayPlaceholders() {
    return new TagResolver[] {
      Placeholder.unparsed("short", Durations.format(shortDelay)),
      Placeholder.unparsed("long", Durations.format(longDelay))
    };
  }

  private ItemBuilder icon(Material material, String key) {
    return Stardrift.menuManager.icon(
      material,
      Trans.$("grave.admin.menu." + key),
      List.of(Trans.$("grave.admin.menu." + key + "-description")));
  }

  private boolean allowed(Player pl) {
    boolean admin = Players.isAdmin(pl);
    if (!admin) {
      Stardrift.menuManager.close(pl);
      Effects.deny(pl);
      pl.sendMessage(Trans.$(Prefix.system, "command.no-permission"));
    }
    return admin;
  }

  private boolean stillThere(Player pl, Grave grave) {
    boolean there = Stardrift.graveManager.exists(grave);
    if (!there) {
      Effects.deny(pl);
      pl.sendMessage(Trans.$(Prefix.grave, "grave.gone"));
      open(pl);
    }
    return there;
  }
}
