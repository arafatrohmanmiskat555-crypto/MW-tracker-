package com.mw.liveactivitytracker.data.firebase

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.mw.liveactivitytracker.data.model.UserProfile
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class AuthRepository(
    private val auth: FirebaseAuth? = FirebaseAvailability.authOrNull(),
    private val database: FirebaseDatabase? = FirebaseAvailability.databaseOrNull()
) {

    val isFirebaseReady: Boolean
        get() = auth != null && database != null

    val currentUser: FirebaseUser?
        get() = auth?.currentUser

    val authStateFlow: Flow<FirebaseUser?> = callbackFlow {
        val firebaseAuth = auth
        if (firebaseAuth == null) {
            trySend(null)
            awaitClose { }
            return@callbackFlow
        }
        val listener = FirebaseAuth.AuthStateListener { stateAuth ->
            trySend(stateAuth.currentUser)
        }
        firebaseAuth.addAuthStateListener(listener)
        awaitClose { firebaseAuth.removeAuthStateListener(listener) }
    }

    suspend fun signUp(displayName: String, email: String, password: String): Result<FirebaseUser> {
        return runCatching {
            val firebaseAuth = auth ?: error("Firebase is not configured yet. Use Quick Code Connect or add google-services.json.")
            val firebaseDb = database ?: error("Firebase Database is not configured yet.")
            val result = firebaseAuth.createUserWithEmailAndPassword(email.trim(), password).await()
            val user = result.user ?: error("Account creation returned null user")
            val profileUpdate = UserProfileChangeRequest.Builder()
                .setDisplayName(displayName.trim())
                .build()
            user.updateProfile(profileUpdate).await()
            user.sendEmailVerification().await()

            val userRecord = mapOf(
                "uid" to user.uid,
                "displayName" to displayName.trim(),
                "email" to (user.email ?: email.trim()),
                "sharingPausedGlobal" to false,
                "createdAtMs" to ServerValue.TIMESTAMP
            )
            firebaseDb.reference.child("users").child(user.uid).setValue(userRecord).await()
            user
        }
    }

    suspend fun signIn(email: String, password: String): Result<FirebaseUser> {
        return runCatching {
            val firebaseAuth = auth ?: error("Firebase is not configured yet. Use Quick Code Connect or add google-services.json.")
            val result = firebaseAuth.signInWithEmailAndPassword(email.trim(), password).await()
            result.user ?: error("Authentication failed")
        }
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> {
        return runCatching {
            val firebaseAuth = auth ?: error("Firebase is not configured yet.")
            firebaseAuth.sendPasswordResetEmail(email.trim()).await()
        }
    }

    suspend fun resendEmailVerification(): Result<Unit> {
        return runCatching {
            val user = auth?.currentUser ?: error("No authenticated user")
            user.sendEmailVerification().await()
        }
    }

    suspend fun refreshUserVerificationStatus(): Result<Boolean> {
        return runCatching {
            val user = auth?.currentUser ?: error("No authenticated user")
            user.reload().await()
            user.isEmailVerified
        }
    }

    suspend fun updateDisplayName(newName: String): Result<Unit> {
        return runCatching {
            val user = auth?.currentUser ?: error("No authenticated user")
            val firebaseDb = database ?: error("Firebase Database not configured")
            val profileUpdate = UserProfileChangeRequest.Builder()
                .setDisplayName(newName.trim())
                .build()
            user.updateProfile(profileUpdate).await()
            firebaseDb.reference.child("users").child(user.uid).child("displayName")
                .setValue(newName.trim()).await()
        }
    }

    suspend fun loadUserProfile(): Result<UserProfile> {
        return runCatching {
            val user = auth?.currentUser ?: error("Not signed in")
            val firebaseDb = database ?: error("Firebase Database not configured")
            val snapshot = firebaseDb.reference.child("users").child(user.uid).get().await()
            UserProfile(
                uid = user.uid,
                displayName = snapshot.child("displayName").getValue(String::class.java)
                    ?: user.displayName.orEmpty(),
                email = user.email.orEmpty(),
                emailVerified = user.isEmailVerified,
                sharingPausedGlobal = snapshot.child("sharingPausedGlobal").getValue(Boolean::class.java) ?: false,
                createdAtMs = snapshot.child("createdAtMs").getValue(Long::class.java) ?: 0L
            )
        }
    }

    suspend fun setGlobalSharingPaused(paused: Boolean): Result<Unit> {
        return runCatching {
            val user = auth?.currentUser ?: return@runCatching
            val firebaseDb = database ?: return@runCatching
            firebaseDb.reference.child("users").child(user.uid).child("sharingPausedGlobal")
                .setValue(paused).await()
        }
    }

    fun signOut() {
        auth?.signOut()
    }
}
