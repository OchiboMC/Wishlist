package net.ochibo.wishlist.client;

import net.ochibo.wishlist.core.inventory.InventorySnapshot;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.ochibo.wishlist.core.model.ResourceIdentity;
import net.ochibo.wishlist.core.utils.StackResolver;
import net.ochibo.wishlist.client.integration.MaterialAdapterRegistry;
import net.ochibo.wishlist.internal.recipe.ItemSemantics;

import java.util.LinkedHashMap;
import java.util.Map;

public final class MinecraftInventorySource {
    public InventorySnapshot snapshot(LocalPlayer player) {
        Map<String, Long> counts = new LinkedHashMap<>();
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            count(inv.getItem(i), counts);
        }
        MaterialAdapterRegistry.addInventory(player, counts);
        return InventorySnapshot.of(counts);
    }

    private static void count(ItemStack stack, Map<String, Long> counts) {
        if (stack.isEmpty()) return;
        counts.merge(StackResolver.id(stack), (long) stack.getCount(), Math::addExact);
        var handler = stack.getCapability(Capabilities.Fluid.ITEM, ItemAccess.forStack(stack));
        if (handler != null) {
            for (int tank = 0; tank < handler.size(); tank++) {
                var fluid = handler.getResource(tank);
                long amount = handler.getAmountAsLong(tank);
                if (!fluid.isEmpty() && amount > 0) {
                    String fluidId = ResourceIdentity.fluid(
                            StackResolver.idOf(BuiltInRegistries.FLUID.getKey(fluid.getFluid())),
                            ItemSemantics.componentKey(fluid.getComponentsPatch()));
                    counts.merge(fluidId, Math.multiplyExact(amount, stack.getCount()), Math::addExact);
                }
            }
        }
    }
}
