package de.raindancer.modules.endcycle.service;

import de.raindancer.core.platform.log.LogChannel;
import de.raindancer.core.platform.util.Scheduling;
import de.raindancer.core.world.manage.WorldRegenerator;
import de.raindancer.core.world.manage.WorldSeed;
import de.raindancer.modules.endcycle.EndCycleSettings;
import de.raindancer.modules.endcycle.model.IslandArea;
import org.bukkit.Chunk;
import org.bukkit.ChunkSnapshot;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.plugin.Plugin;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Puts the End's main island back the way the world's seed made it.
 *
 * <h2>How</h2>
 * The End is one of the server's own dimensions, which Core's regenerator refuses to throw away, and Paper has
 * no way to generate a chunk over again. So a second End is made with the same seed, beside it, and every block
 * in the circle that differs is copied across, chunk by chunk, then that second End is deleted. Comparing
 * happens off the world's thread; only the differing blocks are set on it, a few chunks at a time.
 *
 * <h2>What is kept</h2>
 * The frames of the twenty end gateways (see {@link IslandArea#keeps}), and tamed or named animals. Everything
 * else in the circle goes: builds, dropped items, armour stands, crystals.
 *
 * <p>Folia cannot create a world at runtime; there the island is left as it is and the caller told so.
 */
public final class IslandRebuilder implements IEndCycleService {

    public static final String TEMPLATE = "endcycle_template";
    private static final int IN_FLIGHT = 6;

    private record Change(int x, int y, int z, BlockData data) {
    }

    private final Plugin plugin;
    private final WorldRegenerator worlds;
    private final LogChannel log;
    private volatile EndCycleSettings settings;

    public IslandRebuilder(Plugin plugin, WorldRegenerator worlds, LogChannel log, EndCycleSettings settings) {
        this.plugin = plugin;
        this.worlds = worlds;
        this.log = log;
        this.settings = settings;
    }

    @Override
    public void settings(EndCycleSettings value) {
        settings = value;
    }

    /** Runs on the global thread; {@code done} is told there whether the island was rebuilt. */
    public void rebuild(World end, Consumer<Boolean> done) {
        if (Scheduling.isFolia()) {
            log.warn("Folia cannot create the template world, so the End's island was left as it is.");
            done.accept(false);
            return;
        }
        World leftover = plugin.getServer().getWorld(TEMPLATE);
        if (leftover != null) {
            worlds.delete(leftover, deleted -> Scheduling.global(plugin, () -> {
                if (!deleted) {
                    log.error("A template End is left over from an earlier run and could not be deleted.");
                    done.accept(false);
                    return;
                }
                start(end, done);
            }));
            return;
        }
        start(end, done);
    }

    private void start(World end, Consumer<Boolean> done) {
        if (!worlds.create(TEMPLATE, World.Environment.THE_END, WorldSeed.fixed(end.getSeed()))) {
            log.error("The template End could not be made, so the island was left as it is.");
            done.accept(false);
            return;
        }
        World template = plugin.getServer().getWorld(TEMPLATE);
        if (template == null) {
            done.accept(false);
            return;
        }
        template.setAutoSave(false);
        IslandArea area = new IslandArea(settings.radius());
        Deque<IslandArea.ChunkKey> todo = new ArrayDeque<>(area.chunks());
        int total = todo.size();
        AtomicInteger inFlight = new AtomicInteger();
        AtomicInteger changed = new AtomicInteger();
        AtomicBoolean failed = new AtomicBoolean();
        long started = System.currentTimeMillis();
        log.info("Rebuilding the End's island: {} chunks within {} blocks.", total, area.radius());

        Scheduling.globalTimer(plugin, 1L, 1L, task -> {
            while (inFlight.get() < IN_FLIGHT && !todo.isEmpty()) {
                inFlight.incrementAndGet();
                copy(template, end, area, todo.poll(), changed, failed, inFlight::decrementAndGet);
            }
            if (!todo.isEmpty() || inFlight.get() > 0) {
                return;
            }
            task.cancel();
            log.info("The End's island is rebuilt: {} blocks changed in {} s{}.", changed.get(),
                    (System.currentTimeMillis() - started) / 1000, failed.get() ? ", some chunks failed" : "");
            clearEntities(end, area);
            worlds.delete(template, deleted -> {
                if (!deleted) {
                    log.warn("The template End '{}' could not be deleted; it is deleted on the next run.", TEMPLATE);
                }
            });
            done.accept(!failed.get());
        });
    }

    private void copy(World template, World end, IslandArea area, IslandArea.ChunkKey key, AtomicInteger changed,
                      AtomicBoolean failed, Runnable finished) {
        template.getChunkAtAsync(key.x(), key.z())
                .thenCombine(end.getChunkAtAsync(key.x(), key.z()), (from, to) -> new ChunkSnapshot[]{
                        from.getChunkSnapshot(false, false, false), to.getChunkSnapshot(false, false, false)})
                .thenAccept(snapshots -> Scheduling.async(plugin, () -> {
                    List<Change> changes;
                    try {
                        changes = diff(area, key, snapshots[0], snapshots[1], end.getMinHeight(), end.getMaxHeight());
                    } catch (RuntimeException failure) {
                        // Uncaught here, the chunk would count as in flight for ever and the reset never finish.
                        fail(key, failure, failed, finished);
                        return;
                    }
                    Scheduling.global(plugin, () -> end.getChunkAtAsync(key.x(), key.z()).thenAccept(chunk -> {
                        apply(end, changes);
                        changed.addAndGet(changes.size());
                        finished.run();
                    }).exceptionally(failure -> fail(key, failure, failed, finished)));
                }))
                .exceptionally(failure -> fail(key, failure, failed, finished));
    }

    private Void fail(IslandArea.ChunkKey key, Throwable failure, AtomicBoolean failed, Runnable finished) {
        log.error(failure, "Chunk {} {} of the End could not be rebuilt.", key.x(), key.z());
        failed.set(true);
        finished.run();
        return null;
    }

    private static List<Change> diff(IslandArea area, IslandArea.ChunkKey key, ChunkSnapshot template,
                                     ChunkSnapshot end, int minY, int maxY) {
        List<Change> changes = new ArrayList<>();
        for (int localX = 0; localX < 16; localX++) {
            int x = (key.x() << 4) + localX;
            for (int localZ = 0; localZ < 16; localZ++) {
                int z = (key.z() << 4) + localZ;
                if (!area.covers(x, z)) {
                    continue;
                }
                for (int y = minY; y < maxY; y++) {
                    if (area.keeps(x, y, z)) {
                        continue;
                    }
                    BlockData wanted = template.getBlockData(localX, y, localZ);
                    if (!wanted.equals(end.getBlockData(localX, y, localZ))) {
                        changes.add(new Change(x, y, z, wanted));
                    }
                }
            }
        }
        return changes;
    }

    private static void apply(World end, List<Change> changes) {
        for (Change change : changes) {
            end.getBlockAt(change.x(), change.y(), change.z()).setBlockData(change.data(), false);
        }
    }

    private void clearEntities(World end, IslandArea area) {
        int removed = 0;
        for (IslandArea.ChunkKey key : area.chunks()) {
            if (!end.isChunkLoaded(key.x(), key.z())) {
                continue;
            }
            Chunk chunk = end.getChunkAt(key.x(), key.z());
            for (Entity entity : chunk.getEntities()) {
                if (area.covers(entity.getLocation().getBlockX(), entity.getLocation().getBlockZ()) && goes(entity)) {
                    entity.remove();
                    removed++;
                }
            }
        }
        if (removed > 0) {
            log.info("Removed {} entities from the End's island.", removed);
        }
    }

    private static boolean goes(Entity entity) {
        if (entity instanceof Player) {
            return false;
        }
        if (entity instanceof Tameable tameable && tameable.isTamed()) {
            return false;
        }
        return !(entity instanceof LivingEntity && entity.customName() != null);
    }
}
