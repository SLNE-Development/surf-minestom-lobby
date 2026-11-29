package dev.slne.minestom.lobby.server.world.entity

import dev.slne.surf.api.minestom.extension.editEntityMeta
import it.unimi.dsi.fastutil.objects.Object2ObjectMap
import net.kyori.adventure.nbt.CompoundBinaryTag
import net.minestom.server.codec.Codec
import net.minestom.server.color.DyeColor
import net.minestom.server.component.DataComponents
import net.minestom.server.coordinate.Point
import net.minestom.server.entity.*
import net.minestom.server.entity.metadata.animal.tameable.CatVariant
import net.minestom.server.entity.metadata.display.AbstractDisplayMeta
import net.minestom.server.entity.metadata.display.BlockDisplayMeta
import net.minestom.server.entity.metadata.display.ItemDisplayMeta
import net.minestom.server.entity.metadata.display.TextDisplayMeta
import net.minestom.server.entity.metadata.item.ItemEntityMeta
import net.minestom.server.entity.metadata.other.*
import net.minestom.server.entity.metadata.villager.VillagerMeta
import net.minestom.server.instance.block.Block
import net.minestom.server.item.ItemStack
import net.minestom.server.utils.Direction
import net.minestom.server.utils.Rotation

/**
 * Applies one entity's vanilla NBT to a freshly constructed Minestom [Entity].
 */
fun interface EntityNbtMapper {
    fun apply(entity: Entity, nbt: CompoundBinaryTag)
}

private val displayContextCodec = Codec.Enum(ItemDisplayMeta.DisplayContext::class.java)
private val alignmentCodec = Codec.Enum(TextDisplayMeta.Alignment::class.java)
private val vec3Codec = Codec.VECTOR3D.transform(Point::asVec) { it }
private val billboardCodec = Codec.Enum(AbstractDisplayMeta.BillboardConstraints::class.java)
private val quaternion4fCodec = Codec.FLOAT.list(4)
    .transform({ list ->
        val array = list.toFloatArray()
        require(array.size == 4) { "Expected 4 elements for quaternion, got ${array.size}" }
        array
    }, { array ->
        val list = array.toList()
        require(list.size == 4) { "Expected 4 elements for quaternion, got ${list.size}" }
        list
    })

/**
 * The per-type mappers, keyed by entity type.
 */
object EntityNbtMappers {


