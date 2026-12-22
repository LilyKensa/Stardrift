package dev.huey.stardrift.managers;

import dev.huey.stardrift.Stardrift;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

public class TranslationsManager {

  /** The names double as keys under {@code prefix:}. */
  public enum Prefix { system, tpa, waystone, grave, scroll }

  public static final String langDir = "lang";

  public final MiniMessage miniMessage = MiniMessage.miniMessage();

  public FileConfiguration translations;

  public TranslationsManager() {
    reload();
  }

  public void reload() {
    saveBundled(ConfigManager.defaultLocale);

    String locale = Stardrift.configManager.getLocale();
    File file = langFile(locale);
    if (!file.exists() && !saveBundled(locale)) {
      Stardrift.inst.getLogger().warning(
        "Language file '" + locale + "' not found, falling back to " + ConfigManager.defaultLocale);
      file = langFile(ConfigManager.defaultLocale);
    }
    translations = YamlConfiguration.loadConfiguration(file);
    // Keys added by plugin updates are missing from already saved files.
    translations.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(
      Stardrift.inst.getResource(langDir + "/" + ConfigManager.defaultLocale + ".yml"),
      StandardCharsets.UTF_8)));
  }

  public boolean has(String key) {
    return translations.isString(key);
  }

  public String raw(String key) {
    // getString(key, key) would skip the bundled defaults.
    String value = translations.getString(key);
    return value != null ? value : key;
  }

  public Component get(String key, TagResolver... resolvers) {
    Component message = has(key) ? miniMessage.deserialize(raw(key), resolvers) : Component.text(key);
    return message
      .colorIfAbsent(NamedTextColor.GRAY)
      .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
  }

  /** A whole chat message, labelled with the feature it comes from. */
  public Component get(Prefix prefix, String key, TagResolver... resolvers) {
    return Component.textOfChildren(get("prefix." + prefix.name()), get(key, resolvers));
  }

  private File langFile(String locale) {
    return new File(Stardrift.inst.getDataFolder(), langDir + "/" + locale + ".yml");
  }

  // Returns false when the locale is not bundled in the jar.
  private boolean saveBundled(String locale) {
    String path = langDir + "/" + locale + ".yml";
    if (langFile(locale).exists()) {
      return true;
    }
    if (Stardrift.inst.getResource(path) == null) {
      return false;
    }
    Stardrift.inst.saveResource(path, false);
    return true;
  }
}
