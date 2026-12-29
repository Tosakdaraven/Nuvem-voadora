package com.exemplo.nuvem;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

public final class Cliente {
    @Mod.EventBusSubscriber(modid = NuvemMod.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Registro {
        @SubscribeEvent
        public static void desenhos(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(NuvemMod.NUVEM.get(), DesenhoNuvem::new);
        }
    }

    @Mod.EventBusSubscriber(modid = NuvemMod.MODID, value = Dist.CLIENT)
    public static final class Teclas {
        @SubscribeEvent
        public static void aoPassarTick(TickEvent.ClientTickEvent event) {
            Minecraft mc = Minecraft.getInstance();
            if (event.phase != TickEvent.Phase.START || mc.player == null) return;
            if (mc.player.getVehicle() instanceof Nuvem nuvem) {
                nuvem.subindo = mc.options.keyJump.isDown();
                nuvem.turbo = mc.options.keySprint.isDown();
            }
        }
    }
}
