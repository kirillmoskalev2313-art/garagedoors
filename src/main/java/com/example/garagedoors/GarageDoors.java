package com.example.garagedoors;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(GarageDoors.ID)
public class GarageDoors {
    public static final String ID = "garagedoors";
    static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ID);
    static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    static final DeferredRegister<BlockEntityType<?>> TILES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ID);
    static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    private static BlockBehaviour.Properties metal() {
        return BlockBehaviour.Properties.of().strength(4F, 8F).sound(SoundType.METAL).noOcclusion()
                .pushReaction(PushReaction.BLOCK);
    }

    public static final RegistryObject<Block> DOOR = BLOCKS.register("garage_door",
            () -> new GarageDoorBlock(metal().randomTicks()));
    public static final RegistryObject<Block> LEAF = BLOCKS.register("garage_leaf",
            () -> new GarageLeafBlock(metal().noLootTable()));
    /** Не ставится в мир: хранит модели для отрисовки. */
    public static final RegistryObject<Block> PARTS = BLOCKS.register("garage_parts",
            () -> new PartsBlock(metal().noLootTable()));
    public static final RegistryObject<Block> DUPLICATOR = BLOCKS.register("key_duplicator",
            () -> new DuplicatorBlock(metal()));

    public static final RegistryObject<Item> DOOR_ITEM = ITEMS.register("garage_door",
            () -> new BlockItem(DOOR.get(), new Item.Properties()));
    public static final RegistryObject<Item> DUPLICATOR_ITEM = ITEMS.register("key_duplicator",
            () -> new BlockItem(DUPLICATOR.get(), new Item.Properties()));
    public static final RegistryObject<Item> PADLOCK = ITEMS.register("padlock",
            () -> new CodedItem(new Item.Properties().stacksTo(16)));
    public static final RegistryObject<Item> KEY = ITEMS.register("key",
            () -> new CodedItem(new Item.Properties().stacksTo(16)));
    public static final RegistryObject<Item> LOCKPICK = ITEMS.register("lockpick",
            () -> new Item(new Item.Properties().stacksTo(16)));
    public static final RegistryObject<Item> WIRE_BRUSH = ITEMS.register("wire_brush",
            () -> new Item(new Item.Properties().durability(64)));
    public static final RegistryObject<Item> PAINT_BRUSH = ITEMS.register("paint_brush",
            () -> new PaintBrushItem(new Item.Properties().durability(128)));

    public static final RegistryObject<BlockEntityType<GarageDoorEntity>> DOOR_TILE = TILES.register("garage_door",
            () -> BlockEntityType.Builder.of(GarageDoorEntity::new, DOOR.get()).build(null));

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.garagedoors"))
            .icon(() -> new ItemStack(DOOR_ITEM.get()))
            .displayItems((params, out) -> {
                for (RegistryObject<Item> item : ITEMS.getEntries()) out.accept(item.get());
            }).build());

    public GarageDoors() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        BLOCKS.register(bus);
        ITEMS.register(bus);
        TILES.register(bus);
        TABS.register(bus);
        Net.register();
    }

    @Mod.EventBusSubscriber(modid = ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class Client {
        @SubscribeEvent
        public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
            e.registerBlockEntityRenderer(DOOR_TILE.get(), c -> new GarageDoorRenderer());
        }
    }
}
