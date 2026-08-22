package dev.lilkuzco.missileprogram.missile;

import dev.lilkuzco.missileprogram.MissileProgramEntities;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The missile you can see.
 *
 * <p><b>This entity is a view and nothing else.</b> It carries no trajectory, resolves no impact
 * and decides nothing. Its position is written every server tick by {@link LaunchTracker} from the
 * kinetics body's own state, and if it is never ticked — because the chunk it is over is not
 * loaded, which is the normal case for most of a long flight — the only thing lost is the smoke
 * trail. That separation is CLAUDE.md rule 7, and it is the whole reason the flight is not simply
 * implemented here where it would be easier to write and silently wrong.
 *
 * <p>It is {@code noPhysics} with gravity off for the same reason: kinetics has already accounted
 * for gravity and drag, and a second opinion from the vanilla entity mover would be a body being
 * pulled down twice.
 */
public class MissileEntity extends Entity {

    private static final EntityDataAccessor<Float> ELEVATION =
            SynchedEntityData.defineId(MissileEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> HEADING =
            SynchedEntityData.defineId(MissileEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> BURNING =
            SynchedEntityData.defineId(MissileEntity.class, EntityDataSerializers.BOOLEAN);

    public MissileEntity(EntityType<? extends MissileEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        setNoGravity(true);
    }

    public MissileEntity(Level level) {
        this(MissileProgramEntities.MISSILE, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(ELEVATION, 0.0F);
        builder.define(HEADING, 0.0F);
        builder.define(BURNING, Boolean.FALSE);
    }

    /**
     * Point the model along the flight vector.
     *
     * <p>Synced explicitly rather than derived on the client from {@code getDeltaMovement}: the
     * server does not move this entity by adding a delta, it teleports it to wherever kinetics
     * says the body is, so the client's idea of its velocity is an artefact of interpolation
     * rather than the direction it is actually travelling.
     */
    public void aimAlong(double vx, double vy, double vz) {
        double horizontal = Math.sqrt(vx * vx + vz * vz);
        float heading = (float) Math.toDegrees(Math.atan2(vx, vz));
        float elevation = (float) Math.toDegrees(Math.atan2(vy, horizontal));
        entityData.set(HEADING, heading);
        entityData.set(ELEVATION, elevation);
        setYRot(heading);
        setXRot(-elevation);
    }

    public float heading() { return entityData.get(HEADING); }

    /**
     * How far away the missile is still drawn.
     *
     * <p>Vanilla sizes this from the hitbox — 64 blocks for anything under a block across — and
     * the hitbox here is 0.6 while the Minuteman drawn over it is 18 blocks long. The first
     * flight photographs showed exactly that: lift-off, one frame of climb, then empty sky as
     * the missile blinked out 64 blocks from the camera while still the size of a building. Sized
     * from the model instead; the tracking range (12 chunks) is the real ceiling.
     */
    @Override
    public boolean shouldRenderAtSqrDistance(double distanceSq) {
        double reach = VISUAL_LENGTH * 64.0 * Entity.getViewScale();
        return distanceSq < reach * reach;
    }

    /** Base to nose of the drawn model, in blocks. The mesh is client-only; this is its shadow. */
    private static final double VISUAL_LENGTH = 18.0;

    public float elevation() { return entityData.get(ELEVATION); }

    public boolean burning() { return entityData.get(BURNING); }

    public void setBurning(boolean burning) { entityData.set(BURNING, burning); }

    @Override
    public void tick() {
        // Nothing. Every field this entity has is written by the server tick, from kinetics.
        // A view that updates itself is a second simulation.
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        // Not persisted. A missile that survived a restart would be a view with nothing behind
        // it: the kinetics body is gone, so the thing it is a picture of no longer exists.
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    /**
     * Invulnerable, because there is nothing here to hurt.
     *
     * <p>Shooting the picture would not stop the missile — the flight lives in the kinetics
     * service. Intercepting one is a real feature and a good one, but it belongs in the phase-2
     * list rather than as an accident of the view being damageable.
     */
    @Override
    public boolean hurtServer(net.minecraft.server.level.ServerLevel level,
                              net.minecraft.world.damagesource.DamageSource source,
                              float amount) {
        return false;
    }
}
