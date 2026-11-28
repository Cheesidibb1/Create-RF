package com.createrf.client;

import com.createrf.net.RfPackets;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * Draws antenna beams in the world: a bright cone at the half-power (-3 dB) angle, a faint one at -10 dB, rings every
 * quarter of the length and the boresight axis. Beams stay for 20 seconds after the analyzer is used on an antenna.
 */
public final class BeamRenderer {
    private record Live(RfPackets.Beam beam, long expiry) {}

    private static final List<Live> LIVE = new ArrayList<>();

    private BeamRenderer() {}

    public static void show(List<RfPackets.Beam> beams) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        long expiry = mc.level.getGameTime() + 400;
        synchronized (LIVE) {
            LIVE.clear();
            for (RfPackets.Beam b : beams) LIVE.add(new Live(b, expiry));
        }
    }

    public static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        List<Live> snapshot;
        synchronized (LIVE) {
            long now = mc.level.getGameTime();
            LIVE.removeIf(l -> l.expiry < now);
            if (LIVE.isEmpty()) return;
            snapshot = new ArrayList<>(LIVE);
        }
        Vec3 cam = e.getCamera().getPosition();
        PoseStack ps = e.getPoseStack();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        VertexConsumer vc = buf.getBuffer(RenderType.lines());
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        for (Live l : snapshot) {
            RfPackets.Beam b = l.beam;
            int r = (b.color() >> 16) & 255, g = (b.color() >> 8) & 255, bl = b.color() & 255;
            Vec3 o = new Vec3(b.ox(), b.oy(), b.oz());
            Vec3 d = new Vec3(b.dx(), b.dy(), b.dz()).normalize();
            cone(vc, ps.last(), o, d, b.half10(), b.length(), r, g, bl, 90);
            cone(vc, ps.last(), o, d, b.half3(), b.length(), r, g, bl, 255);
            line(vc, ps.last(), o, o.add(d.scale(b.length() * 1.1)), 255, 255, 255, 255);
        }
        ps.popPose();
        buf.endBatch(RenderType.lines());
    }

    private static void cone(VertexConsumer vc, PoseStack.Pose pose, Vec3 o, Vec3 d, double half, double len,
                             int r, int g, int b, int a) {
        Vec3 ref = Math.abs(d.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 u = d.cross(ref).normalize();
        Vec3 v = d.cross(u).normalize();
        int segs = 24;
        for (int ring = 1; ring <= 4; ring++) {
            double dist = len * ring / 4.0;
            double rad = dist * Math.tan(Math.min(half, 1.5));
            Vec3 prev = null;
            for (int i = 0; i <= segs; i++) {
                double ang = 2 * Math.PI * i / segs;
                Vec3 p = o.add(d.scale(dist)).add(u.scale(Math.cos(ang) * rad)).add(v.scale(Math.sin(ang) * rad));
                if (prev != null) line(vc, pose, prev, p, r, g, b, a);
                prev = p;
            }
        }
        double rad = len * Math.tan(Math.min(half, 1.5));
        for (int i = 0; i < 8; i++) {
            double ang = 2 * Math.PI * i / 8;
            Vec3 p = o.add(d.scale(len)).add(u.scale(Math.cos(ang) * rad)).add(v.scale(Math.sin(ang) * rad));
            line(vc, pose, o, p, r, g, b, a);
        }
    }

    private static void line(VertexConsumer vc, PoseStack.Pose pose, Vec3 a, Vec3 b, int r, int g, int bl, int al) {
        Vec3 n = b.subtract(a);
        double len = n.length();
        if (len < 1e-6) return;
        n = n.scale(1 / len);
        vc.addVertex(pose.pose(), (float) a.x, (float) a.y, (float) a.z).setColor(r, g, bl, al).setNormal(pose, (float) n.x, (float) n.y, (float) n.z);
        vc.addVertex(pose.pose(), (float) b.x, (float) b.y, (float) b.z).setColor(r, g, bl, al).setNormal(pose, (float) n.x, (float) n.y, (float) n.z);
    }
}
