package com.example.data.remote

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.core.PasswordHasher
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val name: String = "",
    val age: Long = 0L,
    val passwordHash: String = "",
    val passwordSalt: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

class UserProfileRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in with Google before accessing your profile.")

    suspend fun fetchOwnProfile(): Result<UserProfile?> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Not signed in with Google."))
        val docPath = "users/$uid"
        return try {
            val snapshot = db.collection("users")
                .document(uid)
                .get()
                .await()
            if (!snapshot.exists()) {
                Result.success(null)
            } else {
                val profile = snapshot.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                Result.success(profile)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    suspend fun createOwnProfile(
        email: String,
        name: String,
        age: Int,
        password: String
    ): Result<UserProfile> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Please sign in with Google first."))
        val docPath = "users/$uid"
        return try {
            val cleanEmail = email.trim().take(120)
            val cleanName = name.trim().take(40)
            require(cleanEmail.length >= 3) { "Valid email is required." }
            require(cleanName.isNotEmpty()) { "Name cannot be empty." }
            require(age in 1..120) { "Age must be between 1 and 120." }
            require(password.length >= 6) { "Password must be at least 6 characters." }

            val hashed = PasswordHasher.hash(password)
            val payload = mapOf(
                "userId" to uid,
                "email" to cleanEmail,
                "name" to cleanName,
                "age" to age.toLong(),
                "passwordHash" to hashed.hashBase64,
                "passwordSalt" to hashed.saltBase64,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).set(payload).await()
            Result.success(
                UserProfile(
                    id = uid,
                    userId = uid,
                    email = cleanEmail,
                    name = cleanName,
                    age = age.toLong(),
                    passwordHash = hashed.hashBase64,
                    passwordSalt = hashed.saltBase64
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateOwnProfile(name: String, age: Int): Result<Unit> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Please sign in with Google first."))
        val docPath = "users/$uid"
        return try {
            val cleanName = name.trim().take(40)
            require(cleanName.isNotEmpty()) { "Name cannot be empty." }
            require(age in 1..120) { "Age must be between 1 and 120." }

            db.collection("users").document(uid).update(
                mapOf(
                    "name" to cleanName,
                    "age" to age.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }
}
