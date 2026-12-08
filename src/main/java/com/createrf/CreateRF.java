package com.createrf;

import com.createrf.command.RfCommands;
import com.createrf.compat.CreateCompat;
import com.createrf.compat.EarthCompat;
import com.createrf.compat.SableCompat;
import com.createrf.item.WalkieTalkieItem;
import com.createrf.net.RfPackets;
import com.createrf.registry.ModRegistry;
import com.createrf.rf.RfMaterials;
import com.createrf.rf.RfNetwork;
import com.mojang.logging.LogUtils;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.slf4j.Logger;

@Mod(CreateRF.MODID)
public class CreateRF {
    public static final String MODID = "createrf";
    public static final Logger LOGGER = LogUtils.getLogger();

    public CreateRF(IEventBus modBus, ModContainer container) {
        ModRegistry.register(modBus);
        if (ModList.get().isLoaded("create")) com.createrf.registry.CreateRegistry.register(modBus);
        container.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        modBus.addListener(this::commonSetup);
        modBus.addListener(this::registerCaps);
        modBus.addListener((RegisterPayloadHandlersEvent e) -> RfPackets.register(e));
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(new RfMaterials.Loader()));
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> RfCommands.register(e.getDispatcher()));
        NeoForge.EVENT_BUS.addListener(com.createrf.chat.ProximityChat::onChat);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof net.minecraft.server.level.ServerPlayer sp) com.createrf.item.RfGogglesItem.tick(sp);
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> RfNetwork.clearAll());
        if (FMLEnvironment.dist == Dist.CLIENT) com.createrf.client.ClientSetup.init(modBus);
    }

    private void commonSetup(FMLCommonSetupEvent e) {
        e.enqueueWork(() -> {
            ModList mods = ModList.get();
            if (mods.isLoaded("sable")) SableCompat.init();
            if (mods.isLoaded("create")) CreateCompat.init();
            EarthCompat.init();
            if (mods.isLoaded("computercraft")) {
                try {
                    com.createrf.compat.cc.CCCompat.init();
                } catch (Throwable t) {
                    LOGGER.warn("CC: Tweaked present but peripheral registration failed: {}", t.toString());
                }
            }
            if (EarthCompat.aeronauticsLoaded()) LOGGER.info("Create Aeronautics detected: antennas and radios on ships follow the ship's pose and Doppler");
        });
    }

    private void registerCaps(RegisterCapabilitiesEvent e) {
        e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModRegistry.RADIO_BE.get(), (be, side) -> be.storage);
        e.registerItem(Capabilities.EnergyStorage.ITEM, (stack, ctx) -> WalkieTalkieItem.energyCap(stack), ModRegistry.WALKIE.get());
        if (ModList.get().isLoaded("computercraft")) {
            try {
                com.createrf.compat.cc.CCCompat.registerCapabilities(e);
            } catch (Throwable t) {
                LOGGER.warn("CC: Tweaked capability registration failed: {}", t.toString());
            }
        }
    }
}
