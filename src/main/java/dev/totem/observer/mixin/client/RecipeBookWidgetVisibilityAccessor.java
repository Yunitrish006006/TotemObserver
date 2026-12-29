package dev.totem.observer.mixin.client;

import net.minecraft.client.gui.components.AbstractWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Changes only the local widget field; RecipeBookComponent.setVisible sends settings packets. */
@Mixin(AbstractWidget.class)
public interface RecipeBookWidgetVisibilityAccessor {
    @Accessor("visible") void totem$setLocalVisible(boolean value);
}
