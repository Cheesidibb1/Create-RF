package com.createrf.item;

import com.createrf.net.RfPackets;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * RF Goggles: worn on the head, they draw the radio path of the strongest recent transmission in the world, including
 * the knife-edge diffraction bend, the loss colour and the first Fresnel zone.
 */
public class RfGogglesItem extends Item implements Equipable {
    public RfGogglesItem(Properties props) {
        super(props);
    }

    @Override
    public EquipmentSlot getEquipmentSlot() {
        return EquipmentSlot.HEAD;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return swapWithEquipmentSlot(this, level, player, hand);
    }

    public static boolean isWearing(Player p) {
        return p.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof RfGogglesItem;
    }

    /** Called once a second from the server player tick. */
    public static void tick(ServerPlayer p) {
        if (p.tickCount % 20 != 0 || !isWearing(p)) return;
        RfPackets.ShowPath path = PathProbe.strongest(p, false);
        if (path != null) PacketDistributor.sendToPlayer(p, path);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, net.minecraft.world.item.TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.createrf.goggles").withStyle(ChatFormatting.DARK_GRAY));
    }
}
