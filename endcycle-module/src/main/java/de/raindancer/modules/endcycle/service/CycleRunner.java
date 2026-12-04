package de.raindancer.modules.endcycle.service;

import de.raindancer.core.platform.log.LogChannel;
import de.raindancer.core.platform.util.Scheduling;
import de.raindancer.modules.endcycle.EndCycleSettings;
import de.raindancer.modules.endcycle.model.CycleSchedule;
import de.raindancer.modules.endcycle.rules.EntryRule;
import de.raindancer.modules.endcycle.util.PermissionNodes;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * One reset, start to end: a new month, everybody off the island, old eggs swept from what is loaded, the island
 * rebuilt, the dragon brought back, the month marked finished. Started on the global thread. A server that went
 * down in the middle finishes it after the restart without counting the month twice.
 */
public final class CycleRunner implements IEndCycleService {

    private static final int CHUNKS_PER_TICK = 40;

    private final Plugin plugin;
    private final EndCycleService service;
    private final EggSweeper sweeper;
    private final IslandRebuilder rebuilder;
    private final DragonReviver reviver;
    private final CycleAnnouncer announcer;
    private final EntryRule entry;
    private final LogChannel log;
    private final AtomicBoolean running = new AtomicBoolean();
    /** On their way out; asked again each second, a teleport not yet landed must not start a second. */
    private final Set<UUID> leaving = ConcurrentHashMap.newKeySet();
    private volatile EndCycleSettings settings;

    public CycleRunner(Plugin plugin, EndCycleService service, EggSweeper sweeper, IslandRebuilder rebuilder,
                       DragonReviver reviver, CycleAnnouncer announcer, EntryRule entry, LogChannel log,
                       EndCycleSettings settings) {
        this.plugin = plugin;
        this.service = service;
        this.sweeper = sweeper;
        this.rebuilder = rebuilder;
        this.reviver = reviver;
        this.announcer = announcer;
        this.entry = entry;
        this.log = log;
        this.settings = settings;
    }

    @Override
    public void settings(EndCycleSettings value) {
        settings = value;
    }

    public boolean running() {
        return running.get();
    }

    /** @return false when one is already running */
    public boolean start() {
        if (!running.compareAndSet(false, true)) {
            return false;
        }
        Scheduling.async(plugin, () -> {
            boolean resuming = service.resetting();
            boolean begun = resuming || service.begin();
            Scheduling.global(plugin, () -> {
                if (!begun) {
                    running.set(false);
                    return;
                }
                log.info(resuming ? "Finishing the End's reset into month {}, which a restart interrupted."
                        : "The End starts over: month {}.", service.cycle());
                announcer.starting();
                run();
            });
        });
        return true;
    }

    private void run() {
        World end = plugin.getServer().getWorld(settings.endWorld());
        if (end == null) {
            log.error("There is no world '{}', so the End was not rebuilt. Old eggs are still swept.",
                    settings.endWorld());
        } else {
            moveOut(end);
        }
        for (Player player : List.copyOf(plugin.getServer().getOnlinePlayers())) {
            Scheduling.entity(plugin, player, () -> sweeper.sweep(player));
        }
        sweepLoaded(() -> {
            if (end == null) {
                done(false, DragonReviver.Outcome.NO_FIGHT);
                return;
            }
            // The fight and the portal's blocks belong to the region around 0,0, which on Folia is not the global one.
            rebuilder.rebuild(end, rebuilt -> Scheduling.region(plugin, new Location(end, 0, 64, 0),
                    () -> done(rebuilt, reviver.revive(end))));
        });
    }

    private void done(boolean rebuilt, DragonReviver.Outcome outcome) {
        Instant now = Instant.now();
        Scheduling.async(plugin, () -> {
            if (!service.finish(now)) {
                log.error("The finished month could not be written; the reset runs again after a restart.");
            }
            Scheduling.global(plugin, () -> {
                running.set(false);
                announcer.finished(rebuilt, outcome);
                log.info("The End has started over. Next time: {}.", CycleSchedule.when(service.nextReset()));
            });
        });
    }

    /** Every chunk loaded right now, a batch per tick, each on its own region's thread. */
    private void sweepLoaded(Runnable then) {
        Deque<Chunk> todo = new ArrayDeque<>();
        for (World world : plugin.getServer().getWorlds()) {
            todo.addAll(List.of(world.getLoadedChunks()));
        }
        Scheduling.globalTimer(plugin, 1L, 1L, task -> {
            for (int i = 0; i < CHUNKS_PER_TICK && !todo.isEmpty(); i++) {
                Chunk chunk = todo.poll();
                Location at = new Location(chunk.getWorld(), chunk.getX() << 4, 0, chunk.getZ() << 4);
                Scheduling.region(plugin, at, () -> {
                    if (chunk.isLoaded()) {
                        sweeper.sweep(chunk);
                    }
                });
            }
            if (todo.isEmpty()) {
                task.cancel();
                then.run();
            }
        });
    }

    /** Everybody on or near the island goes to their bed in the overworld, or its spawn. Asked each second. */
    public void moveOut(World end) {
        if (end == null) {
            return;
        }
        World overworld = plugin.getServer().getWorld(settings.overworldWorld());
        for (Player player : List.copyOf(end.getPlayers())) {
            Location at = player.getLocation();
            if (!entry.mustLeave(service.resetting(), at.getX(), at.getZ(), settings.radius(),
                    player.hasPermission(PermissionNodes.BYPASS)) || !leaving.add(player.getUniqueId())) {
                continue;
            }
            Location bed = player.getRespawnLocation();
            Location target = bed != null && overworld != null && overworld.equals(bed.getWorld()) ? bed
                    : overworld != null ? overworld.getSpawnLocation()
                    : plugin.getServer().getWorlds().getFirst().getSpawnLocation();
            player.teleportAsync(target).whenComplete((moved, failure) -> {
                leaving.remove(player.getUniqueId());
                if (Boolean.TRUE.equals(moved)) {
                    Scheduling.entity(plugin, player, () -> announcer.movedOut(player));
                }
            });
        }
    }
}
