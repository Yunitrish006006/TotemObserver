package dev.totem.observer.mixin.client;

import dev.totem.observer.client.ObserverObservedPlayerIdentity;
import dev.totem.observer.client.ObserverOwnedScreenCoordinator;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Keeps Mojang's InventoryScreen renderer while substituting the observed player identity. */
@Mixin(InventoryScreen.class)
public abstract class ObserverInventoryScreenIdentityMixin {
    @ModifyArg(method = "extractBackground", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/gui/screens/social/EntityPortraitWidget;extractEntityInInventoryFollowsMouse(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIIIFFLnet/minecraft/world/entity/Entity;)V"), index = 7)
    private Entity totem$renderObservedPlayer(Entity original) {
        return ObserverOwnedScreenCoordinator.isReadOnlyObserverScreen(this) && original instanceof LivingEntity living
                ? ObserverObservedPlayerIdentity.resolve(living) : original;
    }
}
