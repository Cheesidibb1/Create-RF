package com.createrf.client;

import com.createrf.net.RfPackets;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * Draws a knife-edge diffraction path: a dim grey straight line (the blocked line of sight), the bent radio path
 * tx -> edge -> rx coloured by loss (green under 6 dB, yellow under 15, red above), a marker cross at the edge and
 * rings showing the first Fresnel zone along the straight line. Shown for 20 seconds from a map, or refreshed every second from goggles.
 */
public final class PathRenderer {
    private static volatile RfPackets.ShowPath current;
    private static volatile long expiry;

    private PathRenderer() {}

    public static void show(RfPackets.ShowPath p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        expiry = mc.level.getGameTime() + (p.openMap() ? 400 : 60);
        current = p;
    }

    static int colorForLoss(double db) {
        if (db < 6) return 0x40FF60;
        if (db < 15) return 0xFFE040;
        return 0xFF4040;
    }

    public static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance();
        RfPackets.ShowPath p = current;
        if (mc.level == null || p == null) return;
        if (mc.level.getGameTime() > expiry) {
            current = null;
            return;
        }
        Vec3 cam = e.getCamera().getPosition();
        PoseStack ps = e.getPoseStack();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        VertexConsumer vc = buf.getBuffer(RenderType.lines());
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        PoseStack.Pose pose = ps.last();
        Vec3 a = p.tx(), b = p.rx();
        line(vc, pose, a, b, 150, 150, 150, 110);
        if (p.hasEdge()) {
            int c = colorForLoss(p.lossDb());
            int r = (c >> 16) & 255, g = (c >> 8) & 255, bl = c & 255;
            Vec3 edge = p.edge();
            // the bent path goes over the obstruction: raise the bend point a block above the straight-line point
            // so it reads as "over the ridge" rather than through it
            Vec3 bend = edge.add(0, 1, 0);
            line(vc, pose, a, bend, r, g, bl, 255);
            line(vc, pose, bend, b, r, g, bl, 255);
            cross(vc, pose, bend, 1.0, 255, 255, 255);
            Vec3 axis = b.subtract(a);
            double len = axis.length();
            if (len > 1e-6 && p.fresnelBlocks() > 0) {
                Vec3 d = axis.scale(1 / len);
                Vec3 ref = Math.abs(d.y) > 0.95 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
                Vec3 u = d.cross(ref).normalize();
                Vec3 v = d.cross(u).normalize();
                double s0 = edge.subtract(a).dot(d) / len;
                int rings = 7;
                for (int i = 1; i < rings; i++) {
                    double s = i / (double) rings;
                    // first Fresnel zone radius scales as sqrt(s (1 - s)); normalised to the radius at the edge
                    double norm = Math.sqrt(s * (1 - s)) / Math.max(Math.sqrt(s0 * (1 - s0)), 1e-3);
                    ring(vc, pose, a.add(axis.scale(s)), u, v, p.fresnelBlocks() * norm, 80, 160, 255, 120);
                }
                ring(vc, pose, edge, u, v, p.fresnelBlocks(), 120, 200, 255, 220);
            }
        } else {
            line(vc, pose, a, b, 64, 255, 96, 255);
        }
        cross(vc, pose, a, 0.6, 255, 255, 255);
        cross(vc, pose, b, 0.6, 255, 255, 255);
        ps.popPose();
        buf.endBatch(RenderType.lines());
    }

    private static void ring(VertexConsumer vc, PoseStack.Pose pose, Vec3 c, Vec3 u, Vec3 v, double rad, int r, int g, int b, int a) {
        int segs = 24;
        Vec3 prev = null;
        for (int i = 0; i <= segs; i++) {
            double ang = 2 * Math.PI * i / segs;
            Vec3 q = c.add(u.scale(Math.cos(ang) * rad)).add(v.scale(Math.sin(ang) * rad));
            if (prev != null) line(vc, pose, prev, q, r, g, b, a);
            prev = q;
        }
    }

    private static void cross(VertexConsumer vc, PoseStack.Pose pose, Vec3 c, double s, int r, int g, int b) {
        line(vc, pose, c.add(s, 0, 0), c.add(-s, 0, 0), r, g, b, 255);
        line(vc, pose, c.add(0, s, 0), c.add(0, -s, 0), r, g, b, 255);
        line(vc, pose, c.add(0, 0, s), c.add(0, 0, -s), r, g, b, 255);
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
