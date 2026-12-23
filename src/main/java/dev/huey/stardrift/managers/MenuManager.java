package dev.huey.stardrift.managers;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.utils.Effects;
import dev.huey.stardrift.utils.Heads;
import dev.huey.stardrift.utils.Trans;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;
import xyz.xenondevs.invui.Click;
import xyz.xenondevs.invui.gui.Gui;
import xyz.xenondevs.invui.gui.Markers;
import xyz.xenondevs.invui.gui.PagedGui;
import xyz.xenondevs.invui.gui.ScrollGui;
import xyz.xenondevs.invui.item.BoundItem;
import xyz.xenondevs.invui.item.Item;
import xyz.xenondevs.invui.item.ItemBuilder;
import xyz.xenondevs.invui.window.AnvilWindow;
import xyz.xenondevs.invui.window.Window;

/**
 * Inventory menu building blocks shared by every feature. Menus take an onBack task, which runs when
 * the player closes them; null closes for good.
 */
public class MenuManager {

  // Texture hashes of the arrow heads
  public static final String upArrow =
    "6ccbf9883dd359fdf2385c90a459d737765382ec4117b04895ac4dc4b60fc";
  public static final String downArrow =
    "72431911f4178b4d2b413aa7f5c78ae4447fe9246943c31df31163c0e043e0d6";
  public static final String leftArrow =
    "37aee9a75bf0df7897183015cca0b2a7d755c63388ff01752d5f4419fc645";
  public static final String rightArrow =
    "682ad1b9cb4dd21259c0d75aa315ff389c3cef752be3949338164bac84a96e";

  // Ticks between checks of how far menu viewers are from what they opened
  private static final int watchInterval = 10;

  private final Map<UUID, Anchor> anchors = new HashMap<>();

  private record Anchor(Object subject, Location location, double distance, boolean[] missed) {}

  public MenuManager() {
    Stardrift.inst.getServer().getScheduler()
      .runTaskTimer(Stardrift.inst, this::checkDistances, watchInterval, watchInterval);
  }

  /**
   * Ties the player's open menus to something in the world, like a waystone or a grave. They are
   * closed when the player gets further than {@code distance} blocks from {@code location} (or
   * leaves its world), and by {@link #closeFor} when the subject is gone. It follows the player
   * through menus that replace each other, and stops once they have no menu open for a moment.
   *
   * @param subject what {@link #closeFor} is called with, like a waystone key or a grave id
   * @param distance in blocks; 0 or less turns the distance check off
   */
  public void watch(Player pl, Object subject, Location location, double distance) {
    anchors.put(pl.getUniqueId(), new Anchor(subject, location, distance, new boolean[1]));
  }

  /** True when some player is watching the subject and currently has a menu open. */
  public boolean isOpen(Object subject) {
    for (Map.Entry<UUID, Anchor> entry : anchors.entrySet()) {
      if (!entry.getValue().subject.equals(subject)) {
        continue;
      }
      Player pl = Stardrift.inst.getServer().getPlayer(entry.getKey());
      if (pl != null && pl.getOpenInventory().getTopInventory().getType() != InventoryType.CRAFTING) {
        return true;
      }
    }
    return false;
  }

  /** Closes the menus of every player watching the subject, which no longer exists. */
  public void closeFor(Object subject) {
    anchors.entrySet().removeIf(entry -> {
      if (!entry.getValue().subject.equals(subject)) {
        return false;
      }
      Player pl = Stardrift.inst.getServer().getPlayer(entry.getKey());
      if (pl != null) {
        close(pl);
      }
      return true;
    });
  }

  private void checkDistances() {
    anchors.entrySet().removeIf(entry -> {
      Player pl = Stardrift.inst.getServer().getPlayer(entry.getKey());
      if (pl == null) {
        return true;
      }
      Anchor anchor = entry.getValue();
      if (pl.getOpenInventory().getTopInventory().getType() == InventoryType.CRAFTING) {
        // Two misses in a row, because a menu replacing another is briefly not open.
        boolean gone = anchor.missed[0];
        anchor.missed[0] = true;
        return gone;
      }
      anchor.missed[0] = false;
      Location at = pl.getLocation();
      if (anchor.distance <= 0
          || (at.getWorld().equals(anchor.location.getWorld())
          && at.distanceSquared(anchor.location) <= anchor.distance * anchor.distance)) {
        return false;
      }
      pl.closeInventory();
      return true;
    });
  }

  public ItemBuilder icon(Material material, Component name, List<Component> lore) {
    return new ItemBuilder(material).setName(name).addLoreLines(lore);
  }

  public Item button(ItemBuilder icon, Consumer<Click> onClick) {
    return Item.builder()
      .setItemProvider(icon)
      .addClickHandler(click -> {
        Effects.click(click.player());
        onClick.accept(click);
      })
      .build();
  }

