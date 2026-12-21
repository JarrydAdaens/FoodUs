package com.maksimowiczm.foodyou.fooddiary

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.maksimowiczm.foodyou.app.infrastructure.room.FoodYouDatabase
import com.maksimowiczm.foodyou.common.domain.edit.EditAvailability
import com.maksimowiczm.foodyou.common.domain.edit.EditSession
import com.maksimowiczm.foodyou.fooddiary.infrastructure.repository.RoomDiarySlotEdits
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalTime
import org.junit.Assert.*
import org.junit.Test

class EditSessionPersistenceTest {
    @Test fun reversibleSlotWritesRollbackAndSurviveReopen() = runBlocking<Unit> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = "session-${UUID.randomUUID()}.db"
        fun open() = Room.databaseBuilder(context, FoodYouDatabase::class.java, file).build()
        val session = EditSession()
        val db = open()
        try {
            val dao = db.diarySlotDao
            val sql = db.openHelper.writableDatabase
            sql.execSQL("INSERT INTO Meal(id,name,fromHour,fromMinute,toHour,toMinute,rank) VALUES(1,'A',1,0,2,0,3),(2,'B',3,0,4,0,7)")
            val slots = RoomDiarySlotEdits(dao, session)
            val initial = dao.snapshot()
            assertTrue(slots.update(1, "C", LocalTime(5, 15), LocalTime(6, 30)))
            val renamed = dao.snapshot()
            assertEquals("C", renamed.first().name)
            assertTrue(session.undo())
            assertEquals(initial, dao.snapshot())
            assertTrue(session.redo())
            assertEquals(renamed, dao.snapshot())

            assertTrue(slots.reorder(listOf(2L, 1L)))
            val ordered = dao.snapshot()
            assertEquals(listOf(2L, 1L), ordered.map { it.id })
            sql.execSQL("CREATE TRIGGER fail_second BEFORE UPDATE ON Meal WHEN OLD.id=2 BEGIN SELECT RAISE(ABORT,'test'); END")
            assertFalse(session.undo())
            assertEquals(ordered, dao.snapshot())
            sql.execSQL("DROP TRIGGER fail_second")
            assertTrue(session.undo())
            assertEquals(renamed, dao.snapshot())
            assertTrue(session.redo())
            assertEquals(ordered, dao.snapshot())
            sql.execSQL("UPDATE Meal SET name='D' WHERE id=1")
            val external = dao.snapshot()
            assertFalse(session.undo())
            assertEquals(external, dao.snapshot())
            session.close()
            db.close()
            val reopened = open()
            try {
                assertEquals(external, reopened.diarySlotDao.snapshot())
                assertEquals(EditAvailability(false, false), session.availability.first())
                assertEquals(EditAvailability(false, false), EditSession().availability.first())
            } finally {
                reopened.close()
            }
        } finally {
            db.close()
            context.deleteDatabase(file)
        }
    }
}
