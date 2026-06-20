package com.imyvm.essentialCommandsImyvmAddition.mixin;

import com.fibermc.essentialcommands.teleportation.PlayerTeleporter;
import com.fibermc.essentialcommands.text.ECText;
import com.fibermc.essentialcommands.types.MinecraftLocation;
import com.imyvm.economy.EconomyMod;
import com.imyvm.essentialCommandsImyvmAddition.EconomyUtil;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerTeleporter.class)
public abstract class EssentialCommandsTakeMoney {
    @Inject(method = "execTeleport", at = @At("HEAD"), cancellable = true, remap = false)
    private static void takeMoney(ServerPlayer playerEntity, MinecraftLocation dest, MutableComponent destName, CallbackInfo ci) {
        var teleportData = EconomyUtil.INSTANCE.getOperationMoneyShouldTake(playerEntity, dest);
        var playerEntityEconomyData = EconomyMod.data.getOrCreate(teleportData.getPlayerEntity());
        var moneyShouldTake = teleportData.getBalanceShouldTake() * 100;
        if (playerEntityEconomyData.getMoney() < moneyShouldTake) {
            ci.cancel();
            EconomyUtil.INSTANCE.teleportDataMapDelete(new EconomyUtil.TeleportKey(dest.pos(), playerEntity.getUUID()));
            playerEntity.sendSystemMessage(Component.translatable("ecomy.cmd.error.no_enough_money"));
            return;
        }
        playerEntityEconomyData.addMoney(-moneyShouldTake);
        EconomyUtil.INSTANCE.playerCommandCountAdd(playerEntity, teleportData.getOperationType());
        EconomyUtil.INSTANCE.teleportDataMapDelete(new EconomyUtil.TeleportKey(dest.pos(), playerEntity.getUUID()));
        playerEntity.sendSystemMessage(ECText.access(playerEntity).getText("ecomy.info.take_money", Component.literal(Long.toString(moneyShouldTake / 100))));
    }
}
