package com.createrf.registry;

import com.createrf.CreateRF;
import com.createrf.compat.create.AlternatorBlock;
import com.createrf.compat.create.AlternatorBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Content that only exists when Create is installed. Never touched unless {@code create} is loaded. */
public final class CreateRegistry {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(CreateRF.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(CreateRF.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, CreateRF.MODID);

    public static final DeferredBlock<AlternatorBlock> ALTERNATOR = BLOCKS.register("alternator",
            () -> new AlternatorBlock(BlockBehaviour.Properties.of().strength(3.0f, 6.0f).sound(SoundType.METAL).noOcclusion()));
    public static final DeferredItem<BlockItem> ALTERNATOR_ITEM = ITEMS.registerSimpleBlockItem("alternator", ALTERNATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AlternatorBlockEntity>> ALTERNATOR_BE = BLOCK_ENTITIES.register("alternator",
            () -> BlockEntityType.Builder.of(AlternatorBlockEntity::new, ALTERNATOR.get()).build(null));

    private CreateRegistry() {}

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
    }
}
