package net.sergofoox.versecraft;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.sergofoox.versecraft.entity.ai.TuffGolemSpawn;
import net.sergofoox.versecraft.registry.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class VerseCraft implements ModInitializer {
    public static final String MOD_ID = "versecraft";

    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {

        RegisterBlocks.registerBlocks();
        RegisterBlockEntities.registerBlockEntities();
        RegisterCreativeInventorySorting.sortInventory();
        RegisterItems.registerItems();
        RegisterEntityTypes.registerEntitiesTypes();
        RegisterWorldgen.init();
        RegisterLootConditions.registerLootConditions();
        TuffGolemSpawn.register();

        FabricLoader.getInstance().getModContainer(MOD_ID).ifPresent(container -> {
            ResourceLoader.registerBuiltinPack(
                    id("calcite_textures"),
                    container,
                    Component.translatable("resourcePack.versecraft.calcite_textures.name"),
                    PackActivationType.NORMAL
            );
        });

        LOGGER.info("Hello Fabric world!");
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }
}
