package dev.optimizer;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import dev.optimizer.mixin.KeyBindingAccessor;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class ExtraBinds {
    public static final int SHIFT = 1, CTRL = 2, ALT = 4;
    public static final String UNBOUND = InputUtil.UNKNOWN_KEY.getTranslationKey();

    public static final class Entry {
        public String action; // KeyBinding id, e.g. key.attack
        public String key;    // InputUtil key translation key, e.g. key.keyboard.k
        public int mods;      // bitmask of SHIFT/CTRL/ALT

        public Entry() {}
        public Entry(String action) { this.action = action; this.key = UNBOUND; }
    }

    public static List<Entry> entries = new ArrayList<>();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("optimizer.json");
    }

    private static final class Data {
        boolean autoStunSlam;
        List<Entry> binds = new ArrayList<>();
    }

    public static boolean autoStunSlam = false;

    public static void load() {
        try {
            if (!Files.exists(file())) return;
            JsonElement root = JsonParser.parseString(Files.readString(file()));
            if (root.isJsonArray()) { // old config format
                List<Entry> l = GSON.fromJson(root, new TypeToken<List<Entry>>() {}.getType());
                if (l != null) entries = l;
            } else if (root.isJsonObject()) {
                Data d = GSON.fromJson(root, Data.class);
                if (d != null) {
                    autoStunSlam = d.autoStunSlam;
                    if (d.binds != null) entries = d.binds;
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void save() {
        try {
            entries.removeIf(e -> UNBOUND.equals(e.key));
            Data d = new Data();
            d.autoStunSlam = autoStunSlam;
            d.binds = entries;
            Files.writeString(file(), GSON.toJson(d));
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static boolean down(long window, int key) {
        return GLFW.glfwGetKey(window, key) == GLFW.GLFW_PRESS;
    }

    public static int currentMods() {
        long w = MinecraftClient.getInstance().getWindow().getHandle();
        int m = 0;
        if (down(w, GLFW.GLFW_KEY_LEFT_SHIFT) || down(w, GLFW.GLFW_KEY_RIGHT_SHIFT)) m |= SHIFT;
        if (down(w, GLFW.GLFW_KEY_LEFT_CONTROL) || down(w, GLFW.GLFW_KEY_RIGHT_CONTROL)) m |= CTRL;
        if (down(w, GLFW.GLFW_KEY_LEFT_ALT) || down(w, GLFW.GLFW_KEY_RIGHT_ALT)) m |= ALT;
        return m;
    }

    public static List<KeyBinding> allBindings() {
        List<KeyBinding> l = new ArrayList<>(KeyBindingAccessor.mkb$getKeysById().values());
        l.sort((a, b) -> Text.translatable(a.getId()).getString()
                .compareToIgnoreCase(Text.translatable(b.getId()).getString()));
        return l;
    }

    public static Text describe(Entry e) {
        StringBuilder sb = new StringBuilder();
        if ((e.mods & CTRL) != 0) sb.append("Ctrl + ");
        if ((e.mods & ALT) != 0) sb.append("Alt + ");
        if ((e.mods & SHIFT) != 0) sb.append("Shift + ");
        Text keyText;
        try {
            keyText = InputUtil.fromTranslationKey(e.key).getLocalizedText();
        } catch (IllegalArgumentException ex) {
            keyText = Text.literal(e.key);
        }
        return Text.literal(sb.toString()).append(keyText);
    }

    /** Called from KeyBinding.onKeyPressed (one-shot presses, e.g. inventory, drop). */
    public static void press(InputUtil.Key key) {
        int mods = currentMods();
        for (Entry e : entries) {
            if (!e.key.equals(key.getTranslationKey()) || e.mods != mods) continue;
            KeyBinding kb = KeyBinding.byId(e.action);
            if (kb == null) continue;
            KeyBindingAccessor acc = (KeyBindingAccessor) kb;
            acc.mkb$setTimesPressed(acc.mkb$getTimesPressed() + 1);
        }
    }

    /** Called from KeyBinding.setKeyPressed (held state, e.g. walking, attacking). */
    public static void setHeld(InputUtil.Key key, boolean pressed) {
        int mods = currentMods();
        for (Entry e : entries) {
            if (!e.key.equals(key.getTranslationKey())) continue;
            if (pressed && e.mods != mods) continue; // release always passes through
            KeyBinding kb = KeyBinding.byId(e.action);
            if (kb != null) kb.setPressed(pressed);
        }
    }
}
