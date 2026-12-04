package de.raindancer.modules.endcycle.listener;

import de.raindancer.modules.endcycle.rules.EggRule;
import de.raindancer.modules.endcycle.service.EggSweeper;
import de.raindancer.modules.endcycle.service.EndCycleService;
import de.raindancer.modules.endcycle.util.EggMarks;
import io.papermc.paper.event.block.DragonEggFormEvent;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.Item;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/**
 * Follows this month's egg wherever it goes, and stops an old one from coming back.
 *
 * <p>An egg item gets this month's stamp the moment it appears in the world as an item, which is the only way
 * one is ever made in survival: pushed by a piston, or dropped by a falling egg. A placed egg is remembered by
 * where it is, since a block carries no stamp; a teleporting or falling egg is followed to where it lands.
 */
public final class EggListener implements IEndCycleListener {

    private final EndCycleService service;
    private final EggRule rule;
    private final EggSweeper sweeper;

    public EggListener(EndCycleService service, EggRule rule, EggSweeper sweeper) {
        this.service = service;
        this.rule = rule;
        this.sweeper = sweeper;
    }

    /** Vanilla lays an egg only the first time a dragon dies on a server; here, once every month. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onEggForm(DragonEggFormEvent event) {
        if (!service.eggMayForm()) {
            return;
        }
        event.setCancelled(false);
        service.eggFormed();
        service.eggArrived(EggMarks.place(event.getBlock()));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onItemSpawn(ItemSpawnEvent event) {
        Item item = event.getEntity();
        ItemStack stack = item.getItemStack();
        if (!EggMarks.isEgg(stack)) {
            return;
        }
        Integer stamp = EggMarks.stamp(stack);
        rule.stampFor(stamp, service.cycle()).ifPresentOrElse(cycle -> {
            EggMarks.stamp(stack, cycle);
            item.setItemStack(stack);
        }, () -> {
            if (rule.itemIsOld(stamp, service.cycle())) {
                event.setCancelled(true);
            }
        });
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (event.getBlockPlaced().getType() != Material.DRAGON_EGG) {
            return;
        }
        if (rule.itemIsOld(EggMarks.stamp(event.getItemInHand()), service.cycle())) {
            event.setCancelled(true);
            event.getPlayer().getInventory().setItem(event.getHand(), null);
            return;
        }
        service.eggArrived(EggMarks.place(event.getBlockPlaced()));
    }

    /** An egg teleports when somebody hits it. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(BlockFromToEvent event) {
        if (event.getBlock().getType() == Material.DRAGON_EGG) {
            service.eggMoved(EggMarks.place(event.getBlock()), EggMarks.place(event.getToBlock()));
        }
    }

    /** An egg starts falling, or a falling one lands. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFall(EntityChangeBlockEvent event) {
        if (!(event.getEntity() instanceof FallingBlock falling)
                || falling.getBlockData().getMaterial() != Material.DRAGON_EGG) {
            return;
        }
        Block block = event.getBlock();
        if (block.getType() == Material.DRAGON_EGG) {
            String place = EggMarks.place(block);
            if (service.blockIsOld(place, sweeper.onPortal(block))) {
                event.setCancelled(true);
                block.setType(Material.AIR, false);
                return;
            }
            service.eggLeft(place);
            EggMarks.stamp(falling, service.cycle());
            return;
        }
        if (rule.itemIsOld(EggMarks.stamp(falling), service.cycle())) {
            event.setCancelled(true);
            falling.remove();
            return;
        }
        service.eggArrived(EggMarks.place(block));
    }

    /** A pushed egg breaks into an item, which gets its stamp as it appears. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPush(BlockPistonExtendEvent event) {
        left(event.getBlocks());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPull(BlockPistonRetractEvent event) {
        left(event.getBlocks());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        left(List.of(event.getBlock()));
    }

    private void left(List<Block> blocks) {
        for (Block block : blocks) {
            if (block.getType() == Material.DRAGON_EGG) {
                service.eggLeft(EggMarks.place(block));
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (sweeper.sweep(event.getItem()) > 0 && !event.getItem().isValid()) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        sweeper.sweep(event.getItemDrop());
    }

    /** Whatever somebody opens: a chest, or another plugin's storage screen with an egg kept from before. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        if (service.cycle() > 0) {
            sweeper.sweep(event.getInventory());
        }
    }
}
