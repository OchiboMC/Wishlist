package net.ochibo.wishlist;

import net.minecraft.resources.ResourceLocation;
import net.ochibo.wishlist.client.WishlistClient;
import net.ochibo.wishlist.client.config.WishlistClientConfig;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.ModContainer;
import net.neoforged.bus.api.IEventBus;

@Mod(WishlistMod.MOD_ID)
public final class WishlistMod {
    public static final String MOD_ID = "wishlist";

    public WishlistMod(IEventBus modBus, ModContainer context) {
        context.registerConfig(ModConfig.Type.CLIENT, WishlistClientConfig.SPEC);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            WishlistClient.register(modBus, context);
        }
    }

    public static boolean isLoaded(String modId) {
        return ModList.get().isLoaded(modId);
    }

    public static ResourceLocation id(String location){ return ResourceLocation.fromNamespaceAndPath(MOD_ID,location); }
}