  public Item backButton(Runnable onBack) {
    return button(icon(Material.OAK_DOOR, Trans.$("menu.back"), List.of()), click -> onBack.run());
  }

  /**
   * A paged list with a bottom bar.
   *
   * @param footer up to seven items placed between the page arrows; null leaves a gap
   */
  public void openList(
    Player pl, Component title, List<Item> content, Runnable onBack, Item... footer
  ) {
    later(pl, () -> {
      PagedGui.Builder<Item> gui = PagedGui.itemsBuilder()
        .setStructure(
          "# # # # # # # # #",
          "# - - - - - - - #",
          "# - - - - - - - #",
          "# - - - - - - - #",
          "# # < # # # > # #",
          "# 1 2 3 4 5 6 7 #")
        .addIngredient('#', filler())
        .addIngredient('-', Markers.CONTENT_LIST_SLOT_HORIZONTAL)
        .addIngredient('<', pageButton(-1, leftArrow, "menu.previous"))
        .addIngredient('>', pageButton(1, rightArrow, "menu.next"))
        .setContent(content);
      for (int i = 0; i < 7; i++) {
        Item item = i < footer.length && footer[i] != null ? footer[i] : filler();
        gui.addIngredient((char) ('1' + i), item);
      }
      open(pl, title, gui.build(), onBack);
    });
  }

  /**
   * A scrolling list whose entries are moved by clicking one, then the entry it should go before.
   * Minecraft does not report dragging with an empty cursor, so it takes two clicks.
   *
   * @param entries read again after every move
   * @param icon builds a new icon for an entry on each call
   * @param move puts the first entry before the second, or at the end when the second is null
   */
  public <T> void openReorder(
    Player pl,
    Component title,
    Supplier<List<T>> entries,
    Function<T, ItemBuilder> icon,
    BiConsumer<T, T> move,
    Runnable onBack
  ) {
    later(pl, () -> new Reorder<>(entries, icon, move).open(pl, title, onBack));
  }

  /**
   * Asks for a line of text with an anvil.
   *
   * @param initial what the text field starts with
   * @param onConfirm receives an empty string when the text was left as it was
   */
  public void prompt(
    Player pl, Component title, Component initial, Consumer<String> onConfirm, Runnable onBack
  ) {
    later(pl, () -> {
      AtomicReference<String> text = new AtomicReference<>("");
      Gui gui = Gui.builder()
        .setStructure("i b c")
        .addIngredient('i', new ItemBuilder(Material.PAPER).setName(initial))
        .addIngredient('b', backButton(onBack))
        .addIngredient('c', button(icon(Material.LIME_DYE, Trans.$("menu.confirm"), List.of()),
          click -> onConfirm.accept(text.get().trim())))
        .build();
      AnvilWindow.builder()
        .setTitle(title)
        .setUpperGui(gui)
        .addRenameHandler(text::set)
        .addCloseHandler(reason -> closed(pl, reason, onBack))
        .open(pl);
    });
  }

  public void confirm(Player pl, Component title, Runnable onConfirm, Runnable onBack) {
    later(pl, () -> {
      Gui gui = Gui.builder()
        .setStructure("# # y # # # n # #")
        .addIngredient('#', filler())
        .addIngredient('y', button(icon(Material.LIME_DYE, Trans.$("menu.confirm"), List.of()),
          click -> onConfirm.run()))
        .addIngredient('n', backButton(onBack))
        .build();
      open(pl, title, gui, onBack);
    });
  }

  /**
   * Asks for an item: clicking the slot while holding one shows a copy there, which counts only once
   * confirmed. Clicking with an empty cursor clears the slot.
   *
   * @param initial what the slot starts with, null for none
   * @param icon builds the slot's icon from its content, which may be null
   * @param onConfirm receives the content of the slot, which may be null
   */
  public void pickItem(
    Player pl, Component title, ItemStack initial, Function<ItemStack, ItemBuilder> icon,
    Consumer<ItemStack> onConfirm, Runnable onBack
  ) {
    later(pl, () -> {
      AtomicReference<ItemStack> picked = new AtomicReference<>(initial);
      Item slot = Item.builder()
        .setItemProvider((Player viewer) -> icon.apply(picked.get()))
        .addClickHandler((item, click) -> {
          ItemStack held = click.player().getItemOnCursor();
          picked.set(held.isEmpty() ? null : held.asOne());
          Effects.click(click.player());
          item.notifyWindows();
        })
        .build();
      Gui gui = Gui.builder()
        .setStructure("# b # # s # # c #")
        .addIngredient('#', filler())
        .addIngredient('b', backButton(onBack))
        .addIngredient('s', slot)
        .addIngredient('c', button(icon(Material.LIME_DYE, Trans.$("menu.confirm"), List.of()),
          click -> onConfirm.accept(picked.get())))
        .build();
      open(pl, title, gui, onBack);
    });
  }

