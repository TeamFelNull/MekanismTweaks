package dev.felnull.mekanismtweaks.misc;

import gregtech.api.recipes.Recipe;
import gregtech.api.recipes.RecipeMap;
import gregtech.api.recipes.RecipeMaps;
import gregtech.api.recipes.builders.SimpleRecipeBuilder;
import gregtech.api.recipes.category.RecipeCategories;
import mekanism.common.MekanismFluids;
import mekanism.common.recipe.RecipeHandler;
import mekanism.common.recipe.inputs.AdvancedMachineInput;
import mekanism.common.recipe.machines.InjectionRecipe;
import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.oredict.OreDictionary;

import java.util.Collections;
import java.util.Map;

/** Supplies vanilla entries under the names used by modded blocks. */
public final class AdditionalBlockTags {

    private static final String HARDENED_CLAY = "blockHardenedClay";

    private AdditionalBlockTags() {}

    public static void register() {
        register("cobblestone", "mossy_cobblestone", 0);
        register("blockObsidian", "obsidian", 0);
        register("blockBrick", "brick_block", 0);
        register("blockNetherBrick", "nether_brick", 0);
        register("blockNetherBrick", "red_nether_brick", 0);
        register("blockClay", "clay", 0);
        register("blockSnow", "snow", 0);
        register("blockWool", "wool", OreDictionary.WILDCARD_VALUE);
        register("blockGlowstone", "glowstone", 0);
        register(HARDENED_CLAY, "hardened_clay", 0);
        register(HARDENED_CLAY, "stained_hardened_clay", OreDictionary.WILDCARD_VALUE);
        register("blockIce", "ice", 0);
        register("blockPackedIce", "packed_ice", 0);
    }

    private static void register(String tag, String name, int damage) {
        Block block = vanillaBlock(name);
        if (block != null) OreDictionary.registerOre(tag, new ItemStack(block, 1, damage));
    }

    private static Block vanillaBlock(String name) {
        return Block.getBlockFromName("minecraft:" + name);
    }

    public static void extendRecipes() {
        extendInjectionRecipe();
        if (Loader.isModLoaded("gregtech") && AdditionalBlockTags.class.getClassLoader()
                .getResource("gregtech/api/recipes/category/RecipeCategories.class") != null) {
            GregTech.extendMaceratorRecipe();
        }
    }

    private static void extendInjectionRecipe() {
        Map<AdvancedMachineInput, InjectionRecipe> recipes = RecipeHandler.Recipe.CHEMICAL_INJECTION_CHAMBER.get();
        AdvancedMachineInput plain = new AdvancedMachineInput(new ItemStack(vanillaBlock("hardened_clay")), MekanismFluids.Water);
        InjectionRecipe original = RecipeHandler.getRecipe(plain, recipes);
        if (original == null || original.getOutput().output.getItem() != Item.getItemFromBlock(vanillaBlock("clay"))) return;

        for (ItemStack entry : OreDictionary.getOres(HARDENED_CLAY)) {
            ItemStack stack = entry.copy();
            stack.setCount(original.getInput().itemStack.getCount());
            AdvancedMachineInput input = new AdvancedMachineInput(stack, original.getInput().gasType);
            if (RecipeHandler.getRecipe(input, recipes) == null)
                recipes.put(input, new InjectionRecipe(input, original.getOutput().copy()));
        }
    }

    private static final class GregTech {

        private static void extendMaceratorRecipe() {
            RecipeMap<SimpleRecipeBuilder> macerator = RecipeMaps.MACERATOR_RECIPES;
            ItemStack plain = new ItemStack(vanillaBlock("hardened_clay"));
            Recipe original = macerator.findRecipe(Long.MAX_VALUE, Collections.singletonList(plain), Collections.emptyList());
            if (original == null || original.getRecipeCategory() != RecipeCategories.MACERATOR_RECYCLING
                    || original.getInputs().size() != 1 || original.getInputs().get(0).isOreDict()
                    || !original.getFluidInputs().isEmpty()) return;
            SimpleRecipeBuilder tagged = new SimpleRecipeBuilder(original, macerator).clearInputs()
                    .input(HARDENED_CLAY, original.getInputs().get(0).getAmount());
            if (macerator.addRecipe(tagged.build())) macerator.removeRecipe(original);
        }

    }

}
