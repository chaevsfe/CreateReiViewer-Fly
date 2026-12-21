package dev.chaevsfe.createreiviewer.client;

import dev.chaevsfe.createreiviewer.CreateReiViewer;
import dev.chaevsfe.createreiviewer.api.CreateReiClientReport;
import dev.chaevsfe.createreiviewer.client.category.CreateReiCategory;
import dev.chaevsfe.createreiviewer.config.ViewerConfig;
import dev.chaevsfe.createreiviewer.display.CreateReiCategories;
import me.shedaniel.rei.api.client.config.ConfigManager;
import me.shedaniel.rei.api.client.config.ConfigObject;
import me.shedaniel.rei.api.client.registry.category.CategoryRegistry;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.plugins.PluginManager;
import me.shedaniel.rei.plugin.common.BuiltinPlugin;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.SequencedMap;
import java.util.Set;
import java.util.StringJoiner;

final class CategoryOrder {
    private static final String CATEGORIES_FIELD = "categories";
    private static final String VANILLA_NAMESPACE = "minecraft";
    private static final String VANILLA_PATH = "plugins/";

    private static volatile boolean pending;
    private static boolean warned;

    private CategoryOrder() {
    }

    static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> tick());
    }

    static void onReloadStarted() {
        pending = false;
    }

    static void onReloadEnded() {
        pending = true;
    }

    private static void tick() {
        if (!pending || PluginManager.areAnyReloading()) {
            return;
        }
        pending = false;
        apply(CategoryRegistry.getInstance());
        try {
            log(CategoryRegistry.getInstance());
        } catch (RuntimeException exception) {
            CreateReiViewer.LOGGER.warn("Could not read the REI category order", exception);
        }
    }

    private static void apply(CategoryRegistry registry) {
        try {
            move(registry);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
            if (!warned) {
                warned = true;
                CreateReiViewer.LOGGER.warn("Could not move Create's pages behind REI's own; they stay in front", exception);
            }
        }
    }

    private static void move(CategoryRegistry registry) throws ReflectiveOperationException {
        List<CategoryIdentifier<?>> current = new ArrayList<>();
        for (CategoryRegistry.CategoryConfiguration<?> configuration : registry) {
            current.add(configuration.getCategoryIdentifier());
        }
        List<CategoryIdentifier<?>> wanted = wanted(current, ours(registry));
        if (wanted.equals(current)) {
            return;
        }
        SequencedMap<CategoryIdentifier<?>, Object> categories = categories(registry);
        if (!categories.keySet().equals(new HashSet<>(wanted))) {
            throw new IllegalStateException("REI's category map does not hold the categories it lists");
        }
        for (CategoryIdentifier<?> identifier : wanted) {
            categories.putLast(identifier, categories.get(identifier));
        }
        migrate(current);
    }

    private static void migrate(List<CategoryIdentifier<?>> oldDefault) {
        if (ViewerConfig.tabOrderMigrated()) {
            return;
        }
        try {
            clearUntouchedOrder(oldDefault);
            ViewerConfig.setTabOrderMigrated();
        } catch (RuntimeException | LinkageError exception) {
            CreateReiViewer.LOGGER.warn("Could not check the tab order saved in REI's settings", exception);
        }
    }

    private static void clearUntouchedOrder(List<CategoryIdentifier<?>> oldDefault) {
        List<CategoryIdentifier<?>> saved = ConfigObject.getInstance().getCategoryOrdering();
        if (saved.isEmpty()) {
            return;
        }
        if (!isUntouched(saved, oldDefault)) {
            CreateReiViewer.LOGGER.info("Kept the tab order saved in REI's settings");
            return;
        }
        saved.clear();
        ConfigManager.getInstance().saveConfig();
        CreateReiViewer.LOGGER.info("Cleared the tab order saved in REI's settings, which was the old default order");
    }

    private static boolean isUntouched(List<CategoryIdentifier<?>> saved, List<CategoryIdentifier<?>> oldDefault) {
        for (CategoryIdentifier<?> identifier : oldDefault) {
            if (isReiPage(identifier) && !saved.contains(identifier)) {
                return false;
            }
        }
        List<CategoryIdentifier<?>> shared = new ArrayList<>(saved);
        shared.retainAll(oldDefault);
        List<CategoryIdentifier<?>> expected = new ArrayList<>(oldDefault);
        expected.retainAll(saved);
        return shared.equals(expected);
    }

    private static List<CategoryIdentifier<?>> wanted(List<CategoryIdentifier<?>> current, Set<CategoryIdentifier<?>> ours) {
        List<CategoryIdentifier<?>> others = new ArrayList<>(current.size());
        List<CategoryIdentifier<?>> moved = new ArrayList<>(ours.size());
        int afterVanilla = 0;
        for (CategoryIdentifier<?> identifier : current) {
            if (ours.contains(identifier)) {
                moved.add(identifier);
            } else if (!identifier.equals(BuiltinPlugin.INFO) && !identifier.equals(BuiltinPlugin.TAG)) {
                others.add(identifier);
                if (isVanilla(identifier)) {
                    afterVanilla = others.size();
                }
            }
        }
        if (afterVanilla == 0) {
            return current;
        }
        others.addAll(afterVanilla, moved);
        if (current.contains(BuiltinPlugin.INFO)) {
            others.add(BuiltinPlugin.INFO);
        }
        if (current.contains(BuiltinPlugin.TAG)) {
            others.add(BuiltinPlugin.TAG);
        }
        return others;
    }

    private static boolean isReiPage(CategoryIdentifier<?> identifier) {
        return isVanilla(identifier) || identifier.equals(BuiltinPlugin.INFO) || identifier.equals(BuiltinPlugin.TAG);
    }

    private static boolean isVanilla(CategoryIdentifier<?> identifier) {
        return identifier.getNamespace().equals(VANILLA_NAMESPACE) && identifier.getPath().startsWith(VANILLA_PATH);
    }

    private static Set<CategoryIdentifier<?>> ours(CategoryRegistry registry) {
        Set<CategoryIdentifier<?>> ours = new HashSet<>(CreateReiCategories.ALL);
        CreateReiClientReport.groups().values().forEach(ours::addAll);
        for (CategoryRegistry.CategoryConfiguration<?> configuration : registry) {
            if (configuration.getCategory() instanceof CreateReiCategory<?>) {
                ours.add(configuration.getCategoryIdentifier());
            }
        }
        return ours;
    }

    @SuppressWarnings("unchecked")
    private static SequencedMap<CategoryIdentifier<?>, Object> categories(CategoryRegistry registry) throws ReflectiveOperationException {
        Field field = registry.getClass().getDeclaredField(CATEGORIES_FIELD);
        field.setAccessible(true);
        return (SequencedMap<CategoryIdentifier<?>, Object>) field.get(registry);
    }

    private static void log(CategoryRegistry registry) {
        StringJoiner order = new StringJoiner(", ");
        for (CategoryRegistry.CategoryConfiguration<?> configuration : registry) {
            order.add(configuration.getCategoryIdentifier().getIdentifier().toString());
        }
        CreateReiViewer.LOGGER.info("Category order: {}", order);
    }
}
