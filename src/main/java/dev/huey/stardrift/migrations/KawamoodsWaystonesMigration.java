package dev.huey.stardrift.migrations;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.bases.Migration;
import dev.huey.stardrift.managers.WaystoneManager.Visibility;
import dev.huey.stardrift.managers.WaystoneManager.Waystone;
import dev.huey.stardrift.managers.WaystoneThemeManager.Theme;
import dev.huey.stardrift.utils.Commands;
import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Container;
import org.bukkit.util.BoundingBox;

/**
 * Brings over the waystones of Kawamood's Waystones, a data pack that keeps them in the command storage
 * {@code pk:waystones}. Each becomes a Stardrift waystone of the same variant, in Ungrouped. Its two
 * blocks are replaced, its display entities removed, and the storage is cleared when all went well.
 */
public class KawamoodsWaystonesMigration extends Migration {

  public static final String storageName = "pk";
  public static final String displayTag = "pk.waystones.waystone";
  public static final String defaultName = "Waystone";
  public static final String clearCommand = "data remove storage pk:waystones database.waystones";

  public KawamoodsWaystonesMigration() {
    super("kawamoods-waystones");
  }

  @Override
  public void preview(Consumer<Integer> onCount, Consumer<Failure> onFail) {
    read(entries -> onCount.accept(entries.size()), onFail);
  }

  @Override
  public void migrate(Consumer<Result> onDone, Consumer<Failure> onFail) {
    read(entries -> begin(entries, onDone), onFail);
  }

  // Loads the chunks the waystones are in, then places them.
  private void begin(List<KawamoodsStorage.Entry> entries, Consumer<Result> onDone) {
    List<Placed> placed = new ArrayList<>();
    List<CompletableFuture<?>> loads = new ArrayList<>();
    Set<String> tickets = new HashSet<>();
    int skipped = 0;
    for (KawamoodsStorage.Entry entry : entries) {
      World world = worldOf(entry.dimension());
      // The waystone is two blocks tall, from the saved position up.
      if (world == null || entry.y() < world.getMinHeight() || entry.y() + 1 >= world.getMaxHeight()) {
        skipped++;
        continue;
      }
      placed.add(new Placed(entry, world));
      int chunkX = entry.x() >> 4;
      int chunkZ = entry.z() >> 4;
      if (tickets.add(world.getUID() + "," + chunkX + "," + chunkZ)) {
        // The ticket keeps the chunk loaded until every one is ready.
        world.addPluginChunkTicket(chunkX, chunkZ, Stardrift.inst);
        loads.add(world.getChunkAtAsync(chunkX, chunkZ));
      }
    }

    int notPlaced = skipped;
    CompletableFuture.allOf(loads.toArray(new CompletableFuture<?>[0])).whenCompleteAsync(
      (result, error) -> onDone.accept(place(placed, notPlaced)),
      Stardrift.inst.getServer().getScheduler().getMainThreadExecutor(Stardrift.inst));
  }

  private record Placed(KawamoodsStorage.Entry entry, World world) {}

  // Runs on the main thread, once the chunks are loaded.
  private Result place(List<Placed> placed, int skipped) {
    int migrated = 0;
    int alreadyDone = 0;
    for (Placed one : placed) {
      KawamoodsStorage.Entry entry = one.entry();
      Block base = one.world().getBlockAt(entry.x(), entry.y(), entry.z());
      removeDisplays(base);
      clearContents(base);
      // Running it again after a partial migration must not touch what was already brought over.
      if (Stardrift.waystoneManager.at(base) != null) {
        alreadyDone++;
        continue;
      }
      Stardrift.waystoneManager.register(waystoneOf(entry, one.world()));
      migrated++;
    }
    for (Placed one : placed) {
      KawamoodsStorage.Entry entry = one.entry();
      one.world().removePluginChunkTicket(entry.x() >> 4, entry.z() >> 4, Stardrift.inst);
    }
    // Anything that could not be brought over stays in the storage, to be fixed and tried again.
    if (skipped == 0) {
      Commands.runQuietly(clearCommand);
    }
    return new Result(migrated, alreadyDone, skipped);
  }

  private Waystone waystoneOf(KawamoodsStorage.Entry entry, World world) {
    Waystone waystone = new Waystone();
    waystone.world = world.getUID();
    waystone.x = entry.x();
    waystone.y = entry.y();
    waystone.z = entry.z();
    waystone.theme = themeOf(entry.variant());
    waystone.owner = entry.owner();
    // The pack names every unnamed waystone "Waystone", which is our default name.
    String name = entry.name();
    waystone.name = name == null || name.isBlank() || name.equals(defaultName) ? null : name;
    waystone.visibility = visibilityOf(entry.visibility());
    waystone.protect = entry.protect();
    waystone.discovered.addAll(entry.discovered());
    waystone.group = null;
    return waystone;
  }

  // The pack's variants are named like our themes. An unknown one gets the first theme.
  private Theme themeOf(String variant) {
    Theme theme = Stardrift.waystoneThemeManager.byId(variant);
    return theme != null ? theme : Stardrift.waystoneThemeManager.all().iterator().next();
  }

  private Visibility visibilityOf(String visibility) {
    return switch (visibility == null ? "" : visibility) {
      case "private" -> Visibility.privately;
      case "discover", "discoverable" -> Visibility.discoverable;
      default -> Visibility.publicly;
    };
  }

  // The pack's top block is a barrel holding a marker item. Replacing a container drops what is in it,
  // as if it were broken, so it is emptied first.
  private void clearContents(Block base) {
    for (Block block : List.of(base, base.getRelative(BlockFace.UP))) {
      if (block.getState() instanceof Container container) {
        container.getInventory().clear();
      }
    }
  }

  // The pack shows each waystone with display entities around it, all with one scoreboard tag.
  private void removeDisplays(Block base) {
    BoundingBox area = BoundingBox.of(base.getLocation().subtract(1, 1, 1), base.getLocation().add(2, 4, 2));
    base.getWorld().getNearbyEntities(area, entity -> entity.getScoreboardTags().contains(displayTag))
      .forEach(entity -> entity.remove());
  }

  private World worldOf(String dimension) {
    for (World world : Bukkit.getWorlds()) {
      if (world.getKey().asString().equals(dimension)) {
        return world;
      }
    }
    return null;
  }

  private void read(Consumer<List<KawamoodsStorage.Entry>> onRead, Consumer<Failure> onFail) {
    if (!Bukkit.getPluginManager().isPluginEnabled("NBTAPI")) {
      onFail.accept(new Failure("migrate.error.no-nbt-api"));
      return;
    }
    // The storage is only written to disk when the world saves, and saving takes a moment: read it
    // only once the save is done.
    Commands.runQuietly("save-all flush", saved -> {
      if (!saved) {
        onFail.accept(new Failure("migrate.error.save"));
        return;
      }
      try {
        onRead.accept(KawamoodsStorage.read(findStorage()));
      } catch (Failure failure) {
        onFail.accept(failure);
      }
    });
  }

  /**
   * The storage of the data pack's namespace, world/data/pk/command_storage.dat. The overworld's own
   * folder is world/dimensions/overworld, so the world folder is two folders up.
   */
  private File findStorage() throws Failure {
    File overworld = Bukkit.getWorlds().getFirst().getWorldFolder();
    File worldFolder = overworld.getParentFile().getParentFile().getParentFile();
    File file = new File(worldFolder, "data/" + storageName + "/command_storage.dat");
    if (!file.isFile()) {
      throw new Failure("migrate.error.no-file", Placeholder.unparsed("path", file.getPath()));
    }
    return file;
  }
}
