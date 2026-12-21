package com.maksimowiczm.foodyou.app.infrastructure.room.migration

import androidx.room.migration.AutoMigrationSpec
import androidx.sqlite.SQLiteConnection
import com.maksimowiczm.foodyou.common.infrastructure.room.LibraryValueConverters
import com.maksimowiczm.foodyou.fooddiary.domain.entity.identityKey

/** Only the exact structured library ledger proves an old imported snapshot's local source. */
class DiaryIdentityMigration : AutoMigrationSpec {
    override fun onPostMigrate(connection: SQLiteConnection) {
        val converters = LibraryValueConverters()
        val sources = listOf(
            "DiaryProduct" to "nutritionMetadata",
            "MealTemplateItem" to "metadata",
            "ManualDiaryEntry" to "nutritionMetadata",
        )
        for ((table, column) in sources) {
            val links = mutableListOf<Pair<Long, String>>()
            connection.prepare("SELECT id, $column FROM $table WHERE $column IS NOT NULL").use { rows ->
                while (rows.step()) {
                    val reference = try {
                        converters.metadata(rows.getText(1))?.reference
                    } catch (_: IllegalArgumentException) {
                        null
                    } ?: continue
                    val namespace = reference.namespace ?: continue
                    val externalId = reference.externalId ?: continue
                    val sql = "SELECT localId FROM LibraryImportIdentity WHERE namespace=? AND kind=? AND externalId=?"
                    connection.prepare(sql).use { lookup ->
                        lookup.bindText(1, namespace)
                        lookup.bindText(2, reference.kind.name)
                        lookup.bindText(3, externalId)
                        if (lookup.step()) {
                            val id = lookup.getLong(0)
                            if (reference.localId == null || reference.localId == id) {
                                reference.copy(localId = id).identityKey()?.let { links.add(rows.getLong(0) to it) }
                            }
                        }
                    }
                }
            }
            connection.prepare("UPDATE $table SET foodKey=? WHERE id=?").use { update ->
                for ((id, key) in links) {
                    update.bindText(1, key)
                    update.bindLong(2, id)
                    update.step()
                    update.reset()
                }
            }
        }
    }
}
