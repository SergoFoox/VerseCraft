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

public class TuffGolemWanderNearHomeGoal extends Goal {

    private final TuffGolem golem;
    private final double speedModifier;
    private int idleCooldown = 0;
    private int stuckTicks = 0;
    @Nullable
    private BlockPos pendingTarget = null;
    @Nullable
    private Vec3 lastProgressPos = null;

    public TuffGolemWanderNearHomeGoal(TuffGolem golem, double speedModifier) {
        this.golem = golem;
        this.speedModifier = speedModifier;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (!this.golem.isAlive() || this.golem.isDeadOrDying() || this.golem.isBusyWithAnim() || !this.golem.getMainHandItem().isEmpty()) {
            return false;
        }

        if (this.idleCooldown > 0) {
            this.idleCooldown--;
            return false;
        }

        if (!this.golem.getNavigation().isDone()) {
            return false;
        }

        BlockPos target = findWanderTarget();
        if (target == null) {
            this.idleCooldown = 15 + this.golem.getRandom().nextInt(20);
            return false;
        }
        this.pendingTarget = target;
        return true;
    }

    @Nullable
    private BlockPos findWanderTarget() {
        BlockPos home = this.golem.getOriginPos();
        if (home == null) {
            home = this.golem.blockPosition();
        }

        Level level = this.golem.level();
        for (int i = 0; i < 12; i++) {
            double angle = this.golem.getRandom().nextDouble() * Math.PI * 2.0;
            double radius = 2.0 + this.golem.getRandom().nextDouble() * 4.0;

            int x = (int) Math.floor(home.getX() + 0.5 + Math.cos(angle) * radius);
            int z = (int) Math.floor(home.getZ() + 0.5 + Math.sin(angle) * radius);

            for (int dy = 2; dy >= -2; dy--) {
                BlockPos check = new BlockPos(x, home.getY() + dy, z);
                if (!TuffGolem.isWalkableSpot(level, check)) {
                    continue;
                }
                boolean occupied = !level.getEntitiesOfClass(
                        TuffGolem.class,
                        new AABB(check).inflate(0.25D),
                        g -> g != this.golem && g.isAlive()
                ).isEmpty();
                if (occupied) {
                    continue;
                }
                Path path = this.golem.getNavigation().createPath(check, 0);
                if (path != null && path.canReach()) {
                    return check;
                }
            }
        }
        return null;
    }

    @Override
    public boolean canContinueToUse() {
        return this.golem.isAlive()
                && !this.golem.isDeadOrDying()
                && !this.golem.isBusyWithAnim()
                && !this.golem.getNavigation().isDone()
                && this.golem.getMainHandItem().isEmpty()
                && this.stuckTicks < 20;
    }

    @Override
    public void start() {
        this.stuckTicks = 0;
        this.lastProgressPos = this.golem.position();
        if (this.pendingTarget != null) {
            this.golem.getNavigation().moveTo(
                    this.pendingTarget.getX() + 0.5D,
                    this.pendingTarget.getY(),
                    this.pendingTarget.getZ() + 0.5D,
                    0,
                    this.speedModifier
            );
            this.pendingTarget = null;
        }
    }

    @Override
    public void tick() {
        Vec3 pos = this.golem.position();
        double movedSq = this.lastProgressPos != null ? pos.distanceToSqr(this.lastProgressPos) : 1.0D;
        if (this.golem.getNavigation().isStuck() || (this.golem.horizontalCollision && movedSq < 0.0025D)) {
            this.stuckTicks++;
        } else {
            this.stuckTicks = 0;
            this.lastProgressPos = pos;
        }
    }

    @Override
    public void stop() {
        this.idleCooldown = 15 + this.golem.getRandom().nextInt(20);
        this.stuckTicks = 0;
        this.pendingTarget = null;
        this.lastProgressPos = null;
        this.golem.getNavigation().stop();
    }
}
