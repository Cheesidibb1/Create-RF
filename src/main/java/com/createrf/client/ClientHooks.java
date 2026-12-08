package com.createrf.client;

import com.createrf.net.RfPackets;
import net.minecraft.client.Minecraft;

/** Client entry points called from packet handlers. Only loaded on the physical client. */
public final class ClientHooks {
    private ClientHooks() {}

    public static void openTuner(RfPackets.OpenTuner p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof TunerScreen ts && ts.pos().equals(p.pos())) ts.update(p);
        else mc.setScreen(new TunerScreen(p));
    }

    public static void openNodes() {
        Minecraft.getInstance().setScreen(new NodeEditorScreen());
    }

    public static void showBeams(RfPackets.ShowBeams p) {
        BeamRenderer.show(p.beams());
    }

    public static void showPath(RfPackets.ShowPath p) {
        PathRenderer.show(p);
        if (p.openMap()) Minecraft.getInstance().setScreen(new PathMapScreen(p));
    }

    public static void openRadio(RfPackets.OpenScreen p) {
        Minecraft.getInstance().setScreen(new RadioScreen(p));
    }
}
