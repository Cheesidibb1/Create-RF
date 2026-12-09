package com.createrf.block;

import com.createrf.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A ground dipole electrode. Two electrodes joined with a Ground Wire form one buried line whose length is the real
 * straight-line distance between them. The distance is stored on both ends when the wire is connected, so the line
 * can be used while the far electrode is in an unloaded chunk.
 */
public class GroundElectrodeBlockEntity extends BlockEntity {
    /** Longest wire a player can connect, in metres. */
    public static final double MAX_LINE_M = 1_000_000.0;

    private BlockPos partner;
    private double lengthM;

    public GroundElectrodeBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.GROUND_ELECTRODE_BE.get(), pos, state);
    }

    public BlockPos partner() {
        return partner;
    }

    public double lengthM() {
        return lengthM;
    }

    /** Distance between the centres of two electrodes, in metres. */
    public static double distanceM(BlockPos a, BlockPos b) {
        return Math.sqrt(a.distSqr(b));
    }

    /** Connect two electrodes; returns the line length in metres. */
    public static double link(Level level, BlockPos a, BlockPos b) {
        unlink(level, a);
        unlink(level, b);
        double d = distanceM(a, b);
        if (level.getBlockEntity(a) instanceof GroundElectrodeBlockEntity ea) ea.set(b, d);
        if (level.getBlockEntity(b) instanceof GroundElectrodeBlockEntity eb) eb.set(a, d);
        return d;
    }

    /** Disconnect an electrode and, when it is loaded, its partner. */
    public static void unlink(Level level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof GroundElectrodeBlockEntity e) || e.partner == null) return;
        BlockPos other = e.partner;
        e.set(null, 0);
        if (level.isLoaded(other) && level.getBlockEntity(other) instanceof GroundElectrodeBlockEntity o && pos.equals(o.partner)) {
            o.set(null, 0);
        }
    }

    private void set(BlockPos p, double len) {
        this.partner = p;
        this.lengthM = len;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        if (partner != null) {
            tag.putLong("Partner", partner.asLong());
            tag.putDouble("Length", lengthM);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        partner = tag.contains("Partner") ? BlockPos.of(tag.getLong("Partner")) : null;
        lengthM = partner == null ? 0 : tag.getDouble("Length");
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
