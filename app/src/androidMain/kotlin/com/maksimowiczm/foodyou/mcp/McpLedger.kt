package com.maksimowiczm.foodyou.mcp

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import com.maksimowiczm.foodyou.app.infrastructure.room.FoodYouDatabase
import java.security.MessageDigest
import kotlinx.serialization.json.*

/**
 * Retains the last 512 committed Room mutations. After eviction, reconcile against the current
 * records before issuing any further mutation. Never wrap network, DataStore or file effects here.
 * A failure must throw so the transaction also discards any partially applied domain changes.
 */
internal class McpLedger(val db: FoodYouDatabase) {
    suspend fun execute(
        tool: String,
        args: JsonObject,
        block: suspend () -> JsonObject,
    ): JsonObject {
        val id = (args["operationId"] as? JsonPrimitive)?.takeIf { it.isString }?.content
        require(id != null && operationId.matches(id))
        val canonical = buildJsonArray {
            add(tool)
            add(canonicalize(args))
        }
        val fingerprint = MessageDigest.getInstance("SHA-256").digest(canonical.toString().encodeToByteArray())

        return db.useWriterConnection { connection ->
            connection.immediateTransaction {
                usePrepared(CREATE_REPLAY) { it.step() }
                val saved = usePrepared(LOOKUP) { statement ->
                    statement.bindText(1, id)
                    if (!statement.step()) null
                    else {
                        if (!statement.getBlob(0).contentEquals(fingerprint)) {
                            throw McpToolError("operation_conflict")
                        }
                        Json.parseToJsonElement(statement.getText(1)).jsonObject
                    }
                }
                if (saved != null) return@immediateTransaction saved

                val outcome = block()
                val encoded = outcome.toString()
                if (encoded.encodeToByteArray().size > MAX_REPLY_BYTES) {
                    throw McpToolError("operation_result_too_large")
                }
                usePrepared(INSERT) { statement ->
                    statement.bindText(1, id)
                    statement.bindBlob(2, fingerprint)
                    statement.bindText(3, encoded)
                    statement.step()
                }
                usePrepared(PRUNE) { statement ->
                    statement.bindLong(1, MAX_ROWS)
                    statement.step()
                }
                outcome
            }
        }
    }

    private fun canonicalize(value: JsonElement): JsonElement = when (value) {
        is JsonObject -> JsonObject(value.toSortedMap().mapValues { canonicalize(it.value) })
        is JsonArray -> JsonArray(value.map(::canonicalize))
        is JsonPrimitive -> value
    }

    private companion object {
        val operationId = Regex("[A-Za-z0-9._:-]{1,128}")
        const val MAX_REPLY_BYTES = 64 * 1024
        const val MAX_ROWS = 512L
        const val LOOKUP = "SELECT fingerprint, outcome FROM foodus_mcp_replay WHERE operation_id = ?"
        const val INSERT = """
            INSERT INTO foodus_mcp_replay (operation_id, fingerprint, outcome) VALUES (?, ?, ?)
        """
        const val PRUNE = """
            DELETE FROM foodus_mcp_replay WHERE sequence <= (
                SELECT sequence FROM foodus_mcp_replay ORDER BY sequence DESC LIMIT 1 OFFSET ?
            )
        """
    }
}

internal const val CREATE_REPLAY = """
            CREATE TABLE IF NOT EXISTS foodus_mcp_replay (
                sequence INTEGER PRIMARY KEY,
                operation_id TEXT NOT NULL UNIQUE,
                fingerprint BLOB NOT NULL,
                outcome TEXT NOT NULL
            )
        """
