package com.maksimowiczm.foodyou.fooddiary.infrastructure.repository

import com.maksimowiczm.foodyou.common.domain.edit.EditSession
import com.maksimowiczm.foodyou.common.domain.edit.ReversibleEdit
import com.maksimowiczm.foodyou.fooddiary.domain.repository.DiarySlotEdits
import com.maksimowiczm.foodyou.fooddiary.infrastructure.room.DiarySlotDao
import com.maksimowiczm.foodyou.fooddiary.infrastructure.room.DiarySlotEntity
import kotlinx.datetime.LocalTime

internal class RoomDiarySlotEdits(private val dao: DiarySlotDao, private val edits: EditSession) :
    DiarySlotEdits {
    override suspend fun update(id: Long, name: String, from: LocalTime, to: LocalTime) =
        change { slots ->
            require(slots.any { it.id == id })
            slots.map {
                if (it.id != id) it else it.copy(
                    name = name,
                    fromHour = from.hour,
                    fromMinute = from.minute,
                    toHour = to.hour,
                    toMinute = to.minute,
                )
            }
        }

    override suspend fun reorder(ids: List<Long>) = change { slots ->
        val byId = slots.associateBy { it.id }
        require(ids.size == slots.size && ids.toSet() == byId.keys)
        if (ids == slots.map { it.id }) slots
        else ids.mapIndexed { rank, id -> byId.getValue(id).copy(rank = rank) }
    }

    private suspend fun change(transform: (List<DiarySlotEntity>) -> List<DiarySlotEntity>) =
        edits.perform {
            val before = dao.snapshot()
            val after = transform(before)
            if (before == after) return@perform null
            dao.replaceIfCurrent(before, after)
            object : ReversibleEdit {
                override suspend fun undo() = dao.replaceIfCurrent(after, before)
                override suspend fun redo() = dao.replaceIfCurrent(before, after)
            }
        }
}
