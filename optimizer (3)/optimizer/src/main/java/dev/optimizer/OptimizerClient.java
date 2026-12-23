package dev.optimizer;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.screen.option.KeybindsScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public class OptimizerClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ExtraBinds.load();
        AutoStunSlam.init();
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof KeybindsScreen) {
                Screens.getButtons(screen).add(
                        ButtonWidget.builder(Text.literal("Optimizer"),
                                        b -> client.setScreen(new ExtraBindsScreen(screen)))
                                .dimensions(6, 6, 80, 20).build());
            }
        });
    }
}
