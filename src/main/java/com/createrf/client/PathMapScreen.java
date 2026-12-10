package com.createrf.client;

import com.createrf.net.RfPackets;
import com.createrf.rf.Rf;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Plan view and side profile of a transmission path, with the knife-edge bend and Fresnel clearance. */
public class PathMapScreen extends Screen {
    private static final int PLAN = 200, CELLS = 100, PW = 190, PH = 110;
    private final RfPackets.ShowPath p;

    public PathMapScreen(RfPackets.ShowPath p) {
        super(Component.translatable("screen.createrf.path_map"));
        this.p = p;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        // Plain dim instead of renderBackground(): 1.21 blurs everything behind it, which made the map look smeared.
        g.fill(0, 0, width, height, 0xC0101010);
        Level level = Minecraft.getInstance().level;
        int left = width / 2 - (PLAN + PW + 16) / 2, top = height / 2 - PLAN / 2;
        g.drawCenteredString(font, title, width / 2, top - 24, 0xFF3AC8FF);
        int col = p.hasEdge() ? PathRenderer.colorForLoss(p.lossDb()) | 0xFF000000 : 0xFF40FF60;
        String summary = p.hasEdge()
                ? String.format(Locale.ROOT, "%s  |  knife edge v = %.2f, diffraction loss %.1f dB", Rf.formatHz(p.hz()), p.v(), p.lossDb())
                : String.format(Locale.ROOT, "%s  |  clear line of sight, no diffraction", Rf.formatHz(p.hz()));
        g.drawCenteredString(font, summary, width / 2, top - 12, col);
        if (level != null) {
            plan(g, level, left, top, col);
            profile(g, level, left + PLAN + 16, top + 4, col);
        }
        super.render(g, mx, my, pt);
    }

    private void plan(GuiGraphics g, Level level, int x0, int y0, int col) {
        Vec3 a = p.tx(), b = p.rx();
        double cx = (a.x + b.x) / 2, cz = (a.z + b.z) / 2;
        double span = Math.max(Math.max(Math.abs(a.x - b.x), Math.abs(a.z - b.z)) + 16, 24);
        double cell = span / CELLS;
        int px = PLAN / CELLS;
        int minY = level.getMinBuildHeight();
        for (int i = 0; i < CELLS; i++) {
            for (int j = 0; j < CELLS; j++) {
                int wx = (int) Math.floor(cx - span / 2 + (i + 0.5) * cell), wz = (int) Math.floor(cz - span / 2 + (j + 0.5) * cell);
                int h = level.getHeight(Heightmap.Types.WORLD_SURFACE, wx, wz);
                int c = 0xFF202830;
                if (h > minY) {
                    BlockPos pos = new BlockPos(wx, h - 1, wz);
                    int mc = level.getBlockState(pos).getMapColor(level, pos).col;
                    double shade = Math.max(0.55, Math.min(1.25, 0.8 + (h - a.y) / 64.0));
                    int r = (int) Math.min(255, ((mc >> 16) & 255) * shade), gr = (int) Math.min(255, ((mc >> 8) & 255) * shade), bl = (int) Math.min(255, (mc & 255) * shade);
                    c = 0xFF000000 | (r << 16) | (gr << 8) | bl;
                }
                g.fill(x0 + i * px, y0 + j * px, x0 + (i + 1) * px, y0 + (j + 1) * px, c);
            }
        }
        g.renderOutline(x0 - 1, y0 - 1, CELLS * px + 2, CELLS * px + 2, 0xFFFFFFFF);
        double k = (CELLS * px) / span;
        int[] pa = {(int) (x0 + (a.x - (cx - span / 2)) * k), (int) (y0 + (a.z - (cz - span / 2)) * k)};
        int[] pb = {(int) (x0 + (b.x - (cx - span / 2)) * k), (int) (y0 + (b.z - (cz - span / 2)) * k)};
        line(g, pa[0], pa[1], pb[0], pb[1], 0x99969696);
        if (p.hasEdge()) {
            int ex = (int) (x0 + (p.edge().x - (cx - span / 2)) * k), ey = (int) (y0 + (p.edge().z - (cz - span / 2)) * k);
            line(g, pa[0], pa[1], ex, ey, col);
            line(g, ex, ey, pb[0], pb[1], col);
            g.fill(ex - 2, ey - 2, ex + 3, ey + 3, 0xFFFFFFFF);
        } else {
            line(g, pa[0], pa[1], pb[0], pb[1], col);
        }
        g.fill(pa[0] - 2, pa[1] - 2, pa[0] + 3, pa[1] + 3, 0xFFFF5050);
        g.fill(pb[0] - 2, pb[1] - 2, pb[0] + 3, pb[1] + 3, 0xFF50A0FF);
        g.drawString(font, "TX", pa[0] + 4, pa[1] - 4, 0xFFFFFFFF);
        g.drawString(font, "RX", pb[0] + 4, pb[1] - 4, 0xFFFFFFFF);
        g.drawString(font, "Plan (north up)", x0, y0 + CELLS * px + 4, 0xFFAAAAAA);
    }

