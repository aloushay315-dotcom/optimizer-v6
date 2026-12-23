package dev.optimizer;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;

/**
 * When enabled: hitting another player who is holding a shield, while you are
 * falling through the air, switches to an axe (hotbar) for that hit, then one tick
 * later switches to a mace (hotbar) and hits the same target.
 * Needs both an axe and a mace in the hotbar, otherwise it does nothing.
 */
public final class AutoStunSlam {
    private static LivingEntity pending;
    private static int delay;
    private static boolean busy;
    private static double peakY;

    /** Minimum fall (blocks) before a slam triggers; matches the mace's smash threshold. */
    private static final double MIN_FALL = 1.5;

    private AutoStunSlam() {}

    private static int findSlot(PlayerEntity p, boolean axe) {
        for (int i = 0; i < 9; i++) {
            ItemStack st = p.getInventory().getStack(i);
            if (axe ? st.isIn(ItemTags.AXES) : st.isOf(Items.MACE)) return i;
        }
        return -1;
    }

    private static boolean hasShield(PlayerEntity t) {
        return t.getMainHandStack().isOf(Items.SHIELD) || t.getOffHandStack().isOf(Items.SHIELD);
    }

    private static void trackFall(ClientPlayerEntity p) {
        if (p.isOnGround() || p.isTouchingWater() || p.isClimbing() || p.isGliding()) {
            peakY = p.getY();
        } else if (p.getY() > peakY) {
            peakY = p.getY();
        }
    }

    private static boolean isFalling(PlayerEntity p) {
        return !p.isOnGround() && !p.isTouchingWater() && !p.isClimbing() && !p.isGliding()
                && p.getVelocity().y < 0 && (peakY - p.getY()) >= MIN_FALL;
    }

    public static void init() {
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (!world.isClient() || !ExtraBinds.autoStunSlam || busy || pending != null) return ActionResult.PASS;
            if (hand != Hand.MAIN_HAND || !(entity instanceof PlayerEntity target)) return ActionResult.PASS;
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.player == null || player != mc.player) return ActionResult.PASS;
            if (!isFalling(player) || !hasShield(target)) return ActionResult.PASS;
            int axe = findSlot(player, true);
            int mace = findSlot(player, false);
            if (axe < 0 || mace < 0) return ActionResult.PASS;
            player.getInventory().setSelectedSlot(axe); // this hit is made with the axe
            pending = target;
            delay = 1;
            return ActionResult.PASS;
        });

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player != null) trackFall(mc.player);
            if (pending == null) return;
            if (delay-- > 0) return;
            LivingEntity t = pending;
            pending = null;
            ClientPlayerEntity p = mc.player;
            if (p == null || mc.interactionManager == null) return;
            if (!t.isAlive() || p.squaredDistanceTo(t) > 36.0) return;
            int mace = findSlot(p, false);
            if (mace < 0) return;
            p.getInventory().setSelectedSlot(mace);
            busy = true;
            try {
                mc.interactionManager.attackEntity(p, t);
                p.swingHand(Hand.MAIN_HAND);
            } finally {
                busy = false;
            }
        });
    }
}
