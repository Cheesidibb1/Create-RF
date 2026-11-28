package com.createrf.compat.create;

import com.createrf.registry.CreateRegistry;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Create rotation to FE: a shaft through the alternator drives a generator that powers touching radios. */
public class AlternatorBlock extends RotatedPillarKineticBlock implements IBE<AlternatorBlockEntity> {
    private static final VoxelShape SHAPE_Y = Block.box(3, 0, 3, 13, 16, 13);
    private static final VoxelShape SHAPE_X = Block.box(0, 3, 3, 16, 13, 13);
    private static final VoxelShape SHAPE_Z = Block.box(3, 3, 0, 13, 13, 16);

    public AlternatorBlock(Properties props) {
        super(props);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return simpleCodec(AlternatorBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Axis preferred = getPreferredAxis(ctx);
        if (preferred == null || (ctx.getPlayer() != null && ctx.getPlayer().isShiftKeyDown()))
            return defaultBlockState().setValue(AXIS, ctx.getNearestLookingDirection().getAxis());
        return defaultBlockState().setValue(AXIS, preferred);
    }

    @Override
    public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
        return face.getAxis() == state.getValue(AXIS);
    }

    @Override
    public Axis getRotationAxis(BlockState state) {
        return state.getValue(AXIS);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return switch (state.getValue(AXIS)) {
            case X -> SHAPE_X;
            case Z -> SHAPE_Z;
            default -> SHAPE_Y;
        };
    }

    @Override
    public Class<AlternatorBlockEntity> getBlockEntityClass() {
        return AlternatorBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends AlternatorBlockEntity> getBlockEntityType() {
        return CreateRegistry.ALTERNATOR_BE.get();
    }
}
