package dev.huey.stardrift.utils;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.managers.TranslationsManager.Prefix;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;

public final class Trans {

  private Trans() {}

  public static Component $(String key) {
    return Stardrift.translationsManager.get(key);
  }

  public static Component $(String key, TagResolver... resolvers) {
    return Stardrift.translationsManager.get(key, resolvers);
  }

  public static Component $(Prefix prefix, String key, TagResolver... resolvers) {
    return Stardrift.translationsManager.get(prefix, key, resolvers);
  }
}
