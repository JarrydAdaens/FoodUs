package com.maksimowiczm.foodyou.common.domain.edit

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Each direction must verify its expected source and commit atomically or throw. */
internal interface ReversibleEdit {
    suspend fun undo()
    suspend fun redo()
}

internal data class EditAvailability(val canUndo: Boolean, val canRedo: Boolean)

internal class EditSession {
    private class Entry(val edit: ReversibleEdit, val next: Entry?)
    private class History(val session: Any = Any(), val past: Entry? = null, val future: Entry? = null)

    private val history = MutableStateFlow(History())
    private val mutex = Mutex()
    val availability = history.map { EditAvailability(it.past != null, it.future != null) }
        .distinctUntilChanged()

    /** Drop references synchronously, even if a database transaction is still finishing. */
    fun close() {
        history.value = History()
    }

    /** Keep the writer's result and exceptions. Only publish after its transaction commits. */
    suspend fun <T> record(write: suspend ((ReversibleEdit) -> Unit) -> T): T {
        val session = history.value.session
        return mutex.withLock {
            val current = history.value
            check(current.session === session)
            var pending: ReversibleEdit? = null
            val result = write { edit ->
                check(pending == null)
                pending = edit
            }
            pending?.let {
                history.compareAndSet(current, History(session, Entry(it, current.past)))
            }
            result
        }
    }

    /** Run one atomic write. Return null from the writer if nothing changed. */
    suspend fun perform(write: suspend () -> ReversibleEdit?): Boolean = transition { current ->
        val edit = write() ?: return@transition current
        History(current.session, Entry(edit, current.past))
    }

    suspend fun undo(): Boolean = transition { current ->
        val head = current.past ?: return@transition current
        head.edit.undo()
        History(current.session, head.next, Entry(head.edit, current.future))
    }

    suspend fun redo(): Boolean = transition { current ->
        val head = current.future ?: return@transition current
        head.edit.redo()
        History(current.session, Entry(head.edit, current.past), head.next)
    }

    private suspend fun transition(change: suspend (History) -> History): Boolean {
        val session = history.value.session
        return mutex.withLock {
            val current = history.value
            if (current.session !== session) return@withLock false
            // Once started, finish both the transaction and its stack update together.
            withContext(NonCancellable) {
                try {
                    history.compareAndSet(current, change(current))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    false
                }
            }
        }
    }
}
