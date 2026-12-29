package dev.totem.observer.mixin.client;

import dev.totem.observer.client.ObserverOwnedScreenCoordinator;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;

/** Feeds the remote logical cursor into the real Screen's vanilla hover/tooltip renderer. */
@Mixin(Screen.class)
public abstract class ObserverReadOnlyScreenCursorMixin {
    /**
     * The native OS pointer is local-only, so render a tiny hard-edged Minecraft-style
     * arrow above the owning Screen after its normal tooltip/carried-stack extraction.
     */
    @WrapMethod(method = "extractRenderStateWithTooltipAndSubtitles")
    private void totem$remoteCursorOverlay(GuiGraphicsExtractor graphics, Operation<Void> original) {
        if (!ObserverOwnedScreenCoordinator.isReadOnlyObserverScreen(this)) {
            original.call(graphics);
            ObserverOwnedScreenCoordinator.recordRenderedFrame(this);
            return;
        }
        var mouse = (GuiGraphicsExtractorMouseAccessor) (Object) graphics;
        int localX = mouse.totem$getMouseX(), localY = mouse.totem$getMouseY();
        mouse.totem$setMouseX(ObserverOwnedScreenCoordinator.renderMouseX(-10000));
        mouse.totem$setMouseY(ObserverOwnedScreenCoordinator.renderMouseY(-10000));
        try {
            original.call(graphics);
            ObserverOwnedScreenCoordinator.recordRenderedFrame(this);
            if (!ObserverOwnedScreenCoordinator.hasRemoteCursor()) return;
            int x = graphics.mouseX();
            int y = graphics.mouseY();
            // One-pixel black outline/shadow followed by a compact vanilla-white arrow.
            graphics.fill(x, y, x + 2, y + 10, 0xFF000000);
            graphics.fill(x + 2, y + 2, x + 4, y + 8, 0xFF000000);
            graphics.fill(x + 4, y + 4, x + 6, y + 7, 0xFF000000);
            graphics.fill(x + 2, y + 7, x + 5, y + 10, 0xFF000000);
            graphics.fill(x + 1, y + 1, x + 2, y + 8, 0xFFFFFFFF);
            graphics.fill(x + 2, y + 2, x + 3, y + 7, 0xFFFFFFFF);
            graphics.fill(x + 3, y + 3, x + 4, y + 6, 0xFFFFFFFF);
            graphics.fill(x + 4, y + 5, x + 5, y + 6, 0xFFFFFFFF);
        } finally {
            mouse.totem$setMouseX(localX);
            mouse.totem$setMouseY(localY);
        }
    }
}
