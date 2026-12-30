package dev.felnull.mekanismtweaks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.common.config.ConfigCategory;
import net.minecraftforge.common.config.ConfigElement;
import net.minecraftforge.common.config.Property;
import net.minecraftforge.fml.client.IModGuiFactory;
import net.minecraftforge.fml.client.config.GuiConfig;
import net.minecraftforge.fml.client.config.GuiConfigEntries;
import net.minecraftforge.fml.client.config.GuiConfigEntries.IConfigEntry;
import net.minecraftforge.fml.client.config.IConfigElement;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class ConfigGuiFactory implements IModGuiFactory {

    @Override
    public void initialize(Minecraft minecraftInstance) {
    }

    @Override
    public boolean hasConfigGui() {
        return true;
    }

    @Override
    public GuiScreen createConfigGui(GuiScreen parentScreen) {
        List<IConfigElement> elements = new ArrayList<>();
        for (String category : MekanismTweaks.config.getCategoryNames())
            elements.add(categoryElement(MekanismTweaks.config.getCategory(category)));
        return new GuiConfig(parentScreen, elements, "mekanismtweaks", false, false, "MekanismTweaks");
    }

    private static IConfigElement categoryElement(ConfigCategory category) {
        return new ConfigElement(category) {
            @Override
            public List<IConfigElement> getChildElements() {
                List<IConfigElement> children = new ArrayList<>();
                for (Property property : category.getOrderedValues())
                    children.add(new ConfigElement(property) {
                        @Override
                        public String getComment() {
                            return super.getComment().replaceFirst(" \\[(range|default): [^]]*]$", ""); // Forge adds them to the comment for the file, and the tooltip shows them again.
                        }
                    });
                return children;
            }

            @Override
            public Class<? extends IConfigEntry> getConfigEntryClass() {
                return CategoryScreen.class;
            }
        };
    }

    /**
     * As Mekanism, a category's screen is titled with the file path alone.
     */
    public static class CategoryScreen extends GuiConfigEntries.CategoryEntry {

        public CategoryScreen(GuiConfig owningScreen, GuiConfigEntries owningEntryList, IConfigElement configElement) {
            super(owningScreen, owningEntryList, configElement);
        }

        @Override
        protected GuiScreen buildChildScreen() {
            return new GuiConfig(owningScreen, configElement.getChildElements(), owningScreen.modID, false, false, GuiConfig.getAbridgedConfigPath(MekanismTweaks.config.toString()));
        }

    }

    @Override
    public Set<RuntimeOptionCategoryElement> runtimeGuiCategories() {
        return null;
    }

}
