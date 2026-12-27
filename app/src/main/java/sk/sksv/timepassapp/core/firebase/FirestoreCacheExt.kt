package sk.sksv.timepassapp.core.firebase

import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/**
 * Fetches fresh data from Firestore server first and gracefully falls back to Firestore's
 * local persistent cache if the device is offline or the server is unreachable.
 */
suspend fun Query.getServerOrCache(): QuerySnapshot =
    try {
        get(Source.SERVER).await()
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (serverError: Throwable) {
        try {
            get(Source.CACHE).await()
        } catch (_: Throwable) {
            throw serverError
        }
    }

/**
 * Fetches a single document from Firestore server first, falling back to local cache when
 * offline (or `null` if offline and the document has never been cached).
 */
suspend fun DocumentReference.getServerOrCacheOrNull(): DocumentSnapshot? =
    try {
        get(Source.SERVER).await()
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Throwable) {
        try {
            get(Source.CACHE).await()
        } catch (_: Throwable) {
            null
        }
    }
