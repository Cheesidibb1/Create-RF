package com.createrf.registry;

import com.createrf.CreateRF;
import com.createrf.block.AntennaPartBlock;
import com.createrf.block.AntennaPartBlock.Part;
import com.createrf.block.RadioBlock;
import com.createrf.block.RadioBlockEntity;
import com.createrf.block.TunerBlock;
import com.createrf.block.TunerBlockEntity;
import com.createrf.item.SpectrumAnalyzerItem;
import com.createrf.item.WalkieTalkieItem;
import com.createrf.settings.RadioSettings;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import com.mojang.serialization.Codec;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRegistry {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(CreateRF.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(CreateRF.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, CreateRF.MODID);
    public static final DeferredRegister<DataComponentType<?>> COMPONENTS = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, CreateRF.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, CreateRF.MODID);

    // ---- data components ----
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<RadioSettings>> RADIO_SETTINGS = COMPONENTS.register("radio_settings",
            () -> DataComponentType.<RadioSettings>builder().persistent(RadioSettings.CODEC).networkSynchronized(RadioSettings.STREAM_CODEC).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> ENERGY = COMPONENTS.register("energy",
            () -> DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());

    private static BlockBehaviour.Properties metal() {
        return BlockBehaviour.Properties.of().strength(2.0f, 6.0f).sound(SoundType.METAL).noOcclusion();
    }

    // ---- blocks ----
    public static final DeferredBlock<RadioBlock> RADIO = BLOCKS.register("radio", () -> new RadioBlock(metal()));
    public static final DeferredBlock<TunerBlock> TUNER = BLOCKS.register("antenna_tuner", () -> new TunerBlock(metal()));
    public static final DeferredBlock<com.createrf.block.CoaxBlock> COAX = BLOCKS.register("antenna_coax", () -> new com.createrf.block.CoaxBlock(metal()));
    public static final DeferredBlock<AntennaPartBlock> MAST = BLOCKS.register("antenna_mast", () -> new AntennaPartBlock(Part.MAST, metal()));
    public static final DeferredBlock<com.createrf.block.MastLightBlock> MAST_LIGHT = BLOCKS.register("mast_light",
            () -> new com.createrf.block.MastLightBlock(metal().lightLevel(st -> st.getValue(com.createrf.block.MastLightBlock.LIT) ? 12 : 0)));
    public static final DeferredBlock<AntennaPartBlock> COIL = BLOCKS.register("antenna_coil", () -> new AntennaPartBlock(Part.COIL, metal()));
    public static final DeferredBlock<AntennaPartBlock> RADIAL = BLOCKS.register("antenna_radial", () -> new AntennaPartBlock(Part.RADIAL, metal()));
    public static final DeferredBlock<AntennaPartBlock> ELEMENT = BLOCKS.register("antenna_element", () -> new AntennaPartBlock(Part.ELEMENT, metal()));
    public static final DeferredBlock<AntennaPartBlock> HELIX = BLOCKS.register("antenna_helix", () -> new AntennaPartBlock(Part.HELIX, metal()));
    public static final DeferredBlock<AntennaPartBlock> DISCONE = BLOCKS.register("antenna_discone", () -> new AntennaPartBlock(Part.DISCONE, metal()));
    public static final DeferredBlock<AntennaPartBlock> LOOP = BLOCKS.register("antenna_loop", () -> new AntennaPartBlock(Part.LOOP, metal()));
    public static final DeferredBlock<AntennaPartBlock> PATCH = BLOCKS.register("antenna_patch", () -> new AntennaPartBlock(Part.PATCH, metal()));
    public static final DeferredBlock<AntennaPartBlock> ARRAY = BLOCKS.register("antenna_array", () -> new AntennaPartBlock(Part.ARRAY, metal()));
    public static final DeferredBlock<AntennaPartBlock> HORN = BLOCKS.register("antenna_horn", () -> new AntennaPartBlock(Part.HORN, metal()));
    public static final DeferredBlock<AntennaPartBlock> GROUND_DIPOLE = BLOCKS.register("antenna_ground_dipole", () -> new AntennaPartBlock(Part.GROUND_DIPOLE, metal()));
    public static final DeferredBlock<AntennaPartBlock> DISH = BLOCKS.register("antenna_dish", () -> new AntennaPartBlock(Part.DISH, metal()));

    // ---- items ----
    public static final DeferredItem<BlockItem> RADIO_ITEM = ITEMS.registerSimpleBlockItem("radio", RADIO);
    public static final DeferredItem<BlockItem> TUNER_ITEM = ITEMS.registerSimpleBlockItem("antenna_tuner", TUNER);
    public static final DeferredItem<BlockItem> COAX_ITEM = ITEMS.registerSimpleBlockItem("antenna_coax", COAX);
    public static final DeferredItem<BlockItem> MAST_ITEM = ITEMS.registerSimpleBlockItem("antenna_mast", MAST);
    public static final DeferredItem<BlockItem> MAST_LIGHT_ITEM = ITEMS.registerSimpleBlockItem("mast_light", MAST_LIGHT);
    public static final DeferredItem<BlockItem> COIL_ITEM = ITEMS.registerSimpleBlockItem("antenna_coil", COIL);
    public static final DeferredItem<BlockItem> RADIAL_ITEM = ITEMS.registerSimpleBlockItem("antenna_radial", RADIAL);
    public static final DeferredItem<BlockItem> ELEMENT_ITEM = ITEMS.registerSimpleBlockItem("antenna_element", ELEMENT);
    public static final DeferredItem<BlockItem> DISH_ITEM = ITEMS.registerSimpleBlockItem("antenna_dish", DISH);
    public static final DeferredItem<BlockItem> HELIX_ITEM = ITEMS.registerSimpleBlockItem("antenna_helix", HELIX);
    public static final DeferredItem<BlockItem> DISCONE_ITEM = ITEMS.registerSimpleBlockItem("antenna_discone", DISCONE);
    public static final DeferredItem<BlockItem> LOOP_ITEM = ITEMS.registerSimpleBlockItem("antenna_loop", LOOP);
    public static final DeferredItem<BlockItem> ARRAY_ITEM = ITEMS.registerSimpleBlockItem("antenna_array", ARRAY);
    public static final DeferredItem<BlockItem> HORN_ITEM = ITEMS.registerSimpleBlockItem("antenna_horn", HORN);
    public static final DeferredItem<BlockItem> GROUND_DIPOLE_ITEM = ITEMS.registerSimpleBlockItem("antenna_ground_dipole", GROUND_DIPOLE);
    public static final DeferredItem<BlockItem> PATCH_ITEM = ITEMS.registerSimpleBlockItem("antenna_patch", PATCH);
    public static final DeferredItem<com.createrf.item.GroundWireItem> GROUND_WIRE = ITEMS.register("ground_wire",
            () -> new com.createrf.item.GroundWireItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<WalkieTalkieItem> WALKIE = ITEMS.register("walkie_talkie",
            () -> new WalkieTalkieItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<com.createrf.item.NodeProgrammerItem> PROGRAMMER = ITEMS.register("node_programmer",
            () -> new com.createrf.item.NodeProgrammerItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<SpectrumAnalyzerItem> ANALYZER = ITEMS.register("spectrum_analyzer",
            () -> new SpectrumAnalyzerItem(new Item.Properties().stacksTo(1)));

    public static final DeferredItem<com.createrf.item.RfGogglesItem> GOGGLES = ITEMS.register("rf_goggles",
            () -> new com.createrf.item.RfGogglesItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<com.createrf.item.PathMapItem> PATH_MAP = ITEMS.register("path_map",
            () -> new com.createrf.item.PathMapItem(new Item.Properties().stacksTo(1)));

    // ---- block entities ----
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RadioBlockEntity>> RADIO_BE = BLOCK_ENTITIES.register("radio",
            () -> BlockEntityType.Builder.of(RadioBlockEntity::new, RADIO.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TunerBlockEntity>> TUNER_BE = BLOCK_ENTITIES.register("antenna_tuner",
            () -> BlockEntityType.Builder.of(TunerBlockEntity::new, TUNER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.createrf.block.GroundElectrodeBlockEntity>> GROUND_ELECTRODE_BE = BLOCK_ENTITIES.register("ground_electrode",
            () -> BlockEntityType.Builder.of(com.createrf.block.GroundElectrodeBlockEntity::new, GROUND_DIPOLE.get()).build(null));

    // ---- creative tab ----
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.createrf"))
                    .icon(() -> new ItemStack(WALKIE.get()))
                    .displayItems((params, out) -> {
                        out.accept(RADIO_ITEM.get());
                        ItemStack w = new ItemStack(WALKIE.get());
                        w.set(ENERGY.get(), WalkieTalkieItem.CAPACITY);
                        out.accept(w);
                        out.accept(ANALYZER.get());
                        out.accept(GOGGLES.get());
                        out.accept(PATH_MAP.get());
                        out.accept(PROGRAMMER.get());
                        out.accept(TUNER_ITEM.get());
                        out.accept(COAX_ITEM.get());
                        out.accept(MAST_ITEM.get());
                        out.accept(MAST_LIGHT_ITEM.get());
                        out.accept(COIL_ITEM.get());
                        out.accept(RADIAL_ITEM.get());
                        out.accept(ELEMENT_ITEM.get());
                        out.accept(DISH_ITEM.get());
                        out.accept(HELIX_ITEM.get());
                        out.accept(DISCONE_ITEM.get());
                        out.accept(LOOP_ITEM.get());
                        out.accept(PATCH_ITEM.get());
                        out.accept(ARRAY_ITEM.get());
                        out.accept(HORN_ITEM.get());
                        out.accept(GROUND_DIPOLE_ITEM.get());
                        out.accept(GROUND_WIRE.get());
                        if (net.neoforged.fml.ModList.get().isLoaded("create")) out.accept(CreateRegistry.ALTERNATOR_ITEM.get());
                    }).build());

    private ModRegistry() {}

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        COMPONENTS.register(bus);
        TABS.register(bus);
    }
}
