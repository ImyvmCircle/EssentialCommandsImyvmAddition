package com.imyvm.essentialCommandsImyvmAddition.mixin;

import com.fibermc.essentialcommands.commands.TeleportAskCommand;
import com.imyvm.essentialCommandsImyvmAddition.EconomyUtil;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TeleportAskCommand.class)
public class EssentialCommandsTpaCheck {
	@Inject(method = "run", at = @At(value = "INVOKE", target = "Lcom/fibermc/essentialcommands/playerdata/PlayerData;sendMessage(Ljava/lang/String;[Lnet/minecraft/network/chat/Component;)V"), cancellable = true)
	private void checkBalanceAndCooldown(CommandContext<CommandSourceStack> context, CallbackInfoReturnable<Integer> cir) throws CommandSyntaxException {
		EconomyUtil.INSTANCE.tpaCheckBalanceAndCooldown(context, cir);
	}
}