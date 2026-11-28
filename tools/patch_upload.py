import os
root = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "java", "com", "createrf")
def ed(p, pairs):
    p = os.path.join(root, p)
    s = open(p, encoding="utf-8").read()
    for o, n in pairs:
        if o not in s: raise SystemExit("NF " + p + " " + o[:70])
        s = s.replace(o, n, 1)
    open(p, "w", encoding="utf-8").write(s)

open(os.path.join(root, "nodes", "ProgramStore.java"), "w", encoding="utf-8").write('''package com.createrf.nodes;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Programs sent from the node editor, fetched by computers through the radio peripheral. This avoids pasting code into
 * a CC terminal, whose paste packet is size limited.
 */
public final class ProgramStore {
    private static final Map<String, String> PROGRAMS = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, String> e) {
            return size() > 64;
        }
    };

    private ProgramStore() {}

    public static synchronized void put(String name, String code) {
        PROGRAMS.put(name, code);
    }

    public static synchronized String get(String name) {
        return PROGRAMS.get(name);
    }
}
''')

ed("net/RfPackets.java", [
 ("    /** One antenna beam to draw:", '''    /** A node-editor program for computers to fetch with radio.getProgram(name). */
    public record UploadProgram(String name, String code) implements CustomPacketPayload {
        public static final Type<UploadProgram> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(CreateRF.MODID, "upload_program"));
        public static final StreamCodec<RegistryFriendlyByteBuf, UploadProgram> CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(64), UploadProgram::name, ByteBufCodecs.stringUtf8(30000), UploadProgram::code, UploadProgram::new);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** One antenna beam to draw:'''),
 ("        r.playToServer(Update.TYPE,", "        r.playToServer(UploadProgram.TYPE, UploadProgram.CODEC, (u, ctx) -> ctx.enqueueWork(() -> com.createrf.nodes.ProgramStore.put(u.name(), u.code())));\n        r.playToServer(Update.TYPE,"),
])

ed("compat/cc/RadioPeripheral.java", [
 ("    /** The best directional radar aperture", '''    /** Program sent from the Create RF node editor under this name. Run it with: load(radio.getProgram("name"))() */
    @LuaFunction
    public final String getProgram(String name) throws LuaException {
        String code = com.createrf.nodes.ProgramStore.get(name);
        if (code == null) throw new LuaException("no program named " + name + ": press Send in the node editor first");
        return code;
    }

    /** The best directional radar aperture'''),
])

ed("client/NodeEditorScreen.java", [
 ('x = button("Copy Lua", x, 62, b -> copyLua());', 'x = button("Send to PC", x, 70, b -> copyLua());'),
 ('''        Minecraft.getInstance().keyboardHandler.setClipboard(oneLine);
        status = "Copied as one line (CC pastes only one line). In a CC computer: edit " + safeName() + ", then Ctrl+V";''',
  '''        String full = code.length() > 30000 ? code.substring(0, 30000) : code;
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(new com.createrf.net.RfPackets.UploadProgram(safeName(), full));
        String stub = "load(peripheral.find(\\"rf_radio\\").getProgram(\\"" + safeName() + "\\"))()";
        Minecraft.getInstance().keyboardHandler.setClipboard(stub);
        status = "Sent. Stub copied: on a CC computer run edit " + safeName() + ", Ctrl+V, save, then run it. Press Send again after changes.";'''),
])
ed("item/SpectrumAnalyzerItem.java", [
 ("    public InteractionResult useOn(UseOnContext ctx) {\n", "    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext ctx) {\n"),
])
print("ok")
