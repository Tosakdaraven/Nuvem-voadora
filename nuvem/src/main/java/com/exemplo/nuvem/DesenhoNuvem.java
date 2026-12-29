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
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Nuvem fofa feita de bolhas que respiram, inclinam e esticam ao voar. */
public class DesenhoNuvem extends EntityRenderer<Nuvem> {
    private static final ResourceLocation BRANCO = new ResourceLocation(NuvemMod.MODID, "textures/entity/branco.png");
    private static final ResourceLocation FUMACA = new ResourceLocation(NuvemMod.MODID, "textures/entity/fumaca.png");
    // x, y, z, raio
    private static final float[][] BOLHAS = {
            {0, 0.32F, 0, 0.55F}, {0.55F, 0.28F, 0.15F, 0.40F}, {-0.55F, 0.28F, 0.1F, 0.42F},
            {0.3F, 0.30F, 0.55F, 0.36F}, {-0.3F, 0.30F, 0.55F, 0.38F}, {0.35F, 0.26F, -0.5F, 0.38F},
            {-0.35F, 0.28F, -0.52F, 0.40F}, {0, 0.24F, -0.85F, 0.28F}, {0.85F, 0.22F, -0.15F, 0.24F},
            {-0.85F, 0.22F, -0.15F, 0.25F}, {0, 0.24F, 0.8F, 0.3F}};

    /** Um sopro da fumaca amarela: onde nasceu, para onde deriva e quando. */
    private record Sopro(Vec3 pos, Vec3 deriva, int nascimento, int semente) {
    }

    /** Rastro desenhado por nós, sem usar as partículas padrão do jogo. */
    private static final Map<Integer, Deque<Sopro>> RASTROS = new HashMap<>();
    private static final Map<Integer, Integer> ULTIMO_TICK = new HashMap<>();
    private static final int VIDA_RASTRO = 38;

    public DesenhoNuvem(EntityRendererProvider.Context contexto) {
        super(contexto);
        this.shadowRadius = 0.8F;
    }

    @Override
    public void render(Nuvem nuvem, float giro, float parcial, PoseStack pose, MultiBufferSource buffers, int luz) {
        float tempo = nuvem.tickCount + parcial;
        float velocidade = (float) Math.min(1.4, Math.hypot(nuvem.getX() - nuvem.xo, nuvem.getZ() - nuvem.zo));
        float curva = Mth.clamp(Mth.wrapDegrees(nuvem.getYRot() - nuvem.yRotO), -10, 10);

        registrarRastro(nuvem, velocidade);
        desenharRastro(nuvem, parcial, pose, buffers, luz);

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
            bolha(pose, vc, b[0] + balanco, b[1] + balanco * 0.5F, b[2], raio, luz, 255);
        }
        pose.popPose();
        super.render(nuvem, giro, parcial, pose, buffers, luz);
    }

    private void registrarRastro(Nuvem nuvem, float velocidade) {
        int id = nuvem.getId();
        if (ULTIMO_TICK.getOrDefault(id, -1) == nuvem.tickCount) return;
        ULTIMO_TICK.put(id, nuvem.tickCount);
        Deque<Sopro> rastro = RASTROS.computeIfAbsent(id, k -> new ArrayDeque<>());
        rastro.removeIf(p -> nuvem.tickCount - p.nascimento() > VIDA_RASTRO);
        if (velocidade > 0.05F) {
            double giro = Math.toRadians(nuvem.getYRot());
            Vec3 atras = new Vec3(Math.sin(giro), 0, -Math.cos(giro));
            Vec3 boca = nuvem.position().add(atras.scale(1.0)).add(0, 0.38, 0);
            Vec3 movimento = new Vec3(nuvem.getX() - nuvem.xo, nuvem.getY() - nuvem.yo,
                    nuvem.getZ() - nuvem.zo);
            int sopros = velocidade > 0.7F ? 3 : 2;
            for (int i = 0; i < sopros; i++) {
                int semente = nuvem.tickCount * 97 + i * 131 + id;
                double rx = Math.sin(semente * 12.9898) * 0.14;
                double ry = Math.sin(semente * 78.233) * 0.10;
                double rz = Math.cos(semente * 37.719) * 0.14;
                Vec3 deriva = atras.scale(0.035).add(movimento.scale(-0.04)).add(rx * 0.02, 0.012 + ry * 0.02, rz * 0.02);
                rastro.addLast(new Sopro(boca.add(rx, ry, rz), deriva, nuvem.tickCount, semente));
            }
        }
        if (rastro.isEmpty()) {
            RASTROS.remove(id);
            ULTIMO_TICK.remove(id);
        }
    }

    private void desenharRastro(Nuvem nuvem, float parcial, PoseStack pose,
                                 MultiBufferSource buffers, int luz) {
        Deque<Sopro> rastro = RASTROS.get(nuvem.getId());
        if (rastro == null || rastro.isEmpty()) return;
        Vec3 origem = nuvem.getPosition(parcial);
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(FUMACA));
        for (Sopro sopro : rastro) {
            float idade = nuvem.tickCount - sopro.nascimento() + parcial;
            if (idade < 0 || idade > VIDA_RASTRO) continue;
            float frac = idade / VIDA_RASTRO;
            Vec3 pos = sopro.pos().add(sopro.deriva().scale(idade)).subtract(origem);
            float tamanho = 0.20F + 0.55F * frac;
            float entra = Math.min(1, idade / 4);
            int alfa = (int) (95 * entra * (1 - frac));
            if (alfa <= 2) continue;
            pose.pushPose();
            pose.translate(pos.x, pos.y, pos.z);
            pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
            Matrix4f m = pose.last().pose();
            Matrix3f n = pose.last().normal();
            float sombra = 0.92F + 0.08F * (float) Math.sin(sopro.semente());
            int r = (int) (255 * sombra), g = (int) (205 * sombra), b = (int) (70 * sombra);
            float[][] cantos = {{-1, -1, 0, 1}, {1, -1, 1, 1}, {1, 1, 1, 0}, {-1, 1, 0, 0}};
            for (float[] c : cantos) {
                vc.vertex(m, c[0] * tamanho, c[1] * tamanho, 0)
                        .color(r, g, b, alfa).uv(c[2], c[3])
                        .overlayCoords(OverlayTexture.NO_OVERLAY)
                        .uv2(luz).normal(n, 0, 0, 1).endVertex();
            }
            pose.popPose();
        }
    }

    private void bolha(PoseStack pose, VertexConsumer vc, float x, float y, float z,
                       float raio, int luz, int alfa) {
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        int lat = 8, lon = 12;
        for (int i = 0; i < lat; i++) {
            for (int j = 0; j < lon; j++) {
                int[][] cantos = {{i, j}, {i + 1, j}, {i + 1, j + 1}, {i, j + 1}};
                for (int[] c : cantos) {
                    float a = Mth.PI * c[0] / lat, o = Mth.TWO_PI * c[1] / lon;
                    float nx = Mth.sin(a) * Mth.cos(o), ny = Mth.cos(a), nz = Mth.sin(a) * Mth.sin(o);
                    float sombra = 0.82F + 0.18F * Math.max(0, ny);
                    int r = (int) (255 * sombra), g = (int) (205 * sombra), b = (int) (70 * sombra);
                    vc.vertex(m, x + nx * raio, y + ny * raio * 0.75F, z + nz * raio)
                            .color(r, g, b, alfa).uv(0.5F, 0.5F).overlayCoords(OverlayTexture.NO_OVERLAY)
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
