package dev.felnull.mekanismtweaks.misc;

import mekanism.api.AdvancedInput;
import mekanism.api.gas.Gas;
import mekanism.api.gas.GasRegistry;
import mekanism.common.recipe.RecipeHandler;
import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;

import java.util.ArrayList;
import java.util.List;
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

    @SuppressWarnings("unchecked") // Mekanism 1.7.10 returns its recipe maps without type arguments.
    public static void extendRecipes() {
        Map<AdvancedInput, ItemStack> recipes = RecipeHandler.Recipe.CHEMICAL_INJECTION_CHAMBER.get();
        Gas water = GasRegistry.getGas("water");
        ItemStack clay = new ItemStack(vanillaBlock("clay"));
        // Mekanism 7 only injects dirt into clay. Its recipe scan also has no exact-before-wildcard ordering.
        for (ItemStack entry : OreDictionary.getOres(HARDENED_CLAY)) {
            List<ItemStack> variants = new ArrayList<>();
            if (entry.getItemDamage() == OreDictionary.WILDCARD_VALUE)
                entry.getItem().getSubItems(entry.getItem(), null, variants);
            else variants.add(entry);
            for (ItemStack variant : variants) {
                ItemStack stack = variant.copy();
                stack.stackSize = 1;
                AdvancedInput input = new AdvancedInput(stack, water);
                if (RecipeHandler.getOutput(input, false, recipes) == null) recipes.put(input, clay.copy());
            }
        }
    }

}
