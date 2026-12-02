package com.example.maceswap.mixin;

import com.example.maceswap.MaceSwapClient;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {

    @Shadow
    protected abstract void ensureHasSentCarriedItem();

    @Unique
    private int maceswap$prevSlot = -1;

    // Before the attack: take the mace. The game itself syncs the slot to the
    // server right at the start of attack(), before the attack packet is sent.
    @Inject(method = "attack", at = @At("HEAD"))
    private void maceswap$swapIn(Player player, Entity target, CallbackInfo ci) {
        maceswap$prevSlot = -1;
        if (!MaceSwapClient.enabled || MaceSwapClient.spearSwapActive || player.isSpectator()) return;

        Inventory inv = player.getInventory();
        int selected = inv.getSelectedSlot();
        if (inv.getItem(selected).is(Items.MACE)) return;

        for (int i = 0; i < 9; i++) {
            if (inv.getItem(i).is(Items.MACE)) {
                maceswap$prevSlot = selected;
                inv.setSelectedSlot(i);
                break;
            }
        }
    }

    // After the attack: put the old slot back and sync it immediately (same tick).
    @Inject(method = "attack", at = @At("RETURN"))
    private void maceswap$swapBack(Player player, Entity target, CallbackInfo ci) {
        if (maceswap$prevSlot != -1) {
            player.getInventory().setSelectedSlot(maceswap$prevSlot);
            maceswap$prevSlot = -1;
            ensureHasSentCarriedItem();
        }
    }
}
