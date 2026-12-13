package com.example.data

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.model.ALLOWLISTED_ADMIN_EMAILS
import com.example.model.AdminNotice
import com.example.model.AnalyticsEvent
import com.example.model.AuditLog
import com.example.model.PaymentRequest
import com.example.model.PlanDefinition
import com.example.model.PlatformConfig
import com.example.model.PrivateVerification
import com.example.model.SEEDED_ADMINS
import com.example.model.School
import com.example.model.TokenUsageRecord
import com.example.model.UltronPointsPolicy
import com.example.model.UsageDaily
import com.example.model.UsageLog
import com.example.model.UserMedia
import com.example.model.UserProfile
import com.example.model.VerificationRequest
import org.json.JSONArray
import org.json.JSONObject
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.util.UUID

class UltronRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Google Sign-In required.")

    fun isCurrentUserAllowlistedAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        val email = user.email?.lowercase().orEmpty()
        return user.isEmailVerified && email in ALLOWLISTED_ADMIN_EMAILS
    }

    fun observeIsVerifiedAdmin(): Flow<Boolean> {
        val user = auth.currentUser ?: return flowOf(false)
        val email = user.email?.lowercase().orEmpty()
        if (!user.isEmailVerified || email.isBlank()) return flowOf(false)
        if (email in ALLOWLISTED_ADMIN_EMAILS) return flowOf(true)
        return db.collection("admins").document(email)
            .snapshots()
            .map { it.exists() }
            .catch {
                if (it is CancellationException) throw it
                emit(false)
            }
    }

    suspend fun ensureAdminsSeeded() {
        if (!isCurrentUserAllowlistedAdmin()) return
        SEEDED_ADMINS.forEach { (email, name) ->
            runCatching {
                val ref = db.collection("admins").document(email.lowercase())
                if (!ref.get().await().exists()) {
                    ref.set(
                        mapOf(
                            "name" to name,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

    fun observePrivateVerification(userId: String): Flow<PrivateVerification?> =
        db.collection("users").document(userId)
            .collection("private").document("idCard")
            .snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toObject(PrivateVerification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

    fun observePlatformConfig(): Flow<PlatformConfig> =
        db.collection("config").document("platform")
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(PlatformConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: PlatformConfig()
                } else {
                    PlatformConfig()
                }
            }

    fun observeSchools(): Flow<List<School>> =
        db.collection("schools")
            .snapshots()
            .map { it.toObjects(School::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeMyPayments(userId: String): Flow<List<PaymentRequest>> =
        db.collection("paymentRequests")
            .whereEqualTo("uid", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(PaymentRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    fun observeMyMedia(userId: String): Flow<List<UserMedia>> =
        db.collection("users").document(userId).collection("media")
            .snapshots()
            .map { snap ->
                snap.toObjects(UserMedia::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    suspend fun saveUserMedia(mediaType: String, label: String, base64: String): Result<Unit> =
        runSafeWrite(OperationType.CREATE, "users/media") {
            val uid = requireUserId()
            val docId = UUID.randomUUID().toString().replace("-", "").take(20)
            val payload = mapOf(
                "uid" to uid,
                "mediaType" to mediaType,
                "label" to label.take(120),
                "dataBase64" to base64,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).collection("media").document(docId).set(payload).await()
        }

    suspend fun completeOnboarding(
        fullName: String,
        nickname: String,
        role: String,
        schoolName: String,
        schoolCity: String,
        className: String,
        section: String,
        rollNumber: String,
        dateOfBirth: String,
        age: Long,
        guardianConsent: Boolean,
        guardianEmail: String,
        contactEmail: String,
        language: String,
        idCardBase64: String?,
        ocrResult: IdOcrResult?,
        skippedTeacherId: Boolean
    ): Result<Unit> = runSafeWrite(OperationType.CREATE, "users/onboarding") {
        val uid = requireUserId()
        val cleanNickname = nickname.trim().take(50).ifBlank { fullName.trim().take(50) }
        val cleanSchoolSlug = schoolName.trim().lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(64)
            .ifBlank { "school_${uid.take(8)}" }

        // Check or create school (avoid duplicate school portals)
        val schoolRef = db.collection("schools").document(cleanSchoolSlug)
        val schoolSnap = schoolRef.get().await()
        if (!schoolSnap.exists()) {
            val schoolPayload = mapOf(
                "name" to schoolName.trim().take(150),
                "city" to schoolCity.trim().take(80),
                "status" to "PENDING",
                "createdByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            schoolRef.set(schoolPayload).await()

            val newSchoolNoticeId = "school_${cleanSchoolSlug}_${uid.take(6)}"
            db.collection("adminNotices").document(newSchoolNoticeId).set(
                mapOf(
                    "uid" to uid,
                    "noticeType" to "NEW_SCHOOL",
                    "title" to "New school portal requested: ${schoolName.trim()}",
                    "message" to "$fullName ($role) requested a portal for ${schoolName.trim()}.",
                    "schoolId" to cleanSchoolSlug,
                    "resolved" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        val initialVerification = when {
            role == "PARENT" -> "VERIFIED"
            role == "PRINCIPAL" -> "PENDING_REVIEW"
            role == "TEACHER" && skippedTeacherId -> "NOT_SUBMITTED"
            idCardBase64 != null -> "PENDING_REVIEW"
            else -> "NOT_SUBMITTED"
        }

        val today = LocalDate.now().toString()
        val userRef = db.collection("users").document(uid)
        val existingUser = userRef.get().await()
        if (!existingUser.exists()) {
            val userPayload = mapOf(
                "uid" to uid,
                "fullName" to fullName.trim().take(120),
                "nickname" to cleanNickname,
                "role" to role,
                "schoolId" to cleanSchoolSlug,
                "schoolName" to schoolName.trim().take(150),
                "className" to className.trim().take(40),
                "section" to section.trim().take(40),
                "rollNumber" to rollNumber.trim().take(40),
                "language" to language,
                "verificationStatus" to initialVerification,
                "verificationReason" to "",
                "plan" to "FREE",
                "tokensUsed" to 0L,
                "tokensLimit" to 10_000_000L,
                "xp" to 0L,
                "ultronPoints" to 0L,
                "streakDays" to 1L,
                "longestStreak" to 1L,
                "lastActiveDate" to today,
                "badges" to listOf("first_step"),
                "leaderboardOptIn" to false,
                "suspended" to false,
                "onboardingCompleted" to true,
                "themeMode" to "DARK",
                "accentPreset" to "sky_emerald",
                "customAccentHex" to "#38BDF8",
                "wallpaperId" to "none",
                "bgBlur" to 0f,
                "bgDim" to 0.35f,
                "fontScale" to "DEFAULT",
                "cardDensity" to "COMFORTABLE",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            userRef.set(userPayload).await()
            incrementUsageDaily(
                dateKey = today,
                tokensDelta = 0L,
                activeUsersDelta = 1L,
                newUsersDelta = 1L
            )
        } else {
            userRef.update(
                mapOf(
                    "fullName" to fullName.trim().take(120),
                    "nickname" to cleanNickname,
                    "schoolId" to cleanSchoolSlug,
                    "schoolName" to schoolName.trim().take(150),
                    "className" to className.trim().take(40),
                    "section" to section.trim().take(40),
                    "rollNumber" to rollNumber.trim().take(40),
                    "language" to language,
                    "onboardingCompleted" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        // Save private PII + encrypted/isolated ID card doc (readable ONLY by owner & admins)
        val privatePayload = mapOf<String, Any?>(
            "uid" to uid,
            "email" to contactEmail.trim().take(160),
            "dateOfBirth" to dateOfBirth.take(30),
            "age" to age,
            "guardianConsent" to guardianConsent,
            "guardianEmail" to guardianEmail.trim().take(160),
            "idCardBase64" to idCardBase64,
            "ocrName" to (ocrResult?.extractedName ?: ""),
            "ocrSchool" to (ocrResult?.extractedSchool ?: ""),
            "ocrIdNumber" to (ocrResult?.extractedIdNumber ?: rollNumber),
            "aadhaarDetected" to (ocrResult?.isAadhaarDetected ?: false),
            "matchSummary" to (ocrResult?.matchSummary ?: ""),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        userRef.collection("private").document("idCard").set(privatePayload).await()

        // Create VerificationRequest for students, principals, and teachers
        if (role != "PARENT") {
            val reqId = "ver_${uid}"
            val reqPayload = mapOf(
                "uid" to uid,
                "userName" to fullName.trim().take(120),
                "userEmail" to contactEmail.trim().take(160),
                "role" to role,
                "schoolId" to cleanSchoolSlug,
                "schoolName" to schoolName.trim().take(150),
                "idNumber" to (ocrResult?.extractedIdNumber?.ifBlank { rollNumber } ?: rollNumber).take(80),
                "hasIdCard" to (idCardBase64 != null),
                "status" to initialVerification,
                "reason" to if (skippedTeacherId) "Teacher signed in without ID card" else "",
                "ocrSummary" to (ocrResult?.matchSummary ?: if (role == "PRINCIPAL") "Principal request (no ID required)" else ""),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("verificationRequests").document(reqId).set(reqPayload).await()
        }

        // Teacher without ID creates automatic Admin Notice
        if (role == "TEACHER" && skippedTeacherId) {
            val noticeId = "teacher_noid_$uid"
            db.collection("adminNotices").document(noticeId).set(
                mapOf(
                    "uid" to uid,
                    "noticeType" to "TEACHER_NO_ID",
                    "title" to "Teacher without ID: ${fullName.trim()}",
                    "message" to "$fullName ($contactEmail) logged in as Teacher at ${schoolName.trim()} without uploading an ID card.",
                    "schoolId" to cleanSchoolSlug,
                    "resolved" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun updateLearningCard(
        marksObtained: Long?,
        marksMax: Long?,
        hardestSubject: String,
        selfLevel: String
    ): Result<Unit> = runSafeWrite(OperationType.UPDATE, "users/learningCard") {
        val uid = requireUserId()
        val updates = mutableMapOf<String, Any>(
            "hardestSubject" to hardestSubject.trim().take(80),
            "selfLevel" to selfLevel.trim().take(40),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (marksObtained != null && marksMax != null && marksMax > 0) {
            updates["marksObtained"] = marksObtained
            updates["marksMax"] = marksMax
        }
        db.collection("users").document(uid).update(updates).await()
    }

    suspend fun updateLanguage(language: String): Result<Unit> =
        runSafeWrite(OperationType.UPDATE, "users/language") {
            val uid = requireUserId()
            db.collection("users").document(uid).update(
                mapOf(
                    "language" to language,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    suspend fun syncAppearanceToProfile(appearance: CachedAppearance): Result<Unit> =
        runSafeWrite(OperationType.UPDATE, "users/appearance") {
            val uid = requireUserId()
            db.collection("users").document(uid).update(
                mapOf(
                    "themeMode" to appearance.themeMode,
                    "accentPreset" to appearance.accentPreset,
                    "customAccentHex" to appearance.customAccentHex,
                    "wallpaperId" to appearance.wallpaperId,
                    "bgBlur" to appearance.bgBlur,
                    "bgDim" to appearance.bgDim,
                    "fontScale" to appearance.fontScale,
                    "cardDensity" to appearance.cardDensity,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

    suspend fun consumeTokensAtomically(
        tokensDelta: Long,
        feature: String = "CHAT"
    ): Result<Unit> = runSafeWrite(OperationType.UPDATE, "users/tokens") {
        val uid = requireUserId()
        val charge = tokensDelta.coerceAtLeast(1L)
        val validFeature = if (feature in setOf("CHAT", "IMAGE", "VIDEO", "QUIZ", "FLASHCARD", "SYLLABUS", "FOCUS")) {
            feature
        } else {
            "CHAT"
        }
        val today = LocalDate.now().toString()
        val userRef = db.collection("users").document(uid)
        val usageLogRef = db.collection("usageLogs")
            .document("ulog_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}")
        val firstActiveToday = db.runTransaction { tx ->
            val snap = tx.get(userRef)
            val used = snap.getLong("tokensUsed") ?: 0L
            val limit = snap.getLong("tokensLimit") ?: 10_000_000L
            val plan = snap.getString("plan") ?: "FREE"
            val role = snap.getString("role") ?: "STUDENT"
            val schoolId = (snap.getString("schoolId") ?: "pending_school").ifBlank { "pending_school" }
            val lastActiveDate = snap.getString("lastActiveDate") ?: ""
            val next = used + charge
            if (plan != "PRO" && next > limit) {
                throw IllegalStateException("Monthly token limit reached. Upgrade your plan or wait for monthly reset.")
            }
            tx.update(
                userRef,
                mapOf(
                    "tokensUsed" to next,
                    "lastActiveDate" to today,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            tx.set(
                usageLogRef,
                mapOf(
                    "uid" to uid,
                    "role" to role,
                    "schoolId" to schoolId,
                    "feature" to validFeature,
                    "tokensCharged" to charge,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            lastActiveDate != today
        }.await()

        incrementUsageDaily(
            dateKey = today,
            tokensDelta = charge,
            activeUsersDelta = if (firstActiveToday) 1L else 0L,
            newUsersDelta = 0L
        )
    }

    private suspend fun incrementUsageDaily(
        dateKey: String,
        tokensDelta: Long = 0L,
        activeUsersDelta: Long = 0L,
        newUsersDelta: Long = 0L,
        paymentsApprovedDelta: Long = 0L,
        revenueInrDelta: Long = 0L
    ) {
        val payload = mapOf<String, Any>(
            "totalTokens" to FieldValue.increment(tokensDelta.coerceAtLeast(0L)),
            "activeUsers" to FieldValue.increment(activeUsersDelta.coerceAtLeast(0L)),
            "newUsers" to FieldValue.increment(newUsersDelta.coerceAtLeast(0L)),
            "paymentsApproved" to FieldValue.increment(paymentsApprovedDelta.coerceAtLeast(0L)),
            "revenueInr" to FieldValue.increment(revenueInrDelta.coerceAtLeast(0L)),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("usageDaily").document(dateKey).set(payload, SetOptions.merge()).await()
    }

    suspend fun awardXpOnce(
        ledgerId: String,
        sourceType: String,
        sourceId: String,
        xpAmount: Long,
        pointsAmount: Long,
        unlockBadgeId: String? = null
    ): Result<Boolean> {
        val uid = requireUserId()
        return try {
            val userRef = db.collection("users").document(uid)
            val ledgerRef = userRef.collection("xpLedger").document(ledgerId)
            val awarded = db.runTransaction { tx ->
                if (tx.get(ledgerRef).exists()) return@runTransaction false
                val userSnap = tx.get(userRef)
                val currentXp = userSnap.getLong("xp") ?: 0L
                val currentPts = userSnap.getLong("ultronPoints") ?: 0L
                @Suppress("UNCHECKED_CAST")
                val existingBadges = (userSnap.get("badges") as? List<String>) ?: emptyList()
                val nextBadges = if (unlockBadgeId != null && unlockBadgeId !in existingBadges) {
                    existingBadges + unlockBadgeId
                } else existingBadges

                tx.set(
                    ledgerRef,
                    mapOf(
                        "uid" to uid,
                        "sourceType" to sourceType,
                        "sourceId" to sourceId,
                        "xp" to xpAmount,
                        "ultronPoints" to pointsAmount,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    userRef,
                    mapOf(
                        "xp" to (currentXp + xpAmount),
                        "ultronPoints" to (currentPts + pointsAmount),
                        "badges" to nextBadges,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                true
            }.await()
            Result.success(awarded)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid/xpLedger/$ledgerId")
            Result.failure(e)
        }
    }

    suspend fun submitUpiPaymentRequest(
        userName: String,
        userEmail: String,
        plan: String,
        amountInr: Long,
        utr: String,
        screenshotBase64: String?
    ): Result<Unit> = runSafeWrite(OperationType.CREATE, "paymentRequests/$utr") {
        val uid = requireUserId()
        require(Regex("^[0-9]{12}$").matches(utr)) { "UTR must be exactly 12 digits." }
        val docRef = db.collection("paymentRequests").document(utr)
        db.runTransaction { tx ->
            if (tx.get(docRef).exists()) {
                throw IllegalStateException("Duplicate UTR detected: $utr has already been submitted.")
            }
            val payload = mapOf<String, Any?>(
                "uid" to uid,
                "userName" to userName.take(120),
                "userEmail" to (userEmail.ifBlank { auth.currentUser?.email.orEmpty() }).take(160),
                "plan" to plan,
                "amountInr" to amountInr,
                "utr" to utr,
                "screenshotBase64" to screenshotBase64,
                "status" to "PENDING",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            tx.set(docRef, payload)
        }.await()
    }

    suspend fun adminUpdateUserAccount(
        targetUid: String,
        newRole: String,
        newPlan: String,
        newTokensLimit: Long,
        suspended: Boolean
    ): Result<Unit> = runSafeWrite(OperationType.UPDATE, "users/$targetUid") {
        val actorUid = requireUserId()
        val actorEmail = auth.currentUser?.email ?: "admin"
        db.collection("users").document(targetUid).update(
            mapOf(
                "role" to newRole,
                "plan" to newPlan,
                "tokensLimit" to newTokensLimit,
                "suspended" to suspended,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        logAdminAudit(
            actorUid,
            actorEmail,
            "ADMIN_UPDATE_USER",
            targetUid,
            "role=$newRole plan=$newPlan suspended=$suspended"
        )
    }

    // --- Admin Operations (Protected by verified email allowlist in Firestore rules) ---
    fun observeAllUsersForAdmin(): Flow<List<UserProfile>> =
        db.collection("users").snapshots().map {
            it.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }

    fun observeVerificationRequests(): Flow<List<VerificationRequest>> =
        db.collection("verificationRequests").snapshots().map {
            it.toObjects(VerificationRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { r -> r.createdAt?.seconds ?: 0L }
        }

    fun observeAdminNotices(): Flow<List<AdminNotice>> =
        db.collection("adminNotices").snapshots().map {
            it.toObjects(AdminNotice::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { n -> n.createdAt?.seconds ?: 0L }
        }

    fun observeAllPaymentRequests(): Flow<List<PaymentRequest>> =
        db.collection("paymentRequests").snapshots().map {
            it.toObjects(PaymentRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { p -> p.createdAt?.seconds ?: 0L }
        }

    fun observeAuditLogs(): Flow<List<AuditLog>> =
        db.collection("auditLogs")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .snapshots()
            .map { it.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeUsageLogsForAdmin(): Flow<List<UsageLog>> =
        db.collection("usageLogs")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(300)
            .snapshots()
            .map { it.toObjects(UsageLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeUsageDailyForAdmin(): Flow<List<UsageDaily>> =
        db.collection("usageDaily")
            .snapshots()
            .map { snap ->
                snap.toObjects(UsageDaily::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.dateKey }
            }

    fun observeAnalyticsEventsForAdmin(): Flow<List<AnalyticsEvent>> =
        db.collection("analyticsEvents")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(250)
            .snapshots()
            .map { it.toObjects(AnalyticsEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeTokenUsageForAdmin(): Flow<List<TokenUsageRecord>> =
        db.collection("tokenUsage")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(250)
            .snapshots()
            .map { it.toObjects(TokenUsageRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    suspend fun recordAnalyticsEvents(
        events: List<RouterTelemetryAttempt>,
        feature: String,
        tokensCharged: Long
    ): Result<Unit> = runSafeWrite(OperationType.CREATE, "analyticsEvents") {
        val uid = requireUserId()
        events.forEach { attempt ->
            val eventId = "evt_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
            val charged = if (attempt.success) tokensCharged.coerceAtLeast(0L) else 0L
            db.collection("analyticsEvents").document(eventId).set(
                mapOf(
                    "uid" to uid,
                    "provider" to attempt.provider.take(40),
                    "model" to attempt.model.take(80),
                    "category" to attempt.category.id.take(40),
                    "persona" to attempt.persona.id.take(60),
                    "tokensEstimated" to attempt.tokensEstimated.coerceAtLeast(0L),
                    "tokensCharged" to charged,
                    "latencyMs" to attempt.latencyMs.coerceAtLeast(0L),
                    "success" to attempt.success,
                    "errorCode" to attempt.errorCode.toLong().coerceAtLeast(0L),
                    "errorMessage" to attempt.errorMessage.take(400),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (attempt.success) {
                val usageId = "tu_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
                db.collection("tokenUsage").document(usageId).set(
                    mapOf(
                        "uid" to uid,
                        "feature" to feature.take(40),
                        "provider" to attempt.provider.take(40),
                        "model" to attempt.model.take(80),
                        "tokensEstimated" to attempt.tokensEstimated.coerceAtLeast(0L),
                        "tokensCharged" to charged,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }

    suspend fun redeemUltronPointsForPlan(targetPlan: String): Result<Unit> =
        runSafeWrite(OperationType.UPDATE, "users/redeemPlan") {
            val uid = requireUserId()
            val normalizedPlan = targetPlan.uppercase()
            val (cost, tokenLimit) = when (normalizedPlan) {
                "BASIC" -> UltronPointsPolicy.BASIC_REDEEM_UP_COST to 1_000_000_000L
                "PRO" -> UltronPointsPolicy.PRO_REDEEM_UP_COST to 1_000_000_000_000L
                else -> throw IllegalArgumentException("Only BASIC or PRO can be redeemed with Ultron Points.")
            }
            val expiry = com.google.firebase.Timestamp(
                java.util.Date(System.currentTimeMillis() + 30L * 24L * 3600L * 1000L)
            )
            val userRef = db.collection("users").document(uid)
            db.runTransaction { tx ->
                val snap = tx.get(userRef)
                val currentUp = snap.getLong("ultronPoints") ?: 0L
                if (currentUp < cost) {
                    throw IllegalStateException("Need $cost UP to unlock 1 month of $normalizedPlan (you have $currentUp UP).")
                }
                tx.update(
                    userRef,
                    mapOf(
                        "plan" to normalizedPlan,
                        "tokensLimit" to tokenLimit,
                        "tokensUsed" to 0L,
                        "planExpiresAt" to expiry,
                        "ultronPoints" to (currentUp - cost),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
        }

    fun observePlans(): Flow<List<PlanDefinition>> =
        db.collection("plans")
            .snapshots()
            .map { snap ->
                val list = snap.toObjects(PlanDefinition::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                val order = mapOf("FREE" to 0, "BASIC" to 1, "PRO" to 2)
                list.sortedBy { order[it.name] ?: 99 }
            }

    suspend fun adminSavePlan(plan: PlanDefinition): Result<Unit> =
        runSafeWrite(OperationType.WRITE, "plans/${plan.name}") {
            val actorUid = requireUserId()
            val actorEmail = auth.currentUser?.email ?: "admin"
            require(plan.name in setOf("FREE", "BASIC", "PRO")) { "Invalid plan name." }
            db.collection("plans").document(plan.name).set(
                mapOf(
                    "name" to plan.name,
                    "monthlyTokenLimit" to plan.monthlyTokenLimit.coerceAtLeast(1L),
                    "firstMonthInr" to plan.firstMonthInr.coerceAtLeast(0L),
                    "monthlyInr" to plan.monthlyInr.coerceAtLeast(0L),
                    "upRedeemCost" to plan.upRedeemCost.coerceAtLeast(0L),
                    "dailyFocusNormal" to plan.dailyFocusNormal.coerceAtLeast(1L),
                    "dailyFocusExam" to plan.dailyFocusExam.coerceAtLeast(1L),
                    "description" to plan.description.take(400),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAdminAudit(actorUid, actorEmail, "UPDATE_PLAN", plan.name, "limit=${plan.monthlyTokenLimit} up=${plan.upRedeemCost}")
        }

    suspend fun exportUserDataJson(uid: String): Result<String> = try {
        val currentUid = requireUserId()
        if (currentUid != uid && !isCurrentUserAllowlistedAdmin()) {
            throw SecurityException("Access denied.")
        }
        val userRef = db.collection("users").document(uid)
        val rootObj = JSONObject()
        val profileSnap = userRef.get().await()
        rootObj.put("exportedAt", java.time.Instant.now().toString())
        rootObj.put("profile", JSONObject(profileSnap.data ?: emptyMap<String, Any>()))

        val subcollections = listOf(
            "memories", "learningReports", "tasks", "notes", "focusSessions",
            "flashcardDecks", "quizzes", "syllabi", "activity", "xpLedger"
        )
        subcollections.forEach { col ->
            val snap = userRef.collection(col).get().await()
            val arr = JSONArray()
            snap.documents.forEach { d ->
                arr.put(JSONObject(d.data ?: emptyMap<String, Any>()).apply { put("_id", d.id) })
            }
            rootObj.put(col, arr)
        }

        val convSnap = userRef.collection("conversations").get().await()
        val convArr = JSONArray()
        convSnap.documents.forEach { convDoc ->
            val convObj = JSONObject(convDoc.data ?: emptyMap<String, Any>()).apply { put("_id", convDoc.id) }
            val msgsSnap = convDoc.reference.collection("messages").get().await()
            val msgArr = JSONArray()
            msgsSnap.documents.forEach { m ->
                msgArr.put(JSONObject(m.data ?: emptyMap<String, Any>()).apply { put("_id", m.id) })
            }
            convObj.put("messages", msgArr)
            convArr.put(convObj)
        }
        rootObj.put("conversations", convArr)
        Result.success(rootObj.toString(2))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteAllUserData(uid: String): Result<Unit> = runSafeWrite(OperationType.DELETE, "users/$uid") {
        val currentUid = requireUserId()
        if (currentUid != uid && !isCurrentUserAllowlistedAdmin()) {
            throw SecurityException("Only the account owner or admin can delete this account.")
        }
        val userRef = db.collection("users").document(uid)

        // Delete conversations and nested messages first
        val convs = userRef.collection("conversations").get().await()
        convs.documents.forEach { conv ->
            val msgs = conv.reference.collection("messages").get().await()
            msgs.documents.forEach { it.reference.delete().await() }
            conv.reference.delete().await()
        }

        val subcollections = listOf(
            "memories", "learningReports", "tasks", "notes", "focusSessions",
            "flashcardDecks", "quizzes", "syllabi", "activity", "media", "private"
        )
        subcollections.forEach { col ->
            val docs = userRef.collection(col).get().await()
            docs.documents.forEach { it.reference.delete().await() }
        }

        // Remove leaderboard opt-in entry if present
        runCatching { db.collection("leaderboardEntries").document(uid).delete().await() }

        // Delete profile doc before cleaning up xpLedger (rules allow xpLedger delete when /users/{uid} is absent)
        val ledgerDocs = userRef.collection("xpLedger").get().await().documents
        userRef.delete().await()
        ledgerDocs.forEach { runCatching { it.reference.delete().await() } }
    }

    suspend fun getPrivateIdCardForAdmin(targetUid: String): Result<PrivateVerification?> = try {
        val snap = db.collection("users").document(targetUid)
            .collection("private").document("idCard").get().await()
        Result.success(snap.toObject(PrivateVerification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.GET, "users/$targetUid/private/idCard")
        Result.failure(e)
    }

    suspend fun adminReviewVerification(
        requestId: String,
        targetUid: String,
        newStatus: String,
        reason: String
    ): Result<Unit> = runSafeWrite(OperationType.UPDATE, "verificationRequests/$requestId") {
        val actorEmail = auth.currentUser?.email ?: "admin"
        val actorUid = requireUserId()
        db.collection("verificationRequests").document(requestId).update(
            mapOf(
                "status" to newStatus,
                "reason" to reason.take(300),
                "reviewedBy" to actorEmail,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        db.collection("users").document(targetUid).update(
            mapOf(
                "verificationStatus" to newStatus,
                "verificationReason" to reason.take(300),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        logAdminAudit(actorUid, actorEmail, "REVIEW_VERIFICATION", targetUid, "Set $newStatus ($reason)")
    }

    suspend fun adminResolveNotice(noticeId: String): Result<Unit> =
        runSafeWrite(OperationType.UPDATE, "adminNotices/$noticeId") {
            db.collection("adminNotices").document(noticeId).update(
                mapOf("resolved" to true, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
        }

    suspend fun adminReviewSchool(schoolId: String, status: String): Result<Unit> =
        runSafeWrite(OperationType.UPDATE, "schools/$schoolId") {
            val actorUid = requireUserId()
            val actorEmail = auth.currentUser?.email ?: "admin"
            db.collection("schools").document(schoolId).update(
                mapOf("status" to status, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            logAdminAudit(actorUid, actorEmail, "REVIEW_SCHOOL", schoolId, "School status -> $status")
        }

    suspend fun adminReviewPayment(
        payment: PaymentRequest,
        approve: Boolean,
        rejectionReason: String,
        config: PlatformConfig
    ): Result<Unit> = runSafeWrite(OperationType.UPDATE, "paymentRequests/${payment.utr}") {
        val actorUid = requireUserId()
        val actorEmail = auth.currentUser?.email ?: "admin"
        val status = if (approve) "APPROVED" else "REJECTED"
        db.collection("paymentRequests").document(payment.utr).update(
            mapOf(
                "status" to status,
                "rejectionReason" to if (approve) "" else rejectionReason.take(300),
                "reviewedBy" to actorEmail,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        if (approve) {
            val tokenLimit = if (payment.plan == "PRO") 1_000_000_000_000L else config.basicTokens
            val expiry = com.google.firebase.Timestamp(
                java.util.Date(System.currentTimeMillis() + 30L * 24L * 3600L * 1000L)
            )
            db.collection("users").document(payment.uid).update(
                mapOf(
                    "plan" to payment.plan,
                    "tokensLimit" to tokenLimit,
                    "tokensUsed" to 0L,
                    "planExpiresAt" to expiry,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            incrementUsageDaily(
                dateKey = LocalDate.now().toString(),
                paymentsApprovedDelta = 1L,
                revenueInrDelta = payment.amountInr
            )
        }
        logAdminAudit(
            actorUid,
            actorEmail,
            if (approve) "APPROVE_PAYMENT" else "REJECT_PAYMENT",
            payment.utr,
            "${payment.plan} for ${payment.userEmail}: $status ${if (!approve) rejectionReason else ""}"
        )
    }

    suspend fun adminChangeFocusMode(newMode: String, examEndDate: String, current: PlatformConfig): Result<Unit> =
        runSafeWrite(OperationType.UPDATE, "config/platform") {
            val actorUid = requireUserId()
            val actorEmail = auth.currentUser?.email ?: "admin"
            val payload = mapOf(
                "upiId" to current.upiId,
                "focusMode" to newMode,
                "examEndDate" to examEndDate.take(30),
                "freeTokens" to current.freeTokens,
                "basicTokens" to current.basicTokens,
                "basicFirstPrice" to current.basicFirstPrice,
                "basicMonthlyPrice" to current.basicMonthlyPrice,
                "proFirstPrice" to current.proFirstPrice,
                "proMonthlyPrice" to current.proMonthlyPrice,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("config").document("platform").set(payload).await()
            logAdminAudit(
                actorUid,
                actorEmail,
                "CHANGE_MODE",
                "platform",
                "${current.focusMode} -> $newMode (end=$examEndDate)"
            )
        }

    suspend fun adminUpdatePlatformConfig(updated: PlatformConfig): Result<Unit> =
        runSafeWrite(OperationType.UPDATE, "config/platform") {
            val actorUid = requireUserId()
            val actorEmail = auth.currentUser?.email ?: "admin"
            db.collection("config").document("platform").set(
                mapOf(
                    "upiId" to updated.upiId.trim(),
                    "focusMode" to updated.focusMode,
                    "examEndDate" to updated.examEndDate,
                    "freeTokens" to updated.freeTokens,
                    "basicTokens" to updated.basicTokens,
                    "basicFirstPrice" to updated.basicFirstPrice,
                    "basicMonthlyPrice" to updated.basicMonthlyPrice,
                    "proFirstPrice" to updated.proFirstPrice,
                    "proMonthlyPrice" to updated.proMonthlyPrice,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            logAdminAudit(actorUid, actorEmail, "UPDATE_CONFIG", "platform", "UPI=${updated.upiId}")
        }

    private suspend fun logAdminAudit(
        actorUid: String,
        actorEmail: String,
        action: String,
        targetId: String,
        details: String
    ) {
        val logId = "log_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        db.collection("auditLogs").document(logId).set(
            mapOf(
                "actorUid" to actorUid,
                "actorEmail" to actorEmail,
                "action" to action.take(80),
                "targetId" to targetId.take(128),
                "details" to details.take(500),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    private inline fun runSafeWrite(
        op: OperationType,
        path: String,
        block: () -> Unit
    ): Result<Unit> = try {
        block()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, op, path)
        Result.failure(e)
    }
}
