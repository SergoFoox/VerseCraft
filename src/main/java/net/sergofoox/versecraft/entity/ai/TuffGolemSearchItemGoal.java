package net.sergofoox.versecraft.entity.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.sergofoox.versecraft.entity.TuffGolem;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TuffGolemSearchItemGoal extends Goal {

    private static final int REPATH_INTERVAL_TICKS = 6;
    private static final int STUCK_NO_PROGRESS_TICKS = 20;
    private static final int NO_PROGRESS_TIMEOUT_TICKS = 50;
    private static final int MAX_CHASE_TICKS = 240;
    private static final int IGNORE_UNREACHABLE_TICKS = 80;
    private static final int IGNORE_STUCK_TICKS = 100;

    private final TuffGolem golem;
    private final double speedModifier;
    @Nullable
    private ItemEntity targetItem;
    @Nullable
    private Path initialPath;
    private int repathCooldown;
    private double bestDistSq;
    private int ticksWithoutProgress;
    private int totalActiveTicks;
    private boolean wasAirborne;
    @Nullable
    private Vec3 lastPathedItemPos;

    public TuffGolemSearchItemGoal(TuffGolem golem, double speedModifier) {
        this.golem = golem;
        this.speedModifier = speedModifier;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public boolean canUse() {
        if (!this.golem.isAlive() || this.golem.isDeadOrDying() || this.golem.isBusyWithAnim() || !this.golem.getMainHandItem().isEmpty()) {
            return false;
        }

        AABB searchBox = this.golem.getBoundingBox().inflate(16.0D, 6.0D, 16.0D);
        List<ItemEntity> items = this.golem.level().getEntitiesOfClass(
                ItemEntity.class,
                searchBox,
                item -> item.isAlive() && !item.isRemoved() && !item.getItem().isEmpty() && !this.golem.isItemIgnored(item)
        );

        if (items.isEmpty()) {
            return false;
        }

        List<TuffGolem> otherGolems = this.golem.level().getEntitiesOfClass(
                TuffGolem.class,
                searchBox,
                other -> other != this.golem && other.isAlive() && !other.isBusyWithAnim() && other.getTargetedItem() != null
        );

        Map<ItemEntity, Integer> claimCounts = new HashMap<>();
        for (TuffGolem other : otherGolems) {
            ItemEntity target = other.getTargetedItem();
            if (target != null) {
                claimCounts.merge(target, 1, Integer::sum);
            }
        }

        List<ItemEntity> unclaimedItems = new ArrayList<>();
        List<ItemEntity> partiallyClaimedItems = new ArrayList<>();

        for (ItemEntity item : items) {
            int claims = claimCounts.getOrDefault(item, 0);
            if (claims == 0) {
                unclaimedItems.add(item);
            } else if (claims < item.getItem().getCount()) {
                partiallyClaimedItems.add(item);
            }
        }

        unclaimedItems.sort(Comparator.comparingDouble(this.golem::distanceToSqr));
        partiallyClaimedItems.sort(Comparator.comparingDouble(this.golem::distanceToSqr));

        List<ItemEntity> candidates = new ArrayList<>(unclaimedItems.size() + partiallyClaimedItems.size());
        candidates.addAll(unclaimedItems);
        candidates.addAll(partiallyClaimedItems);

        boolean canPathNow = this.golem.onGround() || this.golem.isInLiquid() || this.golem.isPassenger();

        for (ItemEntity candidate : candidates) {
            if (this.golem.isWithinPickupReach(candidate)) {
                this.targetItem = candidate;
                this.initialPath = null;
                return true;
            }

            if (!canPathNow || !candidate.onGround()) {
                // Start chasing immediately when thrown in midair or while the golem is mid-step;
                // never blacklist an item before both have settled on the ground.
                this.targetItem = candidate;
                this.initialPath = canPathNow ? this.golem.getNavigation().createPath(getLandingPos(candidate), 0) : null;
                return true;
            }

            Path path = this.golem.getNavigation().createPath(candidate, 0);
            if (isPathAcceptable(path, candidate)) {
                this.targetItem = candidate;
                this.initialPath = path;
                return true;
            } else {
                this.golem.ignoreItem(candidate, IGNORE_UNREACHABLE_TICKS);
            }
        }

        return false;
    }

    @Override
    public boolean canContinueToUse() {
        return this.golem.isAlive()
                && !this.golem.isDeadOrDying()
                && !this.golem.isBusyWithAnim()
                && this.targetItem != null
                && this.targetItem.isAlive()
                && !this.targetItem.isRemoved()
                && !this.targetItem.getItem().isEmpty()
                && !this.golem.isItemIgnored(this.targetItem)
                && this.golem.getMainHandItem().isEmpty();
    }

    @Override
    public void start() {
        this.golem.setTargetedItem(this.targetItem);
        this.golem.setTargetingItem(true);
        this.repathCooldown = 0;
        this.ticksWithoutProgress = 0;
        this.totalActiveTicks = 0;
        this.wasAirborne = this.targetItem != null && !this.targetItem.onGround();
        this.bestDistSq = this.targetItem != null ? this.golem.distanceToSqr(this.targetItem) : Double.MAX_VALUE;
        this.lastPathedItemPos = this.targetItem != null ? this.targetItem.position() : null;

        if (this.targetItem != null) {
            this.golem.getLookControl().setLookAt(this.targetItem, 30.0F, 30.0F);
            if (this.initialPath != null) {
                this.golem.getNavigation().moveTo(this.initialPath, this.speedModifier);
                this.initialPath = null;
                this.repathCooldown = REPATH_INTERVAL_TICKS;
            } else if (this.golem.onGround() || this.golem.isInLiquid()) {
                BlockPos dest = this.targetItem.onGround() ? this.targetItem.blockPosition() : getLandingPos(this.targetItem);
                this.golem.getNavigation().moveTo(dest.getX() + 0.5D, dest.getY(), dest.getZ() + 0.5D, 0, this.speedModifier);
                this.repathCooldown = REPATH_INTERVAL_TICKS;
            }
        }
    }

    @Override
    public void stop() {
        this.golem.setTargetedItem(null);
        this.golem.setTargetingItem(false);
        this.targetItem = null;
        this.initialPath = null;
        this.lastPathedItemPos = null;
        this.wasAirborne = false;
        this.golem.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (!this.golem.isAlive() || this.golem.isDeadOrDying()
                || this.targetItem == null || !this.targetItem.isAlive() || this.targetItem.isRemoved()
                || this.targetItem.getItem().isEmpty() || !this.golem.getMainHandItem().isEmpty()) {
            this.targetItem = null;
            return;
        }

        this.golem.getLookControl().setLookAt(this.targetItem, 30.0F, 30.0F);

        if (this.golem.tryPickUpItemEntity(this.targetItem)) {
            this.targetItem = null;
            return;
        }

        boolean itemAirborne = !this.targetItem.onGround();
        boolean justLanded = this.wasAirborne && !itemAirborne;
        this.wasAirborne = itemAirborne;

        double distSq = this.golem.distanceToSqr(this.targetItem);
        if (itemAirborne) {
            // Don't penalize progress while the thrown item is still flying through the air
            this.bestDistSq = distSq;
            this.ticksWithoutProgress = 0;
        } else {
            this.totalActiveTicks++;
            if (distSq < this.bestDistSq - 0.04D) {
                this.bestDistSq = distSq;
                this.ticksWithoutProgress = 0;
            } else {
                this.ticksWithoutProgress++;
            }
        }

        boolean itemMoved = justLanded || (this.lastPathedItemPos != null
                && this.targetItem.position().distanceToSqr(this.lastPathedItemPos) > 0.64D);
        if (itemMoved) {
            this.bestDistSq = distSq;
            this.ticksWithoutProgress = 0;
        }

        boolean stuck = !itemAirborne && ((this.golem.getNavigation().isStuck() && this.ticksWithoutProgress >= STUCK_NO_PROGRESS_TICKS)
                || this.ticksWithoutProgress >= NO_PROGRESS_TIMEOUT_TICKS
                || this.totalActiveTicks >= MAX_CHASE_TICKS);
        if (stuck) {
            this.golem.ignoreItem(this.targetItem, IGNORE_STUCK_TICKS);
            this.targetItem = null;
            return;
        }

        double dx = this.targetItem.getX() - this.golem.getX();
        double dz = this.targetItem.getZ() - this.golem.getZ();
        double horizDistSq = dx * dx + dz * dz;
        double dy = Math.abs(this.targetItem.getY() - this.golem.getY());

        Path currentPath = this.golem.getNavigation().getPath();
        boolean pathFinishedOrShort = this.golem.getNavigation().isDone()
                || currentPath == null
                || (currentPath.canReach() && (currentPath.getNodeCount() - currentPath.getNextNodeIndex()) <= 2);

        if (horizDistSq <= 1.0D && dy <= 0.6D
                && !this.golem.horizontalCollision
                && this.golem.hasDirectClearanceTo(this.targetItem.getX(), this.targetItem.getY(), this.targetItem.getZ())
                && pathFinishedOrShort) {
            this.golem.getNavigation().stop();
            this.golem.getMoveControl().setWantedPosition(
                    this.targetItem.getX(),
                    this.targetItem.getY(),
                    this.targetItem.getZ(),
                    this.speedModifier
            );
        } else if (this.repathCooldown > 0 && !itemMoved && !this.golem.getNavigation().isDone()) {
            this.repathCooldown--;
        } else {
            boolean canPathNow = this.golem.onGround() || this.golem.isInLiquid() || this.golem.isPassenger();
            if (!canPathNow) {
                return;
            }

            this.repathCooldown = REPATH_INTERVAL_TICKS;
            this.lastPathedItemPos = this.targetItem.position();

            if (itemAirborne) {
                BlockPos landingPos = getLandingPos(this.targetItem);
                Path path = this.golem.getNavigation().createPath(landingPos, 0);
                if (path != null) {
                    this.golem.getNavigation().moveTo(path, this.speedModifier);
                } else {
                    this.golem.getMoveControl().setWantedPosition(
                            this.targetItem.getX(),
                            landingPos.getY(),
                            this.targetItem.getZ(),
                            this.speedModifier
                    );
                }
            } else {
                Path path = this.golem.getNavigation().createPath(this.targetItem, 0);
                if (!isPathAcceptable(path, this.targetItem)) {
                    this.golem.ignoreItem(this.targetItem, IGNORE_UNREACHABLE_TICKS);
                    this.targetItem = null;
                    return;
                }
                this.golem.getNavigation().moveTo(path, this.speedModifier);
            }
        }
    }

    private static BlockPos getLandingPos(ItemEntity item) {
        Level level = item.level();
        BlockPos pos = item.blockPosition();
        for (int i = 0; i < 6; i++) {
            BlockPos below = pos.below();
            if (!level.getBlockState(below).getCollisionShape(level, below).isEmpty()) {
                return pos;
            }
            pos = below;
        }
        return item.blockPosition();
    }

    private static boolean isPathAcceptable(@Nullable Path path, ItemEntity item) {
        if (path == null) {
            return false;
        }
        if (path.canReach()) {
            return true;
        }
        Node endNode = path.getEndNode();
        if (endNode == null) {
            return false;
        }
        double dx = (endNode.x + 0.5D) - item.getX();
        double dz = (endNode.z + 0.5D) - item.getZ();
        double dy = Math.abs(endNode.y - item.getY());
        return (dx * dx + dz * dz) <= 2.25D && dy <= 1.2D;
    }
}
