package com.createrf.compat.create;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

import java.util.List;

/**
 * Turns shaft rotation into FE and hands it to touching energy receivers (radios, walkie chargers, batteries).
 * Output is 2 FE per tick per RPM; the shaft load is 4 stress units per RPM, so 64 RPM costs 256 SU and yields 128 FE/t.
 */
public class AlternatorBlockEntity extends KineticBlockEntity {
    public static final float STRESS_PER_RPM = 4.0f;
    public static final int FE_PER_RPM = 2;

    private int lastOutput;

    public AlternatorBlockEntity(BlockPos pos, BlockState state) {
        super(com.createrf.registry.CreateRegistry.ALTERNATOR_BE.get(), pos, state);
    }

    @Override
    public float calculateStressApplied() {
        this.lastStressApplied = STRESS_PER_RPM;
        return STRESS_PER_RPM;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide) return;
        int fe = (int) Math.min(Math.abs(getSpeed()) * FE_PER_RPM, 20_000);
        lastOutput = 0;
        if (fe <= 0 || isOverStressed()) return;
        Direction.Axis axis = getBlockState().getValue(com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock.AXIS);
        for (Direction d : Direction.values()) {
            if (d.getAxis() == axis) continue;
            IEnergyStorage cap = level.getCapability(Capabilities.EnergyStorage.BLOCK, worldPosition.relative(d), d.getOpposite());
            if (cap != null && cap.canReceive()) {
                int accepted = cap.receiveEnergy(fe, false);
                lastOutput += accepted;
            }
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        tooltip.add(Component.literal("    Alternator output: " + lastOutput + " FE/t"));
        return true;
    }
}
