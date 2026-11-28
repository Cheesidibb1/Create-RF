import os, re
p = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "java", "com", "createrf", "net", "RfPackets.java")
s = open(p, encoding="utf-8").read()
i = s.index("        public static final StreamCodec<RegistryFriendlyByteBuf, OpenTuner> CODEC")
j = s.index("        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }", i)
new = '''        public static final StreamCodec<RegistryFriendlyByteBuf, OpenTuner> CODEC = StreamCodec.of(
                (buf, v) -> {
                    BlockPos.STREAM_CODEC.encode(buf, v.pos);
                    buf.writeVarInt(v.trim);
                    buf.writeUtf(v.info, 4096);
                    buf.writeDouble(v.lo);
                    buf.writeDouble(v.hi);
                    buf.writeVarInt(v.gains.size());
                    for (float f : v.gains) buf.writeFloat(f);
                    buf.writeVarInt(v.marks.size());
                    for (double m : v.marks) buf.writeDouble(m);
                },
                buf -> {
                    BlockPos pos = BlockPos.STREAM_CODEC.decode(buf);
                    int trim = buf.readVarInt();
                    String info = buf.readUtf(4096);
                    double lo = buf.readDouble(), hi = buf.readDouble();
                    int n = Math.min(buf.readVarInt(), 512);
                    List<Float> gains = new ArrayList<>(n);
                    for (int k = 0; k < n; k++) gains.add(buf.readFloat());
                    int m = Math.min(buf.readVarInt(), 64);
                    List<Double> marks = new ArrayList<>(m);
                    for (int k = 0; k < m; k++) marks.add(buf.readDouble());
                    return new OpenTuner(pos, trim, info, lo, hi, gains, marks);
                });
'''
s = s[:i] + new + s[j:]
open(p, "w", encoding="utf-8").write(s)
print("ok")
