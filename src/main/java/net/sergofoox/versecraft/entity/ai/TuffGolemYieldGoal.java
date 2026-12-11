package net.sergofoox.versecraft.entity.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.sergofoox.versecraft.entity.TuffGolem;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;

public class TuffGolemYieldGoal extends Goal {

    private static final int MAX_YIELD_TICKS = 30;
    private static final int YIELD_COOLDOWN_TICKS = 35;
    private static final int NO_SPACE_COOLDOWN_TICKS = 15;

    private final TuffGolem golem;
    private final double speedModifier;
    @Nullable
    private TuffGolem yieldTo;
    @Nullable
    private BlockPos yieldPos;
    private int yieldTicks = 0;
    private int collisionTicks = 0;
    private int cooldown = 0;

    public TuffGolemYieldGoal(TuffGolem golem, double speedModifier) {
        this.golem = golem;
        this.speedModifier = speedModifier;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public boolean canUse() {
        if (!this.golem.isAlive()
                || this.golem.isDeadOrDying()
                || this.golem.isBusyWithAnim()
                || this.golem.isTargetingItem()) {
            return false;
        }

        if (this.cooldown > 0) {
            this.cooldown--;
            return false;
        }

        BlockPos myHome = this.golem.getOriginPos();
        boolean nearlyAtOwnHome = this.golem.wantsToSleep()
                && myHome != null
                && this.golem.distanceToSqr(Vec3.atBottomCenterOf(myHome)) <= 0.25D;

        AABB box = this.golem.getBoundingBox().inflate(2.2D, 1.0D, 2.2D);
        List<TuffGolem> nearby = this.golem.level().getEntitiesOfClass(
                TuffGolem.class,
                box,
                other -> other != this.golem
                        && other.isAlive()
                        && !other.isBusyWithAnim()
                        && !other.isYielding()
                        && other.isActivelyWalking()
        );

        if (nearby.isEmpty()) {
            return false;
        }

        TuffGolem chosen = null;
        double bestScore = Double.NEGATIVE_INFINITY;

        for (TuffGolem other : nearby) {
            if (!shouldYieldTo(other, nearlyAtOwnHome)) {
                continue;
            }

            double distSq = this.golem.distanceToSqr(other);
            boolean crowding = distSq <= 1.25D;
            boolean blockingHome = other.wantsToSleep()
                    && other.getOriginPos() != null
                    && this.golem.distanceToSqr(Vec3.atBottomCenterOf(other.getOriginPos())) <= 1.25D;
            boolean inPath = distSq <= 4.0D && isInFrontOf(other);

            if (!crowding && !blockingHome && !inPath) {
                continue;
            }

            double score = (blockingHome ? 10.0D : 0.0D) + (crowding ? 5.0D : 0.0D) - distSq;
            if (score > bestScore) {
                bestScore = score;
                chosen = other;
            }
        }

        if (chosen == null) {
            return false;
        }

        BlockPos sidePos = findYieldPos(chosen);
        if (sidePos == null) {
            this.cooldown = NO_SPACE_COOLDOWN_TICKS;
            return false;
        }

        this.yieldTo = chosen;
        this.yieldPos = sidePos;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        if (!this.golem.isAlive()
                || this.golem.isDeadOrDying()
                || this.golem.isBusyWithAnim()
                || this.golem.isTargetingItem()
                || this.yieldPos == null
                || this.yieldTicks >= MAX_YIELD_TICKS
                || this.collisionTicks >= 8) {
            return false;
        }

        if (this.golem.getNavigation().isDone()) {
            return false;
        }

        if (this.yieldTicks >= 10) {
            if (this.yieldTo == null
                    || !this.yieldTo.isAlive()
                    || this.yieldTo.isBusyWithAnim()
                    || (!this.yieldTo.isActivelyWalking() && this.golem.distanceToSqr(this.yieldTo) > 1.5D)
                    || this.golem.distanceToSqr(this.yieldTo) > 6.25D) {
                return false;
            }
        }

        return true;
    }

    @Override
    public void start() {
        this.golem.setYielding(true);
        this.yieldTicks = 0;
        this.collisionTicks = 0;
        if (this.yieldPos != null) {
            this.golem.getNavigation().moveTo(
                    this.yieldPos.getX() + 0.5D,
                    this.yieldPos.getY(),
                    this.yieldPos.getZ() + 0.5D,
                    0,
                    this.speedModifier
            );
        }
    }

    @Override
    public void tick() {
        this.yieldTicks++;
        if (this.golem.horizontalCollision) {
            this.collisionTicks++;
        } else {
            this.collisionTicks = 0;
        }
    }

    @Override
    public void stop() {
        this.golem.setYielding(false);
        this.yieldTo = null;
        this.yieldPos = null;
        this.collisionTicks = 0;
        this.cooldown = YIELD_COOLDOWN_TICKS;
        this.golem.getNavigation().stop();
    }

    private boolean shouldYieldTo(TuffGolem other, boolean nearlyAtOwnHome) {
        if (nearlyAtOwnHome) {
            return this.golem.isDeeperGolem(other);
        }

        if (this.golem.wantsToSleep()) {
            if (this.golem.isDeeperGolem(other)) {
                return true;
            }
            if (other.isTargetingItem()) {
                return this.golem.distanceToSqr(other) <= 2.25D;
            }
            if (other.wantsToSleep()) {
                return this.golem.distanceToSqr(other) <= 1.25D && other.getId() < this.golem.getId();
            }
            return false;
        }

        if (other.isTargetingItem() || other.wantsToSleep()) {
            return true;
        }

        return this.golem.distanceToSqr(other) <= 1.5D && other.getId() < this.golem.getId();
    }

    private boolean isInFrontOf(TuffGolem other) {
        Vec3 otherDir = getMovementDirection(other);
        if (otherDir == null) {
            return false;
        }
        Vec3 toMe = new Vec3(this.golem.getX() - other.getX(), 0.0D, this.golem.getZ() - other.getZ());
        double lenSq = toMe.lengthSqr();
        if (lenSq < 1.0E-4D) {
            return true;
        }
        return otherDir.dot(toMe.scale(1.0D / Math.sqrt(lenSq))) > 0.35D;
    }

    @Nullable
    private static Vec3 getMovementDirection(TuffGolem golem) {
        Path path = golem.getNavigation().getPath();
        if (path != null && !path.isDone() && path.getNextNodeIndex() < path.getNodeCount()) {
            BlockPos next = path.getNextNode().asBlockPos();
            Vec3 dir = new Vec3(next.getX() + 0.5D - golem.getX(), 0.0D, next.getZ() + 0.5D - golem.getZ());
            if (dir.lengthSqr() > 1.0E-4D) {
                return dir.normalize();
            }
        }
        Vec3 vel = new Vec3(golem.getDeltaMovement().x, 0.0D, golem.getDeltaMovement().z);
        if (vel.lengthSqr() > 1.0E-4D) {
            return vel.normalize();
        }
        Vec3 look = golem.getLookAngle();
        Vec3 horizLook = new Vec3(look.x, 0.0D, look.z);
        return horizLook.lengthSqr() > 1.0E-4D ? horizLook.normalize() : null;
    }

    @Nullable
    private BlockPos findYieldPos(TuffGolem other) {
        Level level = this.golem.level();
        BlockPos origin = this.golem.blockPosition();
        Vec3 otherDir = getMovementDirection(other);
        if (otherDir == null) {
            Vec3 fallback = new Vec3(this.golem.getX() - other.getX(), 0.0D, this.golem.getZ() - other.getZ());
            otherDir = fallback.lengthSqr() > 1.0E-4D ? fallback.normalize() : new Vec3(1.0D, 0.0D, 0.0D);
        }
        Vec3 rightVec = new Vec3(-otherDir.z, 0.0D, otherDir.x);

        BlockPos otherHome = other.wantsToSleep() ? other.getOriginPos() : null;
        BlockPos best = null;
        double bestScore = Double.NEGATIVE_INFINITY;

        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int manhattan = Math.abs(dx) + Math.abs(dz);
                if (manhattan == 0 || manhattan > 3) {
                    continue;
                }
                for (int dy = 1; dy >= -1; dy--) {
                    BlockPos candidate = origin.offset(dx, dy, dz);
                    if (otherHome != null && candidate.equals(otherHome)) {
                        continue;
                    }
                    if (!TuffGolem.isWalkableSpot(level, candidate)) {
                        continue;
                    }

                    AABB cellBox = new AABB(candidate).inflate(0.1D);
                    boolean occupied = !level.getEntitiesOfClass(
                            TuffGolem.class,
                            cellBox,
                            g -> g != this.golem && g.isAlive()
                    ).isEmpty();
                    if (occupied) {
                        continue;
                    }

                    Path path = this.golem.getNavigation().createPath(candidate, 0);
                    if (path == null || !path.canReach()) {
                        continue;
                    }

                    Vec3 offsetFromOther = new Vec3(
                            candidate.getX() + 0.5D - other.getX(),
                            0.0D,
                            candidate.getZ() + 0.5D - other.getZ()
                    );
                    double distFromOtherSq = offsetFromOther.lengthSqr();
                    if (distFromOtherSq < 1.0D) {
                        continue;
                    }

                    Vec3 stepVec = new Vec3(dx, 0.0D, dz).normalize();
                    double lateralAlign = Math.abs(stepVec.dot(rightVec));
                    double rightBias = stepVec.dot(rightVec) * 0.4D;
                    double pathLineClearance = Math.abs(offsetFromOther.dot(rightVec));

                    double score = lateralAlign * 3.0D + pathLineClearance * 2.0D + rightBias + Math.min(distFromOtherSq, 4.0D) * 0.5D;
                    if (otherHome != null && candidate.distSqr(otherHome) <= 1.5D) {
                        score -= 4.0D;
                    }

                    if (score > bestScore) {
                        bestScore = score;
                        best = candidate;
                    }
                    break;
                }
            }
        }

        return best;
    }
}
