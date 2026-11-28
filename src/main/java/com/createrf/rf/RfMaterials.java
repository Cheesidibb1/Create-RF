package com.createrf.rf;

import com.createrf.CreateRF;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Maps block states to RF materials. Classification is automatic (sound type, tags, name) so modded blocks work
 * out of the box; data packs can override with {@code data/<ns>/rf_materials/*.json}:
 * <pre>{ "blocks": ["minecraft:stone", "#minecraft:logs"], "epsR": 7.0, "sigma": 0.004,
 *   "roughness": 0.5, "scatter": 1.0, "fill": 1.0 }</pre>
 */
public final class RfMaterials {
    public record Info(RfMaterial material, double fill, boolean air, boolean water) {
        public static final Info AIR = new Info(RfMaterial.AIR, 0, true, false);
    }

    private record MatOverride(Set<Block> blocks, List<TagKey<Block>> tags, RfMaterial mat, double fill) {
        boolean matches(BlockState s) {
            if (blocks.contains(s.getBlock())) return true;
            for (TagKey<Block> t : tags) if (s.is(t)) return true;
            return false;
        }
    }

    private static volatile List<MatOverride> overrides = List.of();
    private static final Map<BlockState, Info> CACHE = new ConcurrentHashMap<>();

    private RfMaterials() {}

    public static void clearCache() {
        CACHE.clear();
    }

    public static Info info(BlockState state) {
        if (state.isAir()) return Info.AIR;
        return CACHE.computeIfAbsent(state, RfMaterials::compute);
    }

    private static Info compute(BlockState s) {
        if (s.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock) {
            boolean lava = s.getFluidState().is(net.minecraft.tags.FluidTags.LAVA);
            return new Info(lava ? RfMaterial.MAGMA : RfMaterial.FRESH_WATER, 1.0, false, !lava);
        }
        for (MatOverride o : overrides) {
            if (o.matches(s)) {
                return new Info(o.mat, o.fill >= 0 ? o.fill : fill(s), false, false);
            }
        }
        return new Info(classify(s), fill(s), false, false);
    }

    static double fill(BlockState s) {
        try {
            if (s.canOcclude() && s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)) return 1.0;
            VoxelShape shape = s.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
            if (shape.isEmpty()) return 0.04;
            double v = 0;
            for (AABB b : shape.toAabbs()) v += (b.maxX - b.minX) * (b.maxY - b.minY) * (b.maxZ - b.minZ);
            return Math.max(0.04, Math.min(1.0, v));
        } catch (Throwable t) {
            return 0.5;
        }
    }

    private static final Set<SoundType> METAL_SOUNDS = new HashSet<>(List.of(
            SoundType.METAL, SoundType.COPPER, SoundType.ANVIL, SoundType.CHAIN, SoundType.LANTERN,
            SoundType.NETHERITE_BLOCK, SoundType.COPPER_BULB, SoundType.COPPER_GRATE, SoundType.HEAVY_CORE));
    private static final Set<SoundType> WOOD_SOUNDS = new HashSet<>(List.of(
            SoundType.WOOD, SoundType.BAMBOO_WOOD, SoundType.CHERRY_WOOD, SoundType.NETHER_WOOD, SoundType.LADDER,
            SoundType.SCAFFOLDING, SoundType.BAMBOO, SoundType.CHISELED_BOOKSHELF));
    private static final Set<SoundType> FOLIAGE_SOUNDS = new HashSet<>(List.of(
            SoundType.GRASS, SoundType.VINE, SoundType.AZALEA_LEAVES, SoundType.CHERRY_LEAVES, SoundType.MOSS,
            SoundType.MOSS_CARPET, SoundType.CROP, SoundType.HARD_CROP, SoundType.SWEET_BERRY_BUSH, SoundType.FUNGUS,
            SoundType.ROOTS, SoundType.LILY_PAD, SoundType.WET_GRASS, SoundType.SPORE_BLOSSOM, SoundType.AZALEA,
            SoundType.FLOWERING_AZALEA, SoundType.CAVE_VINES, SoundType.TWISTING_VINES, SoundType.WEEPING_VINES,
            SoundType.NETHER_SPROUTS, SoundType.BIG_DRIPLEAF, SoundType.SMALL_DRIPLEAF, SoundType.GLOW_LICHEN));

    private static RfMaterial classify(BlockState s) {
        Block b = s.getBlock();
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(b);
        String path = id.getPath();
        String ns = id.getNamespace();
        SoundType st = s.getSoundType();

        if (s.is(BlockTags.LEAVES)) return RfMaterial.FOLIAGE;
        if (s.is(BlockTags.ICE)) return RfMaterial.ICE;
        if (s.is(BlockTags.SNOW)) return RfMaterial.SNOW;
        if (s.is(BlockTags.WOOL) || s.is(BlockTags.WOOL_CARPETS)) return RfMaterial.CLOTH;
        if (s.is(BlockTags.SAND)) return RfMaterial.SAND;
        if (s.is(BlockTags.DIRT) || s.is(BlockTags.MINEABLE_WITH_SHOVEL) && !s.is(BlockTags.SNOW)) return RfMaterial.SOIL;

        if (path.contains("iron") || path.contains("gold_block") || path.contains("netherite") || path.contains("copper")
                || path.contains("anvil") || path.contains("rail") || path.contains("hopper") || path.contains("cauldron")
                || path.contains("lightning_rod") || path.contains("bell") || path.contains("furnace")
                || path.contains("brass") || path.contains("zinc") || path.contains("steel") || path.contains("andesite_alloy")
                || path.contains("aluminum") || path.contains("lead_block") || path.contains("silver") || path.contains("tin_block")
                || path.contains("bronze") || path.contains("titanium") || path.contains("tungsten")) {
            if (!path.contains("ore")) return RfMaterial.METAL;
        }
        if (ns.equals("create")) {
            if (path.contains("shaft") || path.contains("cogwheel") || path.contains("gearbox") || path.contains("gantry")
                    || path.contains("pulley") || path.contains("boiler") || path.contains("fluid_tank") || path.contains("pipe")
                    || path.contains("pump") || path.contains("chain") || path.contains("motor") || path.contains("drill")
                    || path.contains("saw") || path.contains("press") || path.contains("mixer") || path.contains("bearing")
                    || path.contains("piston") || path.contains("belt") || path.contains("deployer") || path.contains("crusher"))
                return RfMaterial.METAL;
        }
        if (METAL_SOUNDS.contains(st)) return RfMaterial.METAL;
        if (st == SoundType.GLASS || path.contains("glass") || path.contains("pane")) return RfMaterial.GLASS;
        if (WOOD_SOUNDS.contains(st) || s.is(BlockTags.LOGS) || s.is(BlockTags.PLANKS)) return RfMaterial.WOOD;
        if (st == SoundType.WOOL) return RfMaterial.CLOTH;
        if (FOLIAGE_SOUNDS.contains(st)) return RfMaterial.FOLIAGE;
        if (st == SoundType.SAND || st == SoundType.SUSPICIOUS_SAND) return RfMaterial.SAND;
        if (st == SoundType.SNOW || st == SoundType.POWDER_SNOW) return RfMaterial.SNOW;
        if (path.contains("concrete") || path.contains("casing")) return RfMaterial.CONCRETE;
        if (path.contains("brick") || path.contains("terracotta")) return RfMaterial.BRICK;
        if (st == SoundType.GRAVEL || st == SoundType.MUD || st == SoundType.ROOTED_DIRT || st == SoundType.SOUL_SAND
                || st == SoundType.SOUL_SOIL) return RfMaterial.SOIL;
        return RfMaterial.ROCK;
    }

    // ---- data pack overrides -----------------------------------------------------------------------------------

    public static final class Loader extends SimpleJsonResourceReloadListener {
        private static final Gson GSON = new Gson();

        public Loader() {
            super(GSON, "rf_materials");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> map, ResourceManager rm, ProfilerFiller profiler) {
            List<MatOverride> list = new ArrayList<>();
            for (Map.Entry<ResourceLocation, JsonElement> e : map.entrySet()) {
                try {
                    JsonObject o = e.getValue().getAsJsonObject();
                    Set<Block> blocks = new HashSet<>();
                    List<TagKey<Block>> tags = new ArrayList<>();
                    for (JsonElement el : o.getAsJsonArray("blocks")) {
                        String v = el.getAsString();
                        if (v.startsWith("#")) {
                            tags.add(TagKey.create(Registries.BLOCK, ResourceLocation.parse(v.substring(1))));
                        } else {
                            ResourceLocation rl = ResourceLocation.parse(v);
                            BuiltInRegistries.BLOCK.getOptional(rl).ifPresent(blocks::add);
                        }
                    }
                    RfMaterial m = new RfMaterial(e.getKey().getPath(),
                            o.get("epsR").getAsDouble(), o.get("sigma").getAsDouble(),
                            o.has("roughness") ? o.get("roughness").getAsDouble() : 0.1,
                            o.has("scatter") ? o.get("scatter").getAsDouble() : 0.0);
                    double fill = o.has("fill") ? o.get("fill").getAsDouble() : -1;
                    list.add(new MatOverride(blocks, tags, m, fill));
                } catch (Exception ex) {
                    CreateRF.LOGGER.warn("Bad RF material file {}: {}", e.getKey(), ex.toString());
                }
            }
            overrides = list;
            CACHE.clear();
            CreateRF.LOGGER.info("Loaded {} RF material overrides", list.size());
        }
    }
}
