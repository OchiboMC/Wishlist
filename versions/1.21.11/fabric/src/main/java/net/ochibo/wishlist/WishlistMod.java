package net.ochibo.wishlist;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import net.ochibo.wishlist.client.WishlistClient;

public final class WishlistMod implements ClientModInitializer {
    public static final String MOD_ID = "wishlist";

    @Override
    public void onInitializeClient() {
        WishlistClient.register();
    }

    public static boolean isLoaded(String modId) {
        return FabricLoader.getInstance().isModLoaded(modId);
    }

    public static Identifier id(String location) {
        return Identifier.fromNamespaceAndPath(MOD_ID, location);
    }
}