    private val byType = Object2ObjectMap.ofEntries(
        entry(EntityType.ITEM_DISPLAY) { entity, nbt ->
            entity.editEntityMeta<ItemDisplayMeta> { meta ->
                meta.applyDisplay(nbt)
                nbt.decodeOrNull("item", ItemStack.CODEC)?.let(meta::setItemStack)
                nbt.decodeOrNull("item_display", displayContextCodec)?.let(meta::setDisplayContext)
            }
        },
        entry(EntityType.BLOCK_DISPLAY) { entity, nbt ->
            entity.editEntityMeta<BlockDisplayMeta> { meta ->
                meta.applyDisplay(nbt)
                nbt.decodeOrNull("block_state", Block.COMPACT_STATE_CODEC)?.let(meta::setBlockState)
            }
        },
        entry(EntityType.TEXT_DISPLAY) { entity, nbt ->
            entity.editEntityMeta<TextDisplayMeta> { meta ->
                meta.applyDisplay(nbt)
                nbt.decodeOrNull("text", Codec.COMPONENT)?.let(meta::setText)
                nbt.decodeOrNull("line_width", Codec.INT)?.let(meta::setLineWidth)
                nbt.decodeOrNull("background", Codec.INT)?.let(meta::setBackgroundColor)
                nbt.decodeOrNull("text_opacity", Codec.BYTE)?.let(meta::setTextOpacity)
                nbt.decodeOrNull("shadow", Codec.BOOLEAN)?.let(meta::setShadow)
                nbt.decodeOrNull("see_through", Codec.BOOLEAN)?.let(meta::setSeeThrough)
                nbt.decodeOrNull("default_background", Codec.BOOLEAN)
                    ?.let(meta::setUseDefaultBackground)
                nbt.decodeOrNull("alignment", alignmentCodec)?.let(meta::setAlignment)
            }
        },
        entry(EntityType.ARMOR_STAND) { entity, nbt ->
            entity.editEntityMeta<ArmorStandMeta> { meta ->
                nbt.decodeOrNull("Small", Codec.BOOLEAN)?.let(meta::setSmall)
                nbt.decodeOrNull("ShowArms", Codec.BOOLEAN)?.let(meta::setHasArms)
                nbt.decodeOrNull("NoBasePlate", Codec.BOOLEAN)?.let(meta::setHasNoBasePlate)
                nbt.decodeOrNull("Marker", Codec.BOOLEAN)?.let(meta::setMarker)

                nbt.compoundOrNull("Pose")?.let { pose ->
                    pose.decodeOrNull("Head", vec3Codec)?.let(meta::setHeadRotation)
                    pose.decodeOrNull("Body", vec3Codec)?.let(meta::setBodyRotation)
                    pose.decodeOrNull("LeftArm", vec3Codec)?.let(meta::setLeftArmRotation)
                    pose.decodeOrNull("RightArm", vec3Codec)?.let(meta::setRightArmRotation)
                    pose.decodeOrNull("LeftLeg", vec3Codec)?.let(meta::setLeftLegRotation)
                    pose.decodeOrNull("RightLeg", vec3Codec)?.let(meta::setRightLegRotation)
                }
            }
        },
        entry(EntityType.ITEM_FRAME) { entity, nbt ->
            entity.applyItemFrame(nbt)
        },
        entry(EntityType.GLOW_ITEM_FRAME) { entity, nbt ->
            entity.applyItemFrame(nbt)
        },
        entry(EntityType.PAINTING) { entity, nbt ->
            nbt.decodeOrNull("variant", PaintingVariant.CODEC)
                ?.let { entity.set(DataComponents.PAINTING_VARIANT, it) }

            entity.editEntityMeta<PaintingMeta> { meta ->
                nbt.decodeOrNull("facing", Codec.BYTE)
                    ?.let { Direction.HORIZONTAL.getOrNull(it.toInt()) }
                    ?.let(meta::setDirection)
            }
        },
        entry(EntityType.ITEM) { entity, nbt ->
            entity.editEntityMeta<ItemEntityMeta> { meta ->
                nbt.decodeOrNull("Item", ItemStack.CODEC)?.let(meta::setItem)
            }
        },
        entry(EntityType.VILLAGER) { entity, nbt ->
            entity.editEntityMeta<VillagerMeta> { meta ->
                val data = nbt.compoundOrNull("VillagerData") ?: return@editEntityMeta
                val default = meta.villagerData ?: VillagerMeta.VillagerData.DEFAULT

                val level = data.decodeOrNull("level", Codec.INT)
                    ?.let { VillagerMeta.Level.entries.getOrNull(it - 1) }

                meta.villagerData = VillagerMeta.VillagerData(
                    data.decodeOrNull("type", VillagerType.CODEC) ?: default.type(),
                    data.decodeOrNull("profession", VillagerProfession.NBT_TYPE)
                        ?: default.profession(),
                    level ?: default.level()
                )
            }
        },
        entry(EntityType.CAT) { entity, nbt ->
            nbt.decodeOrNull("variant", CatVariant.NBT_TYPE)
                ?.let { entity.set(DataComponents.CAT_VARIANT, it) }
        },
        entry(EntityType.END_CRYSTAL) { entity, nbt ->
            entity.editEntityMeta<EndCrystalMeta> { meta ->
                nbt.decodeOrNull("ShowBottom", Codec.BOOLEAN)?.let(meta::setShowingBottom)
            }
        },
        entry(EntityType.CUSHION) { entity, nbt ->
            entity.editEntityMeta<CushionMeta> { meta ->
                nbt.decodeOrNull("color", DyeColor.CODEC)?.let(meta::setColor)
            }
        }
    )

    operator fun get(type: EntityType): EntityNbtMapper? = byType[type]

