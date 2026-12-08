package com.createrf.item;

import com.createrf.net.RfPackets;
import com.createrf.rf.AntennaSpec;
import com.createrf.rf.LinkResult;
import com.createrf.rf.Propagation;
import com.createrf.rf.RfNetwork;
import com.createrf.rf.WorldScale;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Server-side helper for the goggles and path map: finds the strongest recent transmission heard at a player. */
final class PathProbe {
    private PathProbe() {}

    /** The strongest recent transmitter's path to the player's head, or null if nothing has transmitted lately. */
    static RfPackets.ShowPath strongest(ServerPlayer p, boolean openMap) {
        ServerLevel sl = p.serverLevel();
        List<RfNetwork.Activity> acts = RfNetwork.activity(sl);
        RfNetwork.Activity best = null;
        double bestDbm = Double.NEGATIVE_INFINITY;
        Vec3 rxPos = p.getEyePosition();
        AntennaSpec rx = AntennaSpec.whip(rxPos);
        for (RfNetwork.Activity a : acts) {
            LinkResult r = Propagation.link(sl, a.hz(), a.watts(), a.mode(), new Propagation.Endpoint(a.pos(), a.ant()),
                    new Propagation.Endpoint(rx.phaseCentre, rx));
            if (r.rxDbm > bestDbm) {
                bestDbm = r.rxDbm;
                best = a;
            }
        }
        if (best == null) return null;
        Propagation.Edge e = Propagation.traceEdge(sl, best.hz(), best.pos(), rxPos);
        double mpb = WorldScale.metersPerBlock();
        return new RfPackets.ShowPath(best.pos(), rxPos, e != null, e != null ? e.pos() : Vec3.ZERO,
                e != null ? (float) e.lossDb() : 0f, e != null ? (float) (e.fresnelRadiusM() / mpb) : 0f,
                best.hz(), e != null ? (float) e.v() : 0f, openMap);
    }
}
