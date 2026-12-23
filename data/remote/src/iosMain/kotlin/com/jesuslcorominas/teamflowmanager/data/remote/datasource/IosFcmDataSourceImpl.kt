package com.jesuslcorominas.teamflowmanager.data.remote.datasource

import com.jesuslcorominas.teamflowmanager.data.core.datasource.FcmDataSource
import com.jesuslcorominas.teamflowmanager.data.remote.firestore.FcmTokenFirestoreModel
import com.jesuslcorominas.teamflowmanager.domain.model.FcmTokenEntry
import dev.gitlive.firebase.firestore.DocumentSnapshot
import dev.gitlive.firebase.firestore.FirebaseFirestore
import platform.Foundation.NSDate
import platform.Foundation.timeIntervalSince1970

/**
 * iOS counterpart of `AndroidFcmDataSourceImpl`: the same `fcmTokens` documents of the
 * signed-in user. Sending and releasing a device go through the notification functions.
 */
internal class IosFcmDataSourceImpl(
    private val firestore: FirebaseFirestore,
) : FcmDataSource {
    override suspend fun saveToken(
        userId: String,
        token: String,
        platform: String,
        topic: String?,
    ) {
        firestore.collection(COLLECTION).document(docId(userId, token)).set(
            FcmTokenFirestoreModel(
                userId = userId,
                token = token,
                platform = platform,
                topic = topic,
                updatedAt = (NSDate().timeIntervalSince1970 * MILLIS_PER_SECOND).toLong(),
            ),
        )
    }

    override suspend fun deleteToken(
        userId: String,
        token: String,
    ) {
        firestore.collection(COLLECTION).document(docId(userId, token)).delete()
    }

    override suspend fun getTokenEntry(
        userId: String,
        token: String,
    ): FcmTokenEntry? {
        val snapshot = firestore.collection(COLLECTION).document(docId(userId, token)).get()
        if (!snapshot.exists) return null
        val model = snapshot.toModelOrNull()
        return FcmTokenEntry(
            docId = snapshot.id,
            userId = model?.userId?.ifEmpty { null } ?: userId,
            topic = model?.topic,
        )
    }

    private fun DocumentSnapshot.toModelOrNull(): FcmTokenFirestoreModel? =
        try {
            data<FcmTokenFirestoreModel>()
        } catch (_: Exception) {
            null
        }

    private fun docId(
        userId: String,
        token: String,
    ) = "${userId}_${token.takeLast(16)}"

    private companion object {
        const val COLLECTION = "fcmTokens"
        const val MILLIS_PER_SECOND = 1000.0
    }
}
