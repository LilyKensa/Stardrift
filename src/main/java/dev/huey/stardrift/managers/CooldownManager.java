package dev.huey.stardrift.managers;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class CooldownManager {

  public final Map<String, Long> expiries = new HashMap<>();

  public void start(UUID id, String key, int seconds) {
    expiries.put(id + ":" + key, System.currentTimeMillis() + seconds * 1000L);
  }

  /** Rounded up, so 0 means the cooldown is over. */
  public long remainingSeconds(UUID id, String key) {
    long millis = expiries.getOrDefault(id + ":" + key, 0L) - System.currentTimeMillis();
    return millis <= 0 ? 0 : (millis + 999) / 1000;
  }
}
