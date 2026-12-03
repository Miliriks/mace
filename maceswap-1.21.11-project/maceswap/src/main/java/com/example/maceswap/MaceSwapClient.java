package com.example.maceswap;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;
import org.lwjgl.glfw.GLFW;

public class MaceSwapClient implements ClientModInitializer {

    public static volatile boolean enabled = true;
    /** true while the mod itself holds a spear for a fist jab (so the mace hook stays out of the way) */
    public static boolean spearSwapActive = false;

    /** Minimum ticks between two spear-charge mace hits (20 ticks = 1 second). Lower = faster. */
    private static final int MIN_INTERVAL_TICKS = 6;
    private static int hitCooldown = 0;
    /** Max distance (blocks) to the target at which the mod swaps and hits. Spear aim reaches ~5-6. */
    private static final double MAX_REACH = 6.0;

    // Visual hold: the mace stays in the player's hand on screen for a few ticks,
    // while the server has already been told to go back to the old slot.
    private static final int HOLD_TICKS = 4;
    private static int holdPrev = -1;
    private static int holdMace = -1;
    private static int holdTicks = 0;
    private static boolean resumeSpear = false;

    public static void beginHold(int prevSlot, int maceSlot) {
        holdPrev = prevSlot;
        holdMace = maceSlot;
        holdTicks = HOLD_TICKS;
    }

    public static void endHold() {
        if (holdPrev == -1) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p != null && p.getInventory().getSelectedSlot() == holdMace) {
            p.getInventory().setSelectedSlot(holdPrev);
        }
        boolean resume = resumeSpear;
        resumeSpear = false;
        holdPrev = -1;
        holdMace = -1;
        holdTicks = 0;
        if (resume && p != null && mc.gameMode != null && mc.options.keyUse.isDown()
                && isSpear(p.getMainHandItem())) {
            mc.gameMode.useItem(p, InteractionHand.MAIN_HAND); // resume the spear charge
        }
    }

    private static KeyMapping toggleKey;

    @Override
    public void onInitializeClient() {
        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.maceswap.toggle",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_R,
                KeyMapping.Category.MISC));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (holdTicks > 0 && --holdTicks == 0) endHold();
            while (toggleKey.consumeClick()) {
                enabled = !enabled;
                if (client.player != null) {
                    client.player.displayClientMessage(
                            Component.literal("Quick slot: " + (enabled ? "ON" : "OFF")), true);
                }
            }
            spearChargeMaceHit(client);
        });
    }

    public static boolean isSpear(ItemStack stack) {
        if (stack.isEmpty()) return false;
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().endsWith("_spear");
    }

    public static boolean hasMaceInHotbar(LocalPlayer p) {
        for (int i = 0; i < 9; i++) {
            if (p.getInventory().getItem(i).is(Items.MACE)) return true;
        }
        return false;
    }

    /**
     * Holding a spear + holding right click (charge): as soon as an enemy is in
     * mace reach and the attack bar is full, hit it with the mace and keep charging.
     */
    private static void spearChargeMaceHit(Minecraft mc) {
        if (hitCooldown > 0) hitCooldown--;
        if (!enabled || hitCooldown > 0) return;
        LocalPlayer p = mc.player;
        if (p == null || mc.gameMode == null || p.isSpectator()) return;
        if (!mc.options.keyUse.isDown() || !p.isUsingItem()) return;
        if (!isSpear(p.getMainHandItem())) return;
        if (!(mc.hitResult instanceof EntityHitResult hit)) return;

        Entity target = hit.getEntity();
        if (!target.isAlive() || !target.isAttackable()) return;
        if (p.getEyePosition().distanceToSqr(hit.getLocation()) > MAX_REACH * MAX_REACH) return;
        if (!hasMaceInHotbar(p)) return;

        hitCooldown = MIN_INTERVAL_TICKS;
        mc.gameMode.attack(p, target);          // MultiPlayerGameModeMixin swaps to mace and back
        p.swing(InteractionHand.MAIN_HAND);
        resumeSpear = true; // charge is resumed when the visual hold ends
    }
}