    private void profile(GuiGraphics g, Level level, int x0, int y0, int col) {
        Vec3 a = p.tx(), b = p.rx();
        int n = PW;
        int[] hs = new int[n + 1];
        double lo = Math.min(a.y, b.y), hi = Math.max(a.y, b.y);
        int minY = level.getMinBuildHeight();
        for (int i = 0; i <= n; i++) {
            double s = i / (double) n;
            int h = level.getHeight(Heightmap.Types.WORLD_SURFACE, (int) Math.floor(a.x + (b.x - a.x) * s), (int) Math.floor(a.z + (b.z - a.z) * s));
            hs[i] = h;
            if (h > minY) {
                lo = Math.min(lo, h);
                hi = Math.max(hi, h);
            }
        }
        lo -= 4;
        hi += 6;
        if (p.hasEdge()) hi = Math.max(hi, p.edge().y + p.fresnelBlocks() + 2);
        double vs = PH / Math.max(hi - lo, 8);
        g.fill(x0, y0, x0 + PW, y0 + PH, 0xFF10161C);
        for (int i = 0; i <= n; i++) {
            if (hs[i] <= minY) continue;
            int top = (int) (y0 + PH - (hs[i] - lo) * vs);
            g.fill(x0 + i, Math.max(y0, top), x0 + i + 1, y0 + PH, 0xFF5C4A32);
        }
        g.renderOutline(x0 - 1, y0 - 1, PW + 2, PH + 2, 0xFFFFFFFF);
        double len = Math.max(Math.hypot(b.x - a.x, b.z - a.z), 1e-6);
        int ay = (int) (y0 + PH - (a.y - lo) * vs), by = (int) (y0 + PH - (b.y - lo) * vs);
        line(g, x0, ay, x0 + PW, by, 0x99969696);
        if (p.hasEdge()) {
            double s = Math.hypot(p.edge().x - a.x, p.edge().z - a.z) / len;
            int ex = (int) (x0 + s * PW), ey = (int) (y0 + PH - (p.edge().y + 1 - lo) * vs);
            line(g, x0, ay, ex, ey, col);
            line(g, ex, ey, x0 + PW, by, col);
            int fr = (int) Math.max(2, p.fresnelBlocks() * vs);
            int cyLine = (int) (ay + (by - ay) * s);
            line(g, ex, cyLine - fr, ex, cyLine + fr, 0xFF78C8FF);
            g.fill(ex - 2, ey - 2, ex + 3, ey + 3, 0xFFFFFFFF);
        } else {
            line(g, x0, ay, x0 + PW, by, col);
        }
        g.fill(x0 - 2, ay - 2, x0 + 3, ay + 3, 0xFFFF5050);
        g.fill(x0 + PW - 2, by - 2, x0 + PW + 3, by + 3, 0xFF50A0FF);
        g.drawString(font, "Profile along path (blue bar = 1st Fresnel zone)", x0, y0 + PH + 4, 0xFFAAAAAA);
        g.drawString(font, String.format(Locale.ROOT, "Distance %.0f blocks", len), x0, y0 + PH + 16, 0xFFAAAAAA);
    }

    private static void line(GuiGraphics g, int x0, int y0, int x1, int y1, int color) {
        int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        if (steps == 0) {
            g.fill(x0, y0, x0 + 1, y0 + 1, color);
            return;
        }
        for (int i = 0; i <= steps; i++) {
            int x = x0 + (x1 - x0) * i / steps, y = y0 + (y1 - y0) * i / steps;
            g.fill(x, y, x + 1, y + 1, color);
        }
    }
}
