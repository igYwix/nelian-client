package client.Nelian.mods.core;

import net.minecraft.client.gui.screens.Screen;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;



public class NelianMod {

    public final String name;
    public final String description;
    public final ModCategory category;

    private int id = -1;
    private final List<Setting<?>> settings = new ArrayList<>();

    private BooleanSupplier getter;
    private Consumer<Boolean> setter;
    private boolean internalEnabled;

    private Consumer<Boolean> onToggle;
    private Function<Screen, Screen> settingsScreen;
    private Supplier<String> disabledReason;

    public NelianMod(String name, String description, ModCategory category) {
        this.name = name;
        this.description = description;
        this.category = category;
    }

    public NelianMod id(int id) {
        this.id = id;
        return this;
    }

    public NelianMod state(BooleanSupplier getter, Consumer<Boolean> setter) {
        this.getter = getter;
        this.setter = setter;
        return this;
    }

    public NelianMod defaultEnabled(boolean enabled) {
        this.internalEnabled = enabled;
        return this;
    }

 
    public NelianMod onToggle(Consumer<Boolean> callback) {
        this.onToggle = callback;
        return this;
    }
    public NelianMod settingsScreen(Function<Screen, Screen> factory) {
        this.settingsScreen = factory;
        return this;
    }
    public NelianMod disabledWhen(Supplier<String> reason) {
        this.disabledReason = reason;
        return this;
    }

    public <S extends Setting<?>> S add(S setting) {
        settings.add(setting);
        return setting;
    }


    public boolean isEnabled() {
        return getter != null ? getter.getAsBoolean() : internalEnabled;
    }

    public void setEnabled(boolean value) {
        if (isEnabled() == value) return;
        if (setter != null) setter.accept(value);
        else internalEnabled = value;
        if (onToggle != null) onToggle.accept(value);
    }

    public void toggle() {
        setEnabled(!isEnabled());
    }

    public int getId() {
        return id;
    }

    public List<Setting<?>> getSettings() {
        return Collections.unmodifiableList(settings);
    }

 
    public boolean hasSettings() {
        return settingsScreen != null || !settings.isEmpty();
    }

    public Screen createSettingsScreen(Screen parent) {
        return settingsScreen == null ? null : settingsScreen.apply(parent);
    }

    public String getDisabledReason() {
        return disabledReason == null ? null : disabledReason.get();
    }

    boolean usesInternalState() {
        return getter == null;
    }

    void restoreEnabled(boolean value) {
        internalEnabled = value;
    }
}