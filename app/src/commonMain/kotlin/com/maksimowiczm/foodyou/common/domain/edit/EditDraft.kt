package com.maksimowiczm.foodyou.common.domain.edit

import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

/** A private backing ingredient is provisional until the recipe editor saves. */
class EditDraft {
    internal enum class Step { Prepare, Save, Discard }
    internal class Phase(val draft: EditDraft, val step: Step) : AbstractCoroutineContextElement(Key) {
        companion object Key : CoroutineContext.Key<Phase>
    }

    internal var prepared: ReversibleEdit? = null
    internal val prepare = Phase(this, Step.Prepare)
    internal val save = Phase(this, Step.Save)
    internal val discard = Phase(this, Step.Discard)
}
