package com.imyvm.essentialCommandsImyvmAddition

import com.fibermc.essentialcommands.playerdata.PlayerData
import com.fibermc.essentialcommands.text.ECText
import com.fibermc.essentialcommands.text.TextFormatType
import com.fibermc.essentialcommands.types.MinecraftLocation
import com.fibermc.essentialcommands.types.WarpLocation
import com.fibermc.essentialcommands.types.WarpStorage
import com.imyvm.essentialCommandsImyvmAddition.EssentialCommandsImyvmAdditionMain.NO_SUCH_PLAYER
import com.mojang.brigadier.StringReader
import com.mojang.brigadier.exceptions.CommandSyntaxException
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType
import com.mojang.serialization.Codec
import net.fabricmc.fabric.api.event.Event
import net.fabricmc.fabric.api.event.EventFactory
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtAccounter
import net.minecraft.nbt.NbtIo
import net.minecraft.resources.Identifier
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.util.datafix.DataFixTypes
import net.minecraft.world.level.saveddata.SavedData
import net.minecraft.world.level.saveddata.SavedDataType
import net.minecraft.world.level.storage.LevelResource
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.util.function.Consumer
import java.util.stream.Stream

/**
* 若flag为0，则此时为白名单模式，blacklist默认为空；
* 若flag为1，则此时为黑名单模式，joinlist中的玩家可以免费传送，blacklist中的玩家不允许传送，
* 其余玩家均可传送，但需要花费游戏币，有冷却时间。
** */
data class ParsedData(val flag: Int, val owner: String, val joinlist: MutableList<String>, val blacklist: MutableList<String>)

object HomeWarpManager: SavedData() {
    private var homeWarps: WarpStorage = WarpStorage()
    private var server: MinecraftServer? = null
    private const val HOME_WARP_KEYS = "homewarps"
    private const val LEGACY_SAVE_DIR = "essentialcommandsimyvmaddition"
    private const val LEGACY_SAVE_FILE = "world_data.dat"

    private val CODEC: Codec<HomeWarpManager> = CompoundTag.CODEC.xmap(
        { tag -> loadFromNbt(tag) },
        { manager -> manager.asNbt() }
    )

    val TYPE: SavedDataType<HomeWarpManager> = SavedDataType(
        Identifier.fromNamespaceAndPath("essential-commands-imyvm-addition", "world_data"),
        { this },
        CODEC,
        DataFixTypes.SAVED_DATA_COMMAND_STORAGE
    )

    private val NO_SUCH_HOME_WARP = SimpleCommandExceptionType(
        ECText.getInstance().getText(
            "ecomy.cmd.error.no_such_homewarp",
            TextFormatType.Error
        )
    )

    private val HOME_WARP_STRING_CORRUPTION = SimpleCommandExceptionType(
        ECText.getInstance().getText(
            "ecomy.cmd.error.homewarp_string_corruption",
            TextFormatType.Error
        )
    )

    private val HOME_WARP_PLAYER_ALREADY_EXISTS = SimpleCommandExceptionType(
        ECText.getInstance().getText(
            "ecomy.cmd.error.homewarp_player_already_exists",
            TextFormatType.Error,
        )
    )

    fun onServerStart(server: MinecraftServer) {
        this.server = server
        server.getDataStorage().computeIfAbsent(TYPE)
        migrateLegacyWorldData(server)
        warpsLoadEvent.invoker().accept(homeWarps)
    }

    private fun migrateLegacyWorldData(server: MinecraftServer) {
        val legacyDataFile = server.getWorldPath(LevelResource.ROOT)
            .resolve(LEGACY_SAVE_DIR)
            .resolve(LEGACY_SAVE_FILE)

        if (homeWarps.isNotEmpty() || !Files.isRegularFile(legacyDataFile) || Files.size(legacyDataFile) == 0L) {
            return
        }

        try {
            val tag = NbtIo.readCompressed(legacyDataFile, NbtAccounter.unlimitedHeap())
                .getCompoundOrEmpty("data")
            loadFromNbt(tag)
            setDirty()
            server.getDataStorage().scheduleSave()
            EssentialCommandsImyvmAdditionMain.LOGGER.info(
                "Migrated legacy HomeWarps data from {}",
                legacyDataFile
            )
        } catch (e: IOException) {
            EssentialCommandsImyvmAdditionMain.LOGGER.error(
                "An unexpected error occurred while loading the legacy Essential Commands World Data file (Path: '{}')",
                legacyDataFile
            )
            e.printStackTrace()
        }
    }

