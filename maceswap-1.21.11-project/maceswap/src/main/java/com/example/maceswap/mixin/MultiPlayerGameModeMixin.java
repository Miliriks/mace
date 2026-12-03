package com.example.maceswap.mixin;

import com.example.maceswap.MaceSwapClient;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {

    @Unique
    private int maceswap$prevSlot = -1;
    @Unique
    private int maceswap$maceSlot = -1;

    // Before the attack: take the mace and tell the server right away.
    @Inject(method = "attack", at = @At("HEAD"))
    private void maceswap$swapIn(Player player, Entity target, CallbackInfo ci) {
        maceswap$prevSlot = -1;
        if (!MaceSwapClient.enabled || MaceSwapClient.spearSwapActive || player.isSpectator()) return;
        if (!(player instanceof LocalPlayer lp)) return;

        // A visual hold from the previous hit may still be running: end it first.
        MaceSwapClient.endHold();

        Inventory inv = player.getInventory();
        int selected = inv.getSelectedSlot();
        if (inv.getItem(selected).is(Items.MACE)) return;

        for (int i = 0; i < 9; i++) {
            if (inv.getItem(i).is(Items.MACE)) {
                maceswap$prevSlot = selected;
                maceswap$maceSlot = i;
                inv.setSelectedSlot(i);
                lp.connection.send(new ServerboundSetCarriedItemPacket(i));
                break;
            }
        }
    }

    // After the attack: the server goes back to the old slot in the same tick,
    // but on screen the mace stays in hand for a few ticks so the swap is visible.
    @Inject(method = "attack", at = @At("RETURN"))
    private void maceswap$swapBack(Player player, Entity target, CallbackInfo ci) {
        if (maceswap$prevSlot == -1) return;
        if (player instanceof LocalPlayer lp) {
            lp.connection.send(new ServerboundSetCarriedItemPacket(maceswap$prevSlot));
            MaceSwapClient.beginHold(maceswap$prevSlot, maceswap$maceSlot);
        }
        maceswap$prevSlot = -1;
        maceswap$maceSlot = -1;
    }
}
