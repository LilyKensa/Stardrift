package dev.huey.stardrift.listeners;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.bases.ScrollListener;
import dev.huey.stardrift.bases.ScrollManager;
import org.bukkit.entity.Player;

public class RewindScrollListener extends ScrollListener {

  @Override
  public ScrollManager manager() {
    return Stardrift.rewindScrollManager;
  }

  @Override
  public void activate(Player pl) {
    Stardrift.rewindScrollManager.use(pl);
  }
}
