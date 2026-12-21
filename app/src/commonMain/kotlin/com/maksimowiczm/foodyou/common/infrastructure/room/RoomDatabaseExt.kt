package com.maksimowiczm.foodyou.common.infrastructure.room

import androidx.room.RoomDatabase
import androidx.room.TransactionScope
import androidx.room.immediateTransaction
import androidx.room.useWriterConnection

interface EditableDatabase {
    suspend fun <T> edit(block: suspend TransactionScope<T>.() -> T): T
}

internal suspend fun <T> EditableDatabase?.changing(write: suspend () -> T): T =
    if (this == null) write() else edit { write() }

suspend fun <T> RoomDatabase.immediateTransaction(block: suspend TransactionScope<T>.() -> T): T =
    if (this is EditableDatabase) edit(block) else useWriterConnection {
        it.immediateTransaction { block(this) }
    }
