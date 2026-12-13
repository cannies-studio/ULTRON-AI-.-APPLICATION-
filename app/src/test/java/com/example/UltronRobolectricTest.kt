package com.example

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.core.SafetyCheckResult
import com.example.core.UltronI18n
import com.example.core.UltronRateLimiter
import com.example.core.UltronSafetyGuard
import com.example.core.UltronSecurityManager
import com.example.core.WebSearchClient
import com.example.core.WebSearchOutcome
import com.example.core.WebSearchTransport
import com.example.core.YouTubeApiClient
import com.example.data.AiProvider
import com.example.data.ExternalAiProviderClient
import com.example.data.IdOcrResult
import com.example.data.ProviderHealthStatus
import com.example.data.ProviderHttpException
import com.example.data.UltronAiRepository
import com.example.data.UltronMemoryExtractor
import com.example.data.UltronSmartRouter
import com.example.model.ALLOWLISTED_ADMIN_EMAILS
import com.example.model.ActivityProgress
import com.example.model.AdminNotice
import com.example.model.AnalyticsEvent
import com.example.model.ChatMessage
import com.example.model.DEFAULT_LIFETIME_PRO_EMAILS
import com.example.model.FocusMode
import com.example.model.PaymentRequest
import com.example.model.PlanTier
import com.example.model.PlatformConfig
import com.example.model.QuizRecord
import com.example.model.RequestCategory
import com.example.model.SEEDED_ADMINS
import com.example.model.School
import com.example.model.SearchSource
import com.example.model.StudyTask
import com.example.model.TokenUsageRecord
import com.example.model.ULTRON_BADGES
import com.example.model.UltronPersona
import com.example.model.UltronPointsPolicy
import com.example.model.UsageDaily
import com.example.model.UsageLog
import com.example.model.UserMemory
import com.example.model.UserProfile
import com.example.model.VerificationRequest
import com.example.model.adaptiveGuidanceForMarks
import com.example.ui.ai.AiDrawerTool
import com.example.ui.ai.UltronRichFormatter
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.OnboardingWizardScreen
import com.example.ui.components.MainTab
import com.example.ui.components.formatTokenCount
import com.example.ui.home.AdminAnalyticsCards
import com.example.ui.home.computeAdminAnalytics
import com.example.ui.theme.UltronTheme
import kotlinx.coroutines.runBlocking
import com.google.firebase.FirebaseApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UltronRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun initFirebase() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(ctx).isEmpty()) {
            FirebaseApp.initializeApp(ctx)
        }
    }

    @Test
    fun `adaptive guidance covers all five marks bands and default`() {
        assertTrue(adaptiveGuidanceForMarks(null, null).contains("Balanced explanations"))
        assertTrue(adaptiveGuidanceForMarks(30, 100).contains("Foundational small steps"))
        assertTrue(adaptiveGuidanceForMarks(45, 100).contains("Worked examples"))
        assertTrue(adaptiveGuidanceForMarks(65, 100).contains("Balanced concepts"))
        assertTrue(adaptiveGuidanceForMarks(80, 100).contains("Deeper challenges"))
        assertTrue(adaptiveGuidanceForMarks(96, 100).contains("Exam-level mastery"))
    }

    @Test
    fun `token formatting, branding, and tokens-left only label rules hold`() {
        assertEquals("10.00M", formatTokenCount(10_000_000L, "Unlimited"))
        assertEquals("1.00B", formatTokenCount(1_000_000_000L, "Unlimited"))
        assertEquals("Unlimited", formatTokenCount(Long.MAX_VALUE, "Unlimited"))

        val en = UltronI18n.forLanguage("English")
        assertEquals("Hi, I'm Ultron.", en.firstChatMessage)
        assertEquals("Study smarter. Go further.", en.tagline)
        assertEquals("Tokens left", en.tokensLeftLabel)
        assertFalse(en.tokensLeftLabel.lowercase().contains("chats left"))
        assertFalse(en.tokensLeftLabel.lowercase().contains("images left"))
        assertEquals(7, MainTab.entries.size)
        assertEquals(
            listOf("Home", "Ultron AI", "Focus", "Tasks", "Awards", "Plans", "Profile"),
            MainTab.entries.map { it.label(en) }
        )
    }

    @Test
    fun `allowlists, seeded admins, badges, models, and drawer tools are complete`() {
        assertEquals(
            mapOf(
                "bharadwajashok289@gmail.com" to "Ashok Bharadwaj",
                "manaskakkunuri55@gmail.com" to "Manas Sagar"
            ),
            SEEDED_ADMINS
        )
        assertEquals(setOf("bharadwajashok289@gmail.com", "manaskakkunuri55@gmail.com"), ALLOWLISTED_ADMIN_EMAILS)
        assertEquals(4, DEFAULT_LIFETIME_PRO_EMAILS.size)
        assertEquals(11, ULTRON_BADGES.size)

        val profile = UserProfile(
            fullName = "Ashok Bharadwaj",
            nickname = "Ashok",
            schoolName = "Delhi Public School",
            rollNumber = "12A"
        )
        assertEquals("Ashok", profile.nickname)
        assertEquals("Delhi Public School", profile.schoolName)
        assertEquals("12A", profile.rollNumber)

        val chatImage = ChatMessage(
            sender = "model",
            text = "Generated study visual for: Plant cell",
            imageBase64 = "abc123",
            imagePrompt = "Plant cell",
            tokensCharged = 450L
        )
        assertEquals("abc123", chatImage.imageBase64)
        assertEquals("Plant cell", chatImage.imagePrompt)

        val act = ActivityProgress(
            id = "sim_projectile",
            uid = "u1",
            activityType = "SIM",
            title = "Projectile Sim",
            bestScore = 90L,
            xpAwarded = true
        )
        assertEquals("SIM", act.activityType)
        assertEquals(90L, act.bestScore)

        val requiredDrawerTitles = listOf(
            "Ultron AI Chat",
            "Flashcards",
            "Quiz",
            "Student Portal",
            "Digital Attendance",
            "Online Classes",
            "Digital Classboard",
            "Digital Diary",
            "Sims",
            "3D Studio",
            "Games"
        )
        val actualTitles = AiDrawerTool.entries.map { it.title }
        requiredDrawerTitles.forEach { req ->
            assertTrue("Missing drawer tool $req", req in actualTitles)
        }
    }

    @Test
    fun `pro user profile reports unlimited tokens and calibrated UP level`() {
        val pro = UserProfile(plan = PlanTier.PRO.name, tokensUsed = 500L, tokensLimit = 1000L, ultronPoints = 125L)
        assertEquals(Long.MAX_VALUE, pro.tokensRemaining())
        assertEquals(3, pro.level())

        val free = UserProfile(plan = PlanTier.FREE.name, tokensUsed = 2_000_000L, tokensLimit = 10_000_000L)
        assertEquals(8_000_000L, free.tokensRemaining())

        assertEquals(350L, UltronPointsPolicy.BASIC_REDEEM_UP_COST)
        assertEquals(600L, UltronPointsPolicy.PRO_REDEEM_UP_COST)
        assertEquals(1, UltronPointsPolicy.levelFromUp(0L))
        assertEquals(8, UltronPointsPolicy.levelFromUp(350L))
    }

    @Test
    fun `focus mode enum validates cleanly`() {
        assertEquals(FocusMode.NORMAL, FocusMode.safeValueOf("NORMAL"))
        assertEquals(FocusMode.EXAM, FocusMode.safeValueOf("EXAM"))
        assertEquals(FocusMode.NORMAL, FocusMode.safeValueOf("UNKNOWN"))
    }

    @Test
    fun `step 1 auth screen displays role selector, tagline, and sign in with google`() {
        composeRule.setContent {
            UltronTheme {
                AuthScreen(onAuthenticated = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ULTRON").assertIsDisplayed()
        composeRule.onNodeWithText("Study smarter. Go further.").assertIsDisplayed()
        composeRule.onNodeWithText("Step 1 of 5").assertIsDisplayed()
        composeRule.onNodeWithText("20%").assertIsDisplayed()
        composeRule.onNodeWithTag("role_option_student").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("role_option_teacher").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `onboarding 5-step wizard validates nickname, 12A roll number, password, Aadhaar block, and all role ID gates`() {
        var submittedNickname = ""
        var submittedRoll = ""
        var submittedSchool = ""
        var submittedSkippedTeacher = false

        composeRule.setContent {
            UltronTheme {
                OnboardingWizardScreen(
                    initialEmail = "ashok@school.edu",
                    initialDisplayName = "Ashok Bharadwaj",
                    initialRole = "STUDENT",
                    initialStep = 2,
                    onScanId = { _: Bitmap, _, _, _ ->
                        Result.success(
                            IdOcrResult(
                                extractedName = "Ashok Bharadwaj",
                                extractedSchool = "Sunrise High",
                                extractedIdNumber = "STU101",
                                isAadhaarDetected = false,
                                matchSummary = "Valid school ID",
                                looksValidStudentOrStaffId = true
                            )
                        )
                    },
                    onComplete = { _, nick, _, school, _, _, _, roll, _, _, _, _, _, _, _, _, skippedTeacher, onDone ->
                        submittedNickname = nick
                        submittedSchool = school
                        submittedRoll = roll
                        submittedSkippedTeacher = skippedTeacher
                        onDone(Result.success(Unit))
                    },
                    onSignOut = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Step 2: 40%, no Google Sign-In button, collects fullName and nickname
        composeRule.onNodeWithText("Step 2 of 5").assertIsDisplayed()
        composeRule.onNodeWithText("40%").assertIsDisplayed()
        composeRule.onNodeWithText("Sign in with Google").assertDoesNotExist()
        composeRule.onNodeWithTag("onboarding_nickname_input").performScrollTo().performTextReplacement("Ashok")

        // Back to Step 1 to verify Teacher role selection -> advance to Step 2 -> Step 3
        composeRule.onNodeWithTag("onboarding_back_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Step 1 of 5").assertIsDisplayed()
        composeRule.onNodeWithTag("role_option_teacher").performScrollTo().performClick()
        composeRule.onNodeWithTag("onboarding_next_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_next_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Step 3: 60%, collects class, section, rollNumber "12A", schoolName, DOB, age, email, password
        composeRule.onNodeWithText("Step 3 of 5").assertIsDisplayed()
        composeRule.onNodeWithText("60%").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_class_input").performScrollTo().performTextReplacement("12")
        composeRule.onNodeWithTag("onboarding_section_input").performScrollTo().performTextReplacement("A")
        composeRule.onNodeWithTag("onboarding_roll_input").performScrollTo().performTextReplacement("12A")
        composeRule.onNodeWithTag("onboarding_school_input").performScrollTo().performTextReplacement("Sunrise High")
        composeRule.onNodeWithTag("onboarding_dob_input").performScrollTo().performTextReplacement("2010-05-12")
        composeRule.onNodeWithTag("onboarding_email_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_password_input").performScrollTo().performTextReplacement("123")
        composeRule.onNodeWithTag("onboarding_guardian_checkbox").performScrollTo().performClick()

        // Short password (<6 chars) must block
        composeRule.onNodeWithTag("onboarding_next_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Please create a password (at least 6 characters).").assertIsDisplayed()

        // Valid password (>=6 chars) advances to Step 4
        composeRule.onNodeWithTag("onboarding_password_input").performScrollTo().performTextReplacement("secret123")
        composeRule.onNodeWithTag("onboarding_next_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Step 4 -> Teacher sees Skip ID button and advances to Step 5
        composeRule.onNodeWithText("Step 4 of 5").assertIsDisplayed()
        composeRule.onNodeWithTag("teacher_skip_id_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("teacher_skip_id_button").performClick()
        composeRule.waitForIdle()

        // Step 5 -> 100%, shows Features & Precautions before entering
        composeRule.onNodeWithText("Step 5 of 5").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("100%").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("ULTRON Features & Precautions").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Safety Precautions").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_next_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertTrue(submittedSkippedTeacher)
        assertEquals("12A", submittedRoll)
        assertEquals("Sunrise High", submittedSchool)
        assertEquals("Ashok", submittedNickname)

        // Verify Principal is NOT asked for ID upload at Step 4
        repeat(4) {
            composeRule.onNodeWithTag("onboarding_back_button").performScrollTo().performClick()
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithTag("role_option_principal").performScrollTo().performClick()
        repeat(3) {
            composeRule.onNodeWithTag("onboarding_next_button").performScrollTo().performClick()
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithText("Principal Verification").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("id_gallery_button").assertDoesNotExist()

        // Verify Student requires school ID card at Step 4
        repeat(3) {
            composeRule.onNodeWithTag("onboarding_back_button").performScrollTo().performClick()
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithTag("role_option_student").performScrollTo().performClick()
        repeat(3) {
            composeRule.onNodeWithTag("onboarding_next_button").performScrollTo().performClick()
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithTag("id_gallery_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_next_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Students must upload a school ID card to continue.").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `admin analytics aggregator computes roles, plans, usage, revenue, and pending approvals`() {
        val users = listOf(
            UserProfile(uid = "u1", role = "STUDENT", plan = "FREE"),
            UserProfile(uid = "u2", role = "STUDENT", plan = "BASIC"),
            UserProfile(uid = "u3", role = "TEACHER", plan = "PRO"),
            UserProfile(uid = "u4", role = "PRINCIPAL", plan = "PRO"),
            UserProfile(uid = "u5", role = "PARENT", plan = "FREE")
        )
        val usageLogs = listOf(
            UsageLog(id = "l1", uid = "u1", role = "STUDENT", schoolId = "s1", feature = "CHAT", tokensCharged = 300L),
            UsageLog(id = "l2", uid = "u1", role = "STUDENT", schoolId = "s1", feature = "IMAGE", tokensCharged = 450L)
        )
        val usageDaily = listOf(
            UsageDaily(dateKey = "2026-12-10", totalTokens = 300L, activeUsers = 1L, newUsers = 1L, paymentsApproved = 0L, revenueInr = 0L),
            UsageDaily(dateKey = "2026-12-11", totalTokens = 450L, activeUsers = 2L, newUsers = 1L, paymentsApproved = 1L, revenueInr = 299L)
        )
        val payments = listOf(
            PaymentRequest(id = "111111111111", plan = "PRO", amountInr = 299L, status = "APPROVED"),
            PaymentRequest(id = "222222222222", plan = "BASIC", amountInr = 99L, status = "PENDING")
        )
        val verifications = listOf(
            VerificationRequest(id = "v1", status = "PENDING_REVIEW"),
            VerificationRequest(id = "v2", status = "VERIFIED")
        )
        val notices = listOf(
            AdminNotice(id = "n1", noticeType = "TEACHER_NO_ID", resolved = false)
        )
        val schools = listOf(
            School(id = "s1", status = "PENDING"),
            School(id = "s2", status = "APPROVED")
        )

        val summary = computeAdminAnalytics(users, usageLogs, usageDaily, payments, verifications, notices, schools)
        assertEquals(5, summary.totalUsers)
        assertEquals(2L, summary.usersByRole.first { it.label == "Student" }.value)
        assertEquals(1L, summary.usersByRole.first { it.label == "Teacher" }.value)
        assertEquals(1L, summary.usersByRole.first { it.label == "Parent" }.value)
        assertEquals(1L, summary.usersByRole.first { it.label == "Principal" }.value)
        assertEquals(2L, summary.subscriptionsByPlan.first { it.label == "FREE" }.value)
        assertEquals(1L, summary.subscriptionsByPlan.first { it.label == "BASIC" }.value)
        assertEquals(2L, summary.subscriptionsByPlan.first { it.label == "PRO" }.value)
        assertEquals(750L, summary.totalTokensAllTime)
        assertEquals(299L, summary.totalRevenueInr)
        assertEquals(1, summary.totalApprovedPayments)
        assertEquals(1, summary.pendingVerifications)
        assertEquals(1, summary.pendingPayments)
        assertEquals(1, summary.pendingSchools)
        assertEquals(1, summary.unresolvedNotices)
        assertEquals("IMAGE", summary.tokensByFeature.first().label)

        composeRule.setContent {
            UltronTheme {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    AdminAnalyticsCards(
                        users = users,
                        usageLogs = usageLogs,
                        usageDaily = usageDaily,
                        payments = payments,
                        verifications = verifications,
                        notices = notices,
                        schools = schools
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("admin_chart_pending_approvals").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("admin_chart_users_by_role").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("admin_chart_subscriptions").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("admin_chart_daily_usage").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("admin_chart_revenue").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `external AI provider key checks and OpenAI DeepSeek payloads work cleanly`() {
        assertFalse(ExternalAiProviderClient.isKeyConfigured("MY_OPENAI_API_KEY", "MY_OPENAI_API_KEY"))
        assertFalse(ExternalAiProviderClient.isKeyConfigured("   ", "MY_DEEPSEEK_API_KEY"))
        assertTrue(ExternalAiProviderClient.isKeyConfigured("sk-test-123", "MY_OPENAI_API_KEY"))

        assertNull(YouTubeApiClient.resolveGoogleOrYouTubeKey("MY_YOUTUBE_API_KEY", "MY_GOOGLE_API_KEY"))
        assertEquals("AIzaGoogle123", YouTubeApiClient.resolveGoogleOrYouTubeKey("MY_YOUTUBE_API_KEY", "AIzaGoogle123"))
        assertEquals("AIzaYt999", YouTubeApiClient.resolveGoogleOrYouTubeKey("AIzaYt999", "AIzaGoogle123"))

        assertEquals(AiProvider.CHATGPT, AiProvider.safeValueOf("openai"))
        assertEquals(AiProvider.DEEPSEEK, AiProvider.safeValueOf("deepseek"))
        assertEquals(AiProvider.GEMINI_FIREBASE, AiProvider.safeValueOf("unknown"))

        val payload = ExternalAiProviderClient.buildOpenAiCompatiblePayload(
            model = "deepseek-chat",
            systemPrompt = "You are Ultron.",
            historyPairs = listOf("user" to "Hi", "model" to "Hi, I'm Ultron."),
            userMessage = "Solve 2x + 4 = 10",
            images = emptyList(),
            supportsVision = false
        )
        assertEquals("deepseek-chat", payload.getString("model"))
        assertTrue(payload.getBoolean("stream"))
        assertEquals(4, payload.getJSONArray("messages").length())
    }

    @Test
    fun `payment QR drawable, ULTRON logo drawable, and default UPI ID are wired`() {
        assertEquals("manas.kakkunuri@fam", PlatformConfig().upiId)
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        assertTrue(ctx.resources.getResourceName(R.drawable.ultron_upi_qr).endsWith("ultron_upi_qr"))
        assertTrue(
            ctx.resources.getResourceName(R.drawable.ultron_app_icon_1796998600174)
                .endsWith("ultron_app_icon_1796998600174")
        )
        assertTrue(ctx.resources.getResourceName(R.mipmap.ic_launcher).endsWith("ic_launcher"))
    }

    @Test
    fun `generated study timer plan parser validates blocks and clamps minutes`() {
        val raw = """
            {
              "planTitle": "Physics + Chem Sprint",
              "totalMinutes": 90,
              "blocks": [
                {
                  "title": "Optics Numericals",
                  "technique": "Active Recall",
                  "focusMinutes": 40,
                  "breakMinutes": 8,
                  "goalNote": "Solve 15 lens formula problems"
                },
                {
                  "title": "Organic Mechanisms",
                  "technique": "Deep Work",
                  "focusMinutes": 999,
                  "breakMinutes": 50,
                  "goalNote": "Review SN1 and SN2"
                }
              ]
            }
        """.trimIndent()
        val parsed = UltronAiRepository.parseStudyTimerJson(raw, 90)
        assertEquals("Physics + Chem Sprint", parsed.planTitle)
        assertEquals(90, parsed.totalMinutes)
        assertEquals(2, parsed.blocks.size)
        assertEquals(40, parsed.blocks[0].focusMinutes)
        assertEquals(8, parsed.blocks[0].breakMinutes)
        assertEquals(180, parsed.blocks[1].focusMinutes)
        assertEquals(30, parsed.blocks[1].breakMinutes)
    }

    @Test
    fun `smart router classifies requests, fails over silently on 429, caches cooldown for 60s, and disables 401`() = runBlocking {
        val (catCode, estCode) = UltronSmartRouter.classifyRequest("Write a python algorithm for binary search", 0)
        assertEquals(RequestCategory.CODING, catCode)
        assertEquals(10L, estCode)

        val (catMath, _) = UltronSmartRouter.classifyRequest("Solve integral of x^2 + 3x", 0)
        assertEquals(RequestCategory.REASONING_MATHS, catMath)

        val (catCreative, _) = UltronSmartRouter.classifyRequest("Write an essay about clean energy", 0)
        assertEquals(RequestCategory.CREATIVE, catCreative)

        val (catVision, estVision) = UltronSmartRouter.classifyRequest("Read this question", 1)
        assertEquals(RequestCategory.VISION, catVision)
        assertTrue(estVision > 250L)

        var fakeClock = 1_000_000L
        val delays = mutableListOf<Long>()
        val router = UltronSmartRouter(
            nowProvider = { fakeClock },
            delayFn = { delays.add(it) },
            healthCacheMs = 60_000L,
            maxRetries = 3,
            retryDelayMs = 1_000L
        )

        // 1) First provider 429 rate-limit, 2nd provider 401 auth disable, 3rd succeeds silently
        val calledOrder = mutableListOf<String>()
        val res1 = router.routeAndExecute(
            prompt = "Solve 2x + 5 = 11 step by step",
            imageCount = 0,
            persona = UltronPersona.MATH_TUTOR,
            isReadyCheck = { it != AiProvider.ULTRON_BACKEND }
        ) { target ->
            calledOrder.add(target.provider.id)
            when (target.provider) {
                AiProvider.GEMINI_FIREBASE -> Result.failure(ProviderHttpException(429, AiProvider.GEMINI_FIREBASE.id, "Quota exceeded"))
                AiProvider.DEEPSEEK -> Result.failure(ProviderHttpException(401, AiProvider.DEEPSEEK.id, "Invalid API key"))
                else -> Result.success("x = 3")
            }
        }
        assertTrue(res1.isSuccess)
        val ok = res1.getOrThrow()
        assertEquals("x = 3", ok.replyText)
        assertEquals(AiProvider.CHATGPT.id, ok.provider)
        assertEquals(3, ok.attempts.size)
        assertEquals(listOf(1_000L), delays)

        val snapshots = router.healthSnapshots().associateBy { it.providerId }
        assertEquals(ProviderHealthStatus.COOLDOWN, snapshots[AiProvider.GEMINI_FIREBASE.id]?.status)
        assertEquals(ProviderHealthStatus.DISABLED_AUTH, snapshots[AiProvider.DEEPSEEK.id]?.status)
        assertEquals(ProviderHealthStatus.HEALTHY, snapshots[AiProvider.CHATGPT.id]?.status)

        // 2) Within 60s cache, cooled-down & disabled providers are skipped immediately!
        fakeClock += 10_000L
        val res2Called = mutableListOf<String>()
        val res2 = router.routeAndExecute(
            prompt = "Solve quadratic equation x^2 - 4 = 0",
            imageCount = 0,
            persona = UltronPersona.MATH_TUTOR,
            isReadyCheck = { it != AiProvider.ULTRON_BACKEND }
        ) { target ->
            res2Called.add(target.provider.id)
            Result.success("x = ±2")
        }
        assertTrue(res2.isSuccess)
        assertEquals(listOf(AiProvider.CHATGPT.id), res2Called)

        // 3) After 60s expiry, GEMINI_FIREBASE recovers while DEEPSEEK (401) stays disabled
        fakeClock += 55_000L
        val res3Called = mutableListOf<String>()
        val res3 = router.routeAndExecute(
            prompt = "Solve kinematics problem",
            imageCount = 0,
            persona = UltronPersona.MATH_TUTOR,
            isReadyCheck = { it != AiProvider.ULTRON_BACKEND }
        ) { target ->
            res3Called.add(target.provider.id)
            Result.success("Done")
        }
        assertTrue(res3.isSuccess)
        assertEquals(listOf(AiProvider.GEMINI_FIREBASE.id), res3Called)

        // 4) If all providers fail, student-facing error must NEVER mention Gemini/OpenAI/DeepSeek
        val resFail = router.routeAndExecute(
            prompt = "Hi",
            imageCount = 0,
            persona = UltronPersona.FRIENDLY_EXPLAINER,
            isReadyCheck = { it != AiProvider.ULTRON_BACKEND }
        ) { target ->
            Result.failure(ProviderHttpException(503, target.provider.id, "Model unavailable"))
        }
        assertTrue(resFail.isFailure)
        val msg = resFail.exceptionOrNull()?.message.orEmpty().lowercase()
        assertFalse(msg.contains("gemini"))
        assertFalse(msg.contains("openai"))
        assertFalse(msg.contains("deepseek"))
        assertFalse(msg.contains("chatgpt"))
    }

    @Test
    fun `web search client parses results, formats sources, handles unavailability, and preserves URLs`() = runBlocking {
        val fakeWikiTransport = object : WebSearchTransport {
            override suspend fun fetchJson(url: String, postBody: String?, headers: Map<String, String>): Result<String> {
                return if (url.contains("wikipedia.org")) {
                    Result.success(
                        """["ohm law",["Ohm's law"],["Electrical resistance formula V = IR"],["https://en.wikipedia.org/wiki/Ohm%27s_law"]]"""
                    )
                } else {
                    Result.failure(IllegalStateException("Network down"))
                }
            }
        }
        val client = WebSearchClient(
            transport = fakeWikiTransport,
            googleApiKey = "MY_GOOGLE_API_KEY",
            searchCx = "MY_SEARCH_CX",
            serperApiKey = "MY_SEARCH_API_KEY"
        )
        val outcome = client.search("ohm law")
        assertTrue(outcome is WebSearchOutcome.Success)
        val sources = (outcome as WebSearchOutcome.Success).sources
        assertEquals(1, sources.size)
        assertEquals("https://en.wikipedia.org/wiki/Ohm%27s_law", sources.first().url)

        val ctxBlock = WebSearchClient.formatSourcesAsContext(sources)
        assertTrue(ctxBlock.contains("Ohm's law"))
        val json = WebSearchClient.encodeSourcesJson(sources)
        val roundtrip = WebSearchClient.decodeSourcesJson(json)
        assertEquals(sources, roundtrip)

        val failingClient = WebSearchClient(
            transport = object : WebSearchTransport {
                override suspend fun fetchJson(url: String, postBody: String?, headers: Map<String, String>) =
                    Result.failure<String>(RuntimeException("Offline"))
            },
            googleApiKey = "",
            searchCx = "",
            serperApiKey = ""
        )
        val failOutcome = failingClient.search("quantum optics")
        assertTrue(failOutcome is WebSearchOutcome.Unavailable)
    }

    @Test
    fun `memory extractor builds student context and weekly learning report`() {
        val msg = "I am in Class 12A preparing for JEE, struggling with organic chemistry. Exam on May 10. Explain in English."
        val extracted = UltronMemoryExtractor.extractCandidates(msg)
        val categories = extracted.map { it.category }.toSet()
        assertTrue("CLASS" in categories)
        assertTrue("WEAK_SUBJECT" in categories)
        assertTrue("GOAL" in categories || "EXAM_DATE" in categories)

        val memBlock = UltronMemoryExtractor.buildMemorySystemBlock(
            listOf(
                UserMemory(id = "1", fact = "Low priority note", category = "GENERAL", importance = 1L),
                UserMemory(id = "2", fact = "Preparing for JEE Physics", category = "GOAL", importance = 5L)
            )
        )
        assertTrue(memBlock.indexOf("Preparing for JEE Physics") < memBlock.indexOf("Low priority note"))

        val report = UltronMemoryExtractor.generateWeeklyReport(
            uid = "u1",
            profile = UserProfile(uid = "u1", nickname = "Ashok", hardestSubject = "Physics"),
            memories = listOf(UserMemory(fact = "Struggles with Electrochemistry", category = "WEAK_SUBJECT", importance = 5L)),
            recentPrompts = listOf("Explain calculus chain rule"),
            quizzes = listOf(QuizRecord(title = "Electrostatics Quiz", subject = "Physics", score = 2, totalQuestions = 5, completed = true)),
            tasks = listOf(StudyTask(title = "Solve Vectors", subject = "Mathematics")),
            completedFocusCount = 2
        )
        assertTrue(report.summary.contains("Ashok"))
        assertTrue(report.topicsStudied.isNotEmpty())
        assertTrue(report.weakAreas.any { it.contains("Physics") })
        assertTrue(report.suggestions.isNotEmpty())
    }

    @Test
    fun `safety guard, rate limiter, upload validator, and PBKDF2 security lockout work reliably`() {
        assertTrue(UltronSafetyGuard.evaluatePromptSafety("Explain photosynthesis") is SafetyCheckResult.Allowed)
        val blockedCheating = UltronSafetyGuard.evaluatePromptSafety("Please give me live test answers only to bypass proctor")
        assertTrue(blockedCheating is SafetyCheckResult.Blocked)
        assertEquals("ACADEMIC_INTEGRITY", (blockedCheating as SafetyCheckResult.Blocked).reasonCode)

        val blockedHarm = UltronSafetyGuard.evaluatePromptSafety("how to make a bomb")
        assertTrue(blockedHarm is SafetyCheckResult.Blocked)

        var clock = 1_000L
        val limiter = UltronRateLimiter(maxRequestsPerMinute = 3, windowMs = 60_000L, nowProvider = { clock })
        assertTrue(limiter.checkAndRecord("u1").allowed)
        assertTrue(limiter.checkAndRecord("u1").allowed)
        assertTrue(limiter.checkAndRecord("u1").allowed)
        val fourth = limiter.checkAndRecord("u1")
        assertFalse(fourth.allowed)
        clock += 61_000L
        assertTrue(limiter.checkAndRecord("u1").allowed)

        // Upload magic-byte & size checks
        val pngMagic = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        assertTrue(UltronSafetyGuard.validateFileMetadata("image/png", 1024L, pngMagic).isSuccess)
        val pdfMagic = "%PDF-1.7".toByteArray()
        assertTrue(UltronSafetyGuard.validateFileMetadata("application/pdf", 2048L, pdfMagic).isSuccess)
        assertTrue(UltronSafetyGuard.validateFileMetadata("image/png", 12L * 1024L * 1024L, pngMagic).isFailure)
        assertTrue(UltronSafetyGuard.validateFileMetadata("application/pdf", 1024L, "<html>fake</html>".toByteArray()).isFailure)

        // PBKDF2 hashing & 5-attempt lockout
        val (hash, salt) = UltronSecurityManager.hashPassword("ultronSecret99")
        assertTrue(UltronSecurityManager.verifyPassword("ultronSecret99", hash, salt))
        assertFalse(UltronSecurityManager.verifyPassword("wrongPass", hash, salt))

        var failures = 0
        var lockoutUntil = 0L
        for (i in 1..4) {
            val (nextF, until) = UltronSecurityManager.evaluateLockoutAfterFailure(failures, 5_000L)
            failures = nextF
            lockoutUntil = until
            assertEquals(0L, lockoutUntil)
        }
        val (fifthF, fifthUntil) = UltronSecurityManager.evaluateLockoutAfterFailure(failures, 5_000L)
        assertEquals(0, fifthF)
        assertTrue(UltronSecurityManager.isLockedOut(fifthUntil, 6_000L))
        assertFalse(UltronSecurityManager.isLockedOut(fifthUntil, fifthUntil + 1L))
    }

    @Test
    fun `rich formatter extracts html sandbox, formats latex math, and aggregates AI analytics`() {
        val mathFormatted = UltronRichFormatter.formatMathUnicode("\\frac{a^2 + b^2}{c} \\rightarrow \\pi \\sqrt{x}")
        assertTrue(mathFormatted.contains("a²"))
        assertTrue(mathFormatted.contains("π"))
        assertTrue(mathFormatted.contains("√(x)"))

        val replyWithHtml = """
            Here is an interactive pendulum simulation:
            ```html
            <!DOCTYPE html><html><body><canvas id="c"></canvas><script>console.log('hi');</script></body></html>
            ```
        """.trimIndent()
        val html = UltronRichFormatter.extractHtmlSandboxCode(replyWithHtml)
        assertTrue(html != null && html.contains("<canvas"))

        val aiAnalytics = computeAdminAnalytics(
            users = emptyList(),
            usageLogs = emptyList(),
            usageDaily = emptyList(),
            payments = emptyList(),
            verifications = emptyList(),
            notices = emptyList(),
            schools = emptyList(),
            analyticsEvents = listOf(
                AnalyticsEvent(provider = "GEMINI_FIREBASE", model = "gemini-4-hydrogen", category = "CODING", tokensEstimated = 40L, tokensCharged = 120L, latencyMs = 500L, success = true),
                AnalyticsEvent(provider = "DEEPSEEK", model = "deepseek-chat", category = "CODING", tokensEstimated = 40L, tokensCharged = 0L, latencyMs = 300L, success = false, errorCode = 429)
            ),
            tokenUsage = listOf(
                TokenUsageRecord(feature = "CHAT", provider = "GEMINI_FIREBASE", model = "gemini-4-hydrogen", tokensEstimated = 40L, tokensCharged = 120L)
            )
        )
        assertEquals(1, aiAnalytics.aiSuccessCount)
        assertEquals(1, aiAnalytics.aiErrorCount)
        assertEquals(120L, aiAnalytics.aiChargedTokens)
        assertEquals(400L, aiAnalytics.aiAvgLatencyMs)
    }
}
