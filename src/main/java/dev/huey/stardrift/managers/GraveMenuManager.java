package dev.huey.stardrift.managers;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.managers.GraveManager.Grave;
import dev.huey.stardrift.managers.TranslationsManager.Prefix;
import dev.huey.stardrift.utils.Effects;
import dev.huey.stardrift.utils.Trans;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import xyz.xenondevs.invui.gui.Gui;
import xyz.xenondevs.invui.item.Item;
import xyz.xenondevs.invui.item.ItemBuilder;
import xyz.xenondevs.invui.item.ItemProvider;

/**
 * The grave menu, laid out like the player's inventory. Whoever may take things clicks an item to
 * move it to their own inventory. Everyone else can only look, if the config lets them.
 */
public class GraveMenuManager {

  // The structure key of every inventory slot, indexed by the slot number (0 to 40).
  private static final String slotKeys = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNO";
  private static final int helmetSlot = 39;
  private static final int chestplateSlot = 38;
  private static final int leggingsSlot = 37;
  private static final int bootsSlot = 36;

  public void open(Player pl, Grave grave) {
    open(pl, grave, null);
  }

  /** @param onBack runs when the player presses Esc, null for none */
  public void open(Player pl, Grave grave, Runnable onBack) {
    if (!stillThere(pl, grave)) {
      return;
    }
    boolean editable = Stardrift.graveManager.canTake(pl, grave);
    if (!editable && !Stardrift.graveManager.canPeek(pl, grave)) {
      Effects.deny(pl);
      pl.sendMessage(Trans.$(Prefix.grave, "grave.private"));
      return;
    }
    Effects.graveOpen(pl);

    // Every item that shows the grave's contents, so they can all be redrawn after a change.
    List<Item> items = new ArrayList<>();
    var gui = Gui.builder()
      .setStructure(
        row(slotKeys.charAt(helmetSlot), slotKeys.charAt(chestplateSlot), slotKeys.charAt(leggingsSlot),
          slotKeys.charAt(bootsSlot), '#', slotKeys.charAt(GraveManager.offHandSlot), '#', '1', '2'),
        row('#', '#', '#', '#', '3', '#', '#', '#', '#'),
        slotRow(9),
        slotRow(18),
        slotRow(27),
        slotRow(0))
      .addIngredient('#', Stardrift.menuManager.filler());
    for (int slot = 0; slot <= GraveManager.offHandSlot; slot++) {
      Item item = slotItem(pl, grave, slot, editable, items);
      items.add(item);
      gui.addIngredient(slotKeys.charAt(slot), item);
    }

    Item info = Item.builder()
      .setItemProvider((Player viewer) -> infoIcon(grave, editable))
      .addClickHandler((item, click) -> {
        if (!editable || !stillThere(pl, grave) || !Stardrift.graveManager.canTake(pl, grave)) {
          return;
        }
        Effects.click(pl);
        if (Stardrift.graveManager.takeXp(pl, grave)) {
          Effects.ding(pl);
        } else {
          Effects.deny(pl);
        }
        refresh(pl, grave, items);
      })
      .build();
    items.add(info);
    gui.addIngredient('3', info);
    gui.addIngredient('1', editable ? takeAllButton(pl, grave, items) : Stardrift.menuManager.filler());
    gui.addIngredient('2', editable ? destroyButton(pl, grave) : Stardrift.menuManager.filler());

    Stardrift.menuManager.openGui(pl,
      Trans.$("grave.menu.title", Placeholder.unparsed("player", grave.ownerName)),
      gui.build(),
      onBack);
  }

  /** Sneak-clicking a grave: takes everything without opening the menu. */
  public void fastPickup(Player pl, Grave grave) {
    if (stillThere(pl, grave) && Stardrift.graveManager.canTake(pl, grave)) {
      takeAllAndTell(pl, grave);
    }
  }

  private void takeAllAndTell(Player pl, Grave grave) {
    int left = Stardrift.graveManager.takeAll(pl, grave);
    if (left > 0) {
      Effects.deny(pl);
      pl.sendMessage(Trans.$(Prefix.grave, "grave.full",
        Placeholder.unparsed("count", String.valueOf(left))));
    } else {
      Effects.success(pl);
      pl.sendMessage(Trans.$(Prefix.grave, "grave.all-taken"));
    }
  }

