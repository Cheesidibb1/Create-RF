package com.createrf.item;

import com.createrf.Config;
import com.createrf.net.RfPackets;
import com.createrf.registry.ModRegistry;
import com.createrf.rf.AntennaSpec;
import com.createrf.rf.Band;
import com.createrf.rf.Rf;
import com.createrf.rf.RfNetwork;
import com.createrf.settings.RadioSettings;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.energy.IEnergyStorage;

/** Handheld transceiver with a short whip antenna and an FE battery. Right-click tunes; sneak-click toggles receive. */
public class WalkieTalkieItem extends Item {
    public static final int CAPACITY = 20_000;

    public WalkieTalkieItem(Properties props) {
        super(props);
    }

    /** Lowest tunable frequency in Hz (from config). */
    public static double minHz() {
        return Config.WALKIE_MIN_MHZ.get() * 1e6;
    }

    /** Highest tunable frequency in Hz (from config). */
    public static double maxHz() {
        return Config.WALKIE_MAX_MHZ.get() * 1e6;
    }

    /** Settings of a walkie-talkie, always inside its tuning range even if the stack was saved under a wider config. */
    public static RadioSettings settings(ItemStack s) {
        RadioSettings raw = s.getOrDefault(ModRegistry.RADIO_SETTINGS.get(), RadioSettings.DEFAULT);
        return raw.sanitized(Config.WALKIE_MAX_WATTS.get(), minHz(), maxHz());
    }

    public static int energy(ItemStack s) {
        return s.getOrDefault(ModRegistry.ENERGY.get(), 0);
    }

    public static boolean hasPower(ItemStack s) {
        return !Config.REQUIRE_ENERGY.get() || energy(s) > 0;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide || !(player instanceof ServerPlayer sp)) return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        if (player.isShiftKeyDown()) {
            RadioSettings s = settings(stack);
            stack.set(ModRegistry.RADIO_SETTINGS.get(), s.withListening(!s.listening()));
            player.displayClientMessage(Component.translatable(s.listening() ? "message.createrf.rx_off" : "message.createrf.rx_on"), true);
        } else {
            RfPackets.openForHand(sp, hand, stack);
        }
        return InteractionResultHolder.sidedSuccess(stack, false);
    }

    public static void transmit(ServerPlayer p, ItemStack stack, String text) {
        RadioSettings s = settings(stack);
        int cost = s.powerW() * 20;
        if (Config.REQUIRE_ENERGY.get()) {
            int e = energy(stack);
            if (e < cost) {
                p.displayClientMessage(Component.translatable("message.createrf.no_power"), true);
                return;
            }
            stack.set(ModRegistry.ENERGY.get(), e - cost);
        }
        ServerLevel level = p.serverLevel();
        AntennaSpec ant = AntennaSpec.whip(p.getEyePosition().add(0, -0.2, 0));
        String cs = s.callsign().isEmpty() ? p.getGameProfile().getName() : s.callsign();
        int n = RfNetwork.transmit(new RfNetwork.Transmission(p.getUUID(), cs, level, ant, ant.phaseCentre, s.hz(), s.mode(),
                s.powerW(), level.getGameTime()), text);
        p.displayClientMessage(Component.translatable("message.createrf.sent", n), true);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        RadioSettings s = settings(stack);
        tip.add(Component.literal(Rf.formatHz(s.hz()) + "  " + s.mode().label + "  " + Band.of(s.hz()).label).withStyle(net.minecraft.ChatFormatting.AQUA));
        tip.add(Component.literal("Tunes " + Rf.formatHz(minHz()) + " - " + Rf.formatHz(maxHz())).withStyle(net.minecraft.ChatFormatting.DARK_AQUA));
        tip.add(Component.literal(s.powerW() + " W  |  " + (s.listening() ? "receiving" : "muted")).withStyle(net.minecraft.ChatFormatting.GRAY));
        tip.add(Component.literal("Battery " + energy(stack) + " / " + CAPACITY + " FE").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        tip.add(Component.translatable("tooltip.createrf.walkie").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0f * Mth.clamp(energy(stack) / (float) CAPACITY, 0, 1));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x3AC8FF;
    }

    /** FE capability for charging the battery. */
    public static IEnergyStorage energyCap(ItemStack stack) {
        return new IEnergyStorage() {
            @Override public int receiveEnergy(int max, boolean sim) {
                int e = energy(stack);
                int v = Math.min(max, CAPACITY - e);
                if (!sim && v > 0) stack.set(ModRegistry.ENERGY.get(), e + v);
                return Math.max(v, 0);
            }
            @Override public int extractEnergy(int max, boolean sim) { return 0; }
            @Override public int getEnergyStored() { return energy(stack); }
            @Override public int getMaxEnergyStored() { return CAPACITY; }
            @Override public boolean canExtract() { return false; }
            @Override public boolean canReceive() { return true; }
        };
    }
}
