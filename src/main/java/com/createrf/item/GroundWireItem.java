package com.createrf.item;

import com.createrf.block.AntennaPartBlock;
import com.createrf.block.GroundElectrodeBlockEntity;
import com.createrf.rf.Rf;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Ground Wire: right-click one ground dipole electrode, then another, to join them with a buried line. The line is as
 * long as the real distance between the two blocks, so spreading the electrodes out is how you tune a ground dipole
 * to lower frequencies. Sneak and right-click an electrode to cut its wire.
 */
public class GroundWireItem extends Item {
    private static final String KEY_POS = "FirstElectrode";
    private static final String KEY_DIM = "FirstDimension";

    public GroundWireItem(Properties props) {
        super(props);
    }

    private static boolean isElectrode(BlockState s) {
        return s.getBlock() instanceof AntennaPartBlock b && b.part == AntennaPartBlock.Part.GROUND_DIPOLE;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        Player player = ctx.getPlayer();
        if (player == null || !isElectrode(level.getBlockState(pos))) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;

        ItemStack stack = ctx.getItemInHand();
        if (player.isShiftKeyDown()) {
            GroundElectrodeBlockEntity.unlink(level, pos);
            player.displayClientMessage(Component.translatable("message.createrf.wire_cut"), true);
            return InteractionResult.CONSUME;
        }

        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        String dim = level.dimension().location().toString();
        if (!tag.contains(KEY_POS) || !dim.equals(tag.getString(KEY_DIM))) {
            tag.putLong(KEY_POS, pos.asLong());
            tag.putString(KEY_DIM, dim);
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
            player.displayClientMessage(Component.translatable("message.createrf.wire_first"), true);
            return InteractionResult.CONSUME;
        }

        BlockPos first = BlockPos.of(tag.getLong(KEY_POS));
        tag.remove(KEY_POS);
        tag.remove(KEY_DIM);
        stack.set(DataComponents.CUSTOM_DATA, tag.isEmpty() ? null : CustomData.of(tag));
        if (first.equals(pos)) {
            player.displayClientMessage(Component.translatable("message.createrf.wire_same"), true);
            return InteractionResult.CONSUME;
        }
        if (!level.isLoaded(first) || !isElectrode(level.getBlockState(first))) {
            player.displayClientMessage(Component.translatable("message.createrf.wire_lost"), true);
            return InteractionResult.CONSUME;
        }
        double d = GroundElectrodeBlockEntity.distanceM(first, pos);
        if (d > GroundElectrodeBlockEntity.MAX_LINE_M) {
            player.displayClientMessage(Component.translatable("message.createrf.wire_too_long", Rf.formatDistance(GroundElectrodeBlockEntity.MAX_LINE_M)), true);
            return InteractionResult.CONSUME;
        }
        GroundElectrodeBlockEntity.link(level, first, pos);
        player.displayClientMessage(Component.translatable("message.createrf.wire_linked", Rf.formatDistance(d)), true);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.createrf.ground_wire").withStyle(ChatFormatting.DARK_GRAY));
    }
}
