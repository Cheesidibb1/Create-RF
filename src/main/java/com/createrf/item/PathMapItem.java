package com.createrf.item;

import com.createrf.net.RfPackets;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

/** RF Path Map: opens a plan view and terrain profile of the strongest recent transmission's path to you. */
public class PathMapItem extends Item {
    public PathMapItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide || !(player instanceof ServerPlayer sp)) return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        RfPackets.ShowPath path = PathProbe.strongest(sp, true);
        if (path == null) sp.displayClientMessage(Component.translatable("message.createrf.no_path"), true);
        else PacketDistributor.sendToPlayer(sp, path);
        return InteractionResultHolder.sidedSuccess(stack, false);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.createrf.path_map").withStyle(ChatFormatting.DARK_GRAY));
    }
}
