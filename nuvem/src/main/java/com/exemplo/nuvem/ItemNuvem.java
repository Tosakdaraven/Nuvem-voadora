package com.exemplo.nuvem;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class ItemNuvem extends Item {
    public ItemNuvem(Properties propriedades) {
        super(propriedades);
    }

    @Override
    public InteractionResult useOn(UseOnContext contexto) {
        Level mundo = contexto.getLevel();
        if (!mundo.isClientSide) {
            Vec3 ponto = contexto.getClickLocation();
            Nuvem nuvem = NuvemMod.NUVEM.get().create(mundo);
            if (nuvem == null) return InteractionResult.FAIL;
            nuvem.moveTo(ponto.x, ponto.y + 0.4, ponto.z,
                    contexto.getPlayer() == null ? 0 : contexto.getPlayer().getYRot(), 0);
            mundo.addFreshEntity(nuvem);
            contexto.getItemInHand().shrink(1);
        }
        return InteractionResult.sidedSuccess(mundo.isClientSide);
    }
}
