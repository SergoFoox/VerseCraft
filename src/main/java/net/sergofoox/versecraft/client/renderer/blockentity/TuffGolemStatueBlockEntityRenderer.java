package net.sergofoox.versecraft.client.renderer.blockentity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DispensibleContainerItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AbstractBedBlock;
import net.minecraft.world.level.block.CopperGolemStatueBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.Vec3;
import net.sergofoox.versecraft.block.entity.TuffGolemStatueBlockEntity;

public class TuffGolemStatueBlockEntityRenderer implements BlockEntityRenderer<TuffGolemStatueBlockEntity, TuffGolemStatueBlockRenderState> {

    public static final float BLOCK_X_OFFSET = 0.0F;
    public static final float BLOCK_Y_OFFSET = 0.725F;
    public static final float BLOCK_Z_OFFSET = -0.61F;
    public static final float BLOCK_SCALE = 0.65F;

    public static final float COPPER_GOLEM_X_OFFSET = 0.0F;
    public static final float COPPER_GOLEM_Y_OFFSET = 0.77F;
    public static final float COPPER_GOLEM_Z_OFFSET = -0.66F;
    public static final float COPPER_GOLEM_SCALE = 0.65F;

    public static final float BANNER_X_OFFSET = 0.0F;
    public static final float BANNER_Y_OFFSET = 0.5825F;
    public static final float BANNER_Z_OFFSET = -0.65F;
    public static final float BANNER_SCALE = 0.5F;
    public static final float BANNER_X_ROTATION = 90.0F;

    public static final float BED_X_OFFSET = 0.0F;
    public static final float BED_Y_OFFSET = 0.62F;
    public static final float BED_Z_OFFSET = -0.5625F;
    public static final float BED_SCALE = 0.45F;

    public static final float SPIKE_X_OFFSET = 0.0F;
    public static final float SPIKE_Y_OFFSET = 0.5825F;
    public static final float SPIKE_Z_OFFSET = -0.65F;
    public static final float SPIKE_SCALE = 0.5F;
    public static final float SPIKE_X_ROTATION = 90.0F;

    public static final float ICICLE_X_OFFSET = 0.0F;
    public static final float ICICLE_Y_OFFSET = 0.5825F;
    public static final float ICICLE_Z_OFFSET = -0.61F;
    public static final float ICICLE_SCALE = 0.5F;
    public static final float ICICLE_X_ROTATION = 90.0F;

    public static final float DOOR_X_OFFSET = 0.0F;
    public static final float DOOR_Y_OFFSET = 0.5825F;
    public static final float DOOR_Z_OFFSET = -0.55F;
    public static final float DOOR_SCALE = 0.42F;
    public static final float DOOR_X_ROTATION = 90.0F;

    public static final float ITEM_X_OFFSET = 0.0F;
    public static final float ITEM_Y_OFFSET = 0.5825F;
    public static final float ITEM_Z_OFFSET = -0.5625F;
    public static final float ITEM_SCALE = 0.5F;
    public static final float ITEM_X_ROTATION = 90.0F;

    private final ItemModelResolver itemModelResolver;

