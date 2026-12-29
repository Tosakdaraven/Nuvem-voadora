package com.exemplo.nuvem;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(NuvemMod.MODID)
public class NuvemMod {
    public static final String MODID = "nuvem";

    private static final DeferredRegister<EntityType<?>> ENTIDADES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);
    private static final DeferredRegister<Item> ITENS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);

    public static final RegistryObject<EntityType<Nuvem>> NUVEM = ENTIDADES.register("nuvem",
            () -> EntityType.Builder.<Nuvem>of(Nuvem::new, MobCategory.MISC)
                    .sized(1.8F, 0.7F).clientTrackingRange(10).updateInterval(2).build("nuvem"));
    public static final RegistryObject<Item> ITEM = ITENS.register("nuvem",
            () -> new ItemNuvem(new Item.Properties().stacksTo(1)));

    public NuvemMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTIDADES.register(bus);
        ITENS.register(bus);
        bus.addListener(this::aoMontarAbas);
    }

    private void aoMontarAbas(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) event.accept(ITEM);
    }
}
