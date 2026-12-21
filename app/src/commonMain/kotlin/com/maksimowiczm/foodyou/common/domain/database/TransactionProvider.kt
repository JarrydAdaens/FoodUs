package com.maksimowiczm.foodyou.common.domain.database

interface TransactionProvider {

    /** Pagination writes are a side effect of reading, never a user edit. */
    suspend fun <T> withCacheTransaction(block: suspend TransactionScope<T>.() -> T): T =
        withTransaction(block)

    /**
     * Executes the given block of code within a database transaction.
     *
     * @param block The block of code to execute within the transaction.
     */
    suspend fun <T> withTransaction(block: suspend TransactionScope<T>.() -> T): T
}
