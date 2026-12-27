package com.voidtitan;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import software.bernie.geckolib.GeckoLib;

@Mod(VoidTitanMod.ID)
public class VoidTitanMod {
    public static final String ID = "voidtitan";
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    public static final RegistryObject<EntityType<VoidTitanEntity>> TITAN = ENTITIES.register("void_titan",
            () -> EntityType.Builder.of(VoidTitanEntity::new, MobCategory.MONSTER)
                    .sized(8F, 20F).clientTrackingRange(16).fireImmune().build("void_titan"));
    public static final RegistryObject<Item> EGG = ITEMS.register("void_titan_spawn_egg",
            () -> new ForgeSpawnEggItem(TITAN, 0x15121C, 0x9B30FF, new Item.Properties()));

    public static final ForgeConfigSpec CONFIG;
    public static final ForgeConfigSpec.IntValue HEIGHT;
    public static final ForgeConfigSpec.DoubleValue BEAM_DAMAGE;
    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        HEIGHT = b.comment("Height in blocks").defineInRange("height", 24, 6, 90);
        BEAM_DAMAGE = b.defineInRange("beamDamage", 8.0, 0.0, 1000.0);
        CONFIG = b.build();
    }

    public VoidTitanMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        GeckoLib.initialize();
        ENTITIES.register(bus);
        ITEMS.register(bus);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(TITAN.get(), VoidTitanEntity.attributes().build()));
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.SPAWN_EGGS) e.accept(EGG);
        });
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, CONFIG);
    }
}
