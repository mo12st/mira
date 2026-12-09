/*
 * MIRA: a derived copy of CloudStream, licensed under the GNU General Public License v3.
 * MIRA is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License version 3, or (at your option) any later version.
 */
package com.lagradost.cloudstream3.utils

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.lagradost.cloudstream3.utils.DataStore.getSharedPrefs
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Library sync through his own Google account.
 *
 * The app is built without a Firebase project until google-services.json is added, so every entry
 * point checks [isConfigured] first and the screen says it is not connected yet instead of
 * crashing. Only the library and watch state are synced; accounts, PINs, settings and anything
 * that looks like a credential never leave the device.
 *
 * Conflicts are settled per entry: the copy that changed since the last sync wins, and when both
 * sides changed the newer timestamp wins.
 */
object MiraSync {
    private const val SYNC_PREFS = "mira_sync"
    private const val SNAPSHOT_PREFIX = "snap:"
    private const val LAST_SYNC = "last_sync_at"
    private const val USERS = "users"
    private const val LIBRARY = "library"

    /** The folders that make up the library and the watch state, and nothing else. */
    private val syncedFolders = listOf(RESULT_WATCH_STATE_DATA, RESULT_WATCH_STATE, VIDEO_WATCH_STATE)

    data class SyncOutcome(val pushed: Int, val pulled: Int)

    private fun syncPrefs(context: Context): SharedPreferences =
        context.getSharedPreferences(SYNC_PREFS, Context.MODE_PRIVATE)

    /** True only when google-services.json was part of the build. */
    fun isConfigured(context: Context): Boolean =
        context.resources.getIdentifier("google_app_id", "string", context.packageName) != 0 &&
            webClientId(context) != null

    fun webClientId(context: Context): String? {
        val id = context.resources.getIdentifier(
            "default_web_client_id", "string", context.packageName
        )
        return if (id == 0) null else context.getString(id)
    }

    fun lastSyncAt(context: Context): Long = syncPrefs(context).getLong(LAST_SYNC, 0L)

    fun signedInAs(): String? {
        val appContext = com.lagradost.cloudstream3.CloudStreamApp.context ?: return null
        return try {
            if (FirebaseApp.getApps(appContext).isEmpty()) {
                null
            } else {
                FirebaseAuth.getInstance().currentUser?.let { it.email ?: it.uid }
            }
        } catch (_: Throwable) {
            null
        }
    }

    /** The signed-in Google account as the profile screen shows it: name, address, photo. */
    data class MiraAccount(val email: String, val name: String?, val photo: String?)

    fun currentAccount(): MiraAccount? {
        val appContext = com.lagradost.cloudstream3.CloudStreamApp.context ?: return null
        return try {
            if (FirebaseApp.getApps(appContext).isEmpty()) return null
            val user = FirebaseAuth.getInstance().currentUser ?: return null
            MiraAccount(
                email = user.email ?: user.uid,
                name = user.displayName?.takeIf { it.isNotBlank() },
                photo = user.photoUrl?.toString()?.takeIf { it.isNotBlank() },
            )
        } catch (_: Throwable) {
            null
        }
    }

    fun signOut() {
        try {
            FirebaseAuth.getInstance().signOut()
        } catch (_: Throwable) {
            // not configured, nothing to sign out of
        }
    }

    /** The Google account picker, for the caller to launch and hand the result back. */
    fun signInIntent(context: Context): Intent? {
        val clientId = webClientId(context) ?: return null
        val options = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(clientId)
            .requestEmail()
            .build()
        return GoogleSignIn.getClient(context, options).signInIntent
    }

