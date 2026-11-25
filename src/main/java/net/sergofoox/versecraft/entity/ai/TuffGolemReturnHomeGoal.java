package net.sergofoox.versecraft.entity.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.sergofoox.versecraft.entity.TuffGolem;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

public class TuffGolemReturnHomeGoal extends Goal {

    private final TuffGolem golem;
    private final double speedModifier;
    private int repathCooldown = 0;
    private double bestHorizDistSq = Double.MAX_VALUE;
    private int noProgressTicks = 0;

    public TuffGolemReturnHomeGoal(TuffGolem golem, double speedModifier) {
        this.golem = golem;
        this.speedModifier = speedModifier;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return this.golem.isAlive()
                && !this.golem.isDeadOrDying()
                && !this.golem.isBusyWithAnim()
                && this.golem.wantsToSleep()
                && this.golem.getOriginPos() != null;
    }

    @Override
    public boolean canContinueToUse() {
        return this.golem.isAlive()
                && !this.golem.isDeadOrDying()
                && !this.golem.isBusyWithAnim()
                && this.canUse();
    }

    @Override
    public void start() {
        this.repathCooldown = 0;
        this.bestHorizDistSq = Double.MAX_VALUE;
        this.noProgressTicks = 0;
        BlockPos home = this.golem.getOriginPos();
        if (home != null) {
            this.golem.getNavigation().moveTo(home.getX() + 0.5D, home.getY(), home.getZ() + 0.5D, 0, this.speedModifier);
        }
    }

    @Override
    public void stop() {
        this.golem.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (!this.golem.isAlive() || this.golem.isDeadOrDying()) {
            this.stop();
            return;
        }

        BlockPos home = this.golem.getOriginPos();
        if (home == null) {
            return;
        }

        Level level = this.golem.level();
        if (!level.getBlockState(home).canBeReplaced()) {
            BlockPos fallback = findNearestFreeHomeSpot(level, home);
            if (fallback != null && !fallback.equals(home)) {
                this.golem.setOriginPos(fallback);
                home = fallback;
                this.bestHorizDistSq = Double.MAX_VALUE;
                this.noProgressTicks = 0;
                this.repathCooldown = 0;
            }
        }

        double targetX = home.getX() + 0.5D;
        double targetZ = home.getZ() + 0.5D;
        double targetY = home.getY();

        Vec3 pos = this.golem.position();
        double toTargetX = targetX - pos.x;
        double toTargetZ = targetZ - pos.z;
        double horizDistSq = toTargetX * toTargetX + toTargetZ * toTargetZ;
        double dy = Math.abs(pos.y - targetY);

        if (horizDistSq < this.bestHorizDistSq - 0.0025D) {
            this.bestHorizDistSq = horizDistSq;
            this.noProgressTicks = 0;
        } else {
            this.noProgressTicks++;
        }

        // Only start sleeping once the golem has walked right onto the spot (no snapping/magnetizing).
        if (dy <= 0.55D && horizDistSq <= 0.01D) {
            this.golem.getNavigation().stop();
            this.golem.setDeltaMovement(Vec3.ZERO);
            this.golem.startGoingToSleep();
            return;
        }

        // If the exact home center is physically blocked for a long time near home, settle on current valid block without teleporting.
        if (dy <= 0.55D && horizDistSq <= 0.64D && this.noProgressTicks >= 55 && !this.golem.isHomeBlockedByOtherGolem()) {
            BlockPos currentPos = this.golem.blockPosition();
            if (isStandableSpot(level, currentPos)) {
                double curDx = (currentPos.getX() + 0.5D) - pos.x;
                double curDz = (currentPos.getZ() + 0.5D) - pos.z;
                if ((curDx * curDx + curDz * curDz) <= 0.04D) {
                    this.golem.setOriginPos(currentPos);
                    this.golem.getNavigation().stop();
                    this.golem.setDeltaMovement(Vec3.ZERO);
                    this.golem.startGoingToSleep();
                    return;
                } else {
                    this.golem.setOriginPos(currentPos);
                    this.noProgressTicks = 0;
                    targetX = currentPos.getX() + 0.5D;
                    targetY = currentPos.getY();
                    targetZ = currentPos.getZ() + 0.5D;
                    toTargetX = targetX - pos.x;
                    toTargetZ = targetZ - pos.z;
                    horizDistSq = toTargetX * toTargetX + toTargetZ * toTargetZ;
                }
            }
        }

        Direction facing = this.golem.getOriginFacing();
        if (horizDistSq <= 0.0625D && facing != null) {
            Vec3 lookVec = Vec3.atLowerCornerOf(facing.getUnitVec3i());
            this.golem.getLookControl().setLookAt(pos.x + lookVec.x * 2.0D, pos.y + 0.5D, pos.z + lookVec.z * 2.0D, 30.0F, 30.0F);
        } else {
            this.golem.getLookControl().setLookAt(targetX, targetY + 0.5D, targetZ, 30.0F, 30.0F);
        }

        Path currentPath = this.golem.getNavigation().getPath();
        boolean closeForDirectStep = horizDistSq <= 0.64D && dy <= 0.6D
                && !this.golem.horizontalCollision
                && this.golem.hasDirectClearanceTo(targetX, targetY, targetZ)
                && (this.golem.getNavigation().isDone()
                || currentPath == null
                || (currentPath.canReach() && (currentPath.getNodeCount() - currentPath.getNextNodeIndex()) <= 2));

        if (closeForDirectStep) {
            this.golem.getNavigation().stop();
            double approachSpeed = horizDistSq <= 0.16D ? Math.max(0.45D, this.speedModifier * 0.55D) : this.speedModifier;
            this.golem.getMoveControl().setWantedPosition(targetX, targetY, targetZ, approachSpeed);
        } else {
            if (this.repathCooldown > 0) {
                this.repathCooldown--;
            }
            boolean stalled = this.noProgressTicks > 0 && (this.noProgressTicks % 15 == 0);
            if (this.repathCooldown <= 0 && (this.golem.getNavigation().isDone() || currentPath == null || stalled)) {
                this.repathCooldown = 12;
                this.golem.getNavigation().moveTo(targetX, targetY, targetZ, 0, this.speedModifier);
            }
        }
    }

    private static boolean isStandableSpot(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        BlockState above = level.getBlockState(pos.above());
        BlockState below = level.getBlockState(pos.below());
        return state.canBeReplaced()
                && above.getCollisionShape(level, pos.above()).isEmpty()
                && !below.isAir()
                && below.isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Nullable
    private BlockPos findNearestFreeHomeSpot(Level level, BlockPos blockedHome) {
        BlockPos best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (int radius = 1; radius <= 3; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.abs(dx) != radius && Math.abs(dz) != radius) {
                        continue;
                    }
                    for (int dy = 1; dy >= -1; dy--) {
                        BlockPos candidate = blockedHome.offset(dx, dy, dz);
                        if (!isStandableSpot(level, candidate)) {
                            continue;
                        }
                        double distSq = this.golem.distanceToSqr(candidate.getX() + 0.5D, candidate.getY(), candidate.getZ() + 0.5D);
                        if (distSq < bestDistSq) {
                            bestDistSq = distSq;
                            best = candidate;
                        }
                    }
                }
            }
            if (best != null) {
                return best;
            }
        }
        return null;
    }
}
