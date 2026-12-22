package dev.huey.stardrift.managers;

import dev.huey.stardrift.Stardrift;
import dev.huey.stardrift.managers.TranslationsManager.Prefix;
import dev.huey.stardrift.utils.Effects;
import dev.huey.stardrift.utils.Players;
import dev.huey.stardrift.utils.Trans;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

public class TpaManager {

  /** The names double as config and translation keys. */
  public enum Type { tpa, tpahere }

  /** Ordered pair, so there is one request from A to B whatever its type. */
  public record Key(UUID sender, UUID target) {}

  // Not a record: buttons rely on identity to tell an old request from a new one.
  public static class Request {

    public Type type;
    public Player sender;
    public Player target;
    public BukkitTask expiry;
    public boolean broadcast;

    public Key key() {
      return new Key(sender.getUniqueId(), target.getUniqueId());
    }

    public Player traveller() {
      return type == Type.tpa ? sender : target;
    }

    public Player destination() {
      return type == Type.tpa ? target : sender;
    }

    public TagResolver route(Player viewer) {
      return Placeholder.component("route", Trans.$("tpa.route",
        Players.placeholder("from", traveller(), viewer),
        Players.placeholder("to", destination(), viewer)));
    }
  }

  public final Map<Key, Request> requests = new HashMap<>();

  public void send(Type type, Player sender, Player target) {
    if (sender.equals(target)) {
      sender.sendMessage(Trans.$(Prefix.tpa, "tpa.self"));
      return;
    }

    if (requests.containsKey(new Key(sender.getUniqueId(), target.getUniqueId()))) {
      sender.sendMessage(Trans.$(Prefix.tpa, "tpa.already-pending",
        Players.placeholder("player", target, sender)));
      return;
    }

    if (onCooldown(type, sender)) {
      return;
    }

    Request request = open(type, sender, target);
    startCooldown(type, sender);
    sender.sendMessage(Trans.$(Prefix.tpa, "tpa.sent",
      request.route(sender),
      Placeholder.unparsed("seconds", String.valueOf(Stardrift.configManager.getTpaTimeout()))));
  }

  /** Sends to every visible player without a pending request from the sender, on one cooldown. */
  public void sendAll(Type type, Player sender) {
    if (onCooldown(type, sender)) {
      return;
    }

    List<? extends Player> targets = Bukkit.getOnlinePlayers().stream()
      .filter(other -> !other.equals(sender) && sender.canSee(other))
      .filter(other -> !requests.containsKey(new Key(sender.getUniqueId(), other.getUniqueId())))
      .toList();
    if (targets.isEmpty()) {
      sender.sendMessage(Trans.$(Prefix.tpa, "tpa.nobody"));
      return;
    }

    for (Player target : targets) {
      open(type, sender, target).broadcast = true;
    }
    startCooldown(type, sender);
    sender.sendMessage(Trans.$(Prefix.tpa, "tpa.sent-all",
      Placeholder.unparsed("count", String.valueOf(targets.size())),
      Placeholder.unparsed("seconds", String.valueOf(Stardrift.configManager.getTpaTimeout()))));
  }

  /** Withdraws the sender's unanswered request. */
  public void cancel(Player sender, Player target) {
    Request request = requests.get(new Key(sender.getUniqueId(), target.getUniqueId()));
    if (request == null) {
      sender.sendMessage(Trans.$(Prefix.tpa, "tpa.no-outgoing",
        Players.placeholder("player", target, sender)));
      return;
    }
    close(request);
    tellBoth(request, "tpa.withdrawn");
  }

  public void answer(Player target, Player sender, boolean accepted) {
    Request request = requests.get(new Key(sender.getUniqueId(), target.getUniqueId()));
    if (request == null) {
      target.sendMessage(Trans.$(Prefix.tpa, "tpa.no-request",
        Players.placeholder("player", sender, target)));
      return;
    }
    answer(request, accepted);
  }

  public void answer(Request request, boolean accepted) {
    if (requests.get(request.key()) != request) {
      request.target.sendMessage(Trans.$(Prefix.tpa, "tpa.no-longer-valid"));
      return;
    }
    close(request);

    announce(request, accepted ? "tpa.accepted" : "tpa.denied");
    if (!accepted) {
      return;
    }

    Player destination = request.destination();
    Stardrift.teleportManager.start(
      request.traveller(),
      Prefix.tpa,
      () -> locate(destination),
      Stardrift.configManager.getTpaWarmup(request.type),
      result -> {
        if (result != TeleportManager.Result.success) {
          tell(request, destination, "tpa.cancelled");
        }
      });
  }

