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
     *
     * <p>These offsets are relative to the <b>turret</b> (they rotate with the turret head),
     * not the hull: the rider sits ON the camera rig, so when the head turns the rider rides
     * along and never gets clipped by the rotating turret mesh. See {@link #positionRider}.</p>
     */
    public static final float CAMERA_X = 0.0F;
    public static final float CAMERA_Y = 2.36F;
    public static final float CAMERA_Z = 0.95F;
    /** Turret pivot in GLB space (node 11 translation) — the seat orbits around this point. */
    public static final float TURRET_PIVOT_X = 0.0F;
    public static final float TURRET_PIVOT_Y = 2.377F;
    public static final float TURRET_PIVOT_Z = 0.52F;

    /**
     * Seat the rider so his EYES land exactly on the turret lens — and keep the seat attached
     * to the turret, so the rider orbits the turret pivot together with the rotating head.
     *
     * <p>Entity.tick() calls {@code vehicle.positionRider(this)} every tick, so this runs each
     * frame and the seat always follows the current turret yaw. (An earlier version anchored the
     * seat in hull space: the turret turned but the rider didn't, so the head swept through the
     * player — clipping.)</p>
     *
     * <p>The seat is now anchored to the <b>turret</b>: the offset (CAMERA_* - TURRET_PIVOT_*)
     * is rotated by {@code hullYaw + turretYaw} around the turret pivot, mirroring exactly the
     * renderer: poseStack uses {@code Axis.YP.rotationDegrees(-yaw)} and the turret node gets
     * {@code rotY4(-turretYaw)}. So the rider's eye point follows the moving head instead of
     * sitting in its sweep path (which is what caused the head to clip through the player).</p>
     *
     * <p>Sign convention: {@code rotY4(θ)} maps (x,z) → (x·cosθ + z·sinθ, −x·sinθ + z·cosθ)
     * (column-major). Both the pivot placement and the turret offset use θ = −yaw, matching the
     * renderer 1:1.</p>
     */
    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction callback) {
        if (!this.hasPassenger(passenger)) return;

        // hull rotation in model space (same sign the renderer uses)
        double hr = Math.toRadians(-this.getYRot());
        double hc = Math.cos(hr), hs = Math.sin(hr);
        // rotY4(-hull) applied to the pivot offset: (px*hc + pz*hs, -px*hs + pz*hc)
        double pivotWx = this.getX() + TURRET_PIVOT_X * hc + TURRET_PIVOT_Z * hs;
        double pivotWz = this.getZ() - TURRET_PIVOT_X * hs + TURRET_PIVOT_Z * hc;

        // turret rotation in model space: rotY4(-(hull + turretYaw))
        double tr = Math.toRadians(-(this.getYRot() + this.getTurretYaw()));
        double tc = Math.cos(tr), ts = Math.sin(tr);
        double lx = CAMERA_X - TURRET_PIVOT_X;
        double lz = CAMERA_Z - TURRET_PIVOT_Z;

        double feetY = this.getY() + CAMERA_Y - passenger.getEyeHeight();
        callback.accept(passenger,
                pivotWx + lx * tc + lz * ts,
                feetY,
                pivotWz - lx * ts + lz * tc);
    }

    // ---- steering feel -------------------------------------------------------
    /** Drive speed along the hull heading (blocks/s). Lowered so it is drivable, not a rocket. */
    private static final float DRIVE_SPEED = 0.20F;
    /** Steer rate (deg per tick per unit of A/D input). Raised so corners are responsive. */
    private static final float STEER_RATE = 7.0F;
    /**
     * Turret traverse rate (deg per tick). 5.0 = 100°/s: a 90° flick takes ~0.9 s to catch up —
     * the head CHASES the rider's view like a real PTZ camera instead of snapping.
     */
    private static final float TURRET_TRACK_RATE = 5.0F;
    /** Vertical drift damping. */
    private static final float PITCH_DAMP = 0.95F;
    /** Eased steering input: ramps toward the raw A/D value so turns start/stop smoothly. */
    private float steerInput = 0.0F;
    /** Wheel radius in blocks (from the GLB: wheel mesh y half-extent ≈ 0.103). */
    public static final float WHEEL_RADIUS = 0.103F;

    // ---- client-side turret chase ------------------------------------------------------
    // The synced DATA_TURRET_YAW is only for OTHER players. For the local rider the chase must
    // run client-side every FRAME: a server-side chase resynced at 20 Hz feels like a rubber
    // band (1-2 ticks of dead time after every flick). The renderer reads this instead.
    private float clientTurretYaw = 0.0F;

    /** Local, frame-rate-chasing turret yaw (degrees, relative to hull). Client only. */
    public float clientTurretYaw() {
        return this.clientTurretYaw;
    }

    /**
     * Advances the local turret toward the rider's view with the PTZ rate limit.
     * Called from the renderer every frame with the real frame delta.
     */
    public void chaseTurretClient(float targetYaw, float deltaSeconds) {
        float gap = Mth.wrapDegrees(targetYaw - this.clientTurretYaw);
        float maxStep = TURRET_TRACK_RATE * deltaSeconds * 20.0F; // rate is per tick
        if (Math.abs(gap) <= maxStep) {
            this.clientTurretYaw = Mth.wrapDegrees(targetYaw);
        } else {
            this.clientTurretYaw = Mth.wrapDegrees(this.clientTurretYaw + Math.signum(gap) * maxStep);
        }
    }

    /** Snaps the local turret to the aim point (mount/dismount, teleports, mode changes). */
    public void snapTurretClient(float targetYaw) {
        this.clientTurretYaw = Mth.wrapDegrees(targetYaw);
    }

    // ---- wheel spin -------------------------------------------------------------------
    /** Accumulated wheel roll angle in degrees (positive = rolling forward). Client-side. */
    private double wheelRollDeg = 0.0D;
    private double lastWheelX, lastWheelZ;

    /** Current wheel roll angle for the renderer (degrees around the axle). */
    public double wheelRollDeg() {
        return this.wheelRollDeg;
    }

    /**
     * Integrates hull displacement into wheel rotation: angle = distance / radius.
     * Called client-side every frame with the interpolated entity position.
     */
    public void integrateWheelRollClient(double x, double z, float deltaSeconds) {
        double dx = x - this.lastWheelX;
        double dz = z - this.lastWheelZ;
        this.lastWheelX = x;
        this.lastWheelZ = z;
        double dist = Math.sqrt(dx * dx + dz * dz);
        // sign: moving forward (+Z local) rolls the wheels forward
        double forwardSpeed = 0.0D;
        if (this.isVehicle() && this.getControllingPassenger() instanceof Player rider) {
            forwardSpeed = rider.zza;
        }
        double sign = forwardSpeed >= 0 ? 1.0 : -1.0;
        // project displacement onto the hull forward axis so side-slip doesn't spin wheels
        double rad = Math.toRadians(this.getYRot());
        double fx = -Math.sin(rad), fz = Math.cos(rad);
        double along = dx * fx + dz * fz;
        this.wheelRollDeg += (along * sign / WHEEL_RADIUS) * (180.0 / Math.PI) * 1.0;
        // small dead-zone so standing still doesn't jitter
        if (Math.abs(dist) < 1e-5) {
            // no movement this frame
        }
    }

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
     * point even after navigation.stop(), which is exactly the "crazy U-turn" bug. Called when a
     * remote task is queued AND every autopilot tick, so no stale MOVE_TO can ever fight us.
     * (Mob.serverAiStep() is final in 1.21.1 — this is the supported way to keep AI hands off.)
     */
    private void clearStaleMovement() {
        if (!this.level().isClientSide) {
            this.getNavigation().stop();
            this.getMoveControl().setWantedPosition(this.getX(), this.getY(), this.getZ(), 0.0D);
        }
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
            // ---- tank-style steering -------------------------------------------
            // A/D steer the hull. Turn authority scales with |forward input|:
            //   stopped  -> 45% authority (heavy vehicle, pivots slowly in place)
            //   cruising -> 100% authority (speed carries the turn, like a real car)
            float speedFactor = 0.45F + 0.55F * Math.abs(rider.zza);
            // Smooth the steering INPUT itself (accel/decel of the turn rate): A/D are binary,
            // so a raw rate jump reads as a twitch. An eased value ramps over ~4 ticks.
            float input = Mth.clamp(this.steerInput + Mth.clamp(-rider.xxa - this.steerInput, -0.25F, 0.25F), -1.0F, 1.0F);
            this.steerInput = input;
            float steer = input * STEER_RATE * speedFactor;
            // constant-speed turn: never slow down while steering (real cars carry speed
            // through corners; scrubbing 30% on every A press is what made corners mushy)
            this.setYRot(this.getYRot() + steer);
            this.yRotO = this.getYRot();
            this.setXRot(this.getXRot() * PITCH_DAMP);
            this.setRot(this.getYRot(), this.getXRot());
            this.yBodyRot = this.getYRot();
            this.yHeadRot = this.yBodyRot;

            // turret CHASES the rider's view at a limited traverse rate (real PTZ camera):
            // flick the view and the head swings over smoothly with ease-out: the PTZ motor
            // is fast when the gap is large and gentles down as it approaches the target
            // (a proportional controller, exactly like real servo-driven camera rigs).
            if (this.isTurretAim()) {
                float target = Mth.wrapDegrees(rider.getYRot() - this.getYRot());
                float gap = Mth.wrapDegrees(target - this.getTurretYaw());
                // P-controller: step = gap * responsiveness, clamped to the motor's max rate.
                // Large flick: full-speed swing. Small correction: proportional, no overshoot.
                float maxStep = TURRET_TRACK_RATE;
                float step = Mth.clamp(gap * 0.30F, -maxStep, maxStep);
                this.setTurretYaw(this.getTurretYaw() + step);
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
