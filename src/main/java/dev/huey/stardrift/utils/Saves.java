package dev.huey.stardrift.utils;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.bukkit.configuration.file.YamlConfiguration;

public final class Saves {

  private Saves() {}

  /**
   * Writes the data to a temporary file and then moves it over the real one, so a crash mid-write
   * leaves the previous file intact instead of a half-written one.
   */
  public static void write(YamlConfiguration data, File file) throws IOException {
    Path target = file.toPath();
    Path temp = target.resolveSibling(file.getName() + ".tmp");
    Files.createDirectories(target.toAbsolutePath().getParent());
    Files.writeString(temp, data.saveToString(), StandardCharsets.UTF_8);
    try {
      Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    } catch (AtomicMoveNotSupportedException e) {
      Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
    }
  }
}
