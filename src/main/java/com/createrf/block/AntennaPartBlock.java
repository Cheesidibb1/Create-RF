package com.createrf.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One block of a modular antenna. Parts connect to each other (and to a radio) by face adjacency and are analysed
 * together by {@code AntennaAssembly}.
 */
public class AntennaPartBlock extends Block implements net.minecraft.world.level.block.EntityBlock {
    public enum Part { TUNER, COAX, MAST, COIL, RADIAL, ELEMENT, DISH, HELIX, DISCONE, LOOP, PATCH, ARRAY, HORN, GROUND_DIPOLE }

    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    /** Element length selector: length = (size + 2) * 0.125 m. */
    public static final IntegerProperty SIZE = IntegerProperty.create("size", 0, 31);

    public final Part part;

    public AntennaPartBlock(Part part, Properties props) {
        super(props);
        this.part = part;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(SIZE, part == Part.ELEMENT ? 6 : part == Part.LOOP ? 10 : part == Part.PATCH ? 12 : part == Part.HELIX ? 14 : part == Part.ARRAY ? 10 : part == Part.GROUND_DIPOLE ? 8 : 0));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return simpleCodec(p -> new AntennaPartBlock(Part.MAST, p));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, SIZE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState s = defaultBlockState();
        return switch (part) {
            case ELEMENT -> s.setValue(FACING, ctx.getHorizontalDirection());
            case DISH, HELIX, PATCH, ARRAY, HORN -> s.setValue(FACING, ctx.getNearestLookingDirection());
            case LOOP -> s.setValue(FACING, ctx.getNearestLookingDirection());
            default -> s;
        };
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rot) {
        return state.setValue(FACING, rot.rotate(state.getValue(FACING)));
    }

    public static double elementLengthMetres(BlockState s) {
        return (s.getValue(SIZE) + 2) * 0.125;
    }

    /** Magnetic loop tuning: capacitor setting maps to 3 MHz * 1.1^size. */
    public static double loopResonanceHz(BlockState s) {
        return 3e6 * Math.pow(1.1, s.getValue(SIZE));
    }

    /** Helix circumference in metres. */
    public static double helixCircumferenceM(BlockState s) {
        return (s.getValue(SIZE) + 4) * 0.125;
    }

    /** Patch resonance: f = c / (2 L sqrt(epsR)) with epsR 2.2 and L = (size + 1) cm. */
    public static double patchResonanceHz(BlockState s) {
        return 299_792_458.0 / (2 * (s.getValue(SIZE) + 1) * 0.01 * Math.sqrt(2.2));
    }

    /** Array resonance: 1.9 GHz stepped up by 10% per size, so sizes 0-31 cover roughly 2 to 37 GHz. */
    public static double arrayResonanceHz(BlockState s) {
        return 1.9e9 * Math.pow(1.1, s.getValue(SIZE));
    }

    private String describeSize(BlockState s) {
        return switch (part) {
            case ELEMENT -> String.format(java.util.Locale.ROOT, "Element length: %.3f m", elementLengthMetres(s));
            case LOOP -> "Loop tuned to " + com.createrf.rf.Rf.formatHz(loopResonanceHz(s));
            case HELIX -> String.format(java.util.Locale.ROOT, "Helix circumference %.3f m, resonant %s", helixCircumferenceM(s),
                    com.createrf.rf.Rf.formatHz(299_792_458.0 / helixCircumferenceM(s)));
            case ARRAY -> "Array tuned to " + com.createrf.rf.Rf.formatHz(arrayResonanceHz(s));
            case PATCH -> "Patch resonant " + com.createrf.rf.Rf.formatHz(patchResonanceHz(s));
            default -> "";
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (part == Part.ELEMENT || part == Part.LOOP || part == Part.PATCH || part == Part.ARRAY || part == Part.HELIX) {
            int size = state.getValue(SIZE);
            size = Math.floorMod(size + (player.isShiftKeyDown() ? -1 : 1), 32);
            BlockState ns = state.setValue(SIZE, size);
            if (!level.isClientSide) {
                level.setBlock(pos, ns, 3);
                player.displayClientMessage(Component.literal(describeSize(ns)), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (part == Part.GROUND_DIPOLE) {
            if (!level.isClientSide && level.getBlockEntity(pos) instanceof GroundElectrodeBlockEntity e) {
                player.displayClientMessage(e.partner() == null
                        ? Component.translatable("message.createrf.electrode_unlinked")
                        : Component.translatable("message.createrf.electrode_linked", com.createrf.rf.Rf.formatDistance(e.lengthM())), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (part == Part.DISH && player.isShiftKeyDown()) {
            Direction d = state.getValue(FACING);
            Direction n = Direction.values()[(d.ordinal() + 1) % 6];
            if (!level.isClientSide) level.setBlock(pos, state.setValue(FACING, n), 3);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    public net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return part == Part.GROUND_DIPOLE ? new GroundElectrodeBlockEntity(pos, state) : null;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (part == Part.GROUND_DIPOLE && !level.isClientSide && !state.is(newState.getBlock())) {
            GroundElectrodeBlockEntity.unlink(level, pos);
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    // ---- shapes -----------------------------------------------------------------------------------------------

    private static final VoxelShape MAST = Block.box(6, 0, 6, 10, 16, 10);
    private static final VoxelShape COIL = Block.box(4, 0, 4, 12, 16, 12);
    private static final VoxelShape RADIAL = Block.box(0, 0, 0, 16, 3, 16);
    private static final VoxelShape COAX = Block.box(5, 5, 5, 11, 11, 11);
    private static final VoxelShape TUNER = Block.box(3, 0, 3, 13, 10, 13);
    private static final VoxelShape ROD_X = Block.box(0, 7, 7, 16, 9, 9);
    private static final VoxelShape ROD_Z = Block.box(7, 7, 0, 9, 9, 16);
    private static final VoxelShape BOOM_X = Block.box(0, 6, 6, 16, 10, 10);
    private static final VoxelShape BOOM_Z = Block.box(6, 6, 0, 10, 10, 16);

    private static VoxelShape loopShape(Direction.Axis axis) {
        return switch (axis) {
            case X -> Block.box(6, 1, 1, 10, 15, 15);
            case Y -> Block.box(1, 6, 1, 15, 10, 15);
            default -> Block.box(1, 1, 6, 15, 15, 10);
        };
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return switch (part) {
            case MAST -> MAST;
            case COIL -> COIL;
            case RADIAL -> RADIAL;
            case COAX -> COAX;
            case TUNER -> TUNER;
            case ELEMENT -> {
                Direction.Axis ax = state.getValue(FACING).getAxis();
                yield ax == Direction.Axis.X ? net.minecraft.world.phys.shapes.Shapes.or(BOOM_X, ROD_Z)
                        : net.minecraft.world.phys.shapes.Shapes.or(BOOM_Z, ROD_X);
            }
            case DISCONE -> Block.box(2, 0, 2, 14, 16, 14);
            case GROUND_DIPOLE -> Block.box(1, 0, 1, 15, 6, 15);
            case HELIX -> Block.box(3, 0, 3, 13, 16, 13);
            case LOOP -> loopShape(state.getValue(FACING).getAxis());
            case PATCH, ARRAY, HORN -> switch (state.getValue(FACING)) {
                case NORTH -> Block.box(1, 1, 11, 15, 15, 16);
                case SOUTH -> Block.box(1, 1, 0, 15, 15, 5);
                case WEST -> Block.box(11, 1, 1, 16, 15, 15);
                case EAST -> Block.box(0, 1, 1, 5, 15, 15);
                case UP -> Block.box(1, 0, 1, 15, 5, 15);
                default -> Block.box(1, 11, 1, 15, 16, 15);
            };
            case DISH -> switch (state.getValue(FACING)) {
                case NORTH -> Block.box(0, 0, 11, 16, 16, 16);
                case SOUTH -> Block.box(0, 0, 0, 16, 16, 5);
                case WEST -> Block.box(11, 0, 0, 16, 16, 16);
                case EAST -> Block.box(0, 0, 0, 5, 16, 16);
                case UP -> Block.box(0, 0, 0, 16, 5, 16);
                default -> Block.box(0, 11, 0, 16, 16, 16);
            };
        };
    }
}
