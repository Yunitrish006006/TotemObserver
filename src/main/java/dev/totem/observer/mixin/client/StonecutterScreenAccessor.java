package dev.totem.observer.mixin.client;

import net.minecraft.client.gui.screens.inventory.StonecutterScreen;
import net.minecraft.client.gui.components.ScrollableLayout;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Read-only semantic access to Stonecutter viewport state. */
@Mixin(StonecutterScreen.class)
public interface StonecutterScreenAccessor {
    @Accessor("recipeArea") ScrollableLayout totem$getRecipeArea();
}
