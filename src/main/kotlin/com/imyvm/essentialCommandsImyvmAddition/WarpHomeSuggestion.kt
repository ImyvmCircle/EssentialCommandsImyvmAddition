package com.imyvm.essentialCommandsImyvmAddition

import com.fibermc.essentialcommands.commands.suggestions.ListSuggestion
import com.fibermc.essentialcommands.types.WarpLocation
import com.mojang.brigadier.context.CommandContext
import net.minecraft.commands.CommandSourceStack


object WarpHomeSuggestion {
    //Brigader Suggestions
    val STRING_SUGGESTIONS_PROVIDER = ListSuggestion.ofContext { ctx: CommandContext<CommandSourceStack> ->
        HomeWarpManager
            .getAccessibleWarps(ctx.source.playerOrException)
            .map { obj: MutableMap.MutableEntry<String, WarpLocation> -> obj.value.name }
            .toList()
    }
    val HOME_WARP_OWNER = ListSuggestion.ofContext { ctx: CommandContext<CommandSourceStack> ->
        HomeWarpManager
            .getOwnerWarps(ctx.source.playerOrException)
            .map { obj: WarpLocation -> obj.name }
            .toList()
    }
}
