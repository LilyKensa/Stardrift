package dev.huey.stardrift.managers;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.listeners.PlayerListener;
import dev.huey.stardrift.listeners.WaystoneListener;
import org.bukkit.event.Listener;

public class EventsManager {

  public EventsManager() {
    register(new PlayerListener());
    register(new WaystoneListener());
  }

  public void register(Listener listener) {
    Stardrift.inst.getServer().getPluginManager().registerEvents(listener, Stardrift.inst);
  }
}
