package com.createrf.block;

import com.createrf.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Stores the trimmer position (percent shift of the resonant frequency) of an antenna tuner. */
public class TunerBlockEntity extends BlockEntity {
    private int trim;

    public TunerBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.TUNER_BE.get(), pos, state);
    }

    public int trim() {
        return trim;
    }

    public void setTrim(int t) {
        this.trim = Math.max(-30, Math.min(30, t));
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        tag.putInt("Trim", trim);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        trim = tag.getInt("Trim");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider lookup) {
        return saveWithoutMetadata(lookup);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
