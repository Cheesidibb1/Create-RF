package com.createrf.chat;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Walks the line between two points and looks for things that block sound. */
public final class Occlusion {
    /** Result of a trace. {@code woolBlocked} means nothing gets through at all. */
    public record Result(int solidBlocks, boolean woolBlocked) {}

    private Occlusion() {}

    public static Result trace(ServerLevel level, Vec3 from, Vec3 to) {
        BlockPos start = BlockPos.containing(from);
        BlockPos end = BlockPos.containing(to);

        double length = from.distanceTo(to);
        int steps = Math.max(1, (int) Math.ceil(length / 0.2));
        Vec3 delta = to.subtract(from).scale(1.0 / steps);

        BlockPos last = null;
        int solid = 0;
        Vec3 point = from;
        for (int i = 0; i <= steps; i++, point = point.add(delta)) {
            BlockPos pos = BlockPos.containing(point);
            if (pos.equals(last)) {
                continue;
            }
            last = pos;
            // The blocks the two heads are in never count.
            if (pos.equals(start) || pos.equals(end) || !level.hasChunkAt(pos)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (state.is(BlockTags.WOOL)) {
                return new Result(solid, true);
            }
            if (state.isCollisionShapeFullBlock(level, pos)) {
                solid++;
            }
        }
        return new Result(solid, false);
    }
}
