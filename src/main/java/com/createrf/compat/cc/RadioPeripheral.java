package com.createrf.compat.cc;

import com.createrf.Config;
import com.createrf.block.RadioBlockEntity;
import com.createrf.rf.AntennaSpec;
import com.createrf.rf.AntennaAssembly;
import com.createrf.rf.Band;
import com.createrf.rf.LinkResult;
import com.createrf.rf.Mode;
import com.createrf.rf.Propagation;
import com.createrf.rf.Radar;
import com.createrf.rf.Rf;
import com.createrf.rf.RfNetwork;
import dan200.computercraft.api.lua.LuaException;
import dan200.computercraft.api.lua.LuaFunction;
import dan200.computercraft.api.peripheral.IComputerAccess;
import dan200.computercraft.api.peripheral.IPeripheral;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;

/**
 * Computer-facing API of the radio block ("rf_radio").
 * Events: {@code rf_message, side, sender, text, hz, mode, snrDb, rssiDbm, clean}.
 */
public class RadioPeripheral implements IPeripheral {
    private final RadioBlockEntity be;
    private final Map<IComputerAccess, Consumer<RadioBlockEntity.Incoming>> attached = new ConcurrentHashMap<>();

    public RadioPeripheral(RadioBlockEntity be) {
        this.be = be;
    }

    @Override public String getType() { return "rf_radio"; }

    @Override
    public boolean equals(@Nullable IPeripheral other) {
        return other instanceof RadioPeripheral p && p.be == be;
    }

    @Override public Object getTarget() { return be; }

    @Override
    public void attach(IComputerAccess computer) {
        Consumer<RadioBlockEntity.Incoming> l = in -> computer.queueEvent("rf_message", computer.getAttachmentName(), in.sender(), in.text(),
                in.hz(), in.mode().name(), in.snrDb(), in.rssiDbm(), in.clean());
        attached.put(computer, l);
        be.listeners.add(l);
    }

    @Override
    public void detach(IComputerAccess computer) {
        Consumer<RadioBlockEntity.Incoming> l = attached.remove(computer);
        if (l != null) be.listeners.remove(l);
    }

    @LuaFunction public final double getFrequency() { return be.settings().hz(); }

    @LuaFunction
    public final void setFrequency(double hz) throws LuaException {
        if (!Band.inSpectrum(hz)) throw new LuaException("frequency must be within 3 Hz and 300 GHz");
        be.setSettings(be.settings().withHz(hz));
    }

    @LuaFunction public final String getMode() { return be.settings().mode().name(); }

    @LuaFunction
    public final void setMode(String mode) throws LuaException {
        try {
            Mode m = Mode.valueOf(mode.toUpperCase());
            if (!m.fitsOn(be.settings().hz())) throw new LuaException(m.name() + " needs a carrier of at least " + Rf.formatHz(m.bandwidthHz * 10));
            be.setSettings(be.settings().withMode(m));
        } catch (IllegalArgumentException e) {
            throw new LuaException("unknown mode, use CW, SSB, AM, NFM, WFM or DATA");
        }
    }

    @LuaFunction public final int getPower() { return be.settings().powerW(); }
    @LuaFunction public final int getMaxPower() { return Config.RADIO_MAX_WATTS.get(); }
    @LuaFunction public final void setPower(int watts) { be.setSettings(be.settings().withPower(watts)); }
    @LuaFunction public final boolean isListening() { return be.settings().listening(); }
    @LuaFunction public final void setListening(boolean on) { be.setSettings(be.settings().withListening(on)); }
    @LuaFunction public final String getCallsign() { return be.settings().callsign(); }
    @LuaFunction public final void setCallsign(String cs) { be.setSettings(be.settings().withCallsign(cs)); }
    @LuaFunction public final int getEnergy() { return be.energy(); }

