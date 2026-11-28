package com.createrf.block;

import com.mojang.serialization.MapCodec;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Coax feedline: a thin cable that draws an arm only toward the antenna parts and radios it actually touches. */
public class CoaxBlock extends AntennaPartBlock {
    public static final Map<Direction, BooleanProperty> ARMS = new EnumMap<>(Direction.class);

    static {
        ARMS.put(Direction.NORTH, BlockStateProperties.NORTH);
        ARMS.put(Direction.EAST, BlockStateProperties.EAST);
        ARMS.put(Direction.SOUTH, BlockStateProperties.SOUTH);
        ARMS.put(Direction.WEST, BlockStateProperties.WEST);
        ARMS.put(Direction.UP, BlockStateProperties.UP);
        ARMS.put(Direction.DOWN, BlockStateProperties.DOWN);
    }

    private static final VoxelShape CORE = Block.box(6, 6, 6, 10, 10, 10);
    private static final Map<Direction, VoxelShape> ARM_SHAPES = new EnumMap<>(Direction.class);

    static {
        ARM_SHAPES.put(Direction.NORTH, Block.box(6, 6, 0, 10, 10, 6));
        ARM_SHAPES.put(Direction.SOUTH, Block.box(6, 6, 10, 10, 10, 16));
        ARM_SHAPES.put(Direction.WEST, Block.box(0, 6, 6, 6, 10, 10));
        ARM_SHAPES.put(Direction.EAST, Block.box(10, 6, 6, 16, 10, 10));
        ARM_SHAPES.put(Direction.DOWN, Block.box(6, 0, 6, 10, 6, 10));
        ARM_SHAPES.put(Direction.UP, Block.box(6, 10, 6, 10, 16, 10));
    }

    public CoaxBlock(Properties props) {
        super(Part.COAX, props);
        BlockState s = defaultBlockState();
        for (BooleanProperty p : ARMS.values()) s = s.setValue(p, false);
        registerDefaultState(s);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return simpleCodec(CoaxBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
        // ARMS is initialised before the first instance is built, so it is safe to use here
        for (BooleanProperty p : ARMS.values()) b.add(p);
    }

    private static boolean connectsTo(BlockState other) {
        return other.getBlock() instanceof AntennaPartBlock || other.getBlock() instanceof RadioBlock;
    }

    private BlockState withArms(BlockState state, LevelReader level, BlockPos pos) {
        for (Map.Entry<Direction, BooleanProperty> e : ARMS.entrySet()) {
            state = state.setValue(e.getValue(), connectsTo(level.getBlockState(pos.relative(e.getKey()))));
        }
        return state;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return withArms(defaultBlockState(), ctx.getLevel(), ctx.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return state.setValue(ARMS.get(dir), connectsTo(neighbor));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        VoxelShape shape = CORE;
        for (Map.Entry<Direction, BooleanProperty> e : ARMS.entrySet()) {
            if (state.getValue(e.getValue())) shape = Shapes.or(shape, ARM_SHAPES.get(e.getKey()));
        }
        return shape;
    }
}
