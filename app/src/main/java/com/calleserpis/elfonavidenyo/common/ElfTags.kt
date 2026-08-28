package com.calleserpis.elfonavidenyo.common

import com.calleserpis.elfonavidenyo.R
import com.calleserpis.elfonavidenyo.domain.model.ElfTag

object ElfTags {
    // Catálogo fijo de tags y sus colores
    val FOOD = ElfTag(label = "FOOD", colortype = 0xFF7C4DFF)
    val ADVENTURE = ElfTag(label = "ADVENTURE", colortype = 0xFF00BCD4)
    val BATHROOM = ElfTag(label = "BATHROOM", colortype = 0xFF4CAF50)
    val SNOW = ElfTag(label = "SNOW", colortype = 0xFF90CAF9)
    val DANGER = ElfTag(label = "DANGER", colortype = 0xFFF44336)
    val MYSTERY = ElfTag(label = "MYSTERY", colortype = 0xFF9C27B0)
    val TREASURE = ElfTag(label = "TREASURE", colortype = 0xFFFFD700)
    val FESTIVAL = ElfTag(label = "FESTIVAL", colortype = 0xFFFF8F00)
    val KITCHEN = ElfTag(label = "KITCHEN", colortype = 0xFFFF8F00)
    val CLOTHES = ElfTag(label = "CLOTHES", colortype = 0xFFFF8F00)
    val BEDROOM = ElfTag(label = "BEDROOM", colortype = 0xFFFF8F00)

    val LIVINGROOM = ElfTag(label = "LIVINGROOM", colortype = 0xFF4DB6AC)
    val EASY = ElfTag(label = "EASY", colortype = 0xFF81C784)
    val MEDIUM = ElfTag(label = "MEDIUM", colortype = 0xFFF39F18)
    val HARD = ElfTag(label = "HARD", colortype = 0xFFFF4D54)

    val all = listOf(

        ADVENTURE,
        BATHROOM,
        BEDROOM,
        CLOTHES,
        DANGER,
        FESTIVAL,
        FOOD,
        KITCHEN,
        LIVINGROOM,
        MYSTERY,
        SNOW,
        TREASURE,








        EASY,
        MEDIUM,
        HARD
    )

    fun findByLabel(label: String): ElfTag? =
        all.firstOrNull { it.label.equals(label, ignoreCase = true) }

    fun labelResId(label: String): Int? = when (label.uppercase()) {
        FOOD.label -> R.string.tag_food
        ADVENTURE.label -> R.string.tag_adventure
        BATHROOM.label -> R.string.tag_bathroom
        SNOW.label -> R.string.tag_snow
        DANGER.label -> R.string.tag_danger
        MYSTERY.label -> R.string.tag_mystery
        TREASURE.label -> R.string.tag_treasure
        FESTIVAL.label -> R.string.tag_festival
        KITCHEN.label -> R.string.tag_kitchen
        CLOTHES.label -> R.string.tag_clothes
        BEDROOM.label -> R.string.tag_bedroom
        LIVINGROOM.label -> R.string.tag_livingroom
        EASY.label -> R.string.tag_easy
        MEDIUM.label -> R.string.tag_medium
        HARD.label -> R.string.tag_hard
        else -> null
    }
}
