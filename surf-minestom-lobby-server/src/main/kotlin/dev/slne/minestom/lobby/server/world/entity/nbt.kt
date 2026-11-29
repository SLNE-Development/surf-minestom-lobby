package dev.slne.minestom.lobby.server.world.entity

import net.kyori.adventure.nbt.CompoundBinaryTag
import net.kyori.adventure.nbt.ListBinaryTag
import net.kyori.adventure.nbt.NumberBinaryTag
import net.minestom.server.MinecraftServer
import net.minestom.server.codec.Codec
import net.minestom.server.codec.Decoder
import net.minestom.server.codec.Transcoder
import net.minestom.server.coordinate.Pos
import net.minestom.server.registry.RegistryTranscoder
import java.util.*


fun CompoundBinaryTag.compoundOrNull(key: String) = get(key) as? CompoundBinaryTag

internal fun <T> CompoundBinaryTag.decodeOrNull(
    key: String,
    decoder: Decoder<T>,
    withRegistries: Boolean = true
): T? {
    val tag = get(key) ?: return null
    val transcoder = if (withRegistries) {
        RegistryTranscoder(Transcoder.NBT, MinecraftServer.getRegistries())
    } else {
        Transcoder.NBT
    }
    return decoder.decode(transcoder, tag).orElse(null)
}

fun CompoundBinaryTag.numberList(key: String): DoubleArray? {
    val list = get(key) as? ListBinaryTag ?: return null

    return DoubleArray(list.size()) {
        (list[it] as? NumberBinaryTag)?.doubleValue() ?: return null
    }
}

fun CompoundBinaryTag.posOrNull(): Pos? {
    val pos = numberList("Pos")?.takeIf { it.size == 3 } ?: return null
    val rotation = numberList("Rotation")

    return Pos(
        pos[0], pos[1], pos[2],
        rotation?.getOrNull(0)?.toFloat() ?: 0f,
        rotation?.getOrNull(1)?.toFloat() ?: 0f
    )
}

fun CompoundBinaryTag.uuidOrNull(key: String = "UUID"): UUID? {
    return decodeOrNull(key, Codec.UUID_COERCED)
}

private fun DoubleArray.getOrNull(index: Int) = if (index in indices) this[index] else null
