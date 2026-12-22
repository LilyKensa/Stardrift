package dev.huey.stardrift.listeners;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.bases.ScrollListener;
import dev.huey.stardrift.bases.ScrollManager;
import dev.huey.stardrift.utils.Effects;
import org.bukkit.entity.Player;

public class WarpScrollListener extends ScrollListener {

  @Override
  public ScrollManager manager() {
    return Stardrift.warpScrollManager;
  }

  @Override
  public void activate(Player pl) {
    Effects.scrollOpen(pl);
    Stardrift.waystoneMenuManager.openScroll(pl);
  }
}
