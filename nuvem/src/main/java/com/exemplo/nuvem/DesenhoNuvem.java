package com.exemplo.nuvem;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Nuvem fofa feita de bolhas que respiram, inclinam e esticam ao voar. */
public class DesenhoNuvem extends EntityRenderer<Nuvem> {
    private static final ResourceLocation BRANCO = new ResourceLocation(NuvemMod.MODID, "textures/entity/branco.png");
    // x, y, z, raio
    private static final float[][] BOLHAS = {
            {0, 0.32F, 0, 0.55F}, {0.55F, 0.28F, 0.15F, 0.40F}, {-0.55F, 0.28F, 0.1F, 0.42F},
            {0.3F, 0.30F, 0.55F, 0.36F}, {-0.3F, 0.30F, 0.55F, 0.38F}, {0.35F, 0.26F, -0.5F, 0.38F},
            {-0.35F, 0.28F, -0.52F, 0.40F}, {0, 0.24F, -0.85F, 0.28F}, {0.85F, 0.22F, -0.15F, 0.24F},
            {-0.85F, 0.22F, -0.15F, 0.25F}, {0, 0.24F, 0.8F, 0.3F}};

    public DesenhoNuvem(EntityRendererProvider.Context contexto) {
        super(contexto);
        this.shadowRadius = 0.8F;
    }

    @Override
    public void render(Nuvem nuvem, float giro, float parcial, PoseStack pose, MultiBufferSource buffers, int luz) {
        float tempo = nuvem.tickCount + parcial;
        float velocidade = (float) Math.min(1.4, Math.hypot(nuvem.getX() - nuvem.xo, nuvem.getZ() - nuvem.zo));
        float curva = Mth.clamp(Mth.wrapDegrees(nuvem.getYRot() - nuvem.yRotO), -10, 10);

        pose.pushPose();
        pose.translate(0, Mth.sin(tempo * 0.1F) * 0.06F, 0); // flutua
        pose.mulPose(Axis.YP.rotationDegrees(-giro));
        pose.mulPose(Axis.XP.rotationDegrees(velocidade * 10));
        pose.mulPose(Axis.ZP.rotationDegrees(curva * 1.5F));
        pose.scale(1 - velocidade * 0.08F, 1 - velocidade * 0.05F, 1 + velocidade * 0.18F);

        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(BRANCO));
        for (int i = 0; i < BOLHAS.length; i++) {
            float[] b = BOLHAS[i];
            float raio = b[3] * (1 + Mth.sin(tempo * 0.13F + i * 1.7F) * 0.08F);
            float balanco = Mth.sin(tempo * 0.09F + i * 2.3F) * 0.04F;
            bolha(pose, vc, b[0] + balanco, b[1] + balanco * 0.5F, b[2], raio, luz);
        }
        // fiapos que se soltam atrás quando está rápida
        for (int i = 0; i < 4 && velocidade > 0.1F; i++) {
            float fase = (tempo * 0.07F + i * 0.25F) % 1;
            bolha(pose, vc, Mth.sin(i * 2.5F) * 0.4F, 0.25F, -0.9F - fase * 1.4F,
                    0.22F * (1 - fase) * Math.min(1, velocidade * 2), luz);
        }
        pose.popPose();
        super.render(nuvem, giro, parcial, pose, buffers, luz);
    }

    private void bolha(PoseStack pose, VertexConsumer vc, float x, float y, float z, float raio, int luz) {
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        int lat = 8, lon = 12;
        for (int i = 0; i < lat; i++) {
            for (int j = 0; j < lon; j++) {
                int[][] cantos = {{i, j}, {i + 1, j}, {i + 1, j + 1}, {i, j + 1}};
                for (int[] c : cantos) {
                    float a = Mth.PI * c[0] / lat, o = Mth.TWO_PI * c[1] / lon;
                    float nx = Mth.sin(a) * Mth.cos(o), ny = Mth.cos(a), nz = Mth.sin(a) * Mth.sin(o);
                    float sombra = 0.84F + 0.16F * Math.max(0, ny); // base levemente azulada
                    int r = (int) (255 * sombra), g = (int) (255 * Math.min(1, sombra + 0.03F));
                    vc.vertex(m, x + nx * raio, y + ny * raio * 0.75F, z + nz * raio)
                            .color(r, g, 255, 255).uv(0.5F, 0.5F).overlayCoords(OverlayTexture.NO_OVERLAY)
                            .uv2(luz).normal(n, 0, 1, 0).endVertex();
                }
            }
        }
    }

    @Override
    public ResourceLocation getTextureLocation(Nuvem nuvem) {
        return BRANCO;
    }
}