    @LuaFunction
    public final boolean transmit(String text, Optional<Double> hz) throws LuaException {
        double f = hz.orElse(0.0);
        if (f > 0 && !Band.inSpectrum(f)) throw new LuaException("frequency must be within 3 Hz and 300 GHz");
        return be.transmit(text, null, f);
    }

    /** Also listen on this frequency (in addition to the tuned one): lets one radio serve as a two-band relay. */
    @LuaFunction
    public final void addListenFrequency(double hz) throws LuaException {
        if (!Band.inSpectrum(hz)) throw new LuaException("frequency must be within 3 Hz and 300 GHz");
        if (be.extraListen.size() < 8 && !be.extraListen.contains(hz)) be.extraListen.add(hz);
    }

    @LuaFunction
    public final void clearListenFrequencies() {
        be.extraListen.clear();
    }

    @LuaFunction
    public final Map<String, Object> getSignal() {
        Map<String, Object> m = new HashMap<>();
        m.put("snr", be.lastSnr());
        m.put("sender", be.lastSender());
        m.put("text", be.lastText());
        m.put("level", be.signal());
        return m;
    }

    @LuaFunction
    public final Map<String, Object> getBand(Optional<Double> hz) {
        double f = hz.orElse(be.settings().hz());
        Band b = Band.of(f);
        Map<String, Object> m = new HashMap<>();
        m.put("name", b.label);
        m.put("minHz", b.minHz);
        m.put("maxHz", b.maxHz);
        m.put("wavelength", Rf.wavelength(f));
        m.put("description", b.description);
        return m;
    }

    @LuaFunction
    public final Map<String, Object> getAntenna() {
        AntennaSpec a = AntennaAssembly.scan(be.getLevel(), be.getBlockPos());
        double f = be.settings().hz();
        Map<String, Object> m = new HashMap<>();
        m.put("fallback", a.isFallback);
        m.put("peakGainDbi", a.peakGainDbi(f));
        m.put("summary", new ArrayList<>(a.summary));
        m.put("radiators", a.radiators.size());
        return m;
    }

    /** Returns received power in dBm per bin from currently active transmissions plus the noise floor. */
    @LuaFunction
    public final Map<Integer, Double> scan(double startHz, double endHz, int bins) throws LuaException {
        if (!(be.getLevel() instanceof ServerLevel sl)) throw new LuaException("no level");
        if (bins < 1 || bins > 512 || endHz <= startHz) throw new LuaException("bad scan range");
        double w = (endHz - startHz) / bins;
        double[] mw = new double[bins];
        double floor = Propagation.noiseDbm(sl, 0.5 * (startHz + endHz), w);
        AntennaSpec ant = AntennaAssembly.scan(sl, be.getBlockPos());
        for (RfNetwork.Activity a : RfNetwork.activity(sl)) {
            if (a.hz() < startHz || a.hz() >= endHz) continue;
            LinkResult r = Propagation.link(sl, a.hz(), a.watts(), a.mode(), new Propagation.Endpoint(a.pos(), a.ant()),
                    new Propagation.Endpoint(ant.phaseCentre, ant));
            mw[(int) ((a.hz() - startHz) / w)] += Math.pow(10, r.rxDbm / 10.0);
        }
        Map<Integer, Double> out = new HashMap<>();
        for (int i = 0; i < bins; i++) out.put(i + 1, Math.max(floor, 10 * Math.log10(Math.max(mw[i], 1e-30))));
        return out;
    }

