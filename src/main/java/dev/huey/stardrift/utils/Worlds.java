package dev.huey.stardrift.utils;

import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.World;

public final class Worlds {

  private Worlds() {}

  /** The dimension's name, uncolored so it takes the color around it. */
  public static Component name(UUID id) {
    World loaded = Bukkit.getWorld(id);
    Component name;
    if (loaded == null) {
      name = Trans.$("dimension.unknown");
    }
    else {
      name = switch (loaded.getEnvironment()) {
        case NORMAL -> Trans.$("dimension.overworld");
        case NETHER -> Trans.$("dimension.nether");
        case THE_END -> Trans.$("dimension.end");
        default -> Component.text(loaded.getName());
      };
    }
    return name.color(null);
  }
}
