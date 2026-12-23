package dev.optimizer;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.screen.ScreenTexts;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class ExtraBindsScreen extends Screen {
    private record Item(KeyBinding kb, ExtraBinds.Entry bind) {}
    private record Label(Text text, int x, int y) {}

    private final Screen parent;
    private final List<Label> labels = new ArrayList<>();
    private ExtraBinds.Entry capturing;
    private boolean capturingIsNew;
    private String oldKey;
    private int oldMods;
    private int page;
    private int pages = 1;
    private boolean dirty;

    public ExtraBindsScreen(Screen parent) {
        super(Text.literal("Optimizer"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        rebuild();
    }

    @Override
    public void close() {
        ExtraBinds.save();
        client.setScreen(parent);
    }

    // Widgets are rebuilt in render(), never inside a click handler, so we never
    // modify the child list while the game is iterating over it.
    private void rebuild() {
        clearChildren();
        labels.clear();

        List<Item> items = new ArrayList<>();
        for (KeyBinding kb : ExtraBinds.allBindings()) {
            items.add(new Item(kb, null));
            for (ExtraBinds.Entry e : ExtraBinds.entries) {
                if (e.action.equals(kb.getId())) items.add(new Item(kb, e));
            }
        }

        int perPage = Math.max(1, (height - 32 - 48) / 24);
        pages = Math.max(1, (items.size() + perPage - 1) / perPage);
        page = Math.max(0, Math.min(page, pages - 1));

        int x0 = width / 2 - 150;
        int start = page * perPage;
        int end = Math.min(items.size(), start + perPage);
        for (int i = start; i < end; i++) {
            Item it = items.get(i);
            int y = 32 + (i - start) * 24;
            if (it.bind() == null) {
                labels.add(new Label(Text.translatable(it.kb().getId()), x0, y + 6));
                String id = it.kb().getId();
                addDrawableChild(ButtonWidget.builder(Text.literal("+"), b -> startAdd(id))
                        .dimensions(x0 + 280, y, 20, 20).build());
            } else {
                ExtraBinds.Entry e = it.bind();
                Text label = e == capturing ? Text.literal("> Press a key <") : ExtraBinds.describe(e);
                addDrawableChild(ButtonWidget.builder(label, b -> startRebind(e))
                        .dimensions(x0 + 100, y, 150, 20).build());
                addDrawableChild(ButtonWidget.builder(Text.literal("x"), b -> remove(e))
                        .dimensions(x0 + 254, y, 20, 20).build());
            }
        }

        ButtonWidget toggle = ButtonWidget.builder(slamText(), b -> {
            ExtraBinds.autoStunSlam = !ExtraBinds.autoStunSlam;
            ExtraBinds.save();
            b.setMessage(slamText());
        }).dimensions(6, 6, 150, 20).build();
        addDrawableChild(toggle);

        ButtonWidget prev = ButtonWidget.builder(Text.literal("<"), b -> changePage(-1))
                .dimensions(width / 2 - 155, height - 27, 50, 20).build();
        prev.active = page > 0;
        addDrawableChild(prev);
        addDrawableChild(ButtonWidget.builder(ScreenTexts.DONE, b -> close())
                .dimensions(width / 2 - 100, height - 27, 200, 20).build());
        ButtonWidget next = ButtonWidget.builder(Text.literal(">"), b -> changePage(1))
                .dimensions(width / 2 + 105, height - 27, 50, 20).build();
        next.active = page < pages - 1;
        addDrawableChild(next);
    }

    private static Text slamText() {
        return Text.literal("Auto Stun Slam: " + (ExtraBinds.autoStunSlam ? "ON" : "OFF"));
    }

    private void changePage(int d) {
        page += d;
        dirty = true;
    }

    private void startAdd(String id) {
        if (capturing != null) return;
        ExtraBinds.Entry e = new ExtraBinds.Entry(id);
        ExtraBinds.entries.add(e);
        capturing = e;
        capturingIsNew = true;
        dirty = true;
    }

    private void startRebind(ExtraBinds.Entry e) {
        if (capturing != null) return;
        capturing = e;
        capturingIsNew = false;
        oldKey = e.key;
        oldMods = e.mods;
        dirty = true;
    }

    private void remove(ExtraBinds.Entry e) {
        if (capturing != null) return;
        ExtraBinds.entries.remove(e);
        ExtraBinds.save();
        dirty = true;
    }

    private void finish(InputUtil.Key key, int mods) {
        capturing.key = key.getTranslationKey();
        capturing.mods = mods;
        capturing = null;
        ExtraBinds.save();
        dirty = true;
    }

    private void cancel() {
        if (capturingIsNew) {
            ExtraBinds.entries.remove(capturing);
        } else {
            capturing.key = oldKey;
            capturing.mods = oldMods;
        }
        capturing = null;
        dirty = true;
    }

    private static boolean isModifier(int k) {
        return k == GLFW.GLFW_KEY_LEFT_SHIFT || k == GLFW.GLFW_KEY_RIGHT_SHIFT
                || k == GLFW.GLFW_KEY_LEFT_CONTROL || k == GLFW.GLFW_KEY_RIGHT_CONTROL
                || k == GLFW.GLFW_KEY_LEFT_ALT || k == GLFW.GLFW_KEY_RIGHT_ALT;
    }

    // ---- input ----

    @Override
    public boolean keyPressed(KeyInput input) {
        if (capturing != null) {
            int key = input.key();
            if (key == GLFW.GLFW_KEY_ESCAPE) { cancel(); return true; }
            if (isModifier(key)) return true; // might be a modifier, or a modifier-only bind
            finish(InputUtil.Type.KEYSYM.createFromCode(key), ExtraBinds.currentMods());
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean keyReleased(KeyInput input) {
        if (capturing != null && isModifier(input.key())) {
            finish(InputUtil.Type.KEYSYM.createFromCode(input.key()), 0);
            return true;
        }
        return super.keyReleased(input);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (capturing != null) {
            finish(InputUtil.Type.MOUSE.createFromCode(click.button()), ExtraBinds.currentMods());
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (capturing == null && vertical != 0) {
            changePage(vertical < 0 ? 1 : -1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    // ---- drawing ----

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (dirty) {
            dirty = false;
            rebuild();
        }
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 12, 0xFFFFFFFF);
        for (Label l : labels) {
            ctx.drawTextWithShadow(textRenderer, l.text(), l.x(), l.y(), 0xFFFFFFFF);
        }
        ctx.drawCenteredTextWithShadow(textRenderer,
                Text.literal("Page " + (page + 1) + "/" + pages), width / 2, height - 40, 0xFFAAAAAA);
    }
}
