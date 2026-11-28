package com.createrf.compat;

import com.createrf.CreateRF;
import com.createrf.rf.RfWorld;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Create contraption compatibility. Moving contraptions (mechanical bearings, pistons, gantries, carriages,
 * trains) are exposed as rigid frames so radio waves see their real blocks, not just a bounding box.
 * Uses reflection on Create's AbstractContraptionEntity so no hard dependency exists.
 */
public final class CreateCompat {
    private static boolean ok;
    private static Class<?> entityClass;
    private static Method getContraption, getBlocks, toLocal, toGlobal;
    private static Method infoState;

    private CreateCompat() {}

    public static boolean available() {
        return ok;
    }

    @SuppressWarnings("unchecked")
    public static void init() {
        try {
            entityClass = Class.forName("com.simibubi.create.content.contraptions.AbstractContraptionEntity");
            getContraption = entityClass.getMethod("getContraption");
            Class<?> contraption = Class.forName("com.simibubi.create.content.contraptions.Contraption");
            getBlocks = contraption.getMethod("getBlocks");
            toLocal = entityClass.getMethod("toLocalVector", Vec3.class, float.class);
            toGlobal = entityClass.getMethod("toGlobalVector", Vec3.class, float.class);
            Class<?> info = Class.forName("net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate$StructureBlockInfo");
            infoState = info.getMethod("state");
            ok = true;
            RfWorld.registerProvider(CreateCompat::collect);
            CreateRF.LOGGER.info("Create detected: contraptions are modelled block-by-block for RF");
        } catch (Throwable t) {
            ok = false;
            CreateRF.LOGGER.warn("Create present but contraption API could not be bound ({}); contraptions fall back to bounding-box absorbers", t.toString());
        }
    }

    @SuppressWarnings("unchecked")
    private static void collect(Level level, AABB region, List<RfWorld.Frame> out) {
        if (!ok) return;
        List<? extends Entity> list = level.getEntitiesOfClass((Class<? extends Entity>) entityClass, region);
        for (Entity e : list) {
            try {
                Object c = getContraption.invoke(e);
                if (c == null) continue;
                Map<BlockPos, Object> blocks = (Map<BlockPos, Object>) getBlocks.invoke(c);
                if (blocks == null || blocks.isEmpty()) continue;
                out.add(new ContraptionFrame(e, blocks));
            } catch (Throwable t) {
                // skip this contraption
            }
        }
    }

    private static final class ContraptionFrame implements RfWorld.Frame {
        private final Entity entity;
        private final Map<BlockPos, Object> blocks;

        ContraptionFrame(Entity entity, Map<BlockPos, Object> blocks) {
            this.entity = entity;
            this.blocks = blocks;
        }

        @Override public AABB bounds() { return entity.getBoundingBox(); }

        @Override public Vec3 toLocal(Vec3 world) {
            try { return (Vec3) toLocal.invoke(entity, world, 1.0f); } catch (Throwable t) { return world; }
        }

        @Override public Vec3 toWorld(Vec3 local) {
            try { return (Vec3) toGlobal.invoke(entity, local, 1.0f); } catch (Throwable t) { return local; }
        }

        @Override public Vec3 normalToWorld(Vec3 n) {
            return toWorld(n).subtract(toWorld(Vec3.ZERO));
        }

        @Override public BlockState state(int x, int y, int z) {
            Object info = blocks.get(new BlockPos(x, y, z));
            if (info == null) return Blocks.AIR.defaultBlockState();
            try { return (BlockState) infoState.invoke(info); } catch (Throwable t) { return Blocks.AIR.defaultBlockState(); }
        }

        @Override public String name() {
            return "contraption";
        }
    }
}
