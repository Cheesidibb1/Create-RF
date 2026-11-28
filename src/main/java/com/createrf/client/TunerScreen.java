package com.createrf.client;

import com.createrf.net.RfPackets;
import com.createrf.rf.Rf;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;

/** Antenna tuner panel: live gain-vs-frequency response of the connected antenna and a +-30% resonance trimmer. */
public class TunerScreen extends Screen {
    private RfPackets.OpenTuner d;

    public TunerScreen(RfPackets.OpenTuner d) {
        super(Component.translatable("screen.createrf.tuner"));
        this.d = d;
    }

    public BlockPos pos() {
        return d.pos();
    }

    public void update(RfPackets.OpenTuner nd) {
        this.d = nd;
    }

    private void trim(int v) {
        PacketDistributor.sendToServer(new RfPackets.TunerTrim(d.pos(), Math.max(-30, Math.min(30, v))));
    }

    @Override
    protected void init() {
        int cx = width / 2, y = height / 2 + 14;
        addRenderableWidget(Button.builder(Component.literal("-5%"), b -> trim(d.trim() - 5)).bounds(cx - 100, y, 38, 20).build());
        addRenderableWidget(Button.builder(Component.literal("-1%"), b -> trim(d.trim() - 1)).bounds(cx - 60, y, 38, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Reset"), b -> trim(0)).bounds(cx - 20, y, 40, 20).build());
        addRenderableWidget(Button.builder(Component.literal("+1%"), b -> trim(d.trim() + 1)).bounds(cx + 22, y, 38, 20).build());
        addRenderableWidget(Button.builder(Component.literal("+5%"), b -> trim(d.trim() + 5)).bounds(cx + 62, y, 38, 20).build());
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        // Screen.render() already calls renderBackground(); drawing the panel here (after the blur) keeps text crisp.
        super.renderBackground(g, mx, my, pt);
        int cx = width / 2, top = height / 2 - 112;
        g.fill(cx - 112, top - 8, cx + 112, top + 216, 0xE0101820);
        g.renderOutline(cx - 112, top - 8, 224, 224, 0xFF3AC8FF);
        g.drawCenteredString(font, title, cx, top, 0xFF3AC8FF);

        int gx = cx - 100, gy = top + 14, gw = 200, gh = 80;
        g.fill(gx, gy, gx + gw, gy + gh, 0xFF05080C);
        List<Float> gains = d.gains();
        float max = -99;
        for (float v : gains) max = Math.max(max, v);
        float hiDb = Math.max(max + 3, 3), loDb = hiDb - 40;
        for (int db = (int) Math.floor(loDb / 10) * 10; db <= hiDb; db += 10) {
            int yy = gy + (int) ((hiDb - db) / (hiDb - loDb) * gh);
            if (yy >= gy && yy < gy + gh) {
                g.fill(gx, yy, gx + gw, yy + 1, db == 0 ? 0xFF405060 : 0xFF182028);
                g.drawString(font, db + "", gx + 2, yy - 8, 0xFF607080, false);
            }
        }
        double ratio = d.hi() / d.lo();
        double hoverFlag = -1;
        for (double m : d.marks()) {
            if (m < d.lo() || m > d.hi()) continue;
            int xx = gx + (int) (Math.log(m / d.lo()) / Math.log(ratio) * (gw - 1));
            g.fill(xx, gy, xx + 1, gy + gh, 0xFFFF9A30);
            // flag: pennant on the pole, so resonances stand out from the gridlines
            for (int fy = 0; fy < 5; fy++) g.fill(xx + 1, gy + fy, xx + 1 + Math.max(1, 6 - fy * 2 / 1), gy + fy + 1, 0xFFFFC040);
            if (mx >= xx - 3 && mx <= xx + 6 && my >= gy && my < gy + gh) hoverFlag = m;
        }
        int n = gains.size();
        int prevY = -1;
        for (int i = 0; i < n; i++) {
            int xx = gx + (int) (i / (double) (n - 1) * (gw - 1));
            int yy = gy + (int) Math.max(0, Math.min(gh - 1, (hiDb - gains.get(i)) / (hiDb - loDb) * gh));
            if (prevY >= 0) g.fill(xx, Math.min(yy, prevY), xx + 1, Math.max(yy, prevY) + 1, 0xFF3AE880);
            else g.fill(xx, yy, xx + 1, yy + 1, 0xFF3AE880);
            prevY = yy;
        }
        g.drawString(font, Rf.formatHz(d.lo()), gx, gy + gh + 2, 0xFF8090A0, false);
        String hiS = Rf.formatHz(d.hi());
        g.drawString(font, hiS, gx + gw - font.width(hiS), gy + gh + 2, 0xFF8090A0, false);
        if (hoverFlag > 0) {
            g.renderTooltip(font, Component.literal("Resonant frequency: " + Rf.formatHz(hoverFlag)), mx, my);
        } else if (mx >= gx && mx < gx + gw && my >= gy && my < gy + gh) {
            double f = d.lo() * Math.pow(ratio, (mx - gx) / (double) (gw - 1));
            int idx = Math.min(n - 1, Math.max(0, (int) Math.round((mx - gx) / (double) (gw - 1) * (n - 1))));
            g.renderTooltip(font, Component.literal(String.format(Locale.ROOT, "%s  %+.1f dBi", Rf.formatHz(f), gains.get(idx))), mx, my);
        }

        g.drawCenteredString(font, String.format(Locale.ROOT, "Trim %+d%%   (flags = resonant frequencies)", d.trim()), cx, top + 106, 0xFFFFFFFF);
        int y = top + 152;
        for (String line : d.info().split("\n")) {
            for (FormattedCharSequence seq : font.split(Component.literal(line), 208)) {
                if (y > top + 206) break;
                g.drawString(font, seq, cx - 104, y, 0xFF9AB0C0, false);
                y += 9;
            }
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
