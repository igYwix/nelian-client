package client.Nelian.mods.core;

/**
 * Bir modulun tek bir ayari. Tipler: Bool, Slider, Mode, Color, Text.
 * Ayar paneli (GUI) bu siniflara bakip kendi kendine dogru kontrolu cizecek,
 * yani yeni mod yazarken UI kodu yazmana gerek kalmayacak.
 */
public abstract class Setting<T> {

    public final String name;
    protected T value;
    private final T defaultValue;
    private Runnable listener;

    protected Setting(String name, T defaultValue) {
        this.name = name;
        this.defaultValue = defaultValue;
        this.value = defaultValue;
    }

    public T get() {
        return value;
    }

    /** Deger gecerli ve degismisse kaydeder, dinleyiciyi cagirir. Gecersiz deger sessizce yok sayilir. */
    public void set(T v) {
        T clean = sanitize(v);
        if (clean == null || clean.equals(value)) return;
        value = clean;
        if (listener != null) listener.run();
    }

    public void reset() {
        set(defaultValue);
    }

    /** Deger degisince calisir (ornegin bir cache'i yenilemek icin). */
    public Setting<T> onChange(Runnable r) {
        this.listener = r;
        return this;
    }

    protected T sanitize(T v) {
        return v;
    }

    public abstract String serialize();

    public abstract void deserialize(String raw);


    public static class Bool extends Setting<Boolean> {
        public Bool(String name, boolean def) {
            super(name, def);
        }

        public boolean isOn() {
            return value;
        }

        public void toggle() {
            set(!value);
        }

        @Override
        public String serialize() {
            return String.valueOf(value);
        }

        @Override
        public void deserialize(String raw) {
            set(Boolean.parseBoolean(raw.trim()));
        }
    }


    public static class Slider extends Setting<Float> {
        public final float min, max, step;

        public Slider(String name, float def, float min, float max, float step) {
            super(name, Math.max(min, Math.min(max, def)));
            this.min = min;
            this.max = max;
            this.step = step;
        }

        public float getFloat() {
            return value;
        }

        public int getInt() {
            return Math.round(value);
        }

        public float progress() {
            return max == min ? 0f : (value - min) / (max - min);
        }

        @Override
        protected Float sanitize(Float v) {
            if (v == null || v.isNaN()) return null;
            float f = Math.max(min, Math.min(max, v));
            if (step > 0f) f = min + Math.round((f - min) / step) * step;
            return Math.max(min, Math.min(max, f));
        }

        @Override
        public String serialize() {
            return String.valueOf(value);
        }

        @Override
        public void deserialize(String raw) {
            set(Float.parseFloat(raw.trim()));
        }
    }

    // ------------------------------------------------------------------ Mode

    public static class Mode extends Setting<String> {
        private final String[] options;

        public Mode(String name, String def, String... options) {
            super(name, def);
            this.options = options.clone();
        }

        public String[] getOptions() {
            return options.clone();
        }

        public int index() {
            for (int i = 0; i < options.length; i++) {
                if (options[i].equalsIgnoreCase(value)) return i;
            }
            return -1;
        }

        public boolean is(String option) {
            return value.equalsIgnoreCase(option);
        }

        public void next() {
            set(options[(index() + 1) % options.length]);
        }

        public void previous() {
            int i = index();
            set(options[(i <= 0 ? options.length : i) - 1]);
        }

        @Override
        protected String sanitize(String v) {
            if (v == null) return null;
            for (String o : options) {
                if (o.equalsIgnoreCase(v)) return o;
            }
            return null;
        }

        @Override
        public String serialize() {
            return value;
        }

        @Override
        public void deserialize(String raw) {
            set(raw.trim());
        }
    }


    /** ARGB renk (0xAARRGGBB). */
    public static class Color extends Setting<Integer> {
        public Color(String name, int argb) {
            super(name, argb);
        }

        public int argb() {
            return value;
        }

        public float a() { return ((value >>> 24) & 0xFF) / 255f; }
        public float r() { return ((value >>> 16) & 0xFF) / 255f; }
        public float g() { return ((value >>> 8) & 0xFF) / 255f; }
        public float b() { return (value & 0xFF) / 255f; }

        @Override
        public String serialize() {
            return String.format("%08X", value);
        }

        @Override
        public void deserialize(String raw) {
            set((int) Long.parseLong(raw.trim(), 16));
        }
    }

    /**
     * Single line of text. The validator returns an error message for an invalid value, or null;
     * invalid values are never stored (set() ignores them), so the mod can trust get().
     */
    public static class Text extends Setting<String> {
        public final int maxLength;
        private final java.util.function.Function<String, String> validator;
        private String hint = "Click to edit.";

        public Text(String name, String def, int maxLength, java.util.function.Function<String, String> validator) {
            super(name, def);
            this.maxLength = maxLength;
            this.validator = validator;
        }

        /** Line shown under the field while it isn't being edited (what a valid value looks like). */
        public Text hint(String hint) {
            this.hint = hint;
            return this;
        }

        public String hint() {
            return hint;
        }

        /** Why {@code v} can't be used, or null if it is fine. */
        public String error(String v) {
            if (v == null) return "Empty";
            if (v.length() > maxLength) return "Max " + maxLength + " characters";
            return validator == null ? null : validator.apply(v);
        }

        @Override
        protected String sanitize(String v) {
            if (v == null) return null;
            v = v.trim();
            return error(v) == null ? v : null;
        }

        @Override
        public String serialize() {
            return value;
        }

        @Override
        public void deserialize(String raw) {
            set(raw);
        }
    }
}
