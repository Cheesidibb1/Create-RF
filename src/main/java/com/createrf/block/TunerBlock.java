package com.createrf.block;

import com.createrf.rf.AntennaAssembly;
import com.createrf.rf.AntennaSpec;
import com.createrf.rf.Rf;
import com.mojang.serialization.MapCodec;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Antenna tuner: trims the resonant frequency of everything connected to it and reports an analysis. */
public class TunerBlock extends AntennaPartBlock implements EntityBlock {
    public TunerBlock(Properties props) {
        super(Part.TUNER, props);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return simpleCodec(TunerBlock::new);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TunerBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (player instanceof net.minecraft.server.level.ServerPlayer sp) com.createrf.net.RfPackets.openTuner(sp, pos);
        return InteractionResult.CONSUME;
    }
}
