package com.example.maceswap.mixin;

import com.example.maceswap.MaceSwapClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {

    @Unique
    private int maceswap$prevSlot = -1;

    // Empty hand + left click: take a spear for the jab, then give the slot back (same tick).
    @Inject(method = "startAttack", at = @At("HEAD"))
    private void maceswap$spearIn(CallbackInfoReturnable<Boolean> cir) {
        maceswap$prevSlot = -1;
        Minecraft mc = (Minecraft) (Object) this;
        LocalPlayer player = mc.player;
        if (!MaceSwapClient.enabled || player == null || player.isSpectator()) return;
        if (!player.getMainHandItem().isEmpty()) return;

        Inventory inv = player.getInventory();
        for (int i = 0; i < 9; i++) {
            if (MaceSwapClient.isSpear(inv.getItem(i))) {
                maceswap$prevSlot = inv.getSelectedSlot();
                inv.setSelectedSlot(i);
                player.connection.send(new ServerboundSetCarriedItemPacket(i));
                MaceSwapClient.spearSwapActive = true;
                break;
            }
        }
    }

    @Inject(method = "startAttack", at = @At("RETURN"))
    private void maceswap$spearOut(CallbackInfoReturnable<Boolean> cir) {
        if (maceswap$prevSlot == -1) return;
        Minecraft mc = (Minecraft) (Object) this;
        LocalPlayer player = mc.player;
        if (player != null) {
            player.getInventory().setSelectedSlot(maceswap$prevSlot);
            player.connection.send(new ServerboundSetCarriedItemPacket(maceswap$prevSlot));
        }
        maceswap$prevSlot = -1;
        MaceSwapClient.spearSwapActive = false;
    }
}
