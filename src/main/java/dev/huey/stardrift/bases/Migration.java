package dev.huey.stardrift.bases;

import dev.huey.stardrift.utils.Trans;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

/**
 * Brings data over from another plugin or data pack. A subclass gives its {@code id}, which is the
 * argument of {@code /stardrift migrate <id>} and names its {@code migrate.target.<id>} lang key, then
 * implements {@link #preview} and {@link #migrate}. Register it in {@code MigrationManager}.
 */
public abstract class Migration {

  /** What a migration did, shown to the admin. */
  public record Result(int migrated, int alreadyDone, int skipped) {}

  /** Why a migration cannot go on. The key is a lang key, shown with the prefix. */
  public static class Failure extends Exception {

    public final String key;
    public final TagResolver[] resolvers;

    public Failure(String key, TagResolver... resolvers) {
      super(key);
      this.key = key;
      this.resolvers = resolvers;
    }
  }

  public final String id;

  protected Migration(String id) {
    this.id = id;
  }

  public Component name() {
    return Trans.$("migrate.target." + id);
  }

  /**
   * Reads the source without changing anything, and tells how many entries would be migrated. Reading
   * may take a while (data may need saving first), so the outcome goes to one of the two callbacks,
   * on the main thread.
   */
  public abstract void preview(Consumer<Integer> onCount, Consumer<Failure> onFail);

  /** Does the migration. Like {@link #preview}, it finishes later, on the main thread. */
  public abstract void migrate(Consumer<Result> onDone, Consumer<Failure> onFail);
}