    private fun loadFromNbt(tag: CompoundTag): HomeWarpManager {
        homeWarps = WarpStorage.fromNbt(tag.getCompoundOrEmpty(HOME_WARP_KEYS))
        return this
    }

    private fun asNbt(): CompoundTag {
        val nbt = CompoundTag()
        val warpsNbt = CompoundTag()
        homeWarps.writeNbt(warpsNbt)
        nbt.put(HOME_WARP_KEYS, warpsNbt)
        return nbt
    }

    private val warpsLoadEvent: Event<Consumer<WarpStorage?>> = EventFactory.createArrayBacked(
        Consumer::class.java
    ) { listeners: Array<Consumer<WarpStorage?>> ->
        Consumer { warps: WarpStorage? ->
            for (event in listeners) {
                event.accept(warps)
            }
        }
    }

    private fun queueSave() {
        setDirty()
        server?.getDataStorage()?.scheduleSave()
    }

    @Throws(CommandSyntaxException::class)
    fun setHomeWarp(warpName: String?, location: MinecraftLocation?, owner: ServerPlayer, type: Int) {
        homeWarps.putCommand(
            warpName, WarpLocation(
                location,
                "${type};${owner.getStringUUID()};\"0\";\"0\"",
                warpName,
            )
        )
        queueSave()
    }

    @Throws(CommandSyntaxException::class)
    fun addToHomeWarp(warpName: String, senderPlayerEntity: ServerPlayer, playerNeedAdd: ServerPlayer) {
        val warpLocation = homeWarps[warpName] ?: throw NO_SUCH_HOME_WARP.create()
        val oldPermissionString = warpLocation.permissionString
        val data = parseString(oldPermissionString)
        if (data.owner != senderPlayerEntity.getStringUUID()) {
            throw NO_SUCH_HOME_WARP.create()
        }
        if (!data.joinlist.contains(playerNeedAdd.getStringUUID())) {
            data.joinlist.add(playerNeedAdd.getStringUUID())
            val newPermissionString = composeString(data)
            changeHomeWarpPermissiongString(warpName, newPermissionString)
            queueSave()
        } else {
            val message = StringReader(playerNeedAdd.name.string)
            throw HOME_WARP_PLAYER_ALREADY_EXISTS.createWithContext(message)
        }
    }

    @Throws(CommandSyntaxException::class)
    fun delHomeWarp(warpName: String, senderPlayerEntity: ServerPlayer): Boolean {
        val warpLocation = homeWarps[warpName] ?: throw NO_SUCH_HOME_WARP.create()
        val oldPermissionString = warpLocation.permissionString
        val data = parseString(oldPermissionString)
        if (data.owner == senderPlayerEntity.getStringUUID()) {
            val prevValue: WarpLocation? = homeWarps.remove(warpName)
            queueSave()
            return prevValue != null
        } else {
               throw NO_SUCH_HOME_WARP.create()
        }
    }

    @Throws(CommandSyntaxException::class)
    fun delFromHomeWarp(warpName: String, senderPlayerEntity: ServerPlayer, playerNeedRemove: ServerPlayer) {
        val warpLocation = homeWarps[warpName] ?: throw NO_SUCH_HOME_WARP.create()
        val oldPermissionString = warpLocation.permissionString
        val data = parseString(oldPermissionString)
        val uuid = playerNeedRemove.getStringUUID()
        if (data.owner != senderPlayerEntity.getStringUUID()) {
            throw NO_SUCH_HOME_WARP.create()
        }
        if (data.flag == 1) {                                                       //黑名单模式
            if (data.joinlist.contains(uuid) && !data.blacklist.contains(uuid)) {   //在白名单，且不在黑名单
                data.joinlist.remove(uuid)
                data.blacklist.add(uuid)
            } else if (!data.blacklist.contains(uuid)) {                            //不在白名单，且不在黑名单
                data.blacklist.add(uuid)
            } else {                                                                //在黑名单
                throw HOME_WARP_PLAYER_ALREADY_EXISTS.create()
            }
        } else {                                                                    //白名单模式
            if (data.joinlist.contains(uuid)) {                                     //在白名单
                data.joinlist.remove(uuid)
            } else {                                                                //不在白名单内
                throw NO_SUCH_PLAYER.create()
            }
        }
        val newPermissionString = composeString(data)
        changeHomeWarpPermissiongString(warpName, newPermissionString)
        queueSave()
    }