  public List<Player> requesters(Player target) {
    List<Player> senders = new ArrayList<>();
    for (Request request : requests.values()) {
      if (request.target.equals(target)) {
        senders.add(request.sender);
      }
    }
    return senders;
  }

  public List<Player> requested(Player sender) {
    List<Player> targets = new ArrayList<>();
    for (Request request : requests.values()) {
      if (request.sender.equals(sender)) {
        targets.add(request.target);
      }
    }
    return targets;
  }

  public void removeAll(Player pl) {
    for (Request request : List.copyOf(requests.values())) {
      if (!request.sender.equals(pl) && !request.target.equals(pl)) {
        continue;
      }
      close(request);
      Player other = request.sender.equals(pl) ? request.target : request.sender;
      tell(request, other, "tpa.left");
    }
  }

  private boolean onCooldown(Type type, Player sender) {
    long cooldown = Stardrift.cooldownManager.remainingSeconds(sender.getUniqueId(), type.name());
    if (cooldown > 0) {
      sender.sendMessage(Trans.$(Prefix.tpa, "tpa.cooldown",
        Placeholder.unparsed("seconds", String.valueOf(cooldown))));
    }
    return cooldown > 0;
  }

  private void startCooldown(Type type, Player sender) {
    Stardrift.cooldownManager.start(
      sender.getUniqueId(), type.name(), Stardrift.configManager.getTpaCooldown(type));
  }

  // Registers the request and notifies its receiver.
  private Request open(Type type, Player sender, Player target) {
    int timeout = Stardrift.configManager.getTpaTimeout();
    Request request = new Request();
    request.type = type;
    request.sender = sender;
    request.target = target;
    request.expiry = Stardrift.inst.getServer().getScheduler().runTaskLater(
      Stardrift.inst, () -> expire(request), timeout * 20L);
    requests.put(request.key(), request);

    target.sendMessage(Trans.$(Prefix.tpa, "tpa.request",
      Players.placeholder("player", sender, target),
      request.route(target)));
    // A separate message, so the buttons line gets the prefix too.
    target.sendMessage(Trans.$(Prefix.tpa, "tpa.request-buttons",
      button("accept", request, timeout, true),
      button("deny", request, timeout, false)));
    Effects.ding(target);
    return request;
  }

  private Location locate(Player pl) {
    return pl.isOnline() && !pl.isDead() ? pl.getLocation() : null;
  }

  private TagResolver button(String name, Request request, int timeout, boolean accepted) {
    Component button = Trans.$("tpa.button." + name)
      .hoverEvent(Trans.$("tpa.button." + name + "-hover"))
      .clickEvent(ClickEvent.callback(
        audience -> answer(request, accepted),
        options -> options.lifetime(Duration.ofSeconds(timeout))));
    return Placeholder.component(name, button);
  }

  private void expire(Request request) {
    close(request);
    // A request to everyone would otherwise flood its sender with expiry notices.
    if (!request.broadcast) {
      tell(request, request.sender, "tpa.expired");
    }
    tell(request, request.target, "tpa.expired");
  }

  private void tellBoth(Request request, String key) {
    tell(request, request.sender, key);
    tell(request, request.target, key);
  }

  /** Picks the "sent" or "incoming" wording depending on the reader's side of the request. */
  private void tell(Request request, Player viewer, String key) {
    boolean isSender = viewer.equals(request.sender);
    Player other = isSender ? request.target : request.sender;
    viewer.sendMessage(Trans.$(Prefix.tpa, key + (isSender ? ".sent" : ".incoming"),
      Players.placeholder("player", other, viewer),
      request.route(viewer)));
  }

  // Built per player, since name colors depend on who is reading.
  private void announce(Request request, String key) {
    request.sender.sendMessage(Trans.$(Prefix.tpa, key, request.route(request.sender)));
    request.target.sendMessage(Trans.$(Prefix.tpa, key, request.route(request.target)));
  }

  private void close(Request request) {
    requests.remove(request.key());
    request.expiry.cancel();
  }
}
