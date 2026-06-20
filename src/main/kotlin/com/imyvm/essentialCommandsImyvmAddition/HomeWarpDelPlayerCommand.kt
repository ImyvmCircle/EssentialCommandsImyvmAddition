package com.imyvm.essentialCommandsImyvmAddition

import com.fibermc.essentialcommands.playerdata.PlayerData
import com.mojang.brigadier.Command
import com.mojang.brigadier.context.CommandContext
import com.mojang.brigadier.exceptions.CommandSyntaxException
import net.minecraft.commands.CommandSourceStack
import net.minecraft.server.level.ServerPlayer

@Throws(CommandSyntaxException::class)
fun homeWarpDelPlayerCommand(
    context: CommandContext<CommandSourceStack>,
    homeWarpName: String,
    playerNeedRemove: ServerPlayer
): Int {
    val senderPlayer = context.source.playerOrException
    val senderPlayerData = PlayerData.access(senderPlayer)
    try {
        HomeWarpManager.delFromHomeWarp(homeWarpName, senderPlayer, playerNeedRemove)
        senderPlayerData.sendCommandFeedback("cmd.warp.home.player.del.feedback", playerNeedRemove.name)
    } catch (e: CommandSyntaxException) {
        senderPlayerData.sendCommandError(e.message)
    }
    return Command.SINGLE_SUCCESS
}