    fun getHomeWarp(warpName: String?): WarpLocation? {
        return homeWarps[warpName]
    }

    @Throws(CommandSyntaxException::class)
    fun checkPermission(warpName: String, player: ServerPlayer): Boolean {
        val warpLocation = homeWarps[warpName]
        val permissionString = warpLocation!!.permissionString
        val data = parseString(permissionString)
        if (data.flag == 0 && (player.getStringUUID() == data.owner || data.joinlist.contains(player.getStringUUID()))) return true
        if (data.flag == 1 && !data.blacklist.contains(player.getStringUUID())) return true
        return false
    }

    fun getHomeWarpNames(): List<String> {
        return this.homeWarps.keys.stream().toList()
    }

    fun getAccessibleWarps(player: ServerPlayer): List<MutableMap.MutableEntry<String, WarpLocation>> {
        return this.homeWarps.entries.filter { loc: MutableMap.MutableEntry<String, WarpLocation> ->
            checkPermission(loc.value.name, player)
        }
    }

    fun getOwnerWarps(player: ServerPlayer): Stream<WarpLocation> {
        val warpStream = this.homeWarps.values.stream()
        return warpStream.filter { loc: WarpLocation ->
            val permissionString = loc.permissionString
            val data = parseString(permissionString)
            data.owner == player.getStringUUID()
        }
    }

    fun changeHomeWarpMode(warpName: String, senderPlayerEntity: ServerPlayer) {
        val warpLocation = homeWarps[warpName] ?: throw NO_SUCH_HOME_WARP.create()
        val senderPlayerData = PlayerData.access(senderPlayerEntity)
        val oldPermissionString = warpLocation.permissionString
        val data = parseString(oldPermissionString)
        if (data.owner != senderPlayerEntity.getStringUUID()) {
            throw NO_SUCH_HOME_WARP.create()
        }
        changeHomeWarpPermissiongString(warpName, composeString(ParsedData(1 - data.flag, data.owner, data.joinlist, data.blacklist)))
        queueSave()
        senderPlayerData.sendCommandFeedback("cmd.warp.home.mode.change")
    }

    private fun changeHomeWarpPermissiongString(warpName: String, newPermissionString: String){
        val warpLocation = homeWarps[warpName]
        val warpLocationNBT = warpLocation!!.asNbt()
        warpLocationNBT.remove("permissionString")
        warpLocationNBT.putString("permissionString", newPermissionString)
        val newWarpLocation = WarpLocation.fromNbt(warpLocationNBT)
        homeWarps.remove(warpName)
        homeWarps.putCommand(
            warpName, newWarpLocation
        )
    }

    private fun parseListSection(section: String): MutableList<String> {
        val parts = section.split(",")
        return if (parts.size == 1 && parts[0].isEmpty()) mutableListOf() else parts.toMutableList()
    }

    private fun parseString(string: String): ParsedData {
        val parts = string.split(";")
        val flag = parts[0].toIntOrNull()
            ?: throw HOME_WARP_STRING_CORRUPTION.create()
        val owner = parts[1]
        val joinlist = parseListSection(parts[2])
        val blacklist = if (parts.size == 4) {
            parseListSection(parts[3])
        } else {
            mutableListOf()
        }
        return ParsedData(flag, owner, joinlist, blacklist)
    }

    private fun composeString(data: ParsedData): String {
        val sb = StringBuilder()
        sb.append(data.flag).append(";")
        sb.append(data.owner).append(";")
        sb.append(data.joinlist.joinToString(","))
        if (data.flag == 1) {
            sb.append(";")
            sb.append(data.blacklist.joinToString(","))
        }
        return sb.toString()
    }

    fun getFreePermission(warpName: String, player: ServerPlayer): Boolean {
        val warpLocation = homeWarps[warpName]
        val permissionString = warpLocation!!.permissionString
        val data = parseString(permissionString)
        val uuid = player.getStringUUID()
        return data.owner == uuid || data.joinlist.contains(uuid)
    }
}
