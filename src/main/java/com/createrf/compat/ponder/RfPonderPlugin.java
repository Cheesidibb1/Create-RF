package com.createrf.compat.ponder;

import com.createrf.CreateRF;
import com.createrf.registry.ModRegistry;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.registration.PonderTagRegistrationHelper;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.resources.ResourceLocation;

/**
 * Ponder integration (Create ships Ponder; it also works standalone). Loaded only when the "ponder" mod is present.
 * Hold W over any Create RF item or block to see how it works.
 */
public class RfPonderPlugin implements PonderPlugin {
    public static final ResourceLocation TAG = ResourceLocation.fromNamespaceAndPath(CreateRF.MODID, "radio_frequency");

    public static void register() {
        PonderIndex.addPlugin(new RfPonderPlugin());
    }

    @Override
    public String getModId() {
        return CreateRF.MODID;
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(CreateRF.MODID, path);
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(id("radio")).addStoryBoard("radio", RfScenes::radio, TAG)
                .addStoryBoard("link", RfScenes::link, TAG);
        helper.forComponents(id("antenna_mast"), id("antenna_coil"), id("antenna_radial"), id("antenna_coax"))
                .addStoryBoard("antenna_basics", RfScenes::antennaBasics, TAG);
        helper.forComponents(id("antenna_tuner")).addStoryBoard("tuner", RfScenes::tuner, TAG)
                .addStoryBoard("antenna_basics", RfScenes::antennaBasics, TAG);
        helper.forComponents(id("antenna_element")).addStoryBoard("yagi", RfScenes::yagi, TAG);
        helper.forComponents(id("antenna_dish")).addStoryBoard("dish", RfScenes::dish, TAG)
                .addStoryBoard("diy_radar", RfScenes::diyRadar, TAG);
        helper.forComponents(id("antenna_helix"), id("antenna_discone"), id("antenna_loop"), id("antenna_patch"), id("antenna_array"), id("antenna_horn"))
                .addStoryBoard("more_antennas", RfScenes::moreAntennas, TAG);
        helper.forComponents(id("antenna_ground_dipole"), id("ground_wire")).addStoryBoard("ground_dipole", RfScenes::groundDipole, TAG);
        helper.forComponents(id("node_programmer")).addStoryBoard("diy_radar", RfScenes::nodeEditor, TAG);
        helper.forComponents(id("walkie_talkie")).addStoryBoard("station", RfScenes::walkie, TAG);
        helper.forComponents(id("spectrum_analyzer")).addStoryBoard("station", RfScenes::analyzer, TAG);
    }

    @Override
    public void registerTags(PonderTagRegistrationHelper<ResourceLocation> helper) {
        helper.registerTag(TAG)
                .addToIndex()
                .item(ModRegistry.WALKIE.get())
                .title("Radio Frequency")
                .description("Radios, antennas and instruments that simulate real radio propagation")
                .register();
        helper.addToTag(TAG)
                .add(id("radio")).add(id("walkie_talkie")).add(id("spectrum_analyzer")).add(id("antenna_tuner"))
                .add(id("antenna_coax")).add(id("antenna_mast")).add(id("antenna_coil")).add(id("antenna_radial"))
                .add(id("antenna_element")).add(id("antenna_dish"))
                .add(id("node_programmer")).add(id("antenna_helix")).add(id("antenna_discone")).add(id("antenna_loop")).add(id("antenna_patch")).add(id("antenna_array")).add(id("antenna_horn")).add(id("antenna_ground_dipole")).add(id("ground_wire"));
    }
}
