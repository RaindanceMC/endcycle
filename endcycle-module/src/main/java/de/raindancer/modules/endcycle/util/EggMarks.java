package de.raindancer.modules.endcycle.util;

import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.BundleMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataHolder;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * The marks this module leaves: the month stamped on an egg item or a falling egg, the month a chunk was last
 * swept in, and the way eggs are found inside items that hold items (shulker boxes, bundles).
 */
public final class EggMarks {

    public static final NamespacedKey CYCLE = new NamespacedKey("endcycle", "cycle");
    public static final NamespacedKey SWEPT = new NamespacedKey("endcycle", "swept");

    private EggMarks() {
    }

    public static boolean isEgg(ItemStack item) {
        return item != null && item.getType() == Material.DRAGON_EGG;
    }

    public static Integer stamp(PersistentDataHolder holder) {
        return holder == null ? null : holder.getPersistentDataContainer().get(CYCLE, PersistentDataType.INTEGER);
    }

    public static Integer stamp(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return null;
        }
        return item.getItemMeta().getPersistentDataContainer().get(CYCLE, PersistentDataType.INTEGER);
    }

    public static void stamp(ItemStack item, int cycle) {
        item.editMeta(meta -> meta.getPersistentDataContainer().set(CYCLE, PersistentDataType.INTEGER, cycle));
    }

    public static void stamp(PersistentDataHolder holder, int cycle) {
        holder.getPersistentDataContainer().set(CYCLE, PersistentDataType.INTEGER, cycle);
    }

    public static Integer swept(Chunk chunk) {
        return chunk.getPersistentDataContainer().get(SWEPT, PersistentDataType.INTEGER);
    }

    public static void swept(Chunk chunk, int cycle) {
        chunk.getPersistentDataContainer().set(SWEPT, PersistentDataType.INTEGER, cycle);
    }

    /** {@code world;x;y;z}, how a placed egg is remembered. */
    public static String place(Block block) {
        return block.getWorld().getName() + ";" + block.getX() + ";" + block.getY() + ";" + block.getZ();
    }

    /**
     * The item with every old egg taken out, however deep in shulker boxes and bundles it sits.
     *
     * @param old    whether an egg with this stamp (null: none) has to go
     * @param counts one entry added per egg stack taken
     * @return the item to keep in its place, or null when the item itself was an old egg
     */
    public static ItemStack withoutOld(ItemStack item, Predicate<Integer> old, List<ItemStack> counts) {
        if (item == null || item.getType().isAir()) {
            return item;
        }
        if (isEgg(item)) {
            if (old.test(stamp(item))) {
                counts.add(item);
                return null;
            }
            return item;
        }
        if (!item.hasItemMeta()) {
            return item;
        }
        ItemMeta meta = item.getItemMeta();
        int before = counts.size();
        if (meta instanceof BlockStateMeta holder && holder.hasBlockState()
                && holder.getBlockState() instanceof Container container) {
            if (clean(container.getInventory(), old, counts) > 0) {
                holder.setBlockState(container);
            }
        } else if (meta instanceof BundleMeta bundle && bundle.hasItems()) {
            List<ItemStack> kept = new ArrayList<>();
            for (ItemStack inside : bundle.getItems()) {
                ItemStack cleaned = withoutOld(inside, old, counts);
                if (cleaned != null) {
                    kept.add(cleaned);
                }
            }
            bundle.setItems(kept);
        }
        if (counts.size() == before) {
            return item;
        }
        ItemStack copy = item.clone();
        copy.setItemMeta(meta);
        return copy;
    }

    /** Takes every old egg out of an inventory. @return how many stacks were taken */
    public static int clean(Inventory inventory, Predicate<Integer> old, List<ItemStack> counts) {
        if (inventory == null) {
            return 0;
        }
        int before = counts.size();
        ItemStack[] contents = inventory.getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (item == null || item.getType().isAir()) {
                continue;
            }
            int was = counts.size();
            ItemStack cleaned = withoutOld(item, old, counts);
            if (counts.size() != was) {
                inventory.setItem(slot, cleaned);
            }
        }
        return counts.size() - before;
    }
}
