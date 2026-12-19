package unknownsignal.arg.entity;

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
    public ScoutEntity(EntityType<? extends ScoutEntity> type, Level level) {
        super(type, level);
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
     * <p>Derived from the model: node 11 "Turret | faceted multi-camera optical head" sits at
     * (0, 2.377, 0.52) and its front-most lens face is at z = 0.879; the main lens cluster centre
     * is x = -0.045, y = 2.36. We push the point slightly (0.02) in front of the glass so the
     * near plane does not clip into the lens mesh. +Z is the vehicle's forward direction.</p>
     */
    public static final float CAMERA_X = -0.045F;
    public static final float CAMERA_Y = 2.36F;
    public static final float CAMERA_Z = 0.90F;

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

    /** In-vehicle driving: the hull faces the rider's look direction, WASD drives it. */
    @Override
    public void travel(Vec3 travelVector) {
        if (this.isAlive() && this.isVehicle() && this.getControllingPassenger() instanceof Player rider) {
            this.setYRot(rider.getYRot());
            this.yRotO = this.getYRot();
            this.setXRot(rider.getXRot() * 0.5F);
            this.setRot(this.getYRot(), this.getXRot());
            this.yBodyRot = this.getYRot();
            this.yHeadRot = this.yBodyRot;

            this.setSpeed(0.45F);
            super.travel(new Vec3(rider.xxa, 0.0D, rider.zza));
        } else {
            super.travel(travelVector);
        }
    }
}
