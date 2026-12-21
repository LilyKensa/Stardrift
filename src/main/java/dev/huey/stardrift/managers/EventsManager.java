package dev.huey.stardrift.managers;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.listeners.PlayerListener;
import org.bukkit.event.Listener;

public class EventsManager {

  public EventsManager() {
    register(new PlayerListener());
  }

  public void register(Listener listener) {
    Stardrift.inst.getServer().getPluginManager().registerEvents(listener, Stardrift.inst);
  }
}
