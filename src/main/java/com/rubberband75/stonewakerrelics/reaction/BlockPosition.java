package com.rubberband75.stonewakerrelics.reaction;

import org.bukkit.World;
import org.bukkit.block.Block;

public record BlockPosition(int x, int y, int z) {

    public static BlockPosition of(Block block) {
        return new BlockPosition(block.getX(), block.getY(), block.getZ());
    }

    public BlockPosition offset(int dx, int dy, int dz) {
        return new BlockPosition(x + dx, y + dy, z + dz);
    }

    public BlockPosition offset(BlockPosition delta) {
        return offset(delta.x, delta.y, delta.z);
    }

    public BlockPosition scale(int factor) {
        return new BlockPosition(x * factor, y * factor, z * factor);
    }

    public long distanceSquared(BlockPosition other) {
        long dx = x - other.x;
        long dy = y - other.y;
        long dz = z - other.z;
        return dx * dx + dy * dy + dz * dz;
    }

    public Block toBlock(World world) {
        return world.getBlockAt(x, y, z);
    }
}
