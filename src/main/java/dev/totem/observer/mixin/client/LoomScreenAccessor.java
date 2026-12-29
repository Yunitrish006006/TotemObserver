package dev.totem.observer.mixin.client;

import net.minecraft.client.gui.screens.inventory.LoomScreen;
import net.minecraft.client.gui.components.ScrollableLayout;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Read-only semantic access to Loom viewport state. */
@Mixin(LoomScreen.class)
public interface LoomScreenAccessor {
    @Accessor("recipeArea") ScrollableLayout totem$getRecipeArea();
    @Accessor("patternScrollAmount") double totem$getPatternScrollAmount();
    @Accessor("patternScrollAmount") void totem$setPatternScrollAmount(double value);
    @Accessor("showingPatterns") boolean totem$getDisplayPatterns();
    @Accessor("showingPatterns") void totem$setDisplayPatterns(boolean value);
    @Accessor("hasMaxPatterns") boolean totem$getHasMaxPatterns();
    @Accessor("hasMaxPatterns") void totem$setHasMaxPatterns(boolean value);
}
