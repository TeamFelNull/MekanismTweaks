package dev.felnull.mekanismtweaks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.common.config.ConfigCategory;
import net.minecraftforge.common.config.ConfigElement;
import net.minecraftforge.common.config.Property;
import cpw.mods.fml.client.IModGuiFactory;
import cpw.mods.fml.client.config.GuiConfig;
import cpw.mods.fml.client.config.GuiConfigEntries;
import cpw.mods.fml.client.config.GuiConfigEntries.IConfigEntry;
import cpw.mods.fml.client.config.IConfigElement;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class ConfigGuiFactory implements IModGuiFactory {

    @Override
    public void initialize(Minecraft minecraftInstance) {
    }

    @Override
    public Class<? extends GuiScreen> mainConfigGuiClass() {
        return ConfigScreen.class;
    }

    /** FML 1.7.10 makes the config screen from its class. */
    public static class ConfigScreen extends GuiConfig {

        public ConfigScreen(GuiScreen parentScreen) {
            super(parentScreen, elements(), "mekanismtweaks", false, false, "MekanismTweaks");
        }

        private static List<IConfigElement> elements() {
            List<IConfigElement> elements = new ArrayList<>();
            for (String category : MekanismTweaks.config.getCategoryNames())
                elements.add(categoryElement(MekanismTweaks.config.getCategory(category)));
            return elements;
        }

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

    @Override
    public RuntimeOptionGuiHandler getHandlerFor(RuntimeOptionCategoryElement element) {
        return null;
    }

}
