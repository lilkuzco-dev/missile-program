package dev.lilkuzco.missileprogram.launcher;

import dev.lilkuzco.missileprogram.MissileProgramEntities;
import dev.lilkuzco.missileprogram.MissileProgramItems;
import dev.lilkuzco.missileprogram.missile.LauncherClass;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * The mobile launcher: a missile on a rail car.
 *
 * <p><b>It trades reach at the top for the ability to leave.</b> A rail launcher takes a booster
 * and a guidance computer, so it shoots further and straighter than a bare pad — and it is capped
 * below the Mass Destruction tier, deliberately. A mobile top-tier launcher is a thing with no
 * counterplay, and the trade this is meant to offer is reach for position, not reach for
 * everything.
 *
 * <p>It runs the same {@link LauncherCore} as the ground launchers, so the tier gate is enforced
 * in exactly one place. What it does not have is a structure to check: {@link #structurePos}
 * returns null, which is the whole of what "carries its own launch rail" means mechanically.
 */
public class RailLauncherEntity extends net.minecraft.world.entity.vehicle.minecart
        .AbstractMinecartContainer implements LauncherHost {

    private static final EntityDataAccessor<Integer> COUNTDOWN =
            SynchedEntityData.defineId(RailLauncherEntity.class, EntityDataSerializers.INT);

    private BlockPos target;
    private String detail = "";

    private final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case LauncherBlockEntity.DATA_STATE -> stateCode();
                case LauncherBlockEntity.DATA_COUNTDOWN -> countdown();
                case LauncherBlockEntity.DATA_TARGET_X -> target == null ? 0 : target.getX();
                case LauncherBlockEntity.DATA_TARGET_Y -> target == null ? 0 : target.getY();
                case LauncherBlockEntity.DATA_TARGET_Z -> target == null ? 0 : target.getZ();
                case LauncherBlockEntity.DATA_HAS_TARGET -> target == null ? 0 : 1;
                case LauncherBlockEntity.DATA_GUIDED -> LauncherCore.guided(RailLauncherEntity.this)
                        ? 1 : 0;
                case LauncherBlockEntity.DATA_RANGE -> target == null ? 0
                        : (int) Math.round(Math.hypot(target.getX() - getX(),
                                target.getZ() - getZ()));
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
        }

        @Override
        public int getCount() { return LauncherBlockEntity.DATA_COUNT; }
    };

    public RailLauncherEntity(EntityType<? extends RailLauncherEntity> type, Level level) {
        super(type, level);
    }

    public RailLauncherEntity(Level level, double x, double y, double z) {
        this(MissileProgramEntities.RAIL_LAUNCHER, level);
        setPos(x, y, z);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(COUNTDOWN, -1);
    }

    // ---- container --------------------------------------------------------

    @Override
    public int getContainerSize() {
        return LauncherCore.SLOT_COUNT;
    }

    @Override
    protected Item getDropItem() {
        return MissileProgramItems.RAIL_LAUNCHER;
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(MissileProgramItems.RAIL_LAUNCHER);
    }

    @Override
    public BlockState getDefaultDisplayBlockState() {
        return Blocks.IRON_BLOCK.defaultBlockState();
    }

    @Override
    public int getDefaultDisplayOffset() {
        return 8;
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory) {
        return new LauncherMenu(containerId, inventory, this, dataAccess);
    }

    // ---- LauncherHost -----------------------------------------------------

    @Override
    public LauncherClass launcherClass() {
        return LauncherClass.RAIL;
    }

    @Override
    public Level hostLevel() { return level(); }

    @Override
    public Vec3 muzzle() {
        return new Vec3(getX(), getY() + 1.5, getZ());
    }

    /** No structure to check. Carrying its own launch rail is the point of the thing. */
    @Override
    public BlockPos structurePos() { return null; }

    @Override
    public ItemStack slot(int index) { return getItem(index); }

    @Override
    public void consume(int index, int count) { getItem(index).shrink(count); }

    @Override
    public BlockPos aimPoint() { return target; }

    // ---- launch sequence --------------------------------------------------

    public void setTarget(BlockPos pos) {
        this.target = pos;
    }

    public int countdown() { return entityData.get(COUNTDOWN); }

    public String detail() { return detail; }

    public String arm() {
        if (countdown() >= 0) return "already counting down";
        String why = LauncherCore.evaluate(this);
        if (why != null) return why;
        entityData.set(COUNTDOWN, LauncherBlockEntity.COUNTDOWN_TICKS);
        return null;
    }

    public void abort() {
        entityData.set(COUNTDOWN, -1);
    }

    private int stateCode() {
        if (countdown() >= 0) return LauncherBlockEntity.STATE_COUNTDOWN;
        String why = LauncherCore.evaluate(this);
        if (why == null) return LauncherBlockEntity.STATE_READY;
        if (why.contains("body") || why.contains("warhead socketed")) {
            return LauncherBlockEntity.STATE_NO_MISSILE;
        }
        if (why.contains("silo")) return LauncherBlockEntity.STATE_TIER_REFUSED;
        if (why.contains("target")) return LauncherBlockEntity.STATE_NO_TARGET;
        return LauncherBlockEntity.STATE_BAD_STRUCTURE;
    }

    /**
     * The countdown, run from the vehicle's own tick.
     *
     * <p>Correct here for the same reason it is correct on the launcher block: a countdown that
     * stops when nobody is around is a launcher waiting for its operator. The instant the missile
     * leaves, the flight belongs to LaunchTracker and the server tick, because from then on the
     * missile is somewhere nobody is.
     */
    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel serverLevel)) return;

        int remaining = countdown();
        if (remaining < 0) return;

        if (remaining % 20 == 0) {
            serverLevel.playSound(null, getX(), getY(), getZ(),
                    SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.BLOCKS,
                    2.5F, remaining <= 60 ? 1.4F : 0.9F);
            serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE,
                    getX(), getY() + 1.0, getZ(), 12, 0.4, 0.2, 0.4, 0.02);
        }

        entityData.set(COUNTDOWN, remaining - 1);
        if (remaining - 1 > 0) return;

        entityData.set(COUNTDOWN, -1);
        String why = LauncherCore.fire(this, serverLevel);
        detail = why == null ? "away" : why;
    }

    // ---- persistence ------------------------------------------------------

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        int tx = input.getIntOr("target_x", Integer.MIN_VALUE);
        if (tx != Integer.MIN_VALUE) {
            this.target = new BlockPos(tx, input.getIntOr("target_y", 64),
                    input.getIntOr("target_z", 0));
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (target != null) {
            output.putInt("target_x", target.getX());
            output.putInt("target_y", target.getY());
            output.putInt("target_z", target.getZ());
        }
    }

}
