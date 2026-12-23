package dev.optimizer.mixin;

import dev.optimizer.ExtraBinds;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyBinding.class)
public class KeyBindingMixin {
    @Inject(method = "onKeyPressed", at = @At("HEAD"))
    private static void mkb$onPressed(InputUtil.Key key, CallbackInfo ci) {
        ExtraBinds.press(key);
    }

    @Inject(method = "setKeyPressed", at = @At("HEAD"))
    private static void mkb$setHeld(InputUtil.Key key, boolean pressed, CallbackInfo ci) {
        ExtraBinds.setHeld(key, pressed);
    }
}
