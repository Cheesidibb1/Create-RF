package com.createrf.block;

import com.createrf.Config;
import com.createrf.compat.Frames;
import com.createrf.registry.ModRegistry;
import com.createrf.rf.AntennaAssembly;
import com.createrf.rf.AntennaSpec;
import com.createrf.rf.LinkResult;
import com.createrf.rf.Mode;
import com.createrf.rf.RfNetwork;
import com.createrf.settings.RadioSettings;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.energy.IEnergyStorage;

/** A one-block radio: transceiver with a speaker, FE buffer, comparator output and a computer-facing event bus. */
public class RadioBlockEntity extends BlockEntity implements RfNetwork.Receiver {
    public static final int CAPACITY = 100_000;

    public record Incoming(String sender, String text, double hz, Mode mode, double snrDb, double rssiDbm, boolean clean) {}

    private RadioSettings settings = RadioSettings.DEFAULT.withCallsign("RADIO");
    private int energy;
    private double lastSnr = -100;
    private long lastRxTick = -1000;
    private String lastText = "";
    private String lastSender = "";

    /** Listeners (e.g. CC: Tweaked peripherals) notified for every decoded message. */
    public final List<Consumer<Incoming>> listeners = new CopyOnWriteArrayList<>();

    public final IEnergyStorage storage = new IEnergyStorage() {
        @Override public int receiveEnergy(int max, boolean sim) {
            int v = Math.min(max, CAPACITY - energy);
            if (!sim && v > 0) { energy += v; setChanged(); }
            return v;
        }
        @Override public int extractEnergy(int max, boolean sim) { return 0; }
        @Override public int getEnergyStored() { return energy; }
        @Override public int getMaxEnergyStored() { return CAPACITY; }
        @Override public boolean canExtract() { return false; }
        @Override public boolean canReceive() { return true; }
    };

    public RadioBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.RADIO_BE.get(), pos, state);
    }

    // ---- lifecycle --------------------------------------------------------------------------------------------

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel) RfNetwork.register(this);
    }

    @Override
    public void setRemoved() {
        if (level instanceof ServerLevel) RfNetwork.unregister(this);
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        if (level instanceof ServerLevel) RfNetwork.unregister(this);
        super.onChunkUnloaded();
    }

    public void serverTick() {
        if (level == null) return;
        if (signal() == 0 && lastSnr > -90 && level.getGameTime() - lastRxTick > 60) {
            lastSnr = -100;
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    // ---- state ------------------------------------------------------------------------------------------------

    public RadioSettings settings() { return settings; }

    public void setSettings(RadioSettings s) {
        this.settings = s.sanitized(Config.RADIO_MAX_WATTS.get());
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    /** Game tick of the last radar pulse (throttle for CC pulse()). */
    public long lastPulseTick = -100;
    public long lastDetectTick = -100;

    public boolean consume(int fe) {
        if (!Config.REQUIRE_ENERGY.get()) return true;
        if (energy < fe) return false;
        energy -= fe;
        setChanged();
        return true;
    }

    public int energy() { return energy; }
    public void setEnergy(int e) { energy = Mth.clamp(e, 0, CAPACITY); setChanged(); }
    public String lastText() { return lastText; }
    public String lastSender() { return lastSender; }
    public double lastSnr() { return lastSnr; }

    /** 0-15 comparator strength from the last received SNR (0 when idle). */
    public int signal() {
        if (level == null || level.getGameTime() - lastRxTick > 60) return 0;
        return Mth.clamp((int) Math.round((lastSnr + 5) / 3.0), 1, 15);
    }

    public boolean powered() {
        return !Config.REQUIRE_ENERGY.get() || energy > 0;
    }

    // ---- transmit ---------------------------------------------------------------------------------------------

    public final List<Double> extraListen = new CopyOnWriteArrayList<>();

    @Override public List<Double> extraListenHz() { return extraListen; }

    public boolean transmit(String text, @Nullable Player who) {
        return transmit(text, who, 0);
    }

    /** Transmits on {@code hzOverride} (when above 0) instead of the tuned frequency. */
    public boolean transmit(String text, @Nullable Player who, double hzOverride) {
        if (!(level instanceof ServerLevel sl)) return false;
        int cost = settings.powerW() * 20;
        if (Config.REQUIRE_ENERGY.get()) {
            if (energy < cost) {
                if (who != null) who.displayClientMessage(Component.translatable("message.createrf.no_power"), true);
                return false;
            }
            energy -= cost;
            setChanged();
        }
        AntennaSpec ant = AntennaAssembly.scan(level, worldPosition);
        String cs = settings.callsign().isEmpty() ? (who != null ? who.getGameProfile().getName() : "RADIO") : settings.callsign();
        int n = RfNetwork.transmit(new RfNetwork.Transmission(this, cs, sl, ant, ant.phaseCentre, hzOverride > 0 ? hzOverride : settings.hz(), settings.mode(),
                settings.powerW(), sl.getGameTime()), text);
        if (who != null) who.displayClientMessage(Component.translatable("message.createrf.sent", n), true);
        return true;
    }

    // ---- receiver ---------------------------------------------------------------------------------------------

    @Override public ServerLevel rxLevel() { return (ServerLevel) level; }
    @Override public AntennaSpec rxAntenna() { return AntennaAssembly.scan(level, worldPosition); }
    @Override public RadioSettings rxSettings() { return settings; }
    @Override public boolean canReceive() { return settings.listening() && powered() && !isRemoved(); }
    @Override public Object rxToken() { return this; }

    @Override
    public void deliver(RfNetwork.Transmission tx, LinkResult link, String text, boolean clean) {
        lastSnr = link.snrDb;
        lastRxTick = level.getGameTime();
        lastText = text;
        lastSender = tx.callsign();
        setChanged();
        level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        Vec3 c = Vec3.atCenterOf(worldPosition);
        Component msg = RfNetwork.format(tx, link, text, clean);
        for (ServerPlayer p : ((ServerLevel) level).players()) {
            if (p.distanceToSqr(c) < 24 * 24) p.sendSystemMessage(msg);
        }
        Incoming in = new Incoming(tx.callsign(), text, tx.hz(), tx.mode(), link.snrDb, link.rxDbm, clean);
        for (Consumer<Incoming> l : listeners) l.accept(in);
    }

    // ---- persistence ------------------------------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.saveAdditional(tag, lookup);
        RadioSettings.CODEC.encodeStart(NbtOps.INSTANCE, settings).result().ifPresent(t -> tag.put("Settings", t));
        tag.putInt("Energy", energy);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider lookup) {
        super.loadAdditional(tag, lookup);
        if (tag.contains("Settings")) {
            RadioSettings.CODEC.parse(NbtOps.INSTANCE, tag.get("Settings")).result().ifPresent(s -> settings = s);
        }
        energy = tag.getInt("Energy");
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder b) {
        super.collectImplicitComponents(b);
        b.set(ModRegistry.RADIO_SETTINGS.get(), settings);
        b.set(ModRegistry.ENERGY.get(), energy);
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput in) {
        super.applyImplicitComponents(in);
        RadioSettings s = in.get(ModRegistry.RADIO_SETTINGS.get());
        if (s != null) settings = s;
        Integer e = in.get(ModRegistry.ENERGY.get());
        if (e != null) energy = e;
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove("Settings");
        tag.remove("Energy");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider lookup) {
        return saveWithoutMetadata(lookup);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    public Level lvl() { return level; }
}
