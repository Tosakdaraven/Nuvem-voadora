package com.exemplo.nuvem;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

public class Nuvem extends Entity {
    /** Preenchidos no computador de quem está pilotando. */
    public boolean subindo, turbo;

    private int passos;
    private double alvoX, alvoY, alvoZ;
    private float alvoGiro;

    public Nuvem(EntityType<? extends Nuvem> tipo, Level mundo) {
        super(tipo, mundo);
        this.blocksBuilding = true;
    }

    @Override
    public void tick() {
        super.tick();
        if (isControlledByLocalInstance()) {
            passos = 0;
            syncPacketPositionCodec(getX(), getY(), getZ());
            pilotar();
            move(MoverType.SELF, getDeltaMovement());
        } else {
            setDeltaMovement(Vec3.ZERO);
            if (passos > 0) { // suaviza o movimento visto pelos outros
                double x = getX() + (alvoX - getX()) / passos;
                double y = getY() + (alvoY - getY()) / passos;
                double z = getZ() + (alvoZ - getZ()) / passos;
                setYRot(getYRot() + net.minecraft.util.Mth.wrapDegrees(alvoGiro - getYRot()) / passos);
                passos--;
                setPos(x, y, z);
            }
        }
        for (Entity passageiro : getPassengers()) passageiro.resetFallDistance();
        if (level().isClientSide) rastro();
    }

    private void pilotar() {
        Vec3 desejo = Vec3.ZERO;
        if (getControllingPassenger() instanceof Player piloto) {
            setYRot(piloto.getYRot());
            float frente = piloto.zza, lado = piloto.xxa;
            Vec3 olhar = piloto.getLookAngle();
            double giro = Math.toRadians(piloto.getYRot());
            Vec3 direita = new Vec3(Math.cos(giro), 0, Math.sin(giro));
            desejo = olhar.scale(frente).add(direita.scale(lado));
            if (subindo) desejo = desejo.add(0, 1, 0);
            if (desejo.lengthSqr() > 1) desejo = desejo.normalize();
            desejo = desejo.scale(turbo ? 1.4 : 0.6);
        }
        // acelera e freia aos poucos, para a nuvem parecer macia
        setDeltaMovement(getDeltaMovement().lerp(desejo, 0.15));
    }

    private void rastro() {
        double dx = getX() - xo, dy = getY() - yo, dz = getZ() - zo;
        double velocidade = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (velocidade < 0.08) {
            if (random.nextInt(8) == 0) soltar(ParticleTypes.CLOUD, 0, -0.02, 0, 0.9);
            return;
        }
        int quantos = 2 + (int) (velocidade * 6);
        for (int i = 0; i < quantos; i++) {
            double t = random.nextDouble();
            level().addParticle(ParticleTypes.CLOUD,
                    getX() - dx * (1 + t) + (random.nextDouble() - 0.5) * 0.9,
                    getY() - dy * (1 + t) + 0.2 + (random.nextDouble() - 0.5) * 0.3,
                    getZ() - dz * (1 + t) + (random.nextDouble() - 0.5) * 0.9,
                    -dx * 0.05, -dy * 0.05, -dz * 0.05);
        }
        if (velocidade > 0.7) soltar(ParticleTypes.END_ROD, -dx * 0.1, -dy * 0.1, -dz * 0.1, 1.2);
    }

    private void soltar(net.minecraft.core.particles.ParticleOptions tipo, double vx, double vy, double vz, double area) {
        level().addParticle(tipo, getX() + (random.nextDouble() - 0.5) * area * 2, getY() + 0.2,
                getZ() + (random.nextDouble() - 0.5) * area * 2, vx, vy, vz);
    }

    @Override
    public void lerpTo(double x, double y, double z, float giro, float inclinacao, int n, boolean teleporte) {
        alvoX = x;
        alvoY = y;
        alvoZ = z;
        alvoGiro = giro;
        passos = 4;
    }

    @Override
    public InteractionResult interact(Player jogador, InteractionHand mao) {
        if (jogador.isSecondaryUseActive() || isVehicle()) return InteractionResult.PASS;
        if (!level().isClientSide) {
            jogador.startRiding(this);
            level().playSound(null, getX(), getY(), getZ(), SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 1, 1.4F);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    /** Bater numa nuvem vazia a devolve como item. */
    @Override
    public boolean hurt(DamageSource fonte, float dano) {
        if (level().isClientSide || isRemoved() || isVehicle()) return false;
        if (!(fonte.getEntity() instanceof Player jogador)) return false;
        if (!jogador.getAbilities().instabuild) spawnAtLocation(NuvemMod.ITEM.get());
        discard();
        return true;
    }

    /** Quem desce no ar cai devagar. */
    @Override
    protected void removePassenger(Entity passageiro) {
        super.removePassenger(passageiro);
        if (!level().isClientSide && !onGround() && passageiro instanceof LivingEntity vivo) {
            vivo.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 20 * 20, 0, false, false));
        }
    }

    @Override
    public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof LivingEntity vivo ? vivo : null;
    }

    @Override
    public double getPassengersRidingOffset() {
        return 0.55;
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