    public TuffGolemStatueBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        this.itemModelResolver = context.itemModelResolver();
    }

    @Override
    public TuffGolemStatueBlockRenderState createRenderState() {
        return new TuffGolemStatueBlockRenderState();
    }

    @Override
    public void extractRenderState(TuffGolemStatueBlockEntity blockEntity, TuffGolemStatueBlockRenderState renderState, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderState.extractBase(blockEntity, renderState, crumblingOverlay);
        if (blockEntity.getBlockState().hasProperty(HorizontalDirectionalBlock.FACING)) {
            renderState.facing = blockEntity.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        }
        ItemStack stack = blockEntity.getItem();
        if (!stack.isEmpty()) {
            this.itemModelResolver.updateForTopItem(renderState.item, stack, ItemDisplayContext.FIXED, blockEntity.getLevel(), null, 0);
            boolean isCopperGolem = (stack.getItem() instanceof BlockItem blockItem) && (blockItem.getBlock() instanceof CopperGolemStatueBlock);
            renderState.isCopperGolemStatue = isCopperGolem;
            renderState.isBanner = stack.getItem() instanceof BannerItem;
            renderState.isBed = (stack.getItem() instanceof BlockItem blockItem) && (blockItem.getBlock() instanceof AbstractBedBlock);
            renderState.isSpike = stack.is(Items.POINTED_DRIPSTONE) || stack.is(Items.SULFUR_SPIKE);
            renderState.isIcicle = stack.is(Items.ICICLE);
            renderState.isDoor = (stack.getItem() instanceof BlockItem blockItem) && (blockItem.getBlock() instanceof DoorBlock);
            boolean is3dGeometry = renderState.item.usesBlockLight() || (stack.getItem() instanceof BlockItem && renderState.item.getModelBoundingBox().getZsize() > 0.15);
            renderState.isBlock = is3dGeometry && !isCopperGolem && !(stack.getItem() instanceof DispensibleContainerItem) && !renderState.isBed && !renderState.isBanner && !renderState.isSpike && !renderState.isIcicle && !renderState.isDoor;
        } else {
            renderState.item.clear();
            renderState.isBlock = false;
            renderState.isCopperGolemStatue = false;
            renderState.isBed = false;
            renderState.isBanner = false;
            renderState.isSpike = false;
            renderState.isIcicle = false;
            renderState.isDoor = false;
        }
    }

    @Override
    public void submit(TuffGolemStatueBlockRenderState renderState, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, CameraRenderState cameraRenderState) {
        if (!renderState.item.isEmpty()) {
            poseStack.pushPose();
            poseStack.translate(0.5F, 0.0F, 0.5F);
            poseStack.rotateDegrees(Axis.YP, -renderState.facing.toYRot() + 180.0F);

            if (renderState.isCopperGolemStatue) {
                poseStack.translate(COPPER_GOLEM_X_OFFSET, COPPER_GOLEM_Y_OFFSET, COPPER_GOLEM_Z_OFFSET);
                poseStack.scale(COPPER_GOLEM_SCALE, COPPER_GOLEM_SCALE, COPPER_GOLEM_SCALE);
            } else if (renderState.isBanner) {
                poseStack.translate(BANNER_X_OFFSET, BANNER_Y_OFFSET, BANNER_Z_OFFSET);
                poseStack.rotateDegrees(Axis.XP, BANNER_X_ROTATION);
                poseStack.scale(BANNER_SCALE, BANNER_SCALE, BANNER_SCALE);
            } else if (renderState.isSpike) {
                poseStack.translate(SPIKE_X_OFFSET, SPIKE_Y_OFFSET, SPIKE_Z_OFFSET);
                poseStack.rotateDegrees(Axis.XP, SPIKE_X_ROTATION);
                poseStack.scale(SPIKE_SCALE, SPIKE_SCALE, SPIKE_SCALE);
            } else if (renderState.isIcicle) {
                poseStack.translate(ICICLE_X_OFFSET, ICICLE_Y_OFFSET, ICICLE_Z_OFFSET);
                poseStack.rotateDegrees(Axis.XP, ICICLE_X_ROTATION);
                poseStack.scale(ICICLE_SCALE, ICICLE_SCALE, ICICLE_SCALE);
            } else if (renderState.isBed) {
                poseStack.translate(BED_X_OFFSET, BED_Y_OFFSET, BED_Z_OFFSET);
                poseStack.rotateDegrees(Axis.XP, 90.0F);
                poseStack.scale(BED_SCALE, BED_SCALE, BED_SCALE);
            } else if (renderState.isDoor) {
                poseStack.translate(DOOR_X_OFFSET, DOOR_Y_OFFSET, DOOR_Z_OFFSET);
                poseStack.rotateDegrees(Axis.XP, DOOR_X_ROTATION);
                poseStack.scale(DOOR_SCALE, DOOR_SCALE, DOOR_SCALE);
            } else if (renderState.isBlock) {
                poseStack.translate(BLOCK_X_OFFSET, BLOCK_Y_OFFSET, BLOCK_Z_OFFSET);
                poseStack.scale(BLOCK_SCALE, BLOCK_SCALE, BLOCK_SCALE);
            } else {
                poseStack.translate(ITEM_X_OFFSET, ITEM_Y_OFFSET, ITEM_Z_OFFSET);
                poseStack.rotateDegrees(Axis.XP, ITEM_X_ROTATION);
                poseStack.scale(ITEM_SCALE, ITEM_SCALE, ITEM_SCALE);
            }

            renderState.item.submit(poseStack, submitNodeCollector, renderState.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }
    }
}
