package com.maksimowiczm.foodyou.mcp

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.maksimowiczm.foodyou.common.domain.userpreferences.UserPreferences
import com.maksimowiczm.foodyou.common.domain.userpreferences.UserPreferencesRepository
import com.maksimowiczm.foodyou.fooddiary.domain.entity.DiarySlotsCardsLayout
import com.maksimowiczm.foodyou.fooddiary.domain.entity.DiarySlotsPreferences
import com.maksimowiczm.foodyou.theme.*
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.*
import org.koin.core.qualifier.named

private inline fun <reified T : UserPreferences> McpTools.preferences() =
    koin.get<UserPreferencesRepository<T>>(named(T::class.qualifiedName!!))

internal fun McpTools.appearanceTools(): List<McpTool> {
    val themes by lazy { preferences<ThemeSettings>() }
    val colors by lazy { preferences<NutrientsColors>() }
    val cards by lazy { preferences<DiarySlotsPreferences>() }
    return listOf(
        tool("appearance_get", "Read theme, nutrient colours and diary slot presentation.") {
            buildJsonObject {
                put("theme", themes.observe().first().appearance())
                put("colors", colors.observe().first().appearance())
                put("cards", cards.observe().first().appearance())
            }
        },
        tool(
            "theme_update",
            "Set option System/Light/Dark or select Default/Dynamic/Custom mode. Custom requires seedColor #AARRGGBB. " +
                "Style: ${ThemeStyle.entries}. Contrast: ${ThemeContrast.entries}. Randomization applies on next launch.",
            "option?" to "string", "mode?" to "string", "seedColor?" to "string",
            "style?" to "string", "contrast?" to "string", "amoled?" to "boolean",
            "randomizeOnLaunch?" to "boolean",
        ) { args ->
            require(args.isNotEmpty())
            val mode = args["mode"]?.let { args.text("mode") }
            if (mode != "Custom") {
                require(args.keys.none { it in setOf("seedColor", "style", "contrast", "amoled") })
            }
            themes.update {
                val selected = when (mode) {
                    null -> theme
                    "Default" -> Theme.Default
                    "Dynamic" -> Theme.Dynamic
                    "Custom" -> Theme.Custom(
                        seedColor = args.text("seedColor").packedColor(),
                        style = args["style"]?.let { ThemeStyle.valueOf(args.text("style")) } ?: ThemeStyle.TonalSpot,
                        contrast = args["contrast"]?.let { ThemeContrast.valueOf(args.text("contrast")) } ?: ThemeContrast.Default,
                        isAmoled = args["amoled"]?.jsonPrimitive?.boolean ?: false,
                    )
                    else -> throw McpToolError("invalid_theme")
                }
                copy(
                    theme = selected,
                    themeOption = args["option"]?.let { ThemeOption.valueOf(args.text("option")) } ?: themeOption,
                    randomizeOnLaunch = args["randomizeOnLaunch"]?.jsonPrimitive?.boolean
                        ?: (mode == null && randomizeOnLaunch),
                )
            }
            themes.observe().first().appearance()
        },
        tool(
            "nutrient_colors_update", "Set colours as #AARRGGBB or default to clear an override.",
            "proteins?" to "string", "carbohydrates?" to "string", "fats?" to "string",
        ) { args ->
            require(args.isNotEmpty())
            colors.update {
                copy(
                    proteins = args.color("proteins", proteins),
                    carbohydrates = args.color("carbohydrates", carbohydrates),
                    fats = args.color("fats", fats),
                )
            }
            colors.observe().first().appearance()
        },
        tool(
            "slot_cards_update", "Change Horizontal/Vertical diary card layout and time-based ordering.",
            "layout?" to "string", "useTimeBasedSorting?" to "boolean", "ignoreAllDayDiarySlots?" to "boolean",
        ) { args ->
            require(args.isNotEmpty())
            cards.update {
                copy(
                    layout = args["layout"]?.let { DiarySlotsCardsLayout.valueOf(args.text("layout")) } ?: layout,
                    useTimeBasedSorting = args["useTimeBasedSorting"]?.jsonPrimitive?.boolean ?: useTimeBasedSorting,
                    ignoreAllDayDiarySlots = args["ignoreAllDayDiarySlots"]?.jsonPrimitive?.boolean ?: ignoreAllDayDiarySlots,
                )
            }
            cards.observe().first().appearance()
        },
    )
}

// Preferences hold Compose's packed value, not the ARGB integer from the wire.
private fun String.packedColor(): ULong {
    require(matches(Regex("#[0-9a-fA-F]{8}")))
    return Color(drop(1).toUInt(16).toInt()).value
}

private fun ULong.argb() = "#" + Color(this).toArgb().toUInt().toString(16).padStart(8, '0').uppercase()

private fun JsonObject.color(key: String, previous: ULong?): ULong? =
    if (key !in this) previous else text(key).takeUnless { it == "default" }?.packedColor()

private fun ThemeSettings.appearance() = buildJsonObject {
    put("option", themeOption.name)
    put("randomizeOnLaunch", randomizeOnLaunch)
    when (val selected = theme) {
        Theme.Default -> put("mode", "Default")
        Theme.Dynamic -> put("mode", "Dynamic")
        is Theme.Custom -> {
            put("mode", "Custom")
            put("seedColor", selected.seedColor.argb())
            put("style", selected.style.name)
            put("contrast", selected.contrast.name)
            put("amoled", selected.isAmoled)
        }
    }
}

private fun NutrientsColors.appearance() = buildJsonObject {
    put("proteins", proteins?.argb() ?: "default")
    put("carbohydrates", carbohydrates?.argb() ?: "default")
    put("fats", fats?.argb() ?: "default")
}

private fun DiarySlotsPreferences.appearance() = buildJsonObject {
    put("layout", layout.name)
    put("useTimeBasedSorting", useTimeBasedSorting)
    put("ignoreAllDayDiarySlots", ignoreAllDayDiarySlots)
}
