package dev.huey.stardrift.migrations;

import de.tr7zw.nbtapi.NBT;
import de.tr7zw.nbtapi.iface.ReadWriteNBT;
import de.tr7zw.nbtapi.iface.ReadableNBT;
import dev.huey.stardrift.bases.Migration.Failure;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

/**
 * Reads the data pack's command storage with NBT-API. Only this class touches NBT-API, so the rest of
 * the plugin loads without it: use it only once the NBTAPI plugin is known to be there.
 */
final class KawamoodsStorage {

  /** One waystone of the data pack, as plain values. Missing values are null, 0 or empty. */
  record Entry(
    UUID owner, String variant, String dimension, int x, int y, int z, boolean protect,
    String visibility, String name, Set<UUID> discovered
  ) {}

  private KawamoodsStorage() {}

  static List<Entry> read(File file) throws Failure {
    ReadWriteNBT root;
    try {
      root = NBT.readFile(file);
    } catch (IOException | RuntimeException e) {
      throw new Failure("migrate.error.read", Placeholder.unparsed("reason", String.valueOf(e.getMessage())));
    }
    // The file of a namespace holds each of its storages under data.contents: here pk:waystones.
    ReadWriteNBT database = root.resolveCompound("data.contents.waystones.database");
    List<Entry> entries = new ArrayList<>();
    if (database == null) {
      return entries;
    }
    for (ReadableNBT waystone : database.getCompoundList("waystones")) {
      entries.add(entry(waystone));
    }
    return entries;
  }

  private static Entry entry(ReadableNBT waystone) {
    ReadableNBT location = waystone.getCompound("location");
    Set<UUID> discovered = new HashSet<>();
    for (ReadableNBT discoverer : waystone.getCompoundList("discovered_by")) {
      UUID id = uuid(discoverer.getIntArray("uuid"));
      if (id != null) {
        discovered.add(id);
      }
    }
    return new Entry(
      uuid(waystone.getIntArray("owner")),
      waystone.getString("variant"),
      location == null ? null : location.getString("dimension"),
      location == null ? 0 : location.getInteger("x"),
      location == null ? 0 : location.getInteger("y"),
      location == null ? 0 : location.getInteger("z"),
      waystone.getByte("protected") != 0,
      waystone.getString("visibility"),
      name(waystone),
      discovered);
  }

  // The name is a text component: usually {text: "..."}, but it could be a plain string.
  private static String name(ReadableNBT waystone) {
    try {
      ReadableNBT component = waystone.getCompound("name");
      if (component != null) {
        return component.getString("text");
      }
    } catch (RuntimeException e) {
      // Not a compound, so try it as a string below.
    }
    try {
      return waystone.getString("name");
    } catch (RuntimeException e) {
      return null;
    }
  }

  /** Minecraft stores a UUID as four ints, most significant first. */
  private static UUID uuid(int[] ints) {
    if (ints == null || ints.length != 4) {
      return null;
    }
    return new UUID(
      ((long) ints[0] << 32) | (ints[1] & 0xFFFFFFFFL),
      ((long) ints[2] << 32) | (ints[3] & 0xFFFFFFFFL));
  }
}
