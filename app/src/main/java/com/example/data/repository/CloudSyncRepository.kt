package com.example.data.repository

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.example.BuildConfig
import com.example.R
import com.example.data.database.entities.FavoriteWordEntity
import com.example.data.database.entities.VocabularyProgressEntity
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?,
    auth: FirebaseAuth = Firebase.auth
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = auth.currentUser
    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("isSignedIn", currentUser != null)
        put("userId", currentUser?.uid)
        put("emailVerified", currentUser?.isEmailVerified)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    if (BuildConfig.DEBUG) {
        Log.e("FirestoreError", "Firestore Error: $jsonString")
    }
    return jsonString
}

@Keep
@IgnoreExtraProperties
data class SyncedFavorite(
    @DocumentId val id: String = "",
    val userId: String = "",
    val entryId: String = "",
    val headword: String = "",
    val primaryTranslation: String = "",
    val language: String = "en",
    val folderTag: String = "General",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SyncedVocabProgress(
    @DocumentId val id: String = "",
    val userId: String = "",
    val entryId: String = "",
    val masteryLevel: Long = 0L,
    val correctCount: Long = 0L,
    val incorrectCount: Long = 0L,
    val needsReview: Boolean = false,
    val lastReviewedAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

class CloudSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Cloud Firestore.")
    }

    fun observeRemoteFavorites(userId: String): Flow<List<SyncedFavorite>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User mismatch" }
        val path = "users/$uid/favorites"
        emitAll(
            db.collection("users").document(uid).collection("favorites")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SyncedFavorite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun syncLocalDataBidirectionally(localRepo: DictionaryRepository): Result<Int> {
        var currentPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            var syncedCount = 0

            // 1. Push & pull favorites
            val favCol = db.collection("users").document(uid).collection("favorites")
            currentPath = favCol.path
            val localFavorites = localRepo.getFavoritesOnce()
            val remoteFavSnapshot = favCol.get().await()
            val remoteFavs = remoteFavSnapshot.toObjects(
                SyncedFavorite::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            val remoteFavMap = remoteFavs.associateBy { it.entryId }

            for (local in localFavorites) {
                val docId = sanitizeDocId(local.entryId)
                val safeHeadword = local.headword.trim().ifBlank { docId }.take(120)
                val safePrimary = local.primaryTranslation.trim().ifBlank { safeHeadword }.take(240)
                val safeLang = if (local.language in listOf("en", "tl")) local.language else "en"
                val safeFolder = local.folderTag.trim().ifBlank { "General" }.take(40)
                currentPath = "${favCol.path}/$docId"
                val existingRemote = remoteFavMap[docId]
                if (existingRemote == null) {
                    favCol.document(docId).set(
                        mapOf(
                            "userId" to uid,
                            "entryId" to docId,
                            "headword" to safeHeadword,
                            "primaryTranslation" to safePrimary,
                            "language" to safeLang,
                            "folderTag" to safeFolder,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    syncedCount++
                } else if (existingRemote.folderTag != safeFolder) {
                    favCol.document(docId).update(
                        mapOf(
                            "headword" to safeHeadword,
                            "primaryTranslation" to safePrimary,
                            "language" to safeLang,
                            "folderTag" to safeFolder,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    syncedCount++
                }
            }

            for (remote in remoteFavs) {
                localRepo.upsertFavoriteFromSync(
                    FavoriteWordEntity(
                        entryId = remote.entryId,
                        headword = remote.headword,
                        primaryTranslation = remote.primaryTranslation,
                        language = remote.language,
                        folderTag = remote.folderTag,
                        addedAt = remote.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                    )
                )
            }

            // 2. Push & pull vocabulary progress
            val progCol = db.collection("users").document(uid).collection("vocabProgress")
            currentPath = progCol.path
            val localProgress = localRepo.getAllVocabularyProgressOnce()
            val remoteProgSnapshot = progCol.get().await()
            val remoteProgs = remoteProgSnapshot.toObjects(
                SyncedVocabProgress::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            val remoteProgMap = remoteProgs.associateBy { it.entryId }

            for (local in localProgress) {
                val docId = sanitizeDocId(local.entryId)
                currentPath = "${progCol.path}/$docId"
                val existingRemote = remoteProgMap[docId]
                if (existingRemote == null) {
                    progCol.document(docId).set(
                        mapOf(
                            "userId" to uid,
                            "entryId" to docId,
                            "masteryLevel" to local.masteryLevel.coerceIn(0, 5),
                            "correctCount" to local.correctCount.coerceAtLeast(0),
                            "incorrectCount" to local.incorrectCount.coerceAtLeast(0),
                            "needsReview" to local.needsReview,
                            "lastReviewedAtMs" to local.lastReviewedAt.coerceAtLeast(0L),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    syncedCount++
                } else if (local.lastReviewedAt > existingRemote.lastReviewedAtMs) {
                    progCol.document(docId).update(
                        mapOf(
                            "masteryLevel" to local.masteryLevel.coerceIn(0, 5),
                            "correctCount" to local.correctCount.coerceAtLeast(0),
                            "incorrectCount" to local.incorrectCount.coerceAtLeast(0),
                            "needsReview" to local.needsReview,
                            "lastReviewedAtMs" to local.lastReviewedAt.coerceAtLeast(0L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    syncedCount++
                }
            }

            for (remote in remoteProgs) {
                localRepo.upsertVocabularyProgressFromSync(
                    VocabularyProgressEntity(
                        entryId = remote.entryId,
                        masteryLevel = remote.masteryLevel.toInt().coerceIn(0, 5),
                        correctCount = remote.correctCount.toInt().coerceAtLeast(0),
                        incorrectCount = remote.incorrectCount.toInt().coerceAtLeast(0),
                        needsReview = remote.needsReview,
                        lastReviewedAt = remote.lastReviewedAtMs
                    )
                )
            }

            Result.success(syncedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    private fun sanitizeDocId(raw: String): String {
        return raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128).ifBlank { "entry" }
    }
}
