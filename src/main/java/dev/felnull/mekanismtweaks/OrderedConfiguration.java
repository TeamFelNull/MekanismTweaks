package dev.felnull.mekanismtweaks;

import net.minecraftforge.common.config.ConfigCategory;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Keeps the order the code reads settings in, as Forge sorts them by name, drops what is no longer read, moves older versions' settings, and names the categories from the lang files.
 */
public class OrderedConfiguration extends Configuration {

    private static final String GENERAL = "general"; // Up to 1.3, the settings were in general.
    private static final String LANG = "mekanismtweaks.config.";

    private final Map<String, List<String>> order = new LinkedHashMap<>();

    public OrderedConfiguration(File file) {
        super(file);
    }

    @Override
    public Property get(String category, String key, String defaultValue, String comment, Property.Type type) {
        List<String> keys = order.computeIfAbsent(category, c -> new ArrayList<>());
        if (!keys.contains(key)) keys.add(key);
        String lower = Character.toLowerCase(key.charAt(0)) + key.substring(1); // Keys started in lower case up to 1.3.
        for (String from : new String[]{category, GENERAL})
            for (String name : new String[]{key, lower})
                if (!hasKey(category, key) && hasKey(from, name)) {
                    Property moved = getCategory(from).remove(name);
                    getCategory(category).put(key, new Property(key, moved.getString(), moved.getType()));
                }
        Property old = hasKey(category, key) ? getCategory(category).get(key) : null;
        if (old != null && old.getType() != type) getCategory(category).put(key, new Property(key, old.getString(), type)); // SustEnergy and SustGas were strings up to 1.3.
        return super.get(category, key, defaultValue, comment, type);
    }

    // Forge makes a string property, whose config screen shows no range; a double property shows it like an int.
    @Override
    public float getFloat(String name, String category, float defaultValue, float minValue, float maxValue, String comment, String langKey) {
        Property prop = get(category, name, (double) defaultValue, comment + " [range: " + minValue + " ~ " + maxValue + ", default: " + defaultValue + "]", minValue, maxValue);
        prop.setLanguageKey(langKey);
        return (float) Math.max(minValue, Math.min(maxValue, prop.getDouble(defaultValue)));
    }

    @Override
    public Set<String> getCategoryNames() {
        return new LinkedHashSet<>(order.keySet()); // For the config screen; the file keeps Forge's order.
    }

    public void orderAsRead() {
        for (String name : new ArrayList<>(super.getCategoryNames()))
            if (!order.containsKey(name)) removeCategory(getCategory(name));
        for (Map.Entry<String, List<String>> entry : order.entrySet()) {
            ConfigCategory category = getCategory(entry.getKey());
            for (String key : new ArrayList<>(category.keySet()))
                if (!entry.getValue().contains(key)) category.remove(key); // Settings no longer read, such as enableCoFHCompatibility.
            category.setPropertyOrder(new ArrayList<>(entry.getValue()));
            category.setLanguageKey(LANG + entry.getKey()); // Category names for the config screen, from the lang files, as Mekanism does.
        }
    }

}
