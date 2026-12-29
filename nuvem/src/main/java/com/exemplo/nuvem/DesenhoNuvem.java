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
import java.util.ArrayList;
import java.util.List;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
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

    /** Um pedaço do rastro: onde a nuvem passou e quando. */
    private record Pedaco(Vec3 pos, int nascimento, int semente) {
    }

    /** Rastro desenhado por nós, sem usar as partículas padrão do jogo. */
    private static final Map<Integer, Deque<Pedaco>> RASTROS = new HashMap<>();
    private static final Map<Integer, Integer> ULTIMO_TICK = new HashMap<>();
    private static final int VIDA_RASTRO = 30;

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
        // fiapos que se soltam atrás quando está rápida
        for (int i = 0; i < 4 && velocidade > 0.1F; i++) {
            float fase = (tempo * 0.07F + i * 0.25F) % 1;
            bolha(pose, vc, Mth.sin(i * 2.5F) * 0.4F, 0.25F, -0.9F - fase * 1.4F,
                    0.22F * (1 - fase) * Math.min(1, velocidade * 2), luz, 255);
        }
        pose.popPose();
        super.render(nuvem, giro, parcial, pose, buffers, luz);
    }

    private void registrarRastro(Nuvem nuvem, float velocidade) {
        int id = nuvem.getId();
        if (ULTIMO_TICK.getOrDefault(id, -1) == nuvem.tickCount) return;
        ULTIMO_TICK.put(id, nuvem.tickCount);
        Deque<Pedaco> rastro = RASTROS.computeIfAbsent(id, k -> new ArrayDeque<>());
        rastro.removeIf(p -> nuvem.tickCount - p.nascimento() > VIDA_RASTRO);
        if (velocidade > 0.05F) {
            double giro = Math.toRadians(nuvem.getYRot());
            Vec3 atras = new Vec3(Math.sin(giro), 0, -Math.cos(giro)).scale(1.15);
            rastro.addLast(new Pedaco(nuvem.position().add(atras).add(0, 0.38, 0),
                    nuvem.tickCount, nuvem.tickCount * 31 + id));
        }
        if (rastro.isEmpty()) {
            RASTROS.remove(id);
            ULTIMO_TICK.remove(id);
        }
    }

    private void desenharRastro(Nuvem nuvem, float parcial, PoseStack pose,
                                 MultiBufferSource buffers, int luz) {
        Deque<Pedaco> rastro = RASTROS.get(nuvem.getId());
        if (rastro == null || rastro.size() < 2) return;
        Vec3 origem = nuvem.getPosition(parcial);
        VertexConsumer vc = buffers.getBuffer(RenderType.entityTranslucent(BRANCO));
        List<Pedaco> lista = new ArrayList<>(rastro);
        // cabeca do rastro grudada na parte de tras da nuvem neste instante,
        // mesmo voando de lado: ele nunca solta nem sai de fora da nuvem
        double giro = Math.toRadians(Mth.rotLerp(parcial, nuvem.yRotO, nuvem.getYRot()));
        Vec3 atras = new Vec3(Math.sin(giro), 0, -Math.cos(giro)).scale(1.15);
        lista.add(new Pedaco(origem.add(atras).add(0, 0.38, 0), nuvem.tickCount, 0));
        Pedaco[] pontos = lista.toArray(new Pedaco[0]);
        // do mais novo para o mais velho, ligando cada ponto ao seguinte:
        // um rastro continuo de nuvem, sem pedacos separados se recriando
        for (int i = pontos.length - 1; i > 0; i--) {
            Pedaco novo = pontos[i], velho = pontos[i - 1];
            float idadeNovo = nuvem.tickCount - novo.nascimento() + parcial;
            float idadeVelho = nuvem.tickCount - velho.nascimento() + parcial;
            if (idadeVelho > VIDA_RASTRO) continue;
            Vec3 a = novo.pos().subtract(origem);
            Vec3 b = velho.pos().subtract(origem);
            double comprimento = a.distanceTo(b);
            int passos = Math.max(1, (int) Math.ceil(comprimento / 0.22));
            for (int passo = 0; passo < passos; passo++) {
                float t0 = (float) passo / passos, t1 = (float) (passo + 1) / passos;
                Vec3 p0 = a.lerp(b, t0), p1 = a.lerp(b, t1);
                float frac0 = Mth.clamp((idadeNovo + (idadeVelho - idadeNovo) * t0) / VIDA_RASTRO, 0, 1);
                float frac1 = Mth.clamp((idadeNovo + (idadeVelho - idadeNovo) * t1) / VIDA_RASTRO, 0, 1);
                trecho(vc, pose, p0, p1, raioRastro(frac0), raioRastro(frac1),
                        (int) (105 * (1 - frac0)), (int) (105 * (1 - frac1)), luz);
            }
        }
    }

    private float raioRastro(float frac) {
        // continuo como uma cauda, com barriguinhas de nuvem ao longo dele,
        // afinando ate sumir na ponta
        float base = 0.17F * (1 - frac) + 0.03F;
        float barriga = 1 + 0.55F * (float) Math.sin(frac * 26);
        return base * barriga;
    }

    private void trecho(VertexConsumer vc, PoseStack pose, Vec3 a, Vec3 b,
                        float raioA, float raioB, int alfaA, int alfaB, int luz) {
        Vec3 eixo = b.subtract(a);
        if (eixo.lengthSqr() < 0.000001) return;
        eixo = eixo.normalize();
        Vec3 referencia = Math.abs(eixo.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 lado = eixo.cross(referencia).normalize();
        Vec3 cima = lado.cross(eixo).normalize();
        Matrix4f m = pose.last().pose();
        Matrix3f n = pose.last().normal();
        int lados = 10;
        for (int j = 0; j < lados; j++) {
            double ang0 = Math.PI * 2 * j / lados;
            double ang1 = Math.PI * 2 * (j + 1) / lados;
            Vec3 dir0 = lado.scale(Math.cos(ang0)).add(cima.scale(Math.sin(ang0)));
            Vec3 dir1 = lado.scale(Math.cos(ang1)).add(cima.scale(Math.sin(ang1)));
            vertice(vc, m, n, a.add(dir0.scale(raioA)), dir0, alfaA, luz);
            vertice(vc, m, n, b.add(dir0.scale(raioB)), dir0, alfaB, luz);
            vertice(vc, m, n, b.add(dir1.scale(raioB)), dir1, alfaB, luz);
            vertice(vc, m, n, a.add(dir1.scale(raioA)), dir1, alfaA, luz);
        }
    }

    private void vertice(VertexConsumer vc, Matrix4f m, Matrix3f n, Vec3 pos,
                         Vec3 normal, int alfa, int luz) {
        float sombra = 0.84F + 0.16F * (float) Math.max(0, normal.y);
        int r = (int) (255 * sombra), g = (int) (205 * sombra), b = (int) (70 * sombra);
        vc.vertex(m, (float) pos.x, (float) pos.y, (float) pos.z)
                .color(r, g, b, alfa).uv(0.5F, 0.5F)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(luz).normal(n, (float) normal.x, (float) normal.y, (float) normal.z)
                .endVertex();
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
