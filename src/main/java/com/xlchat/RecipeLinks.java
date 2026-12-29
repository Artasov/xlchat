package com.xlchat;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;

/** Local recipe navigation for the creative materials list. Only registry IDs cross worlds. */
@JeiPlugin
public final class RecipeLinks implements IModPlugin {
    private static IJeiRuntime current;

    @Override public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(Core.MODID, "recipes");
    }

    @Override public void onRuntimeAvailable(IJeiRuntime runtime) { current = runtime; }
    @Override public void onRuntimeUnavailable() { current = null; }

    static boolean open(ResourceLocation id) {
        var runtime = current;
        var item = BuiltInRegistries.ITEM.getOptional(id).orElse(Items.AIR);
        if (runtime == null || item == Items.AIR) return false;
        var focus = runtime.getJeiHelpers().getFocusFactory().createFocus(
                RecipeIngredientRole.OUTPUT, VanillaTypes.ITEM_STACK, item.getDefaultInstance());
        runtime.getGuiRuntime().getRecipesGui().show(java.util.List.of(focus));
        return true;
    }
}
