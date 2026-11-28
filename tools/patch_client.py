import os
p = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "java", "com", "createrf", "client", "ClientSetup.java")
s = open(p, encoding="utf-8").read()
s = s.replace("import net.neoforged.neoforge.client.event.ClientTickEvent;",
              "import net.neoforged.fml.ModList;\nimport net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;\nimport net.neoforged.neoforge.client.event.ClientTickEvent;")
s = s.replace("        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(PTT));",
              """        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(PTT));
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() -> {
            if (ModList.get().isLoaded("ponder")) {
                try {
                    com.createrf.compat.ponder.RfPonderPlugin.register();
                } catch (Throwable t) {
                    CreateRF.LOGGER.warn("Ponder is present but the Create RF scenes could not be registered: {}", t.toString());
                }
            }
        }));""")
open(p, "w", encoding="utf-8").write(s)
print("ok")