    /**
     * Fires one radar pulse along the boresight of the connected dish antenna and returns the echoes.
     * Build a radar by mounting a dish on a rotating contraption (Create bearing / Aeronautics ship) and calling this
     * from a computer while turning it. Needs a dish, at least 100 MHz, and power (40 FE per watt).
     */
    @LuaFunction
    public final List<Map<String, Object>> pulse(Optional<Double> rangeBlocks) throws LuaException {
        if (!(be.getLevel() instanceof ServerLevel sl)) throw new LuaException("no level");
        double hz = be.settings().hz();
        if (hz < 100e6) throw new LuaException("radar needs a carrier of at least 100 MHz");
        AntennaSpec ant = AntennaAssembly.scan(sl, be.getBlockPos());
        AntennaSpec.Radiator dish = aperture(ant, hz);
        if (dish == null) throw new LuaException("pulse() needs a dish or phased array antenna attached to the radio");
        long now = sl.getGameTime();
        if (now - be.lastPulseTick < 2) throw new LuaException("radar still cycling, wait 2 ticks between pulses");
        if (!be.consume(be.settings().powerW() * 40)) throw new LuaException(String.format("not enough power: this needs %d FE (%d W x 40) but the radio holds %d of %d FE. Lower the power or feed the radio more FE", be.settings().powerW() * 40, be.settings().powerW(), be.energy(), com.createrf.block.RadioBlockEntity.CAPACITY));
        be.lastPulseTick = now;
        double gain = dish.peakAt(hz) - dish.lossDb() - ant.feedLossDb(hz);
        double range = Math.min(rangeBlocks.orElse((double) Radar.maxRange()), Radar.maxRange());
        List<Radar.Echo> echoes = Radar.pulse(sl, ant.phaseCentre, hz, be.settings().powerW(), gain,
                dish.beamwidthDeg(hz), dish.boresight(), range);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Radar.Echo e : echoes) {
            Map<String, Object> m = new HashMap<>();
            m.put("kind", e.kind().name());
            m.put("name", e.name());
            m.put("range", e.rangeM());
            m.put("bearing", e.bearingDeg());
            m.put("elevation", e.elevationDeg());
            m.put("rcsDbsm", e.rcsDbsm());
            m.put("snr", e.snrDb());
            m.put("x", e.pos().x);
            m.put("y", e.pos().y);
            m.put("z", e.pos().z);
            out.add(m);
        }
        return out;
    }

    /** Program sent from the Create RF node editor under this name. Run it with: load(radio.getProgram("name"))() */
    @LuaFunction
    public final String getProgram(String name) throws LuaException {
        String code = com.createrf.nodes.ProgramStore.get(name);
        if (code == null) throw new LuaException("no program named " + name + ": press Send in the node editor first");
        return code;
    }

    /**
     * Tunes the radio to the centre of the connected phased array (a dish is broadband, so the frequency is left alone).
     * A radar only works well when the carrier is inside the array's band; returns the frequency now in use.
     */
    @LuaFunction
    public final double tuneToAperture() throws LuaException {
        AntennaSpec ant = AntennaAssembly.scan(be.getLevel(), be.getBlockPos());
        AntennaSpec.Radiator best = null;
        for (AntennaSpec.Radiator r : ant.radiators) if (r.kind() == AntennaSpec.Kind.ARRAY && (best == null || r.elements() > best.elements())) best = r;
        if (best == null) return be.settings().hz();
        setFrequency(Math.max(best.f0Hz(), 100e6));
        return be.settings().hz();
    }

    /** The best directional radar aperture (dish or phased array) on the antenna at this frequency. */
    private static AntennaSpec.Radiator aperture(AntennaSpec ant, double hz) {
        AntennaSpec.Radiator best = null;
        for (AntennaSpec.Radiator r : ant.radiators) {
            if (r.kind() != AntennaSpec.Kind.DISH && r.kind() != AntennaSpec.Kind.ARRAY && r.kind() != AntennaSpec.Kind.HORN) continue;
            if (best == null || r.gainDbi(r.boresight(), hz) > best.gainDbi(best.boresight(), hz)) best = r;
        }
        return best;
    }

    private List<Radar.Detection> detection(Optional<Double> rangeBlocks) throws LuaException {
        if (!(be.getLevel() instanceof ServerLevel sl)) throw new LuaException("no level");
        double hz = be.settings().hz();
        if (hz < 100e6) throw new LuaException("radar needs a carrier of at least 100 MHz");
        AntennaSpec ant = AntennaAssembly.scan(sl, be.getBlockPos());
        AntennaSpec.Radiator dish = aperture(ant, hz);
        if (dish == null) throw new LuaException("detection needs a dish or phased array antenna attached to the radio");
        long now = sl.getGameTime();
        if (now - be.lastDetectTick < 2) throw new LuaException("radar still cycling, wait 2 ticks between pulses");
        if (!be.consume(be.settings().powerW() * 60)) throw new LuaException(String.format("not enough power: this needs %d FE (%d W x 60) but the radio holds %d of %d FE. Lower the power or feed the radio more FE", be.settings().powerW() * 60, be.settings().powerW(), be.energy(), com.createrf.block.RadioBlockEntity.CAPACITY));
        be.lastDetectTick = now;
        double gain = dish.peakAt(hz) - dish.lossDb() - ant.feedLossDb(hz);
        double range = Math.min(rangeBlocks.orElse((double) Radar.maxRange()), Radar.maxRange());
        return Radar.detect(sl, ant.phaseCentre, hz, be.settings().powerW(), gain, dish.beamwidthDeg(hz), dish.boresight(), range);
    }

    private static Map<String, Object> detMap(Radar.Detection d) {
        Map<String, Object> m = new HashMap<>();
        m.put("type", d.type());
        m.put("block", d.block() == null ? "" : d.block());
        if (d.type().equals("ENTITY")) m.put("name", d.block());
        if (d.structure() != null) m.put("structure", d.structure());
        m.put("range", d.rangeM());
        m.put("bearing", d.bearingDeg());
        m.put("elevation", d.elevationDeg());
        m.put("snr", d.snrDb());
        m.put("hits", d.hits());
        m.put("x", d.pos().x);
        m.put("y", d.pos().y);
        m.put("z", d.pos().z);
        return m;
    }

    /**
     * Resolves the individual blocks inside the beam (id, position, range, SNR). Narrow beams (phased arrays, big
     * dishes) resolve single blocks; wide ones blur. Blocks that belong to a sub-level are tagged with its name.
     */
    @LuaFunction
    public final List<Map<String, Object>> detectBlocks(Optional<Double> rangeBlocks) throws LuaException {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Radar.Detection d : detection(rangeBlocks)) out.add(detMap(d));
        return out;
    }

    /** Everything in the beam: blocks, structures (sub-levels, contraptions) and entities, each tagged with its type. */
    @LuaFunction
    public final List<Map<String, Object>> detectAll(Optional<Double> rangeBlocks) throws LuaException {
        return detectBlocks(rangeBlocks);
    }

    /** Like detectBlocks but only moving structures (Sable sub-levels, Create contraptions), one entry each. */
    @LuaFunction
    public final List<Map<String, Object>> detectStructures(Optional<Double> rangeBlocks) throws LuaException {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Radar.Detection d : detection(rangeBlocks)) if (d.type().equals("STRUCTURE")) out.add(detMap(d));
        return out;
    }

    @LuaFunction
    public final Map<String, Object> getDish() throws LuaException {
        AntennaSpec ant = AntennaAssembly.scan(be.getLevel(), be.getBlockPos());
        for (AntennaSpec.Radiator r : ant.radiators) {
            if ((r.kind() == AntennaSpec.Kind.DISH || r.kind() == AntennaSpec.Kind.ARRAY || r.kind() == AntennaSpec.Kind.HORN)) {
                double hz = be.settings().hz();
                Map<String, Object> m = new HashMap<>();
                m.put("diameter", r.dishDiameterM());
                m.put("gainDbi", r.peakAt(hz));
                m.put("beamwidth", r.beamwidthDeg(hz));
                m.put("boresightX", r.boresight().x);
                m.put("boresightY", r.boresight().y);
                m.put("boresightZ", r.boresight().z);
                return m;
            }
        }
        throw new LuaException("no dish attached");
    }
}
