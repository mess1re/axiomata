package me.mss1r.axiomata.ballistics;

import me.mss1r.axiomata.ballistics.profile.EntityMaterials;
import me.mss1r.axiomata.collision.StructureCollisionResolver;
import me.mss1r.axiomata.ballistics.profile.ImpactMaterialProfile;
import net.minecraft.world.level.ClipContext;
import me.mss1r.axiomata.ballistics.profile.ProjectilePhysicsProfile;
import me.mss1r.axiomata.data.profile.ProfileCatalog;
import me.mss1r.axiomata.collision.CollidableStructure;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public abstract class BallisticProjectile extends ThrowableItemProjectile {
    private static final double RENDER_DISTANCE = 160.0D;

    private static final String TAG_BASE_DAMAGE = "BaseDamage";
    private static final String TAG_REFERENCE_SPEED = "ReferenceSpeedMps";
    private static final String TAG_IN_GROUND = "InGround";
    private static final String TAG_SHAKE_TIME = "ShakeTime";
    private static final String TAG_PHYSICS_PROFILE = "PhysicsProfile";
    private static final String TAG_BLOCK_AUTHORITY = "BlockAuthority";
    private static final String TAG_RESPONSIBLE_PLAYER = "ResponsiblePlayer";
    private static final double TICKS_PER_SECOND = 20.0D;
    /** Per-tick velocity multiplier vanilla applies to thrown projectiles in air. */
    private static final double VANILLA_AIR_RETENTION = 0.99D;
    /** Ticks a client extrapolates past the latest server position before waiting for the next one. */
    private static final int MAX_TICKS_AHEAD = 3;
    /**
     * Exact launch velocity. The spawn packet clamps velocity to 3.9 blocks/tick, and a cannon ball is about five times
     * faster.
     */
    private static final EntityDataAccessor<Vector3f> LAUNCH_VELOCITY =
            SynchedEntityData.defineId(BallisticProjectile.class, EntityDataSerializers.VECTOR3);

    private boolean applyingPredictedPhysics;
    private boolean hitEntityThisTick;
    private static final int MAX_CONTACTS_PER_TICK = 8;
    private boolean redirected;
    private Vec3 segmentStart = Vec3.ZERO;
    private Vec3 segmentEnd = Vec3.ZERO;
    private boolean vanillaMove;
    private double timeLeft;
    private Vec3 outgoing;
    private final Set<Integer> hitTargets = new HashSet<>();
    protected boolean inGround;
    protected int shakeTime;
    private double baseDamage = 2;
    private double referenceSpeedMps;
    private SoundEvent hitSound = SoundEvents.ARROW_HIT;
    @Nullable
    private ResourceLocation physicsProfileId;
    // Set from the shooter while the superclass constructs, so these must not have initializers.
    private boolean blockAuthorityEnabled;
    @Nullable
    private UUID responsiblePlayerId;
    /** Game time of the last flight tick, used to detect shots the level stopped ticking (see DistantFlight). */
    private long lastFlownTick = Long.MIN_VALUE;
    /** Entry point into the body it is stuck in; the remaining energy opens the crater there. */
    @Nullable
    private Vec3 craterMouth;
    @Nullable
    private Vec3 craterFace;
    /** Client only: last server position, and how far the shot moved in the server tick before it. */
    @Nullable
    private Vec3 serverPosition;
    private Vec3 serverStep = Vec3.ZERO;
    private int serverPositionsThisTick;
    private int ticksAheadOfServer;

    public BallisticProjectile(EntityType<? extends BallisticProjectile> entityEntityType, Level level) {
        super(entityEntityType, level);
        moveItself();
    }

    @Override
    //? if <1.21 {
    /*protected void defineSynchedData() {
        super.defineSynchedData();
        SynchedEntityData data = this.entityData;
    *///?} else {
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        var data = builder;
    //?}
        data.define(LAUNCH_VELOCITY, new Vector3f());
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distanceSquared) {
        double range = RENDER_DISTANCE * getViewScale();
        return distanceSquared < range * range;
    }

    public BallisticProjectile(EntityType<? extends BallisticProjectile> type, LivingEntity shooter, Level level) {
        super(type, shooter, level);
        moveItself();
    }

    /**
     * Shots move and collide on their own. A moving engine's arm or frame must not push or carry them, e.g. a slow
     * stone just released from a low-power throw.
     */
    private void moveItself() {
        noPhysics = true;
    }

    @Override
    protected Item getDefaultItem() {
        return Items.STONE;
    }

    // Vanilla gravity is skipped: {@link #flyThroughAir} applies drag and gravity after the move.
    //? if <1.21 {
    /*@Override
    protected float getGravity() {
        return 0.0F;
    }
    *///?} else {
    @Override
    protected double getDefaultGravity() {
        return 0.0D;
    }
    //?}

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putDouble(TAG_BASE_DAMAGE, baseDamage);
        tag.putDouble(TAG_REFERENCE_SPEED, referenceSpeedMps);
        tag.putBoolean(TAG_IN_GROUND, inGround);
        tag.putInt(TAG_SHAKE_TIME, shakeTime);
        tag.putBoolean(blockAuthorityKey(), blockAuthorityEnabled);
        if (responsiblePlayerId != null) {
            tag.putUUID(TAG_RESPONSIBLE_PLAYER, responsiblePlayerId);
        }
        if (physicsProfileId != null) {
            tag.putString(TAG_PHYSICS_PROFILE, physicsProfileId.toString());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains(TAG_BASE_DAMAGE)) setBaseDamage(tag.getDouble(TAG_BASE_DAMAGE));
        if (tag.contains(TAG_REFERENCE_SPEED) && tag.getDouble(TAG_REFERENCE_SPEED) > 0) setReferenceSpeed(tag.getDouble(TAG_REFERENCE_SPEED));
        if (tag.contains(TAG_IN_GROUND)) {
            inGround = tag.getBoolean(TAG_IN_GROUND);
        }
        if (tag.contains(TAG_SHAKE_TIME)) {
            shakeTime = tag.getInt(TAG_SHAKE_TIME);
        }
        blockAuthorityEnabled = tag.getBoolean(blockAuthorityKey());
        responsiblePlayerId = tag.hasUUID(TAG_RESPONSIBLE_PLAYER) ? tag.getUUID(TAG_RESPONSIBLE_PLAYER) : null;
        physicsProfileId = tag.contains(TAG_PHYSICS_PROFILE)
                ? ResourceLocation.tryParse(tag.getString(TAG_PHYSICS_PROFILE))
                : null;
    }

    @Override
    protected boolean canHitEntity(Entity target) {
        // Ignore debris thrown from the hole this shot just made.
        if (target instanceof FallingBlockEntity || hasHitTarget(target) || !mayHitTarget(target)) {
            return false;
        }
        if (target instanceof CollidableStructure structure && !structure.collisionGroups().isEmpty()) {
            return true;
        }
        return super.canHitEntity(target);
    }

    @Override
    protected void onHit(HitResult hitResult) {
        if (hitResult instanceof EntityHitResult contact) {
            // A vanilla entity hit has no part information. Supplemental sweeps already carry it.
            if (!level().isClientSide && !(contact instanceof ProjectileSweep.PartHit)
                    && contact.getEntity() instanceof CollidableStructure structure && !structure.collisionGroups().isEmpty()) {
                var face = StructureCollisionResolver.clipSurface(structure, segmentStart, segmentEnd,
                        getSupplementalEntitySweepPadding()).orElse(null);
                if (face != null) {
                    contact = new ProjectileSweep.PartHit(contact.getEntity(), face);
                    hitResult = contact;
                }
            }
            if (deflectStructure(contact)) return;
            damageNonLivingTarget(contact);
            hitEntityThisTick = true;
        }
        super.onHit(hitResult);
    }

    @Override
    protected void onHitEntity(EntityHitResult entityHitResult) {
        super.onHitEntity(entityHitResult);
        if (entityHitResult.getEntity().level().isClientSide()) return;
        Entity hitTarget = entityHitResult.getEntity();
        rememberHitTarget(hitTarget);
        var impact = impactTarget(hitTarget, entityHitResult.getLocation());
        if (impact != null && impact.physics().passedThrough()) {
            continueThrough(impact.physics());
        } else if (!hasPendingRedirect()) discard();
    }

    @Override
    public void tick() {
        Vec3 previousPos = position();
        Vec3 previousMovement = getDeltaMovement();
        segmentStart = previousPos;
        segmentEnd = previousPos.add(previousMovement);
        hitEntityThisTick = false;
        redirected = false;
        outgoing = null;
        timeLeft = 1.0;

        if (this.level().isClientSide && !shouldPredictMotionOnClient()) {
            this.xo = getX();
            this.yo = getY();
            this.zo = getZ();
            super.baseTick();
            followServer();
            return;
        }

        applyingPredictedPhysics = true;
        try {
            vanillaMove = true;
            super.tick();
            // Trace the original segment only until the first turn. Later legs get their own sweep.
            if (!redirected && !inGround && !isRemoved() && level() instanceof ServerLevel server) {
                sweepMissedEntityHit(server, previousPos, position(), previousMovement);
            }
            vanillaMove = false;
            if (redirected && !isRemoved() && level() instanceof ServerLevel server) {
                finishRedirectedMove(server);
            }
            if (!this.inGround && !this.isRemoved()) {
                flyThroughAir();
            }
        } finally {
            vanillaMove = false;
            applyingPredictedPhysics = false;
        }

    }

    protected final boolean redirectedThisTick() { return redirected; }

    /** Called from a block hit. Synthetic fallback hits have no reliable face. */
    protected final boolean redirectAt(BlockHitResult hit, Vec3 velocity) {
        return !hit.isInside() && redirectAt(hit.getLocation(), Vec3.atLowerCornerOf(hit.getDirection().getNormal()), velocity);
    }

    protected final boolean hasPendingRedirect() { return outgoing != null; }

    private boolean redirectAt(Vec3 point, Vec3 normal, Vec3 velocity) {
        if ((!vanillaMove && !redirected) || velocity.lengthSqr() < 1E-8) return false;
        if (velocity.dot(normal) <= 0 || getDeltaMovement().dot(normal) >= 0) return false;
        if (vanillaMove) {
            timeLeft = Math.max(0, 1 - segmentStart.distanceTo(point) / Math.max(1E-8, segmentStart.distanceTo(segmentEnd)));
        }
        redirected = true;
        outgoing = velocity;
        setPos(point.add(normal.scale(1E-4)));
        // Vanilla still adds the current motion after onHit returns. We've already reached the face.
        setDeltaMovement(Vec3.ZERO);
        return true;
    }

    private void finishRedirectedMove(ServerLevel level) {
        for (int contacts = 1; contacts < MAX_CONTACTS_PER_TICK && timeLeft > 1E-6; contacts++) {
            Vec3 motion = outgoing;
            outgoing = null;
            setDeltaMovement(motion);
            Vec3 start = position();
            Vec3 end = start.add(motion.scale(timeLeft));
            segmentStart = start;
            segmentEnd = end;
            var block = level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            Vec3 limit = block.getLocation();
            var entity = start.distanceToSqr(limit) < 1E-12 ? null : ProjectileSweep.findFirstEntityHit(
                    level, this, start, limit, limit.subtract(start), this::canHitEntity, getSupplementalEntitySweepPadding());
            if (entity == null && block.getType() == HitResult.Type.MISS) {
                setPos(end);
                break;
            }
            HitResult hit = entity == null ? block : entity;
            timeLeft = Math.max(0, timeLeft - start.distanceTo(hit.getLocation()) / motion.length());
            setPos(hit.getLocation());
            onHit(hit);
            if (isRemoved() || inGround) return;
            if (outgoing == null) break;
        }
        // The budget only limits work in this tick. Keep the last bounce for the next one.
        Vec3 motion = outgoing != null ? outgoing : getDeltaMovement();
        outgoing = null;
        setDeltaMovement(motion.scale(isInWater() ? 0.8 : VANILLA_AIR_RETENTION));
        markMotionDirty();
    }

    protected final double remainingMoveDistance() {
        return timeLeft * getDeltaMovement().length();
    }

    protected boolean shouldPredictMotionOnClient() {
        return false;
    }

    @Override
    //? if <1.21 {
    /*public void lerpTo(double x, double y, double z, float yaw, float pitch, int interpolationSteps, boolean teleport) {
    *///?} else {
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int interpolationSteps) {
    //?}
        Vec3 target = new Vec3(x, y, z);
        if (shouldPredictMotionOnClient()) {
            setPos(x, y, z);
        } else if (!target.equals(lerpTarget()) && !target.equals(position())) {
            // A rotation-only packet resends the current position or target.
            startFollowingServer();
            serverStep = target.subtract(serverPosition);
            serverPosition = target;
            serverPositionsThisTick++;
        }
        setRot(yaw, pitch);
    }

    private Vec3 lerpTarget() {
        return serverPosition != null ? serverPosition : position();
    }

    /** Starts at the spawn position with the exact launch velocity. */
    private void startFollowingServer() {
        if (serverPosition == null) {
            serverPosition = position();
            serverStep = new Vec3(entityData.get(LAUNCH_VELOCITY));
        }
    }

    //? if >=1.21 {
    @Override
    public double lerpTargetX() {
        return lerpTarget().x;
    }

    @Override
    public double lerpTargetY() {
        return lerpTarget().y;
    }

    @Override
    public double lerpTargetZ() {
        return lerpTarget().z;
    }
    //?}

    /**
     * Client: shows the shot where the server has it now, extrapolating from the latest server position by the last
     * server step for each elapsed tick. Server updates arrive unevenly (none one tick, two the next), so the shot
     * keeps moving through gaps and later positions correct it. A shot the server stopped has no velocity and stays
     * put.
     */
    private void followServer() {
        startFollowingServer();
        ticksAheadOfServer = Mth.clamp(ticksAheadOfServer + 1 - serverPositionsThisTick, 0, MAX_TICKS_AHEAD);
        serverPositionsThisTick = 0;
        Vec3 step = getDeltaMovement().lengthSqr() > 1.0E-8D ? serverStep : Vec3.ZERO;
        Vec3 shown = serverPosition.add(step.scale(ticksAheadOfServer));
        setPos(shown.x, shown.y, shown.z);
    }

    /**
     * Applies air drag from mass, diameter and drag coefficient, plus real gravity, instead of vanilla's flat 1% per
     * tick, which slows heavy balls far too much. In water, vanilla's drag still applies.
     */
    private void flyThroughAir() {
        if (level() instanceof ServerLevel serverLevel) {
            lastFlownTick = serverLevel.getGameTime();
            DistantFlight.track(this);
        }
        Vec3 movement = getDeltaMovement();
        if (isInWater()) {
            if (!isNoGravity()) {
                super.setDeltaMovement(movement.add(0.0D, -Ballistics.GRAVITY, 0.0D));
            }
            return;
        }
        ProjectilePhysicsProfile physics = getPhysicsProfile();
        double gravity = isNoGravity() ? 0.0D : Ballistics.GRAVITY;
        Ballistics.Flight air = new Ballistics.Flight(gravity, physics.airDrag(physics.diameterOf(this)),
                0.0D, 0);
        super.setDeltaMovement(air.afterMove(movement.scale(1.0D / VANILLA_AIR_RETENTION)));
    }

    /** Whether it flew on the given game tick. */
    public boolean flewOn(long gameTime) {
        return lastFlownTick == gameTime;
    }

    /** True while in the air, not stuck in or resting on anything. */
    public boolean isInFlight() {
        return !inGround && !isRemoved();
    }

    @Override
    public void setDeltaMovement(Vec3 deltaMovement) {
        super.setDeltaMovement(deltaMovement);
        if (!level().isClientSide && tickCount == 0) {
            if (!(referenceSpeedMps > 0) && deltaMovement.lengthSqr() > 0) setReferenceSpeed(deltaMovement.length() * TICKS_PER_SECOND);
            entityData.set(LAUNCH_VELOCITY, deltaMovement.toVector3f());
        }
        if (!level().isClientSide && tickCount > 0 && !applyingPredictedPhysics) {
            markMotionDirty();
        }
    }

    protected void markMotionDirty() {
        this.hasImpulse = true;
    }

    protected boolean sweepMissedEntityHit(ServerLevel serverLevel, Vec3 previousPos, Vec3 currentPos, Vec3 previousMovement) {
        if (hitEntityThisTick || !shouldSupplementalEntitySweep()) {
            return false;
        }

        EntityHitResult hit = ProjectileSweep.findFirstEntityHit(serverLevel, this, previousPos, currentPos,
                previousMovement, this::canHitEntity, getSupplementalEntitySweepPadding());
        if (hit == null) {
            return false;
        }

        hitEntityThisTick = true;
        if (deflectStructure(hit)) return true;
        damageNonLivingTarget(hit);
        onHitEntity(hit);
        return true;
    }

    protected boolean shouldSupplementalEntitySweep() {
        return true;
    }

    protected double getSupplementalEntitySweepPadding() {
        return Math.max(0.35D, getBbWidth() * 0.5D);
    }

    @Override
    protected void onHitBlock(BlockHitResult blockHitResult) {
        notifyHitBlock(blockHitResult);
    }

    private void notifyHitBlock(BlockHitResult hit) {
        // Some blocks shatter or ignite inside the vanilla callback, before penetration is resolved.
        if (level() instanceof ServerLevel server && !impacts().allowsBlockHit(server, hit, breaker(), ImpactSource.of(this))) return;
        super.onHitBlock(hit);
    }

    public double getBaseDamage() { return baseDamage; }

    public void setBaseDamage(double damage) {
        if (!(damage >= 0) || !Double.isFinite(damage)) throw new IllegalArgumentException("damage must be finite and nonnegative");
        baseDamage = damage;
    }

    public double getReferenceSpeed() {
        return getPhysicsProfile().directHit().referenceSpeed().orElse(referenceSpeedMps);
    }

    public void setReferenceSpeed(double speedMps) {
        if (!(speedMps > 0) || !Double.isFinite(speedMps)) throw new IllegalArgumentException("reference speed must be finite and positive");
        referenceSpeedMps = speedMps;
    }

    protected void setImpactSound(SoundEvent soundEvent) {
        this.hitSound = soundEvent;
    }

    protected SoundEvent getImpactSound() {
        return hitSound != null ? hitSound : SoundEvents.ANVIL_LAND;
    }

    @Override
    public void setOwner(@Nullable Entity owner) {
        super.setOwner(owner);
        if (hasBlockAuthority(owner)) {
            blockAuthorityEnabled = true;
            responsiblePlayerId = responsibleUuid(owner);
        }
    }

    /**
     * Lets a burst not fired by an engine (e.g. a placed pot) break blocks, with {@code responsible} as the player to
     * blame.
     */
    public void reachBlocksAs(@Nullable UUID responsible) {
        blockAuthorityEnabled = true;
        responsiblePlayerId = responsible;
    }

    /** Retains block-damage permission if the shooter is unloaded or removed. */
    public boolean canDamageBlocks() {
        return blockAuthorityEnabled;
    }

    /** Uses a different profile than the entity type's, for variants such as explosive rounds. */
    public void setPhysicsProfile(ResourceLocation profileId) {
        this.physicsProfileId = profileId;
    }

    public ProjectilePhysicsProfile getPhysicsProfile() {
        return physicsProfileId != null
                ? profileCatalog().get(physicsProfileId)
                : profileCatalog().forEntity(this.getType());
    }

    /**
     * Penetrates the hit block as far as it can. If it exits the far side it is moved there and keeps flying at the
     * remaining speed; otherwise the result says where it stopped.
     */
    protected ImpactResults.Drive driveInto(ServerLevel level, BlockHitResult hit) {
        return driveInto(level, hit, 64.0D);
    }

    /** As {@link #driveInto}, but never advances farther than the remaining movement in this tick. */
    protected ImpactResults.Drive driveInto(ServerLevel level, BlockHitResult hit, double maxDistance) {
        Vec3 velocity = getDeltaMovement();
        double speed = velocity.length();
        notifyHitBlock(hit);
        if (!blockAuthorityEnabled || speed < 1.0E-6D) {
            craterMouth = hit.getLocation();
            craterFace = Vec3.atLowerCornerOf(hit.getDirection().getNormal());
            return new ImpactResults.Drive(false, hit.getLocation(), speed, hit.getBlockPos(), hit.getLocation(),
                    Vec3.atLowerCornerOf(hit.getDirection().getNormal()));
        }
        ProjectilePhysicsProfile physics = getPhysicsProfile();
        double metresPerSecond = TICKS_PER_SECOND;
        ImpactResults.Drive drive = impacts().drive(level, physics, physics.diameterOf(this),
                hit.getLocation(), hit.getBlockPos(), velocity.scale(metresPerSecond), breaker(), maxDistance, ImpactSource.of(this));
        double kept = drive.speed() / metresPerSecond;
        if (drive.passedThrough()) {
            ProjectileImpulses.surface(level, hit.getLocation(), Vec3.atLowerCornerOf(hit.getDirection().getNormal()),
                    ImpactSource.of(this), Math.max(0, physics.kineticEnergy(realSpeed(speed)) - physics.kineticEnergy(drive.speed())),
                    Math.max(0, physics.mass() * (realSpeed(speed) - drive.speed())));
            setPos(drive.position().x, drive.position().y, drive.position().z);
            setDeltaMovement(velocity.scale(kept / speed));
            hasImpulse = true;
        }
        craterMouth = drive.passedThrough() ? null : drive.mouth();
        craterFace = drive.passedThrough() ? null : drive.face();
        return new ImpactResults.Drive(drive.passedThrough(), drive.position(), kept, drive.block(),
                drive.mouth(), drive.face());
    }

    /**
     * Spends the remaining energy where the shot stopped: breaks the surrounding material, then sets off any charge and
     * fire. {@code speed} is in blocks/tick.
     */
    protected void arrive(ServerLevel level, Vec3 at, double speed) {
        arrive(level, at, speed, getDeltaMovement());
    }

    /** Preserves the incoming direction when a delayed fuse bursts after the projectile has stopped. */
    protected void arrive(ServerLevel level, Vec3 at, double speed, Vec3 incoming) {
        ProjectilePhysicsProfile physics = getPhysicsProfile();
        Vec3 outward = incoming.lengthSqr() > 1.0E-8D
                ? incoming.normalize().reverse()
                : new Vec3(0.0D, 1.0D, 0.0D);
        if (craterMouth != null) ProjectileImpulses.surface(level, craterMouth,
                craterFace != null ? craterFace : outward, ImpactSource.of(this),
                physics.kineticEnergy(realSpeed(speed)), physics.mass() * realSpeed(speed));
        if (blockAuthorityEnabled && craterMouth != null) impacts().stop(level, craterMouth, craterFace != null ? craterFace : outward,
                outward.reverse(), physics, realSpeed(speed), physics.diameterOf(this), breaker(), ImpactSource.of(this));
        craterMouth = null;
        craterFace = null;
        double blastEnergy = payloadBlastEnergy(physics);
        ProjectilePhysicsProfile.Fire fire = payloadFire(physics);
        Player breaker = breaker();
        if (blastEnergy > 0) {
            var fragments = me.mss1r.axiomata.ballistics.impact.Fragmentation.release(
                    physics.casingMass() / physics.material().density(), blastEnergy, physics.material().fragmentation());
            FragmentFlight.emit(level, impacts(), ImpactSource.of(this), at, Vec3.ZERO, fragments,
                    physics.material(), physics.fragmentBlock(), physics.hardness(), breaker);
            double gasEnergy = fragments.remainingEnergyJ();
            ProjectileImpulses.blast(level, at, ImpactSource.of(this), gasEnergy, physics.blast().radius());
            if (blockAuthorityEnabled) impacts().blast(level, at, outward, gasEnergy, breaker, ImpactSource.of(this));
            ProjectileBlastResolver.applyBlast(level, at, ImpactSource.of(this), physics, speed);
        }
        if (blockAuthorityEnabled) impacts().ignite(level, at, fire, breaker, ImpactSource.of(this));
        if (fire.radius() > 0 && fire.burnSeconds() > 0) {
            var source = ImpactSource.of(this);
            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class,
                    new net.minecraft.world.phys.AABB(at, at).inflate(fire.radius()),
                    entity -> entity.isAlive() && !entity.fireImmune() && source.mayHit().test(entity))) {
                if (target.getBoundingBox().distanceToSqr(at) <= fire.radius() * fire.radius()
                        && net.minecraft.world.level.Explosion.getSeenPercent(at, target) > 0) {
                    target.setRemainingFireTicks(Math.max(target.getRemainingFireTicks(), fire.burnSeconds() * 20));
                }
            }
        }
        if (blockAuthorityEnabled && (blastEnergy > 0.0D || fire.radius() > 0.0D)) {
            onPayloadBurst(level, at, physics, responsiblePlayerId);
        }
    }

    /** Blast energy of the payload, in joules. */
    protected double payloadBlastEnergy(ProjectilePhysicsProfile physics) {
        return physics.blast().energy();
    }

    /** Fire spread by the payload. */
    protected ProjectilePhysicsProfile.Fire payloadFire(ProjectilePhysicsProfile physics) {
        return physics.fire();
    }

    /** Impact speed in m/s for a speed of {@code speed} blocks/tick. */
    public double realSpeed(double speed) {
        return speed * TICKS_PER_SECOND;
    }

    @Nullable
    private Player breaker() {
        // A change of crew while the shot is in the air must not change whose claims it can damage.
        if (responsiblePlayerId != null && level() instanceof ServerLevel serverLevel) {
            return resolvePlayer(serverLevel, responsiblePlayerId);
        }
        return responsiblePlayer(getOwner());
    }

    protected boolean canDeflect() { return false; }

    protected Vec3 deflection(ImpactMaterialProfile material, Vec3 normal) { return Vec3.ZERO; }

    protected void onDeflected(EntityHitResult hit, ImpactMaterialProfile material, Vec3 incoming, Vec3 reflected) {}

    private boolean deflectStructure(EntityHitResult hit) {
        Entity target = hit.getEntity();
        if (!canDeflect() || level().isClientSide || !mayHitTarget(target) || hasHitTarget(target)) return false;
        Vec3 point = hit.getLocation();
        Vec3 normal;
        ImpactMaterialProfile material;
        if (target instanceof CollidableStructure structure && !structure.collisionGroups().isEmpty()) {
            if (!(hit instanceof ProjectileSweep.PartHit part) || part.face.normal().lengthSqr() < .99) return false;
            material = part.material;
            normal = part.face.normal();
        } else {
            material = EntityMaterials.assigned(target, "");
            if (material == null) return false;
            var box = target.getBoundingBox();
            if (box.contains(segmentStart)) return false;
            var intersection = box.clip(segmentStart, segmentEnd);
            if (intersection.isEmpty()) return false;
            point = intersection.get();
            normal = ProjectilePhysics.entryNormal(box, point);
        }
        return material != null && deflectEntity(target, point, normal, material, deflection(material, normal));
    }

    private boolean deflectEntity(Entity target, Vec3 point, Vec3 normal, ImpactMaterialProfile material, Vec3 reflected) {
        Vec3 incoming = getDeltaMovement();
        if (!redirectAt(point, normal, reflected)) return false;
        rememberHitTarget(target);
        hitEntityThisTick = true;
        onDeflected(new EntityHitResult(target, point), material, incoming, reflected);
        return true;
    }

    private void damageNonLivingTarget(EntityHitResult hit) {
        Entity target = hit.getEntity();
        if (level().isClientSide || livingTarget(target) != null || !mayHitTarget(target) || hasHitTarget(target)) return;
        // The sweep already checked whether this entity can be hit. A material only decides how the shot bounces.
        double speed = getDeltaMovement().length() * TICKS_PER_SECOND;
        if (!(speed > 0)) return;
        var direct = getPhysicsProfile().directHit();
        double reference = getReferenceSpeed();
        float damage = (float) new me.mss1r.axiomata.ballistics.impact.DirectDamage(
                direct.damage().orElse(baseDamage), reference > 0 ? reference : speed).atSpeed(speed);
        var source = ProjectileCombat.source(level(), net.minecraft.resources.ResourceKey.create(
                net.minecraft.core.registries.Registries.DAMAGE_TYPE, direct.damageType()), this, impactAttacker());
        if (target instanceof ProjectileContactTarget structure) structure.hurtAtContact(source, damage, hit.getLocation());
        else target.hurt(source, damage);
    }

    public record EntityImpact(ProjectilePhysics.Hit physics, boolean damageApplied,
                               boolean shieldStopped, boolean shieldEmbedded) {
        public EntityImpact(ProjectilePhysics.Hit physics, boolean damageApplied) {
            this(physics, damageApplied, false, false);
        }
    }

    @Nullable
    protected EntityImpact impactTarget(Entity target, Vec3 at) {
        if (!(level() instanceof ServerLevel serverLevel)) return null;
        LivingEntity living = livingTarget(target);
        if (living == null || !mayHitTarget(target)) return null;
        var profile = getPhysicsProfile();
        Vec3 previousMotion = living.getDeltaMovement();
        var shot = me.mss1r.axiomata.ballistics.impact.LayeredImpact.Shot.circular(profile.mass(), profile.diameterOf(this));
        Vec3 velocity = getDeltaMovement().scale(TICKS_PER_SECOND);
        double reference = getReferenceSpeed();
        if (!(reference > 0)) reference = getDeltaMovement().length() * TICKS_PER_SECOND;
        if (!(reference > 0)) return null;
        float damage = (float) new me.mss1r.axiomata.ballistics.impact.DirectDamage(
                profile.directHit().damage().orElse(baseDamage), reference).atSpeed(getDeltaMovement().length() * TICKS_PER_SECOND);
        var original = ProjectileCombat.source(level(), net.minecraft.resources.ResourceKey.create(
                net.minecraft.core.registries.Registries.DAMAGE_TYPE, profile.directHit().damageType()), this, impactAttacker());
        var source = new DirectImpactSource(original, living, shot, velocity, profile.directHit());
        // Resolve against the equipment and motion at contact, before hurt can break armor or add knockback.
        var body = ProjectilePhysics.prepare(velocity.normalize(), at, living, target);
        var result = body.resolve(shot, velocity.length());
        Vec3 armorNormal = Vec3.ZERO;
        Vec3 reflected = Vec3.ZERO;
        if (canDeflect() && result.stoppedAtArmor() && !result.embedded() && (vanillaMove || redirected)) {
            armorNormal = body.normal();
            reflected = deflection(body.equipment().material(), armorNormal);
            if (reflected.lengthSqr() > 0) {
                source.armorDamageScale((float) (1 - reflected.lengthSqr() / getDeltaMovement().lengthSqr()));
            }
        }
        boolean applied = damage > 0 && target.hurt(source, damage);
        var shield = source.contact();
        // A pack can set HP damage to zero and still rely on the collision for knockback.
        if (damage > 0 && !applied && shield == null) return null;
        source.finishBlock();

        boolean stopped = shield != null && shield.exitSpeed() == 0;
        var direction = velocity.normalize();
        // A shield accepted by vanilla takes precedence over the armor behind it.
        if (shield != null) {
            result = body.resolve(shot, shield.exitSpeed());
            if (stopped && !shield.embedded() && canDeflect()) {
                Vec3 normal = living.getViewVector(1);
                deflectEntity(target, at, normal, source.shieldMaterial(), deflection(source.shieldMaterial(), normal));
            }
        } else if (reflected.lengthSqr() > 0) {
            deflectEntity(target, at, armorNormal, body.equipment().material(), reflected);
        }
        if (living.isAlive()) {
            living.setDeltaMovement(previousMotion);
            Vec3 change = result.targetVelocityMps().subtract(previousMotion.scale(TICKS_PER_SECOND));
            if (shield != null) change = change.add(direction.scale(shield.impulse() / body.mass()));
            if (outgoing != null) {
                change = velocity.subtract(outgoing.scale(TICKS_PER_SECOND)).scale(shot.massKg() / body.mass());
            }
            ImpactReactions.apply(new ImpactReactions.Impact(serverLevel, living, at, change,
                    ImpactReactions.Kind.DIRECT, ImpactSource.of(this)));
        }
        return new EntityImpact(result, applied, stopped, stopped && shield.embedded());
    }

    protected void continueThrough(ProjectilePhysics.Hit impact) {
        Vec3 direction = getDeltaMovement().normalize();
        setDeltaMovement(direction.scale(impact.exitSpeedMps() / TICKS_PER_SECOND));
        setPos(impact.exitPosition().x, impact.exitPosition().y, impact.exitPosition().z);
        hasImpulse = true;
    }

    @Nullable
    protected Entity impactAttacker() { return getOwner(); }

    protected LivingEntity livingTarget(Entity target) {
        return ProjectileCombat.livingTarget(target);
    }

    protected void rememberHitTarget(Entity target) {
        hitTargets.add(ProjectileCombat.targetId(target));
    }

    protected boolean hasHitTarget(Entity target) {
        return hitTargets.contains(ProjectileCombat.targetId(target));
    }

    protected abstract ProfileCatalog<ProjectilePhysicsProfile> profileCatalog();

    protected abstract ImpactResolver impacts();

    protected String blockAuthorityKey() { return TAG_BLOCK_AUTHORITY; }

    protected boolean hasBlockAuthority(@Nullable Entity owner) { return owner instanceof Player; }

    @Nullable
    protected UUID responsibleUuid(@Nullable Entity owner) {
        return owner instanceof Player player ? player.getUUID() : null;
    }

    @Nullable
    protected Player responsiblePlayer(@Nullable Entity owner) {
        return owner instanceof Player player ? player : null;
    }

    @Nullable
    protected Player resolvePlayer(ServerLevel level, @Nullable UUID id) {
        return ProtectedBlockAccess.playerFor(level, id);
    }

    protected boolean mayHitTarget(Entity target) {
        return mayHitFrom(getOwner(), impactAttacker(), target);
    }

    protected boolean mayHitFrom(@Nullable Entity machine, @Nullable Entity attacker, Entity target) {
        Entity logical = ProjectileCombat.logicalTarget(target);
        Entity owner = ProjectileCombat.logicalTarget(machine);
        Entity actor = ProjectileCombat.logicalTarget(attacker);
        return logical != owner && logical != actor && (actor == null || !actor.isAlliedTo(logical)
                || actor.getTeam() == null || actor.getTeam().isAllowFriendlyFire());
    }

    protected void onPayloadBurst(ServerLevel level, Vec3 position,
                                  ProjectilePhysicsProfile physics, @Nullable UUID responsible) {
    }

}
