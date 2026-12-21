package com.maksimowiczm.foodyou.profile.infrastructure

import com.maksimowiczm.foodyou.common.infrastructure.room.EditableDatabase
import com.maksimowiczm.foodyou.common.infrastructure.room.changing
import com.maksimowiczm.foodyou.profile.domain.Profile
import com.maksimowiczm.foodyou.profile.domain.ProfileRepository
import com.maksimowiczm.foodyou.profile.infrastructure.room.ProfileDao
import com.maksimowiczm.foodyou.profile.infrastructure.room.ProfileEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal class RoomProfileRepository(private val dao: ProfileDao, private val database: EditableDatabase? = null) : ProfileRepository {
    override fun observe(): Flow<Profile?> = dao.observe().map { it?.toDomain() }

    override suspend fun get(): Profile? = dao.get()?.toDomain()

    override suspend fun insert(profile: Profile) {
        dao.insert(profile.toEntity())
    }

    override suspend fun updateUsername(
        id: String,
        username: String,
        lastEditedEpochSeconds: Long,
    ) = database.changing {
        dao.updateUsername(
            id = id,
            username = username,
            lastEditedEpochSeconds = lastEditedEpochSeconds,
        )
    }

    override suspend fun updatePublicKey(
        id: String,
        publicKey: String,
        keyAlgorithm: String,
        lastEditedEpochSeconds: Long,
    ) {
        dao.updatePublicKey(
            id = id,
            publicKey = publicKey,
            keyAlgorithm = keyAlgorithm,
            lastEditedEpochSeconds = lastEditedEpochSeconds,
        )
    }
}

private fun ProfileEntity.toDomain(): Profile =
    Profile(
        id = id,
        username = username,
        createdEpochSeconds = createdEpochSeconds,
        lastEditedEpochSeconds = lastEditedEpochSeconds,
        publicKey = publicKey,
        keyAlgorithm = keyAlgorithm,
    )

private fun Profile.toEntity(): ProfileEntity =
    ProfileEntity(
        id = id,
        username = username,
        createdEpochSeconds = createdEpochSeconds,
        lastEditedEpochSeconds = lastEditedEpochSeconds,
        publicKey = publicKey,
        keyAlgorithm = keyAlgorithm,
    )
