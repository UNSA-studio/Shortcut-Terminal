package unknownsignal.arg.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** A land vehicle "mob" whose body is a full 3D GLB rendered by GemRender. Rideable + drivable. */
public class ScoutEntity extends Monster {

    private static final EntityDataAccessor<Float> DATA_TURRET_YAW =
            SynchedEntityData.defineId(ScoutEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_TURRET_AIM =
            SynchedEntityData.defineId(ScoutEntity.class, EntityDataSerializers.BOOLEAN);
    /** Power state: when false the advanced systems (sonar, thermal/UV lens, antenna) are off. */
    private static final EntityDataAccessor<Boolean> DATA_POWERED =
            SynchedEntityData.defineId(ScoutEntity.class, EntityDataSerializers.BOOLEAN);

    public ScoutEntity(EntityType<? extends ScoutEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_TURRET_YAW, 0.0F);
        builder.define(DATA_TURRET_AIM, true);
        builder.define(DATA_POWERED, false);
    }

    /** Power state of the scout's advanced systems (sonar, thermal/UV lens, antenna). */
    public boolean isPowered() {
        return this.entityData.get(DATA_POWERED);
    }

    public void setPowered(boolean powered) {
        this.entityData.set(DATA_POWERED, powered);
    }

    /** Relative yaw (degrees) of the turret head vs the hull: 0 = straight forward. */
    public float getTurretYaw() {
        return this.entityData.get(DATA_TURRET_YAW);
    }

    public void setTurretYaw(float yaw) {
        this.entityData.set(DATA_TURRET_YAW, Mth.wrapDegrees(yaw));
    }

    /** True while the turret follows the rider's look (default). */
    public boolean isTurretAim() {
        return this.entityData.get(DATA_TURRET_AIM);
    }

    public void setTurretAim(boolean aim) {
        this.entityData.set(DATA_TURRET_AIM, aim);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 40.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.35D)
                .add(Attributes.FOLLOW_RANGE, 24.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(4, new RandomLookAroundGoal(this));
    }

    @Override
    public boolean isPushable() {
        return true;
    }

    // ------------------------------------------------------------------ riding