    private fun entry(
        type: EntityType,
        mapper: EntityNbtMapper
    ): Object2ObjectMap.Entry<EntityType, EntityNbtMapper> {
        return Object2ObjectMap.entry(type, mapper)
    }
}

fun Entity.applyCommon(nbt: CompoundBinaryTag) {
    nbt.decodeOrNull("CustomName", Codec.COMPONENT)
        ?.let { set(DataComponents.CUSTOM_NAME, it) }
    nbt.decodeOrNull("CustomNameVisible", Codec.BOOLEAN)?.let(::setCustomNameVisible)
    nbt.decodeOrNull("NoGravity", Codec.BOOLEAN)?.let(::setNoGravity)
    nbt.decodeOrNull("Silent", Codec.BOOLEAN)?.let(::setSilent)
    nbt.decodeOrNull("Glowing", Codec.BOOLEAN)?.let(::setGlowing)
    nbt.decodeOrNull("Invisible", Codec.BOOLEAN)?.let(::setInvisible)
    nbt.decodeOrNull("Motion", vec3Codec)?.let(::setVelocity)

    if (this is LivingEntity) {
        nbt.decodeOrNull("Health", Codec.FLOAT)?.let(::setHealth)
        nbt.compoundOrNull("equipment")?.let(::applyEquipment)
    }
}

private fun LivingEntity.applyEquipment(equipment: CompoundBinaryTag) {
    for (slot in EquipmentSlot.entries) {
        val item = equipment.decodeOrNull(slot.nbtName(), ItemStack.CODEC) ?: continue

        setEquipment(slot, item)
    }
}

private fun Entity.applyItemFrame(nbt: CompoundBinaryTag) {
    editEntityMeta(ItemFrameMeta::class.java) { meta ->
        nbt.decodeOrNull("Item", ItemStack.CODEC)?.let(meta::setItem)
        nbt.decodeOrNull("ItemRotation", Codec.BYTE)
            ?.let { Rotation.entries.getOrNull(it.toInt()) }
            ?.let(meta::setRotation)

        nbt.decodeOrNull("Facing", Codec.BYTE)
            ?.let { Direction.entries.getOrNull(it.toInt()) }
            ?.let(meta::setDirection)
    }
}

private fun AbstractDisplayMeta.applyDisplay(nbt: CompoundBinaryTag) {
    nbt.compoundOrNull("transformation")?.let { transformation ->
        transformation.decodeOrNull("translation", vec3Codec)?.let(::setTranslation)
        transformation.decodeOrNull("scale", vec3Codec)?.let(::setScale)
        transformation.decodeOrNull("left_rotation", quaternion4fCodec)?.let(::setLeftRotation)
        transformation.decodeOrNull("right_rotation", quaternion4fCodec)?.let(::setRightRotation)
    }

    nbt.decodeOrNull("billboard", billboardCodec)?.let(::setBillboardRenderConstraints)
    nbt.decodeOrNull("view_range", Codec.FLOAT)?.let(::setViewRange)
    nbt.decodeOrNull("shadow_radius", Codec.FLOAT)?.let(::setShadowRadius)
    nbt.decodeOrNull("shadow_strength", Codec.FLOAT)?.let(::setShadowStrength)
    nbt.decodeOrNull("width", Codec.FLOAT)?.let(::setWidth)
    nbt.decodeOrNull("height", Codec.FLOAT)?.let(::setHeight)
    nbt.decodeOrNull("glow_color_override", Codec.INT)?.let(::setGlowColorOverride)
    nbt.decodeOrNull("interpolation_duration", Codec.INT)
        ?.let(::setTransformationInterpolationDuration)
    nbt.decodeOrNull("start_interpolation", Codec.INT)
        ?.let(::setTransformationInterpolationStartDelta)
    nbt.decodeOrNull("teleport_duration", Codec.INT)?.let(::setPosRotInterpolationDuration)

    nbt.compoundOrNull("brightness")?.let { brightness ->
        setBrightness(
            brightness.decodeOrNull("block", Codec.INT) ?: 0,
            brightness.decodeOrNull("sky", Codec.INT) ?: 0
        )
    }
}