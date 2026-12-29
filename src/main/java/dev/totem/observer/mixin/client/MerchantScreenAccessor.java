package dev.totem.observer.mixin.client;

import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MerchantScreen.class)
public interface MerchantScreenAccessor {
    @Accessor("selectedOfferIndex")
    int totem$getSelectedOffer();

    @Accessor("selectedOfferIndex")
    void totem$setSelectedOffer(int value);
}
