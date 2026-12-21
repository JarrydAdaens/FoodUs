package com.maksimowiczm.foodyou.common.infrastructure.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.maksimowiczm.foodyou.common.domain.edit.EditSession
import com.maksimowiczm.foodyou.common.domain.edit.ReversibleEdit

/** Never capture the complete DataStore. It also holds credentials and device-only settings. */
internal class HistoryPreferences(
    val storage: DataStore<Preferences>,
    private val session: EditSession,
) : DataStore<Preferences> by storage {
    override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
        session.record { publish ->
            storage.updateData transformPreferences@{ current ->
                val updated = transform(current)
                val before = current.asMap()
                val after = updated.asMap()
                // Launch bookkeeping materializes default settings in the same write.
                val keys = before.keys + after.keys
                if (keys.any { it.name == "launches_count" && before[it] != after[it] }) {
                    return@transformPreferences updated
                }
                val changes = keys
                    .filter { it.name in editable && before[it] != after[it] }
                    .map { Change(it, before[it], after[it]) }
                if (changes.isNotEmpty()) publish(SettingsEdit(storage, changes))
                updated
            }
        }

    private class Change(val key: Preferences.Key<*>, val old: Any?, val new: Any?)

    private class SettingsEdit(
        val storage: DataStore<Preferences>,
        val changes: List<Change>,
    ) : ReversibleEdit {
        override suspend fun undo() = replace(undo = true)
        override suspend fun redo() = replace(undo = false)

        private suspend fun replace(undo: Boolean) {
            storage.edit { target ->
                for (change in changes) {
                    // Values always come from this exact key in the same typed store.
                    @Suppress("UNCHECKED_CAST")
                    val key = change.key as Preferences.Key<Any>
                    check(target[key] == if (undo) change.new else change.old)
                    val value = if (undo) change.old else change.new
                    if (value == null) target.remove(key) else target[key] = value
                }
            }
        }
    }

    private companion object {
        val editable = setOf(
            "fooddiary:weekly_goals_2", "fooddiary:meals_preferences:layout",
            "fooddiary:meals_preferences:use_time_based_sorting",
            "fooddiary:meals_preferences:ignore_all_day_meals",
            "food:selected_search_sources", "food:use_australian_food_composition_database",
            "food:use_open_food_facts", "food:use_usda",
            "settings:energyFormat", "settings:expandGoalCard", "settings:remainingEnergyFirst", "settings:graphStyle",
            "settings:homeCardOrder", "settings:librarySortOrder", "settings:nutrientsOrder",
            "settings:showTranslationWarning", "settings:weekLayout", "settings:hidePreviewDialog",
            "settings:uiNameBarEnabled", "settings:uiNameBarIncludeHierarchy",
            "theme:amoled", "theme:contrast", "theme:default", "theme:dynamicColor",
            "theme:keyColor", "theme:option", "theme:random", "theme:style",
            "nutrientsColors:proteins", "nutrientsColors:carbohydrates", "nutrientsColors:fats",
            "dismissed_polls",
        )
    }
}
