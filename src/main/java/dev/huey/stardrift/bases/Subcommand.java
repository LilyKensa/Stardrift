package dev.huey.stardrift.bases;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.managers.ConfigManager.Feature;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.List;
import org.bukkit.command.CommandSender;

public abstract class Subcommand {

  @Retention(RetentionPolicy.RUNTIME)
  @Target(ElementType.TYPE)
  public @interface Info {

    String name();

    /** Also registers {@code /<name>} next to {@code /stardrift <name>}. */
    boolean standalone() default false;

    /** The feature this belongs to. The command stops working while the feature is disabled. */
    Feature feature() default Feature.none;
  }

  public final String name;
  public final boolean standalone;
  public final Feature feature;

  public Subcommand() {
    Info info = getClass().getAnnotation(Info.class);
    if (info == null) {
      throw new IllegalStateException(getClass().getName() + " is missing @Subcommand.Info");
    }
    name = info.name();
    standalone = info.standalone();
    feature = info.feature();
  }

  /** Read on every use, so reloading the config switches it without a restart. */
  public boolean isEnabled() {
    return Stardrift.configManager.isEnabled(feature);
  }

  /** Permission checks belong in the body, since usage may differ by role. */
  public abstract void execute(CommandSender sender, String[] args);

  public List<String> tabComplete(CommandSender sender, String[] args) {
    return List.of();
  }

  /** The arguments shown in usage and help, e.g. {@code <player>}. */
  public String arguments() {
    return "";
  }

  /** Whether the help text lists this for the sender. It does not restrict execution. */
  public boolean isListed(CommandSender sender) {
    return true;
  }

  public String syntax(String root) {
    String command = standalone ? "/" + name : "/" + root + " " + name;
    return arguments().isEmpty() ? command : command + " " + arguments();
  }
}
