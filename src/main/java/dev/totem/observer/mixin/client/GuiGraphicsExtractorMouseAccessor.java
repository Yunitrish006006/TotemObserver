package dev.totem.observer.mixin.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GuiGraphicsExtractor.class)
public interface GuiGraphicsExtractorMouseAccessor {
    @Accessor("mouseX") int totem$getMouseX();
    @Accessor("mouseY") int totem$getMouseY();
    @Mutable @Accessor("mouseX") void totem$setMouseX(int value);
    @Mutable @Accessor("mouseY") void totem$setMouseY(int value);
}
