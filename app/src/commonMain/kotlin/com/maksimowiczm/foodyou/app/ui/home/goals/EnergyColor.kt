package com.maksimowiczm.foodyou.app.ui.home.goals

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.maksimowiczm.foodyou.goals.domain.entity.EnergyBand

internal fun EnergyBand.colorOn(background: Color, fallback: Color): Color {
    val dark = background.luminance() < 0.4f
    return when (this) {
        EnergyBand.Below -> if (dark) Color(0xFF92CAFF) else Color(0xFF005DA8)
        EnergyBand.OnTarget -> if (dark) Color(0xFF78E298) else Color(0xFF006B36)
        EnergyBand.Over -> if (dark) Color(0xFFFFE066) else Color(0xFF886600)
        EnergyBand.High -> if (dark) Color(0xFFFFA29B) else Color(0xFFB21C26)
        EnergyBand.NoGoal -> fallback
    }
}
