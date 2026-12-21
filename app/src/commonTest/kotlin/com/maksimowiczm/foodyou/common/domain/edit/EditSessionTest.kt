package com.maksimowiczm.foodyou.common.domain.edit

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class EditSessionTest {
    private val session = EditSession()
    private var saved = listOf(1, 2)
    private var fail = false

    private fun replace(value: List<Int>): ReversibleEdit {
        val previous = saved
        saved = value
        return object : ReversibleEdit {
            override suspend fun undo() {
                check(!fail && saved == value)
                saved = previous
            }

            override suspend fun redo() {
                check(!fail && saved == previous)
                saved = value
            }
        }
    }

    @Test fun readsAndNoOpsLeaveHistoryAloneAndEditsBranch() = runBlocking {
        assertEquals(EditAvailability(false, false), session.availability.first())
        session.perform { replace(listOf(1, 3)) }
        session.perform { replace(listOf(3, 1)) }
        assertTrue(session.undo())
        assertEquals(listOf(1, 3), saved)
        session.perform { null }
        assertEquals(EditAvailability(true, true), session.availability.first())
        assertTrue(session.redo())
        assertEquals(listOf(3, 1), saved)
        session.undo()
        session.perform { replace(listOf(4, 3)) }
        assertEquals(EditAvailability(true, false), session.availability.first())
        session.undo()
        session.undo()
        assertEquals(listOf(1, 2), saved)
    }

    @Test fun failedTransitionsCanRetry() = runBlocking {
        session.perform { replace(listOf(2, 1)) }
        fail = true
        assertFalse(session.undo())
        assertEquals(listOf(2, 1), saved)
        fail = false
        assertTrue(session.undo())
        assertFalse(session.perform { error("write") })
        fail = true
        assertFalse(session.redo())
        assertEquals(listOf(1, 2), saved)
        fail = false
        assertTrue(session.redo())
    }

    @Test fun closeDropsBothBranchesWithoutRevertingSavedData() = runBlocking {
        session.perform { replace(listOf(3, 2)) }
        session.perform { replace(listOf(2, 3)) }
        session.undo()
        session.close()
        session.undo()
        session.redo()
        assertEquals(listOf(3, 2), saved)
        assertEquals(EditAvailability(false, false), session.availability.first())
    }

    @Test fun inFlightCommitCannotRestoreHistoryAfterClose() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val resume = CompletableDeferred<Unit>()
        val result = async {
            session.perform {
                started.complete(Unit)
                resume.await()
                replace(listOf(2, 1))
            }
        }
        started.await()
        session.close()
        resume.complete(Unit)
        assertFalse(result.await())
        assertEquals(listOf(2, 1), saved)
        assertEquals(EditAvailability(false, false), session.availability.first())
    }
}
