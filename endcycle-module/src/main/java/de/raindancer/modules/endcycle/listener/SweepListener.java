package de.raindancer.modules.endcycle.listener;

import de.raindancer.modules.endcycle.rules.EggRule;
import de.raindancer.modules.endcycle.service.EggSweeper;
import de.raindancer.modules.endcycle.service.EndCycleService;
import de.raindancer.modules.endcycle.util.EggMarks;
import org.bukkit.entity.Entity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.EntitiesLoadEvent;

/**
 * Old eggs where nobody looked at reset time: a chunk the first time it loads in a new month, its entities, and
 * a player who was offline. A brand-new chunk has no old egg and is only marked.
 */
public final class SweepListener implements IEndCycleListener {

    private final EndCycleService service;
    private final EggRule rule;
    private final EggSweeper sweeper;

    public SweepListener(EndCycleService service, EggRule rule, EggSweeper sweeper) {
        this.service = service;
        this.rule = rule;
        this.sweeper = sweeper;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunk(ChunkLoadEvent event) {
        if (!rule.chunkNeedsSweep(EggMarks.swept(event.getChunk()), service.cycle())) {
            return;
        }
        if (event.isNewChunk()) {
            EggMarks.swept(event.getChunk(), service.cycle());
            return;
        }
        sweeper.sweep(event.getChunk());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onEntities(EntitiesLoadEvent event) {
        if (service.cycle() == 0) {
            return;
        }
        for (Entity entity : event.getEntities()) {
            sweeper.sweep(entity);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        if (service.cycle() > 0) {
            sweeper.sweep(event.getPlayer());
        }
    }
}
