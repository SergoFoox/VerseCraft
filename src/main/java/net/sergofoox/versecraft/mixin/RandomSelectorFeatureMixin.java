package net.sergofoox.versecraft.mixin;

import net.minecraft.data.worldgen.placement.TreePlacements;
import net.minecraft.world.level.levelgen.feature.RandomSelectorFeature;
import net.minecraft.world.level.levelgen.feature.WeightedPlacedFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(RandomSelectorFeature.class)
public abstract class RandomSelectorFeatureMixin {

    @Unique
    private static final float VERSECRAFT$PALE_OAK_CREAKING_CHANCE = 0.30F;

    @Redirect(
            method = "place",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/levelgen/feature/WeightedPlacedFeature;chance()F"
            )
    )
    private float versecraft$modifyPaleOakCreakingChance(WeightedPlacedFeature feature) {
        if (feature.feature().is(TreePlacements.PALE_OAK_CREAKING_CHECKED)) {
            return VERSECRAFT$PALE_OAK_CREAKING_CHANCE;
        }
        return feature.chance();
    }
}
