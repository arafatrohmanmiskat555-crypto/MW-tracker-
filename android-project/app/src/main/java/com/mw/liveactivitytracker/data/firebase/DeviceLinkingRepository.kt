package com.mw.liveactivitytracker.data.firebase

import android.os.Build
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener
import com.mw.liveactivitytracker.data.local.PreferencesManager
import com.mw.liveactivitytracker.data.model.LinkedDevice
import com.mw.liveactivitytracker.data.model.PairingCodeRecord
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

/**
 * Manages device registration, cross-account mutual-consent pairing codes,
 * peer device discovery, renaming, unlinking, and instant sharing revocation.
 */
class DeviceLinkingRepository(
    private val prefs: PreferencesManager,
    private val auth: FirebaseAuth? = FirebaseAvailability.authOrNull(),
    private val database: FirebaseDatabase? = FirebaseAvailability.databaseOrNull()
) {
    private val random = SecureRandom()
    private val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    suspend fun registerCurrentDevice(consentGranted: Boolean): Result<LinkedDevice> {
        return runCatching {
            val user = auth?.currentUser ?: error("Authentication required")
            val db = database ?: error("Firebase not configured")
            val deviceId = prefs.getOrCreateDeviceId()
            val deviceName = prefs.getDeviceName()

            val payload = mapOf(
                "deviceId" to deviceId,
                "ownerUid" to user.uid,
                "deviceName" to deviceName,
                "model" to "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
                "androidVersion" to "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                "consentGranted" to consentGranted,
                "revokedAtMs" to if (consentGranted) null else System.currentTimeMillis(),
                "online" to true
            )

            val ref = db.reference.child("devices").child(user.uid).child(deviceId)
            ref.updateChildren(payload).await()
            ref.child("online").onDisconnect().setValue(false)
            prefs.setConsentGranted(consentGranted)

            LinkedDevice(
                deviceId = deviceId,
                ownerUid = user.uid,
                deviceName = deviceName,
                model = payload["model"] as String,
                androidVersion = payload["androidVersion"] as String,
                consentGranted = consentGranted,
                online = true
            )
        }
    }

    fun observeAllLinkedDevices(): Flow<List<LinkedDevice>> {
        return combine(observeOwnedDevices(), observePeerDevices()) { owned, peers ->
            (owned + peers.map { it.copy(isPeerDevice = true) })
                .distinctBy { "${it.ownerUid}_${it.deviceId}" }
                .sortedByDescending { it.lastSyncAtMs }
        }
    }

    fun observeOwnedDevices(): Flow<List<LinkedDevice>> = callbackFlow {
        val uid = auth?.currentUser?.uid
        val db = database
        if (uid == null || db == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val ref = db.reference.child("devices").child(uid)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = snapshot.children.mapNotNull { child ->
                    child.getValue(LinkedDevice::class.java)
                }
                trySend(list)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(emptyList())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    private fun observePeerDevices(): Flow<List<LinkedDevice>> = callbackFlow {
        val uid = auth?.currentUser?.uid
        val db = database
        if (uid == null || db == null) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val peerRef = db.reference.child("linkedPeers").child(uid)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = mutableListOf<LinkedDevice>()
                for (child in snapshot.children) {
                    val peerOwnerUid = child.child("ownerUid").getValue(String::class.java) ?: continue
                    val peerDeviceId = child.child("deviceId").getValue(String::class.java) ?: continue
                    val peerName = child.child("deviceName").getValue(String::class.java) ?: "Connected Phone"
                    list.add(
                        LinkedDevice(
                            deviceId = peerDeviceId,
                            ownerUid = peerOwnerUid,
                            deviceName = peerName,
                            consentGranted = true,
                            online = true,
                            isPeerDevice = true
                        )
                    )
                }
                trySend(list)
            }

            override fun onCancelled(error: DatabaseError) {
                trySend(emptyList())
            }
        }
        peerRef.addValueEventListener(listener)
        awaitClose { peerRef.removeEventListener(listener) }
    }

    suspend fun generatePairingCode(): Result<PairingCodeRecord> {
        return runCatching {
            val user = auth?.currentUser ?: error("Sign in with Firebase or use Web Code Connect below")
            val db = database ?: error("Firebase not configured")
            val deviceId = prefs.getOrCreateDeviceId()
            val deviceName = prefs.getDeviceName()
            val code = buildString {
                repeat(6) {
                    append(alphabet[random.nextInt(alphabet.length)])
                }
            }
            val now = System.currentTimeMillis()
            val expiresAt = now + 5 * 60 * 1000L

            val record = PairingCodeRecord(
                code = code,
                initiatorUid = user.uid,
                initiatorEmail = user.email.orEmpty(),
                initiatorDeviceId = deviceId,
                initiatorDeviceName = deviceName,
                createdAtMs = now,
                expiresAtMs = expiresAt,
                status = "PENDING"
            )

            db.reference.child("pairingCodes").child(code).setValue(record).await()
            record
        }
    }

    suspend fun lookupPairingCode(codeInput: String): Result<PairingCodeRecord> {
        return runCatching {
            val db = database ?: error("Firebase not configured")
            val code = codeInput.trim().uppercase()
            require(code.length == 6) { "Enter a valid 6-character pairing code" }
            val snapshot = db.reference.child("pairingCodes").child(code).get().await()
            val record = snapshot.getValue(PairingCodeRecord::class.java)
                ?: error("Pairing code not found")
            if (System.currentTimeMillis() > record.expiresAtMs) {
                error("This pairing code has expired")
            }
            if (record.status != "PENDING") {
                error("This pairing code has already been used")
            }
            record
        }
    }

    suspend fun acceptPairingWithMutualConsent(codeInput: String): Result<PairingCodeRecord> {
        return runCatching {
            val user = auth?.currentUser ?: error("Authentication required")
            val db = database ?: error("Firebase not configured")
            val record = lookupPairingCode(codeInput).getOrThrow()
            val deviceId = prefs.getOrCreateDeviceId()
            val deviceName = prefs.getDeviceName()

            registerCurrentDevice(consentGranted = true).getOrThrow()

            val updates = hashMapOf<String, Any?>(
                "/pairingCodes/${record.code}/status" to "ACCEPTED",
                "/pairingCodes/${record.code}/acceptedByUid" to user.uid,
                "/pairingCodes/${record.code}/acceptedByDeviceId" to deviceId,
                "/pairingCodes/${record.code}/acceptedByDeviceName" to deviceName,
                "/sharedAccess/${user.uid}/${record.initiatorUid}" to mapOf(
                    "granted" to true,
                    "grantedAtMs" to ServerValue.TIMESTAMP,
                    "deviceId" to deviceId
                ),
                "/linkedPeers/${record.initiatorUid}/$deviceId" to mapOf(
                    "ownerUid" to user.uid,
                    "deviceId" to deviceId,
                    "deviceName" to deviceName
                ),
                "/linkedPeers/${user.uid}/${record.initiatorDeviceId}" to mapOf(
                    "ownerUid" to record.initiatorUid,
                    "deviceId" to record.initiatorDeviceId,
                    "deviceName" to record.initiatorDeviceName
                )
            )
            db.reference.updateChildren(updates).await()
            record.copy(status = "ACCEPTED", acceptedByUid = user.uid, acceptedByDeviceId = deviceId)
        }
    }

    suspend fun renameDevice(deviceId: String, newName: String): Result<Unit> {
        return runCatching {
            val uid = auth?.currentUser?.uid ?: error("Authentication required")
            val db = database ?: error("Firebase not configured")
            val clean = newName.trim()
            require(clean.isNotEmpty()) { "Device name cannot be empty" }
            db.reference.child("devices").child(uid).child(deviceId)
                .child("deviceName").setValue(clean).await()
            if (deviceId == prefs.getOrCreateDeviceId()) {
                prefs.setDeviceName(clean)
            }
        }
    }

    suspend fun revokeDeviceSharing(deviceId: String): Result<Unit> {
        return runCatching {
            val uid = auth?.currentUser?.uid ?: error("Authentication required")
            val db = database ?: error("Firebase not configured")
            val updates = mapOf(
                "consentGranted" to false,
                "revokedAtMs" to ServerValue.TIMESTAMP,
                "online" to false
            )
            db.reference.child("devices").child(uid).child(deviceId)
                .updateChildren(updates).await()
            if (deviceId == prefs.getOrCreateDeviceId()) {
                prefs.setConsentGranted(false)
            }
        }
    }

    suspend fun restoreDeviceSharing(deviceId: String): Result<Unit> {
        return runCatching {
            val uid = auth?.currentUser?.uid ?: error("Authentication required")
            val db = database ?: error("Firebase not configured")
            val updates = mapOf(
                "consentGranted" to true,
                "revokedAtMs" to null,
                "online" to true
            )
            db.reference.child("devices").child(uid).child(deviceId)
                .updateChildren(updates).await()
            if (deviceId == prefs.getOrCreateDeviceId()) {
                prefs.setConsentGranted(true)
            }
        }
    }

    suspend fun unlinkDevice(deviceId: String): Result<Unit> {
        return runCatching {
            val uid = auth?.currentUser?.uid ?: error("Authentication required")
            val db = database ?: error("Firebase not configured")
            db.reference.child("devices").child(uid).child(deviceId).removeValue().await()
            db.reference.child("linkedPeers").child(uid).child(deviceId).removeValue().await()
            db.reference.child("usageReports").child(uid).child(deviceId).removeValue().await()
        }
    }

    suspend fun updateFcmToken(token: String) {
        val uid = auth?.currentUser?.uid ?: return
        val db = database ?: return
        val deviceId = prefs.getOrCreateDeviceId()
        db.reference.child("devices").child(uid).child(deviceId).updateChildren(
            mapOf(
                "fcmToken" to token,
                "fcmTokenUpdatedAtMs" to ServerValue.TIMESTAMP
            )
        ).await()
    }
}
