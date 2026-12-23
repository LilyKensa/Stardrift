package dev.huey.stardrift.managers;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.listeners.GraveListener;
import dev.huey.stardrift.listeners.PlayerListener;
import dev.huey.stardrift.listeners.RecoveryScrollListener;
import dev.huey.stardrift.listeners.RewindScrollListener;
import dev.huey.stardrift.listeners.RiftPaperListener;
import dev.huey.stardrift.listeners.SpawnScrollListener;
import dev.huey.stardrift.listeners.WarpScrollListener;
import dev.huey.stardrift.listeners.WaystoneListener;
import org.bukkit.event.Listener;

public class EventsManager {

  public EventsManager() {
    register(new PlayerListener());
    register(new WaystoneListener());
    register(new WarpScrollListener());
    register(new RiftPaperListener());
    register(new GraveListener());
    register(new RecoveryScrollListener());
    register(new RewindScrollListener());
    register(new SpawnScrollListener());
  }

  public void register(Listener listener) {
    Stardrift.inst.getServer().getPluginManager().registerEvents(listener, Stardrift.inst);
  }
}
