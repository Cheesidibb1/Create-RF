package com.createrf.settings;

import com.createrf.rf.Band;
import com.createrf.rf.Mode;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Tuning state of a radio: carrier, emission mode, transmit power, squelch and callsign. */
public record RadioSettings(double hz, Mode mode, int powerW, boolean listening, int squelchDb, String callsign) {
    public static final RadioSettings DEFAULT = new RadioSettings(146_520_000.0, Mode.NFM, 1, true, 0, "");

    public static final Codec<RadioSettings> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.DOUBLE.fieldOf("hz").forGetter(RadioSettings::hz),
            Codec.STRING.fieldOf("mode").forGetter(s -> s.mode.name()),
            Codec.INT.fieldOf("power").forGetter(RadioSettings::powerW),
            Codec.BOOL.fieldOf("listening").forGetter(RadioSettings::listening),
            Codec.INT.fieldOf("squelch").forGetter(RadioSettings::squelchDb),
            Codec.STRING.fieldOf("callsign").forGetter(RadioSettings::callsign)
    ).apply(i, (hz, m, p, l, sq, cs) -> new RadioSettings(hz, parseMode(m), p, l, sq, cs)));

    public static final StreamCodec<ByteBuf, RadioSettings> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, RadioSettings::hz,
            ByteBufCodecs.VAR_INT, s -> s.mode.ordinal(),
            ByteBufCodecs.VAR_INT, RadioSettings::powerW,
            ByteBufCodecs.BOOL, RadioSettings::listening,
            ByteBufCodecs.VAR_INT, RadioSettings::squelchDb,
            ByteBufCodecs.STRING_UTF8, RadioSettings::callsign,
            (hz, m, p, l, sq, cs) -> new RadioSettings(hz, Mode.values()[Math.floorMod(m, Mode.values().length)], p, l, sq, cs));

    private static Mode parseMode(String s) {
        try {
            return Mode.valueOf(s);
        } catch (IllegalArgumentException e) {
            return Mode.NFM;
        }
    }

    /** Clamp everything into legal territory; this is applied to every value that arrives from a client. */
    public RadioSettings sanitized(int maxPowerW) {
        return sanitized(maxPowerW, Band.MIN_HZ, Band.MAX_HZ);
    }

    /** As {@link #sanitized(int)}, additionally limiting the carrier to the tuning range of the device. */
    public RadioSettings sanitized(int maxPowerW, double minHz, double maxHz) {
        double lo = Math.max(Band.MIN_HZ, Math.min(minHz, maxHz));
        double hi = Math.min(Band.MAX_HZ, Math.max(minHz, maxHz));
        double f = Double.isNaN(hz) ? Math.max(lo, Math.min(hi, DEFAULT.hz)) : Math.max(lo, Math.min(hi, hz));
        Mode m = mode.fitsOn(f) ? mode : fallbackMode(f);
        int p = Math.max(1, Math.min(maxPowerW, powerW));
        String cs = callsign.length() > 16 ? callsign.substring(0, 16) : callsign;
        return new RadioSettings(f, m, p, listening, Math.max(0, Math.min(40, squelchDb)), cs);
    }

    private static Mode fallbackMode(double f) {
        for (Mode m : new Mode[]{Mode.NFM, Mode.AM, Mode.SSB, Mode.DATA, Mode.CW}) if (m.fitsOn(f)) return m;
        return Mode.CW;
    }

    public RadioSettings withHz(double v) { return new RadioSettings(v, mode, powerW, listening, squelchDb, callsign); }
    public RadioSettings withMode(Mode v) { return new RadioSettings(hz, v, powerW, listening, squelchDb, callsign); }
    public RadioSettings withPower(int v) { return new RadioSettings(hz, mode, v, listening, squelchDb, callsign); }
    public RadioSettings withListening(boolean v) { return new RadioSettings(hz, mode, powerW, v, squelchDb, callsign); }
    public RadioSettings withCallsign(String v) { return new RadioSettings(hz, mode, powerW, listening, squelchDb, v); }
}