    /** Exchanges the Google id token for a Firebase session and returns the account name. */
    suspend fun completeSignIn(context: Context, intent: Intent?): String? {
        if (intent == null) return null
        val account = GoogleSignIn.getSignedInAccountFromIntent(intent).awaitTask() ?: return null
        val token = account.idToken ?: return null
        val auth = FirebaseAuth.getInstance()
        val result = auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).awaitTask()
        return result?.user?.email ?: result?.user?.uid
    }

    suspend fun sync(context: Context): SyncOutcome {
        val auth = FirebaseAuth.getInstance()
        val user = auth.currentUser ?: return SyncOutcome(0, 0)
        val collection = FirebaseFirestore.getInstance()
            .collection(USERS).document(user.uid).collection(LIBRARY)

        val remote = HashMap<String, Pair<String?, Long>>()
        collection.get().awaitTask()?.documents?.forEach { doc ->
            val key = doc.getString("key") ?: return@forEach
            remote[key] = (doc.getString("value") to (doc.getLong("updatedAt") ?: 0L))
        }

        val local = localEntries(context)
        val base = snapshot(context)
        val lastSync = lastSyncAt(context)
        val now = System.currentTimeMillis()
        val editor = context.getSharedPrefs().edit()
        val newSnapshot = HashMap<String, String?>()
        var pushed = 0
        var pulled = 0

        (local.keys + remote.keys + base.keys).forEach { key ->
            val localValue = local[key]
            val remoteEntry = remote[key]
            val remoteValue = remoteEntry?.first
            val baseValue = base[key]
            val localChanged = localValue != baseValue
            val remoteChanged = remoteValue != baseValue

            when {
                localChanged && !remoteChanged -> {
                    push(collection, key, localValue, now)
                    newSnapshot[key] = localValue
                    pushed++
                }

                !localChanged && remoteChanged -> {
                    applyRemote(editor, key, remoteValue)
                    newSnapshot[key] = remoteValue
                    pulled++
                }

                localChanged && remoteChanged -> {
                    val remoteIsNewer = (remoteEntry?.second ?: 0L) > lastSync
                    if (remoteIsNewer) {
                        applyRemote(editor, key, remoteValue)
                        newSnapshot[key] = remoteValue
                        pulled++
                    } else {
                        push(collection, key, localValue, now)
                        newSnapshot[key] = localValue
                        pushed++
                    }
                }

                else -> newSnapshot[key] = localValue ?: remoteValue
            }
        }

        editor.apply()

        val snapshotEditor = syncPrefs(context).edit()
        snapshot(context).keys.forEach { snapshotEditor.remove(SNAPSHOT_PREFIX + it) }
        newSnapshot.forEach { (key, value) ->
            if (value == null) snapshotEditor.remove(SNAPSHOT_PREFIX + key)
            else snapshotEditor.putString(SNAPSHOT_PREFIX + key, value)
        }
        snapshotEditor.putLong(LAST_SYNC, now)
        snapshotEditor.apply()

        return SyncOutcome(pushed, pulled)
    }

    private suspend fun push(
        collection: com.google.firebase.firestore.CollectionReference,
        key: String,
        value: String?,
        now: Long,
    ) {
        val doc = collection.document(docId(key))
        if (value == null) {
            doc.delete().awaitTask()
        } else {
            doc.set(mapOf("key" to key, "value" to value, "updatedAt" to now)).awaitTask()
        }
    }

    private fun docId(key: String): String = key.replace("/", "~")

    private fun applyRemote(editor: SharedPreferences.Editor, key: String, encoded: String?) {
        if (encoded == null) {
            editor.remove(key)
            return
        }
        when {
            encoded.startsWith("b:") -> editor.putBoolean(key, encoded.substring(2).toBoolean())
            encoded.startsWith("i:") -> encoded.substring(2).toIntOrNull()?.let { editor.putInt(key, it) }
            encoded.startsWith("l:") -> encoded.substring(2).toLongOrNull()?.let { editor.putLong(key, it) }
            encoded.startsWith("f:") -> encoded.substring(2).toFloatOrNull()?.let { editor.putFloat(key, it) }
            encoded.startsWith("t:") -> editor.putStringSet(
                key,
                if (encoded.length > 2) encoded.substring(2).split("\u0001").toSet() else emptySet(),
            )
            encoded.startsWith("s:") -> editor.putString(key, encoded.substring(2))
        }
    }

    private fun localEntries(context: Context): Map<String, String> =
        context.getSharedPrefs().all.mapNotNull { (key, value) ->
            if (syncedFolders.none { key.contains(it) }) return@mapNotNull null
            encode(value)?.let { key to it }
        }.toMap()

    private fun snapshot(context: Context): Map<String, String> =
        syncPrefs(context).all.mapNotNull { (key, value) ->
            if (!key.startsWith(SNAPSHOT_PREFIX)) return@mapNotNull null
            val stored = value as? String ?: return@mapNotNull null
            key.removePrefix(SNAPSHOT_PREFIX) to stored
        }.toMap()

    private fun encode(value: Any?): String? = when (value) {
        is Boolean -> "b:$value"
        is Int -> "i:$value"
        is Long -> "l:$value"
        is Float -> "f:$value"
        is String -> "s:$value"
        is Set<*> -> "t:" + value.joinToString("\u0001")
        else -> null
    }

    private suspend fun <T> Task<T>.awaitTask(): T? = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { result -> cont.resume(result) }
        addOnFailureListener { error -> cont.resumeWithException(error) }
    }
}