  /** Opens a menu built elsewhere, like the grave's inventory layout. */
  public void openGui(Player pl, Component title, Gui gui, Runnable onBack) {
    later(pl, () -> open(pl, title, gui, onBack));
  }

  public void close(Player pl) {
    later(pl, pl::closeInventory);
  }

  private void open(Player pl, Component title, Gui gui, Runnable onBack) {
    Window.builder()
      .setTitle(title)
      .setUpperGui(gui)
      .addCloseHandler(reason -> closed(pl, reason, onBack))
      .open(pl);
  }

  // Only the player closing a menu goes back, not a plugin, a teleport or the next menu opening.
  private void closed(Player pl, InventoryCloseEvent.Reason reason, Runnable onBack) {
    if (reason == InventoryCloseEvent.Reason.PLAYER && onBack != null) {
      onBack.run();
    }
  }

  // Changing windows a tick late keeps queued clicks from reaching the window being replaced.
  private void later(Player pl, Runnable task) {
    Stardrift.inst.getServer().getScheduler().runTask(Stardrift.inst, () -> {
      if (pl.isOnline()) {
        task.run();
      }
    });
  }

  public Item filler() {
    return Item.simple(new ItemBuilder(Material.BLACK_STAINED_GLASS_PANE).hideTooltip(true));
  }

  private ItemBuilder arrow(String hash, String key) {
    return new ItemBuilder(Heads.fromHash(hash)).setCustomName(Trans.$(key));
  }

  private BoundItem pageButton(int step, String hash, String key) {
    return BoundItem.pagedBuilder()
      .setItemProvider(arrow(hash, key))
      .addClickHandler((item, gui, click) -> {
        int page = gui.getPage() + step;
        if (page >= 0 && page < gui.getPageCount()) {
          Effects.click(click.player());
          gui.setPage(page);
        }
      })
      .build();
  }

  private BoundItem scrollButton(int step, String hash, String key) {
    return BoundItem.scrollBuilder()
      .setItemProvider(arrow(hash, key))
      .addClickHandler((item, gui, click) -> {
        int line = gui.getLine() + step;
        if (line >= 0 && line <= gui.getMaxLine()) {
          Effects.click(click.player());
          gui.setLine(line);
        }
      })
      .build();
  }

  /** One open reorder menu. Its content is replaced in place, which keeps the scroll position. */
  private class Reorder<T> {

    final Supplier<List<T>> entries;
    final Function<T, ItemBuilder> icon;
    final BiConsumer<T, T> move;
    ScrollGui<Item> gui;
    T picked;

    Reorder(Supplier<List<T>> entries, Function<T, ItemBuilder> icon, BiConsumer<T, T> move) {
      this.entries = entries;
      this.icon = icon;
      this.move = move;
    }

    void open(Player pl, Component title, Runnable onBack) {
      gui = ScrollGui.itemsBuilder()
        .setStructure(
          "# # # # # # # # #",
          "# - - - - - - - ^",
          "# - - - - - - - #",
          "# - - - - - - - v",
          "# # # # # # # # #",
          "# b # # e # # # #")
        .addIngredient('-', Markers.CONTENT_LIST_SLOT_HORIZONTAL)
        .addIngredient('#', filler())
        .addIngredient('^', scrollButton(-1, upArrow, "menu.up"))
        .addIngredient('v', scrollButton(1, downArrow, "menu.down"))
        .addIngredient('b', backButton(onBack))
        .addIngredient('e', button(
          MenuManager.this.icon(Material.HOPPER, Trans.$("menu.reorder.end"), List.of()),
          click -> drop(null)))
        .setContent(content())
        .build();
      MenuManager.this.open(pl, title, gui, onBack);
    }

    List<Item> content() {
      List<Item> content = new ArrayList<>();
      for (T entry : entries.get()) {
        boolean isPicked = entry == picked;
        String hint = isPicked ? "selected" : picked == null ? "pick" : "insert";
        ItemBuilder builder = icon.apply(entry)
          .setGlint(isPicked)
          .addLoreLines(Trans.$("menu.reorder." + hint));
        content.add(button(builder, click -> {
          // A quick second click also arrives as a double click, which must not count.
          if (click.clickType() != ClickType.LEFT && click.clickType() != ClickType.RIGHT) {
            return;
          }
          if (picked == null) {
            picked = entry;
            gui.setContent(content());
          } else {
            drop(entry);
          }
        }));
      }
      return content;
    }

    void drop(T target) {
      if (picked == null) {
        return;
      }
      if (picked != target) {
        move.accept(picked, target);
      }
      picked = null;
      gui.setContent(content());
    }
  }
}