    /** Right-click an empty scout to get in. Shift (sneak) gets you out, like a minecart. */
    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (this.getPassengers().isEmpty()) {
            if (!this.level().isClientSide) {
                player.startRiding(this);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    public @Nullable LivingEntity getControllingPassenger() {
        Entity first = this.getFirstPassenger();
        return first instanceof LivingEntity living ? living : null;
    }

    /**
     * Camera mount point, measured in the GLB's model space (1 model unit = 1 block).
     *
     * <p>The main lens face is at z = 0.879 (node 11 "Turret | faceted multi-camera optical
     * head", lens4). We seat the rider's EYES slightly <b>in front of the lens glass</b>
     * (z = 0.95), NOT at the turret pivot (0, 2.377, 0.52) — putting the eye at the pivot
     * inside the hull is what makes the view look like you are sitting in the cabin instead
     * of behind a camera.</p>
     */
    public static final float CAMERA_X = 0.0F;
    public static final float CAMERA_Y = 2.36F;
    public static final float CAMERA_Z = 0.95F;

    /**
     * Seat the rider so his EYES land exactly on the turret lens — that gives a true
     * in-vehicle first-person camera (the vanilla camera uses the passenger's eye position).
     */
    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction callback) {
        if (!this.hasPassenger(passenger)) return;
        double rad = Math.toRadians(this.getYRot());
        double cos = Math.cos(rad), sin = Math.sin(rad);
        // rotate the model-space offset by the hull's yaw (same convention as the GLB renderer)
        double ox = CAMERA_X * cos - CAMERA_Z * sin;
        double oz = CAMERA_X * sin + CAMERA_Z * cos;
        double feetY = this.getY() + CAMERA_Y - passenger.getEyeHeight();
        callback.accept(passenger, this.getX() + ox, feetY, this.getZ() + oz);
    }

    // ---- steering feel -------------------------------------------------------
    /** Drive speed along the hull heading (blocks/s). Lowered so it is drivable, not a rocket. */
    private static final float DRIVE_SPEED = 0.20F;
    /** Steer rate (deg per tick per unit of A/D input). Raised so corners are responsive. */
    private static final float STEER_RATE = 7.0F;
    /** Vertical drift damping. */
    private static final float PITCH_DAMP = 0.95F;

    // ---- remote autopilot (web terminal "rc" instructions) ----------------------------
    /**
     * Pending remote turns/ drives. The autopilot replays the exact same driving physics as a
     * rider: stationary steering = STEER_RATE * 0.45 deg/tick (what A/D does without W),
     * driving = DRIVE_SPEED with the same S-speed factor — so remote movement feels identical
     * to sitting in the seat.
     */
    private float remoteTurnRemaining = 0.0F; // degrees; + = yaw increase (= right)
    private double remoteDriveRemaining = 0.0D; // blocks; + = forward

    /** Queues a hull turn. Positive degrees turn right (MC yaw grows clockwise). */
    public void remoteTurn(float degrees) {
        remoteTurnRemaining += degrees;
        clearStaleMovement(); // kill any stale path / moveControl target first
    }

    /** Queues forward/backward travel in blocks along the current heading. */
    public void remoteDrive(double blocks) {
        remoteDriveRemaining += blocks;
        clearStaleMovement(); // kill any stale path / moveControl target first
    }

    /** Cancels any pending remote task (rc stop). */
    public void remoteStop() {
        remoteTurnRemaining = 0.0F;
        remoteDriveRemaining = 0.0D;
    }

    /** True while the remote autopilot still has turns/drives to replay. */
    public boolean hasRemoteTask() {
        return remoteTurnRemaining != 0.0F || remoteDriveRemaining != 0.0D;
    }

    /**
     * Neutralizes whatever MoveControl operation is still pending (e.g. the target of an old
     * navigation.moveTo) — otherwise moveControl.tick() keeps rotating the hull toward that stale
     * point even after navigation.stop(), which is exactly the "crazy U-turn" bug.
     */
    private void clearStaleMovement() {
        if (!this.level().isClientSide) {
            this.getNavigation().stop();
            this.getMoveControl().setWantedPosition(this.getX(), this.getY(), this.getZ(), 0.0D);
        }
    }

    /**
     * While a remote task is queued the AI is fully silent: no goals (LookAtPlayer /
     * RandomLookAround), no lookControl, no moveControl, no navigation — the autopilot owns the
     * hull. serverAiStep() runs from LivingEntity.aiStep() BEFORE travel() every tick, so
     * skipping it here is the only way the queued physics can't be overruled mid-tick.
     */
    @Override
    public void serverAiStep() {
        if (this.hasRemoteTask()) return;
        super.serverAiStep();
    }

    /**
     * Steering: A/D turn the hull, W/S drive along the hull's heading. The turret head follows the
     * rider's view (relative yaw vs the hull, 360° free) so the player aims by looking around.
     *
     * <p><b>Remote autopilot:</b> while a queued rc task runs we must NOT fall through to
     * {@code super.travel} with AI enabled — in 1.21.1 {@code serverAiStep()} (goals, lookControl,
     * moveControl, navigation) runs <i>inside</i> super.travel() before the actual move, so
     * LookAtPlayer/RandomLookAround and any stale moveControl "wanted" vector would fight the
     * autopilot every tick and wrench the hull off course (the observed "crazy U-turns"). While
     * the autopilot owns the hull we freeze the AI and apply the exact rider physics ourselves.</p>
     */
    @Override
    public void travel(Vec3 travelVector) {
        if (this.isAlive() && this.isVehicle() && this.getControllingPassenger() instanceof Player rider) {
            // A/D steer the hull (yaw grows clockwise in Minecraft); scale with forward speed so
            // you can spin in place but the turn rate feels natural while moving.
            float speedFactor = 0.45F + 0.55F * Math.abs(rider.zza);
            float steer = -rider.xxa * STEER_RATE * speedFactor;
            this.setYRot(this.getYRot() + steer);
            this.yRotO = this.getYRot();
            this.setXRot(this.getXRot() * PITCH_DAMP);
            this.setRot(this.getYRot(), this.getXRot());
            this.yBodyRot = this.getYRot();
            this.yHeadRot = this.yBodyRot;

            // turret aims at the rider's view, relative to the hull — full 360°
            if (this.isTurretAim()) {
                this.setTurretYaw(rider.getYRot() - this.getYRot());
            }

            // drive along the hull heading only
            this.setSpeed(DRIVE_SPEED * (rider.zza > 0 ? 1.0F : 0.7F));
            super.travel(new Vec3(0.0D, 0.0D, rider.zza));
        } else if (!this.level().isClientSide && this.hasRemoteTask()) {
            // AI is silent this tick (serverAiStep short-circuited above). Move purely with
            // vanilla physics: friction, gravity, collision — no hand-rolled move() calls.
            clearStaleMovement();
            if (this.remoteTurnRemaining != 0.0F) {
                // stationary steering rate — identical to pressing A/D without W
                float maxStep = STEER_RATE * 0.45F;
                float step = Math.signum(this.remoteTurnRemaining)
                        * Math.min(Math.abs(this.remoteTurnRemaining), maxStep);
                this.remoteTurnRemaining -= step;
                this.setYRot(this.getYRot() + step);
                this.setRot(this.getYRot(), this.getXRot());
                this.yBodyRot = this.getYRot();
                this.yHeadRot = this.yBodyRot;
                // keep the lens locked on its world direction while the hull rotates under it
                this.setTurretYaw(this.getTurretYaw() - step);
                if (Math.abs(this.remoteTurnRemaining) < 0.05F) this.remoteTurnRemaining = 0.0F;
                this.setSpeed(0.0F);
                super.travel(new Vec3(0.0D, 0.0D, 0.0D));
            } else {
                boolean forward = this.remoteDriveRemaining > 0;
                double ox = this.getX(), oz = this.getZ();
                this.setSpeed(DRIVE_SPEED * (forward ? 1.0F : 0.7F));
                super.travel(new Vec3(0.0D, 0.0D, forward ? 1.0D : -1.0D));
                double dx = this.getX() - ox, dz = this.getZ() - oz;
                double moved = Math.sqrt(dx * dx + dz * dz);
                this.remoteDriveRemaining -= Math.signum(this.remoteDriveRemaining) * moved;
                if (Math.abs(this.remoteDriveRemaining) < 0.05D) this.remoteDriveRemaining = 0.0D;
            }
        } else {
            super.travel(travelVector);
        }
    }
}
