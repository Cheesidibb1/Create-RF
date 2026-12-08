package com.createrf.client;

import com.createrf.net.RfPackets;
import com.createrf.rf.Band;
import com.createrf.rf.Mode;
import com.createrf.rf.Rf;
import com.createrf.settings.RadioSettings;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;

/** Radio / walkie-talkie front panel: tune, pick a mode and power, read the band, and key the transmitter. */
public class RadioScreen extends Screen {
    private final RfPackets.OpenScreen data;
    private RadioSettings s;
    private EditBox freq, call, message;
    private Button modeBtn, listenBtn, powerBtn;

    public RadioScreen(RfPackets.OpenScreen data) {
        super(Component.translatable("screen.createrf.radio"));
        this.data = data;
        this.s = data.settings();
    }

    @Override
    protected void init() {
        int cx = width / 2, top = height / 2 - 100;
        freq = new EditBox(font, cx - 100, top + 18, 120, 18, Component.literal("Frequency"));
        freq.setMaxLength(24);
        freq.setValue(Rf.formatHz(s.hz()));
        addRenderableWidget(freq);
        addRenderableWidget(Button.builder(Component.literal("Set"), b -> applyFreq()).bounds(cx + 24, top + 17, 36, 20).build());
        addRenderableWidget(Button.builder(Component.literal("-"), b -> nudge(-1)).bounds(cx + 62, top + 17, 18, 20).build());
        addRenderableWidget(Button.builder(Component.literal("+"), b -> nudge(1)).bounds(cx + 82, top + 17, 18, 20).build());

        modeBtn = addRenderableWidget(Button.builder(Component.empty(), b -> {
            Mode m = s.mode().next();
            for (int i = 0; i < Mode.values().length && !m.fitsOn(s.hz()); i++) m = m.next();
            s = s.withMode(m);
            refresh();
        }).bounds(cx - 100, top + 44, 98, 20).build());
        powerBtn = addRenderableWidget(Button.builder(Component.empty(), b -> {
            int p = s.powerW();
            int[] steps = {1, 2, 5, 10, 25, 50, 100, 250, 500, 1000};
            int next = steps[0];
            for (int st : steps) if (st > p && st <= data.maxPower()) { next = st; break; }
            s = s.withPower(next);
            refresh();
        }).bounds(cx + 2, top + 44, 98, 20).build());
        listenBtn = addRenderableWidget(Button.builder(Component.empty(), b -> {
            s = s.withListening(!s.listening());
            refresh();
        }).bounds(cx - 100, top + 68, 98, 20).build());
        call = new EditBox(font, cx + 2, top + 68, 98, 20, Component.literal("Callsign"));
        call.setMaxLength(16);
        call.setValue(s.callsign());
        call.setHint(Component.literal("callsign"));
        addRenderableWidget(call);

        message = new EditBox(font, cx - 100, top + 150, 150, 20, Component.literal("Message"));
        message.setMaxLength(200);
        message.setHint(Component.literal("message to transmit"));
        addRenderableWidget(message);
        addRenderableWidget(Button.builder(Component.literal("Transmit"), b -> transmit()).bounds(cx + 54, top + 150, 46, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Apply & close"), b -> { push(); onClose(); })
                .bounds(cx - 100, top + 176, 200, 20).build());
        refresh();
    }

    private void refresh() {
        modeBtn.setMessage(Component.literal("Mode: " + s.mode().label));
        powerBtn.setMessage(Component.literal("Power: " + s.powerW() + " W"));
        listenBtn.setMessage(Component.literal(s.listening() ? "Receive: ON" : "Receive: OFF"));
    }

    private void applyFreq() {
        double hz = Rf.parseHz(freq.getValue().replace("Hz", ""));
        if (!Double.isNaN(hz) && Band.inSpectrum(hz)) {
            hz = Math.max(data.minHz(), Math.min(data.maxHz(), hz));
            s = s.withHz(hz);
            if (!s.mode().fitsOn(hz)) {
                Mode m = Mode.CW;
                for (Mode c : new Mode[]{Mode.NFM, Mode.AM, Mode.SSB, Mode.DATA, Mode.CW}) if (c.fitsOn(hz)) { m = c; break; }
                s = s.withMode(m);
            }
        }
        freq.setValue(Rf.formatHz(s.hz()));
        refresh();
    }

    private void nudge(int dir) {
        applyFreq();
        double step = Math.max(1.0, s.mode().bandwidthHz * (hasShiftDown() ? 10 : 1));
        s = s.withHz(Math.max(data.minHz(), Math.min(data.maxHz(), s.hz() + dir * step)));
        freq.setValue(Rf.formatHz(s.hz()));
        refresh();
    }

    private void push() {
        applyFreq();
        s = s.withCallsign(call.getValue());
        PacketDistributor.sendToServer(new RfPackets.Update(data.target(), s));
    }

    private void transmit() {
        push();
        String t = message.getValue().strip();
        if (!t.isEmpty()) {
            PacketDistributor.sendToServer(new RfPackets.Transmit(data.target(), t));
            message.setValue("");
        }
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if ((key == 257 || key == 335) && message.isFocused()) {
            transmit();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void onClose() {
        super.onClose();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        // Screen.render() already calls renderBackground(); drawing the panel here (after the blur) keeps text crisp.
        super.renderBackground(g, mx, my, pt);
        int cx = width / 2, top = height / 2 - 100;
        g.fill(cx - 108, top - 8, cx + 108, top + 204, 0xE0101820);
        g.renderOutline(cx - 108, top - 8, 216, 212, 0xFF3AC8FF);
        g.drawCenteredString(font, title, cx, top, 0xFF3AC8FF);
        double hz = s.hz();
        Band band = Band.of(hz);
        g.fill(cx - 100, top + 92, cx - 96, top + 108, 0xFF000000 | band.color);
        g.drawString(font, String.format(Locale.ROOT, "%s band | %s | lambda %s", band.label, Rf.formatHz(hz),
                Rf.formatDistance(Rf.wavelength(hz))), cx - 92, top + 93, 0xFFFFFFFF, false);
        g.drawString(font, String.format(Locale.ROOT, "BW %s, needs SNR %.0f dB%s", Rf.formatHz(s.mode().bandwidthHz),
                s.mode().minSnrDb, s.mode().fitsOn(hz) ? "" : "  (too wide!)"), cx - 92, top + 103, 0xFFAAAAAA, false);
        List<FormattedCharSequence> lines = font.split(Component.literal(band.description), 200);
        int y = top + 116;
        for (int i = 0; i < Math.min(2, lines.size()); i++, y += 9) g.drawString(font, lines.get(i), cx - 100, y, 0xFF9AB0C0, false);
        String bat = String.format(Locale.ROOT, "Battery %d / %d FE", data.energy(), data.capacity());
        g.drawString(font, bat, cx - 100, top + 136, 0xFF7CE08A, false);
        if (!data.info().isEmpty()) {
            String first = data.info().split("\n")[0];
            g.drawString(font, font.plainSubstrByWidth(first, 200), cx - 100, top + 192 + 14, 0xFF7090A0, false);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
