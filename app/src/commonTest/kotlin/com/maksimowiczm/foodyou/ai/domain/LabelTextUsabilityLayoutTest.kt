package com.maksimowiczm.foodyou.ai.domain

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LabelTextUsabilityLayoutTest {
    @Test fun explicitUnitHeadersAndSplitRowsAreUsableWithoutGuessingUnits() {
        for (text in listOf("Energy (kcal)\n100", "Protein (g)\n4", "Fat (g) 0", "Energy (kJ)\n418.4",
            "Per serving | Per 100 g\nProtein (g)\n4 | 8", "Protein\n4 g")) {
            assertTrue(LabelTextUsability.isUsable(text), text)
        }
    }

    @Test fun brandingMissingNumbersAndPercentOnlyTextRemainUnusable() {
        for (text in listOf("Synthetic Brand", "Synthetic Brand 100 g", "Fat free 100g", "Fat free (g) 100",
            "Protein (g)", "Protein (g) -4", "Protein (g) 4%", "Protein (g) 4 %", "Protein 20% daily value", "Energy (kcal) NaN")) {
            assertFalse(LabelTextUsability.isUsable(text), text)
        }
    }
}
