package de.raindancer.modules.endcycle.model;

import java.util.ArrayList;
import java.util.List;

/**
 * The part of the End that is rebuilt: a circle around 0,0, all heights, minus the frames of the twenty end
 * gateways. Those are kept as they are, because they lead to the outer islands where people live, and the
 * dragon fight's own record of which gateways already exist is not touched by a rebuild.
 */
public record IslandArea(int radius) {

    /** The obsidian pillars stand within 43 blocks, the gateways at 96. */
    public static final int SMALLEST = 100;
    /** The outer islands begin at 1000; well short of them. */
    public static final int LARGEST = 400;

    public record ChunkKey(int x, int z) {
    }

    public record Spot(int x, int y, int z) {
    }

    /** Where the game puts the gateways, in the order it opens them: {@code floor(96 * cos/sin(2(-π + iπ/20)))}. */
    public static final List<Spot> GATEWAYS = gateways();

    public IslandArea {
        radius = Math.clamp(radius, SMALLEST, LARGEST);
    }

    public boolean covers(int x, int z) {
        return (long) x * x + (long) z * z <= (long) radius * radius;
    }

    /** Whether any column of this chunk is inside. */
    public boolean touches(ChunkKey chunk) {
        int minX = chunk.x() << 4;
        int minZ = chunk.z() << 4;
        int nearestX = Math.clamp(0, minX, minX + 15);
        int nearestZ = Math.clamp(0, minZ, minZ + 15);
        return covers(nearestX, nearestZ);
    }

    public List<ChunkKey> chunks() {
        int reach = (radius >> 4) + 1;
        List<ChunkKey> chunks = new ArrayList<>();
        for (int x = -reach; x <= reach; x++) {
            for (int z = -reach; z <= reach; z++) {
                ChunkKey chunk = new ChunkKey(x, z);
                if (touches(chunk)) {
                    chunks.add(chunk);
                }
            }
        }
        return chunks;
    }

    /** Whether this block belongs to a gateway's frame (3 wide, 5 high), which a rebuild leaves alone. */
    public boolean keeps(int x, int y, int z) {
        for (Spot gateway : GATEWAYS) {
            if (Math.abs(x - gateway.x()) <= 1 && Math.abs(z - gateway.z()) <= 1 && Math.abs(y - gateway.y()) <= 2) {
                return true;
            }
        }
        return false;
    }

    private static List<Spot> gateways() {
        List<Spot> spots = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            double angle = 2.0 * (-Math.PI + (Math.PI / 20.0) * i);
            spots.add(new Spot((int) Math.floor(96.0 * Math.cos(angle)), 75, (int) Math.floor(96.0 * Math.sin(angle))));
        }
        return List.copyOf(spots);
    }
}
