package de.raindancer.modules.endcycle.service;

import de.raindancer.core.platform.log.LogChannel;
import de.raindancer.modules.endcycle.EndCycleSettings;
import de.raindancer.modules.endcycle.rules.EggRule;
import de.raindancer.modules.endcycle.util.EggMarks;
import org.bukkit.Chunk;
import org.bukkit.ChunkSnapshot;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.Item;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Takes old eggs out of the world: from a player, a chunk (containers, placed eggs, entities) or one entity.
 * Every method runs on the thread that owns what it touches. Each counts what it took for the log.
 */
public final class EggSweeper implements IEndCycleService {

    private static final BlockData EGG = Material.DRAGON_EGG.createBlockData();

    private final EndCycleService service;
    private final EggRule rule;
    private final LogChannel log;
    private volatile EndCycleSettings settings;

    public EggSweeper(EndCycleService service, EggRule rule, LogChannel log, EndCycleSettings settings) {
        this.service = service;
        this.rule = rule;
        this.log = log;
        this.settings = settings;
    }

    @Override
    public void settings(EndCycleSettings value) {
        settings = value;
    }

    private Predicate<Integer> old() {
        int cycle = service.cycle();
        return stamp -> rule.itemIsOld(stamp, cycle);
    }

    /** Inventory, ender chest, the item on the cursor and whatever they have open. */
    public int sweep(Player player) {
        List<ItemStack> taken = new ArrayList<>();
        Predicate<Integer> old = old();
        EggMarks.clean(player.getInventory(), old, taken);
        EggMarks.clean(player.getEnderChest(), old, taken);
        Inventory open = player.getOpenInventory().getTopInventory();
        if (open != player.getInventory()) {
            EggMarks.clean(open, old, taken);
        }
        ItemStack cursor = player.getItemOnCursor();
        int before = taken.size();
        ItemStack cleaned = EggMarks.withoutOld(cursor, old, taken);
        if (taken.size() != before) {
            player.setItemOnCursor(cleaned);
        }
        if (!taken.isEmpty()) {
            log.info("Took {} old dragon egg stack(s) from {}.", taken.size(), player.getName());
        }
        return taken.size();
    }

    /** One inventory somebody opened: a chest, or a plugin's storage screen. */
    public int sweep(Inventory inventory) {
        List<ItemStack> taken = new ArrayList<>();
        EggMarks.clean(inventory, old(), taken);
        return taken.size();
    }

    /** A chunk once per month: containers, placed eggs and the entities in it, then marked as swept. */
    public int sweep(Chunk chunk) {
        if (!rule.chunkNeedsSweep(EggMarks.swept(chunk), service.cycle())) {
            return 0;
        }
        int taken = 0;
        Predicate<Integer> old = old();
        List<ItemStack> stacks = new ArrayList<>();
        for (BlockState state : chunk.getTileEntities(block -> true, false)) {
            if (state instanceof InventoryHolder holder) {
                EggMarks.clean(holder.getInventory(), old, stacks);
            }
        }
        taken += stacks.size();
        if (chunk.contains(EGG)) {
            taken += sweepPlacedEggs(chunk);
        }
        for (Entity entity : chunk.getEntities()) {
            taken += sweep(entity);
        }
        EggMarks.swept(chunk, service.cycle());
        if (taken > 0) {
            log.info("Took {} old dragon egg(s) out of chunk {} {} in {}.", taken, chunk.getX(), chunk.getZ(),
                    chunk.getWorld().getName());
        }
        return taken;
    }

    private int sweepPlacedEggs(Chunk chunk) {
        ChunkSnapshot snapshot = chunk.getChunkSnapshot(false, false, false);
        int min = chunk.getWorld().getMinHeight();
        int max = chunk.getWorld().getMaxHeight();
        int taken = 0;
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = min; y < max; y++) {
                    if (snapshot.getBlockType(x, y, z) != Material.DRAGON_EGG) {
                        continue;
                    }
                    Block block = chunk.getBlock(x, y, z);
                    if (service.blockIsOld(EggMarks.place(block), onPortal(block))) {
                        block.setType(Material.AIR, false);
                        taken++;
                    }
                }
            }
        }
        return taken;
    }

    /** Where the dragon lays its egg: the top of the exit portal, in the End, around 0,0. */
    public boolean onPortal(Block block) {
        return block.getWorld().getName().equals(settings.endWorld())
                && Math.abs(block.getX()) <= 3 && Math.abs(block.getZ()) <= 3;
    }

    /** One entity: a dropped egg, a falling one, or anything carrying items. */
    public int sweep(Entity entity) {
        Predicate<Integer> old = old();
        List<ItemStack> taken = new ArrayList<>();
        switch (entity) {
            case Item item -> {
                ItemStack cleaned = EggMarks.withoutOld(item.getItemStack(), old, taken);
                if (cleaned == null) {
                    item.remove();
                } else if (!taken.isEmpty()) {
                    item.setItemStack(cleaned);
                }
            }
            case FallingBlock falling -> {
                if (falling.getBlockData().getMaterial() == Material.DRAGON_EGG && old.test(EggMarks.stamp(falling))) {
                    falling.remove();
                    return 1;
                }
            }
            case ItemFrame frame -> {
                ItemStack cleaned = EggMarks.withoutOld(frame.getItem(), old, taken);
                if (!taken.isEmpty()) {
                    frame.setItem(cleaned);
                }
            }
            case ItemDisplay display -> {
                ItemStack cleaned = EggMarks.withoutOld(display.getItemStack(), old, taken);
                if (!taken.isEmpty()) {
                    display.setItemStack(cleaned);
                }
            }
            case Player player -> {
                return sweep(player);
            }
            default -> {
                if (entity instanceof InventoryHolder holder) {
                    EggMarks.clean(holder.getInventory(), old, taken);
                }
                if (entity instanceof LivingEntity living && living.getEquipment() != null) {
                    sweep(living.getEquipment(), old, taken);
                }
            }
        }
        return taken.size();
    }

    private static void sweep(EntityEquipment equipment, Predicate<Integer> old, List<ItemStack> taken) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ItemStack item;
            try {
                item = equipment.getItem(slot);
            } catch (IllegalArgumentException notThisEntity) {
                continue;
            }
            int before = taken.size();
            ItemStack cleaned = EggMarks.withoutOld(item, old, taken);
            if (taken.size() != before) {
                equipment.setItem(slot, cleaned);
            }
        }
    }
}
