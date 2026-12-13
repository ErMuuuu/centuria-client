package dev.freebuff.core.module;

import dev.freebuff.core.render.FontEngine;
import dev.freebuff.core.util.KeyCodes;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Central {@link Module} registry.
 *
 * <p>Responsibilities: registration (which runs {@code onInitialize}), typed
 * lookup, per-category queries, keybind dispatch, and the sorted module list
 * shown in the HUD array list.</p>
 */
public final class ModuleManager {

    private static final ModuleManager INSTANCE = new ModuleManager();

    /** @return the singleton registry. */
    public static ModuleManager get() {
        return INSTANCE;
    }

    private final Map<String, Module> byKey = new LinkedHashMap<>();
    private final List<Module> modules = new ArrayList<>();
    private final List<Module> modulesView = Collections.unmodifiableList(this.modules);
    private final List<Module> enabledSorted = new ArrayList<>();

    private ModuleManager() {
    }

    /** Registers a module and calls its {@code onInitialize} hook. */
    public <M extends Module> M register(M module) {
        String key = module.configKey();
        Module existing = this.byKey.get(key);
        if (existing != null) {
            throw new IllegalStateException("duplicate module key: " + key);
        }
        this.byKey.put(key, module);
        this.modules.add(module);
        try {
            module.onInitialize();
        } catch (Throwable t) {
            t.printStackTrace();
        }
        return module;
    }

    /** @return immutable list of all modules in registration order. */
    public List<Module> all() {
        return this.modulesView;
    }

    /** @return modules in a category, registration order. */
    public List<Module> inCategory(Category category) {
        List<Module> out = new ArrayList<>();
        for (Module m : this.modules) {
            if (m.getCategory() == category) {
                out.add(m);
            }
        }
        return out;
    }

    /** @return module by config key, or null. */
    public Module byKey(String key) {
        return this.byKey.get(key);
    }

    /** Typed lookup helper. */
    public <M extends Module> M byClass(Class<M> type) {
        for (Module m : this.modules) {
            if (type.isInstance(m)) {
                return type.cast(m);
            }
        }
        return null;
    }

    /** Dispatches a key press to matching module binds (called from input hook). */
    public void handleKeyPress(int glfwKey) {
        for (Module m : this.modules) {
            if (m.getBind() != KeyCodes.NONE && m.getBind() == glfwKey) {
                m.toggle();
            }
        }
    }

    /**
     * @return enabled modules sorted longest-first for the HUD array list.
     * The returned list is a shared scratch buffer — consume immediately.
     */
    public List<Module> enabledModulesForArrayList() {
        this.enabledSorted.clear();
        for (Module m : this.modules) {
            if (m.isEnabled() && m.isVisibleInArrayList()) {
                this.enabledSorted.add(m);
            }
        }
        this.enabledSorted.sort((a, b) -> Float.compare(widthOf(b), widthOf(a)));
        return this.enabledSorted;
    }

    private static float widthOf(Module m) {
        FontEngine fonts = dev.freebuff.core.version.VersionProvider.get().canvas().fonts();
        return fonts.width(m.getName(), 10.0f);
    }

    /** Clears every module (used by tests). */
    void clearForTests() {
        this.byKey.clear();
        this.modules.clear();
    }
}