  private Item slotItem(Player pl, Grave grave, int slot, boolean editable, List<Item> items) {
    return Item.builder()
      .setItemProvider((Player viewer) -> slotIcon(grave, slot, editable))
      .addClickHandler((item, click) -> {
        if (!editable || grave.items.get(slot) == null || !stillThere(pl, grave)
            || !Stardrift.graveManager.canTake(pl, grave)) {
          return;
        }
        if (Stardrift.graveManager.take(pl, grave, slot)) {
          Effects.take(pl);
        } else {
          Effects.deny(pl);
          pl.sendMessage(Trans.$(Prefix.grave, "grave.no-room"));
        }
        refresh(pl, grave, items);
      })
      .build();
  }

  private ItemProvider slotIcon(Grave grave, int slot, boolean editable) {
    ItemStack stack = grave.items.get(slot);
    if (stack == null) {
      return ItemBuilder.EMPTY;
    }
    ItemBuilder icon = new ItemBuilder(stack.clone());
    return editable ? icon.addLoreLines(Trans.$("grave.menu.take")) : icon;
  }

  private ItemProvider infoIcon(Grave grave, boolean editable) {
    List<Component> lore = new ArrayList<>();
    lore.add(grave.expiryText());
    if (!editable) {
      lore.add(Trans.$("grave.menu.view-only"));
    } else if (grave.xp > 0) {
      lore.add(Trans.$("grave.menu.take-xp"));
    }
    return Stardrift.menuManager.icon(
      Material.EXPERIENCE_BOTTLE,
      Trans.$("grave.menu.xp", Placeholder.unparsed("xp", String.valueOf(grave.xp))),
      lore);
  }

  private Item takeAllButton(Player pl, Grave grave, List<Item> items) {
    ItemBuilder icon = Stardrift.menuManager.icon(
      Material.CHEST,
      Trans.$("grave.menu.take-all"),
      List.of(Trans.$("grave.menu.take-all-description")));
    return Stardrift.menuManager.button(icon, click -> {
      if (!stillThere(pl, grave) || !Stardrift.graveManager.canTake(pl, grave)) {
        return;
      }
      takeAllAndTell(pl, grave);
      refresh(pl, grave, items);
    });
  }

  private Item destroyButton(Player pl, Grave grave) {
    ItemBuilder icon = Stardrift.menuManager.icon(
      Material.BARRIER,
      Trans.$("grave.menu.destroy"),
      List.of(Trans.$("grave.menu.destroy-description")));
    return Stardrift.menuManager.button(icon, click -> {
      if (!stillThere(pl, grave) || !Stardrift.graveManager.canTake(pl, grave)) {
        return;
      }
      Stardrift.graveManager.destroy(grave);
      Stardrift.menuManager.close(pl);
      Effects.delete(pl);
      pl.sendMessage(Trans.$(Prefix.grave, "grave.destroyed"));
    });
  }

  // Redraws the contents, or closes the menu when the grave has been emptied.
  private void refresh(Player pl, Grave grave, List<Item> items) {
    if (!Stardrift.graveManager.exists(grave)) {
      Stardrift.menuManager.close(pl);
      return;
    }
    items.forEach(Item::notifyWindows);
  }

  // A menu can be stale when clicked, so this is checked before every action.
  private boolean stillThere(Player pl, Grave grave) {
    boolean there = Stardrift.graveManager.exists(grave);
    if (!there) {
      Stardrift.menuManager.close(pl);
      Effects.deny(pl);
      pl.sendMessage(Trans.$(Prefix.grave, "grave.gone"));
    }
    return there;
  }

  // Nine inventory slots in a row, starting at the given one.
  private String slotRow(int first) {
    char[] keys = new char[9];
    for (int i = 0; i < 9; i++) {
      keys[i] = slotKeys.charAt(first + i);
    }
    return row(keys);
  }

  private String row(char... keys) {
    StringBuilder row = new StringBuilder();
    for (char key : keys) {
      if (!row.isEmpty()) {
        row.append(' ');
      }
      row.append(key);
    }
    return row.toString();
  }
}
