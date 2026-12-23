package dev.optimizer.mixin;

import net.minecraft.client.option.KeyBinding;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(KeyBinding.class)
public interface KeyBindingAccessor {
    @Accessor("timesPressed")
    int mkb$getTimesPressed();

    @Accessor("timesPressed")
    void mkb$setTimesPressed(int value);

    @Accessor("KEYS_BY_ID")
    static Map<String, KeyBinding> mkb$getKeysById() {
        throw new AssertionError();
    }
}
