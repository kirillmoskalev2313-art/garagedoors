package com.example.garagedoors;

import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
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

    public static final RegistryObject<Block> DOOR = BLOCKS.register("garage_door", () -> new GarageDoorBlock(
            BlockBehaviour.Properties.of().strength(4F, 8F).sound(SoundType.METAL).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
    public static final RegistryObject<Block> LEAF = BLOCKS.register("garage_leaf", () -> new GarageLeafBlock(
            BlockBehaviour.Properties.of().strength(4F, 8F).sound(SoundType.METAL).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).noLootTable()));
    public static final RegistryObject<Item> DOOR_ITEM = ITEMS.register("garage_door",
            () -> new BlockItem(DOOR.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<GarageDoorEntity>> DOOR_TILE = TILES.register("garage_door",
            () -> BlockEntityType.Builder.of(GarageDoorEntity::new, DOOR.get()).build(null));

    public GarageDoors() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        BLOCKS.register(bus);
        ITEMS.register(bus);
        TILES.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) e.accept(DOOR_ITEM);
        });
    }

    @Mod.EventBusSubscriber(modid = ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class Client {
        @SubscribeEvent
        public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
            e.registerBlockEntityRenderer(DOOR_TILE.get(), c -> new GarageDoorRenderer());
        }
    }
}
