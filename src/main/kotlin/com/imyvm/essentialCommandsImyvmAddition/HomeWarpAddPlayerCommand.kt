package com.imyvm.essentialCommandsImyvmAddition

import com.fibermc.essentialcommands.playerdata.PlayerData
import com.mojang.brigadier.Command
import com.mojang.brigadier.context.CommandContext
import com.mojang.brigadier.exceptions.CommandSyntaxException
import net.minecraft.commands.CommandSourceStack
import net.minecraft.server.level.ServerPlayer

@Throws(CommandSyntaxException::class)
fun homeWarpAddPlayerCommand(
    context: CommandContext<CommandSourceStack>,
    homeWarpName: String,
    playerNeedAdd: ServerPlayer
): Int {
    val senderPlayer = context.source.playerOrException
    val senderPlayerData = PlayerData.access(senderPlayer)
    try {
        HomeWarpManager.addToHomeWarp(homeWarpName, senderPlayer, playerNeedAdd)
        senderPlayerData.sendCommandFeedback("cmd.warp.home.player.add.feedback", playerNeedAdd.name)
    } catch (e: CommandSyntaxException) {
        senderPlayerData.sendCommandError(e.message)
    }
    return Command.SINGLE_SUCCESS
}