package dev.totem.observer.mixin.client;

import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.gui.screens.recipebook.RecipeBookPage;
import net.minecraft.client.gui.components.tabs.TabManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

/** Read-only recipe-book UI state. Search text itself is deliberately never exposed. */
@Mixin(RecipeBookComponent.class)
public interface RecipeBookComponentAccessor {
    @Accessor("tabInfos") List<RecipeBookComponent.TabInfo> totem$getTabInfos();
    @Accessor("tabManager") TabManager totem$getTabManager();
    @Accessor("filterButton") CycleButton<Boolean> totem$getFilterButton();
    @Accessor("searchBox") EditBox totem$getSearchBox();
    @Accessor("recipeBookPage") RecipeBookPage totem$getRecipeBookPage();
    @Accessor("widthTooNarrow") void totem$setWidthTooNarrow(boolean value);
    @Invoker("initVisuals") void totem$initVisuals();
}
