package de.raindancer.modules.endcycle.service;

import de.raindancer.core.platform.log.LogChannel;
import de.raindancer.modules.endcycle.EndCycleSettings;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.boss.DragonBattle;
import org.bukkit.entity.EnderCrystal;
import org.bukkit.entity.EnderDragon;

import java.util.ArrayList;
import java.util.List;

/**
 * Brings the dragon back.
 *
 * <p>A dead dragon comes back the way players would bring it: four crystals on the exit portal and the
 * respawn sequence, with its beams and rebuilt pillars. Like the whole fight it only runs while somebody is
 * near the island, so it starts when the first player arrives. A dragon nobody killed is taken away and the
 * pillar crystals put back; the game makes a fresh dragon within a minute of somebody being there.
 */
public final class DragonReviver implements IEndCycleService {

    private static final List<BlockFace> SIDES = List.of(BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH,
            BlockFace.WEST);

    public enum Outcome { RESPAWNING, FRESH_DRAGON, NO_FIGHT }

    private final LogChannel log;
    private volatile EndCycleSettings settings;

    public DragonReviver(LogChannel log, EndCycleSettings settings) {
        this.log = log;
        this.settings = settings;
    }

    @Override
    public void settings(EndCycleSettings value) {
        settings = value;
    }

    /** On the global thread, after the island is back. */
    public Outcome revive(World end) {
        DragonBattle battle = end.getEnderDragonBattle();
        if (battle == null) {
            log.warn("'{}' has no dragon fight; nothing to respawn.", end.getName());
            return Outcome.NO_FIGHT;
        }
        clearPortalTop(end);
        EnderDragon alive = battle.getEnderDragon();
        if (alive != null && !alive.isDead()) {
            alive.remove();
            return fresh(battle);
        }
        battle.generateEndPortal(false);
        Location portal = battle.getEndPortalLocation();
        if (portal == null || battle.getRespawnPhase() != DragonBattle.RespawnPhase.NONE) {
            return fresh(battle);
        }
        List<EnderCrystal> crystals = new ArrayList<>();
        for (BlockFace side : SIDES) {
            Location at = portal.clone().add(side.getModX() * 3 + 0.5, 1, side.getModZ() * 3 + 0.5);
            crystals.add(end.spawn(at, EnderCrystal.class, crystal -> crystal.setShowingBottom(true)));
        }
        if (battle.initiateRespawn(crystals)) {
            log.info("The dragon's respawn is set up; it starts when somebody is near the island.");
            return Outcome.RESPAWNING;
        }
        // Refused: the dragon was never killed on this server, or is alive in a chunk nobody has loaded.
        crystals.forEach(EnderCrystal::remove);
        return fresh(battle);
    }

    private Outcome fresh(DragonBattle battle) {
        battle.resetCrystals();
        log.info("The pillar crystals are back; a dragon appears when somebody is near the island.");
        return Outcome.FRESH_DRAGON;
    }

    /** Last month's egg, if nobody took it, goes with the island. */
    private void clearPortalTop(World end) {
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                for (int y = end.getMinHeight(); y < end.getMaxHeight(); y++) {
                    Block block = end.getBlockAt(x, y, z);
                    if (block.getType() == Material.DRAGON_EGG) {
                        block.setType(Material.AIR, false);
                    }
                }
            }
        }
    }
}
