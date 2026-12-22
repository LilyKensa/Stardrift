package dev.huey.stardrift.listeners;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.bases.ScrollListener;
import dev.huey.stardrift.bases.ScrollManager;
import org.bukkit.entity.Player;

public class SpawnScrollListener extends ScrollListener {

  @Override
  public ScrollManager manager() {
    return Stardrift.spawnScrollManager;
  }

  @Override
  public void activate(Player pl) {
    Stardrift.spawnScrollManager.use(pl);
  }
}
