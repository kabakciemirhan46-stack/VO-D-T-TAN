package com.voidtitan;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

public class VoidTitanEntity extends Monster implements GeoEntity {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("death");
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("entity.voidtitan.void_titan"),
            BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
    private enum Attack { NONE, CLAW, SLAM, BEAM }
    private Attack attack = Attack.NONE;
    private int attackTick, cooldown = 60;
    private boolean introduced;

    public VoidTitanEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        setMaxUpStep(3F);
        setPersistenceRequired();
        refreshDimensions();
        xpReward = 500;
    }

    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1000).add(Attributes.ATTACK_DAMAGE, 18)
                .add(Attributes.MOVEMENT_SPEED, 0.28).add(Attributes.FOLLOW_RANGE, 80)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.ARMOR, 10);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Monster.class, 40, true, false,
                e -> !(e instanceof VoidTitanEntity)));
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        float h = VoidTitanMod.HEIGHT.get();
        return EntityDimensions.scalable(h * 0.35F, h * 0.85F);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(VoidTitanMod.HEIGHT.get());
    }

    private int phase() {
        float f = getHealth() / getMaxHealth();
        return f > 0.66F ? 1 : f > 0.33F ? 2 : 3;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        bar.setProgress(getHealth() / getMaxHealth());
        if (!introduced) {
            introduced = true;
            triggerAnim("action", "roar");
            playSound(SoundEvents.ENDER_DRAGON_GROWL, 8F, 0.5F);
        }
        if (cooldown > 0) cooldown--;
        LivingEntity target = getTarget();
        if (attack != Attack.NONE) {
            runAttack(target);
            return;
        }
        if (target == null || !target.isAlive()) {
            // gentle wandering
            if (tickCount % 200 == 0) {
                getMoveControl().setWantedPosition(getX() + random.nextInt(33) - 16, getY(), getZ() + random.nextInt(33) - 16, 0.6);
            }
            return;
        }
        getLookControl().setLookAt(target, 10F, 30F);
        double dist = Math.hypot(target.getX() - getX(), target.getZ() - getZ());
        double reach = getBbWidth() / 2 + VoidTitanMod.HEIGHT.get() * 0.2;
        if (dist > reach) getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), phase() == 3 ? 1.3 : 1.0);
        if (cooldown == 0) {
            if (dist <= reach + 2) start(random.nextInt(phase() + 1) == 0 ? Attack.CLAW : Attack.SLAM);
            else if (phase() >= 2 || random.nextInt(3) == 0) start(Attack.BEAM);
            else cooldown = 40;
        }
    }

    private void start(Attack a) {
        attack = a;
        attackTick = 0;
        getNavigation().stop();
        triggerAnim("action", a.name().toLowerCase(java.util.Locale.ROOT));
        if (a == Attack.BEAM) playSound(SoundEvents.BEACON_POWER_SELECT, 8F, 0.5F);
    }

    private void end(int wait) {
        attack = Attack.NONE;
        cooldown = phase() == 3 ? wait / 2 : wait;
    }

    private void runAttack(LivingEntity target) {
        attackTick++;
        getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0);
        if (target != null && attackTick < 30) {
            float yaw = (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90F;
            setYRot(yaw);
            yBodyRot = yaw;
            yHeadRot = yaw;
        }
        double h = VoidTitanMod.HEIGHT.get();
        if (attack == Attack.CLAW) {
            if (attackTick == 13) {
                hitAround(position().add(forward().scale(h * 0.25)), h * 0.25, 18F);
                playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 6F, 0.5F);
            }
            if (attackTick >= 24) end(40);
        } else if (attack == Attack.SLAM) {
            if (attackTick == 22) {
                hitAround(position(), h * 0.5, 24F);
                playSound(SoundEvents.GENERIC_EXPLODE, 8F, 0.6F);
                for (int i = 0; i < 40; i++) {
                    double a = i * Math.PI * 2 / 40;
                    particles(ParticleTypes.EXPLOSION, position().add(Math.cos(a) * h * 0.4, 1, Math.sin(a) * h * 0.4), 1);
                }
            }
            if (attackTick >= 40) end(60);
        } else if (attack == Attack.BEAM) {
            Vec3 mouth = position().add(forward().scale(h * 0.45)).add(0, h * 0.75, 0);
            if (attackTick < 30) particles(ParticleTypes.PORTAL, mouth, 8);
            else if (attackTick <= 70) fireBeam(mouth, target);
            if (attackTick == 30) playSound(SoundEvents.WARDEN_SONIC_BOOM, 8F, 0.7F);
            if (attackTick >= 80) end(160);
        }
    }

    private Vec3 forward() {
        return Vec3.directionFromRotation(0F, yBodyRot);
    }

    /** Fires along the body's facing; only the pitch follows the target. */
    private void fireBeam(Vec3 mouth, LivingEntity target) {
        Vec3 flat = forward();
        double pitch = -0.5;
        if (target != null) {
            double d = Math.max(1, Math.hypot(target.getX() - mouth.x, target.getZ() - mouth.z));
            pitch = (target.getY(0.5) - mouth.y) / d;
        }
        Vec3 dir = new Vec3(flat.x, pitch, flat.z).normalize();
        for (double d = 0; d < 64; d += 1.5) {
            Vec3 p = mouth.add(dir.scale(d));
            boolean wall = level().getBlockState(BlockPos.containing(p)).isSolid();
            particles(ParticleTypes.DRAGON_BREATH, p, 2);
            if (attackTick % 5 == 0) hitAround(p, 2.5, VoidTitanMod.BEAM_DAMAGE.get().floatValue());
            if (wall) {
                particles(ParticleTypes.EXPLOSION, p, 1);
                break;
            }
        }
    }

    private void hitAround(Vec3 c, double r, float damage) {
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(r),
                e -> e != this && e.isAlive())) {
            if (e.hurt(damageSources().mobAttack(this), damage)) e.knockback(1.5, getX() - e.getX(), getZ() - e.getZ());
        }
    }

    private void particles(ParticleOptions type, Vec3 p, int count) {
        if (level() instanceof ServerLevel server) {
            for (ServerPlayer player : server.players()) {
                server.sendParticles(player, type, true, p.x, p.y, p.z, count, 0.3, 0.3, 0.3, 0.01);
            }
        }
    }

    @Override
    protected void tickDeath() {
        if (++deathTime >= 70 && !level().isClientSide() && !isRemoved()) {
            level().broadcastEntityEvent(this, (byte) 60);
            remove(RemovalReason.KILLED);
        }
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Introduced", introduced);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        introduced = tag.getBoolean("Introduced");
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ENDER_DRAGON_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ENDER_DRAGON_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        playSound(SoundEvents.WARDEN_STEP, 4F, 0.5F);
    }

    @Override
    public float getVoicePitch() {
        return 0.5F;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "move", 8, state -> {
            if (isDeadOrDying()) return state.setAndContinue(DEATH);
            return state.setAndContinue(state.isMoving() ? WALK : IDLE);
        }));
        AnimationController<VoidTitanEntity> action = new AnimationController<>(this, "action", 4, state -> PlayState.STOP);
        for (String n : new String[]{"claw", "slam", "beam", "roar"}) {
            action.triggerableAnim(n, RawAnimation.begin().thenPlay(n));
        }
        controllers.add(action);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
