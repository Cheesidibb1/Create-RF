package com.createrf.client;

import com.createrf.CreateRF;
import com.createrf.item.WalkieTalkieItem;
import com.createrf.net.RfPackets;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

public final class ClientSetup {
    public static final KeyMapping PTT = new KeyMapping("key.createrf.ptt", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, "key.categories.createrf");

    public static final KeyMapping NODES = new KeyMapping("key.createrf.nodes", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_N, "key.categories.createrf");

    private ClientSetup() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.register(PTT);
            e.register(NODES);
        });
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() -> {
            if (ModList.get().isLoaded("ponder")) {
                try {
                    com.createrf.compat.ponder.RfPonderPlugin.register();
                } catch (Throwable t) {
                    CreateRF.LOGGER.warn("Ponder is present but the Create RF scenes could not be registered: {}", t.toString());
                }
            }
        }));
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderLevelStageEvent e) -> { BeamRenderer.render(e); PathRenderer.render(e); });
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            Minecraft mc = Minecraft.getInstance();
            while (NODES.consumeClick()) {
                if (mc.player != null && mc.screen == null) mc.setScreen(new NodeEditorScreen());
            }
            while (PTT.consumeClick()) {
                if (mc.player == null || mc.screen != null) continue;
                int kind = walkieHand(mc.player);
                if (kind != 0) mc.setScreen(new PttScreen(kind));
            }
        });
    }

    private static int walkieHand(Player p) {
        if (p.getItemInHand(InteractionHand.MAIN_HAND).getItem() instanceof WalkieTalkieItem) return 1;
        if (p.getItemInHand(InteractionHand.OFF_HAND).getItem() instanceof WalkieTalkieItem) return 2;
        return 0;
    }

    /** Push-to-talk prompt: type a line and press Enter to key the walkie-talkie. */
    private static final class PttScreen extends Screen {
        private final int kind;
        private EditBox box;

        PttScreen(int kind) {
            super(Component.translatable("screen.createrf.ptt"));
            this.kind = kind;
        }

        @Override
        protected void init() {
            box = new EditBox(font, width / 2 - 150, height - 60, 300, 20, title);
            box.setMaxLength(200);
            box.setHint(Component.translatable("screen.createrf.ptt_hint"));
            addRenderableWidget(box);
            setInitialFocus(box);
        }

        @Override
        public boolean keyPressed(int key, int scan, int mods) {
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                String t = box.getValue().strip();
                if (!t.isEmpty()) PacketDistributor.sendToServer(new RfPackets.Transmit(new RfPackets.Target(kind, BlockPos.ZERO), t));
                onClose();
                return true;
            }
            return super.keyPressed(key, scan, mods);
        }

        @Override
        public void render(GuiGraphics g, int mx, int my, float pt) {
            super.render(g, mx, my, pt);
            g.drawCenteredString(font, title, width / 2, height - 76, 0xFF3AC8FF);
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }
}
