package dev.totem.observer.client;

import dev.totem.observer.mixin.client.AbstractContainerScreenMenuAccessor;
import dev.totem.observer.mixin.client.AbstractRecipeBookScreenAccessor;
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import dev.totem.observer.network.ObserverRemoteCursorPayloads;
import dev.totem.observer.network.ObserverRemoteCursorPayloads.Layout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

final class ObserverCursorLayout {
    private ObserverCursorLayout() {}

    static Layout capture(Screen screen) {
        if (screen == null || screen.width < 1 || screen.height < 1
                || screen.width > ObserverRemoteCursorPayloads.MAX_CONTENT_SIZE
                || screen.height > ObserverRemoteCursorPayloads.MAX_CONTENT_SIZE) return null;
        if (screen instanceof AbstractContainerScreen<?> container) {
            var panel = (AbstractContainerScreenMenuAccessor) container;
            int left = panel.totem$getPanelLeft();
            int top = panel.totem$getPanelTop();
            if (left < -ObserverRemoteCursorPayloads.MAX_CONTENT_SIZE || left >= screen.width
                    || top < -ObserverRemoteCursorPayloads.MAX_CONTENT_SIZE || top >= screen.height) return null;
            boolean open = screen instanceof AbstractRecipeBookScreen<?>
                    && ((AbstractRecipeBookScreenAccessor) screen).totem$getRecipeBookComponent().isVisible();
            return new Layout(screen.width, screen.height, true, left, top, open);
        }
        return Layout.full(screen.width, screen.height);
    }
}
