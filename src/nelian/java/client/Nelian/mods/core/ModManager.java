package client.Nelian.mods.core;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Properties;

/**
 * Tum modlarin listesi + yeni modlarin ayarlarini diske kaydet/yukle.
 * Eski modlar (Nelianoptions'a bagli olanlar) burada kaydedilmez, onlari Nelianoptions.save() yapmaya devam ediyor.
 */
public final class ModManager {

    private static final List<NelianMod> MODS = new ArrayList<>();
    private static int nextId = 100;
    private static File file;

    private ModManager() {
    }

    public static NelianMod register(NelianMod mod) {
        for (NelianMod m : MODS) {
            if (m.name.equalsIgnoreCase(mod.name)) {
                throw new IllegalStateException("Ayni isimde iki mod: " + mod.name);
            }
        }
        if (mod.getId() < 0) {
            mod.id(nextId++);
        } else {
            for (NelianMod m : MODS) {
                if (m.getId() == mod.getId()) {
                    throw new IllegalStateException("Ayni id'li iki mod: " + mod.getId() + " (" + mod.name + ")");
                }
            }
        }
        MODS.add(mod);
        return mod;
    }

    public static List<NelianMod> all() {
        return Collections.unmodifiableList(MODS);
    }

    public static NelianMod byName(String name) {
        for (NelianMod m : MODS) {
            if (m.name.equalsIgnoreCase(name)) return m;
        }
        return null;
    }

    /** Tum modlar register edildikten SONRA bir kez cagir. Ornek: ModManager.init(new File(mc.mcDataDir, "nelian_mods.properties")) */
    public static void init(File target) {
        file = target;
        load();
    }

    public static void load() {
        if (file == null || !file.isFile()) return;
        Properties p = new Properties();
        try (InputStream in = new FileInputStream(file)) {
            p.load(in);
        } catch (IOException e) {
            e.printStackTrace();
            return;
        }
        for (NelianMod mod : MODS) {
            if (mod.usesInternalState()) {
                String enabled = p.getProperty(mod.name + "#enabled");
                if (enabled != null) mod.restoreEnabled(Boolean.parseBoolean(enabled.trim()));
            }
            for (Setting<?> s : mod.getSettings()) {
                String raw = p.getProperty(mod.name + "." + s.name);
                if (raw == null) continue;
                try {
                    s.deserialize(raw);
                } catch (RuntimeException ignored) {
                }
            }
        }
    }

    public static void save() {
        if (file == null) return;
        Properties p = new Properties();
        for (NelianMod mod : MODS) {
            if (mod.usesInternalState()) p.setProperty(mod.name + "#enabled", String.valueOf(mod.isEnabled()));
            for (Setting<?> s : mod.getSettings()) {
                p.setProperty(mod.name + "." + s.name, s.serialize());
            }
        }
        if (p.isEmpty()) return;
        File parent = file.getParentFile();
        if (parent != null) parent.mkdirs();
        try (OutputStream out = new FileOutputStream(file)) {
            p.store(out, "Nelian mods");
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}