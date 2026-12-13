const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_student_1";
const BOB_UID = "bob_student_2";
const TEACHER_UID = "teacher_1";
const PARENT_UID = "parent_1";
const ADMIN_UID = "admin_ashok";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowPast() {
  return new Date(Date.now() - 2000);
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("schools").get());
  await assertFails(unauthDb.collection("config").doc("platform").get());
});

test("User registration prevents self-assigning ADMIN or VERIFIED or extra XP", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "student@example.com",
    email_verified: true,
  }).firestore();
  const ts = nowPast();

  // Valid STUDENT profile with string schoolName, string rollNumber "12A", and nickname
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      fullName: "Alice Rao",
      nickname: "Ally",
      role: "STUDENT",
      schoolId: "school_1",
      schoolName: "Sunrise Public School",
      className: "12",
      section: "A",
      rollNumber: "12A",
      language: "English",
      verificationStatus: "PENDING_REVIEW",
      plan: "FREE",
      tokensUsed: 0,
      tokensLimit: 10000000,
      xp: 0,
      ultronPoints: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject missing nickname (or integer schoolName)
  await assertFails(
    aliceDb.collection("users").doc("bad_profile").set({
      uid: "bad_profile",
      fullName: "Bad User",
      role: "STUDENT",
      schoolId: "school_1",
      schoolName: 123,
      language: "English",
      verificationStatus: "PENDING_REVIEW",
      plan: "FREE",
      tokensUsed: 0,
      tokensLimit: 10000000,
      xp: 0,
      ultronPoints: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject self-assigned ADMIN
  await assertFails(
    aliceDb.collection("users").doc("evil_user").set({
      uid: "evil_user",
      fullName: "Evil",
      nickname: "Evil",
      role: "ADMIN",
      schoolId: "school_1",
      schoolName: "Sunrise Public School",
      language: "English",
      verificationStatus: "VERIFIED",
      plan: "PRO",
      tokensUsed: 0,
      tokensLimit: 999999999,
      xp: 0,
      ultronPoints: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject student inflating own tokensLimit or plan
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      plan: "PRO",
      tokensLimit: 999999999,
      updatedAt: nowPast(),
    })
  );
});

test("Spoofed admin email without email_verified=true is rejected", async () => {
  const spoofAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: "bharadwajashok289@gmail.com",
    email_verified: false,
  }).firestore();
  const ts = nowPast();

  await assertFails(
    spoofAdminDb.collection("config").doc("platform").set({
      upiId: "attacker@upi",
      focusMode: "EXAM",
      freeTokens: 10000000,
      basicTokens: 1000000000,
      basicFirstPrice: 99,
      basicMonthlyPrice: 199,
      proFirstPrice: 299,
      proMonthlyPrice: 399,
      updatedAt: ts,
    })
  );
});

test("Verified allowlisted admin can manage config, approve payments, and audit logs", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "bharadwajashok289@gmail.com",
    email_verified: true,
  }).firestore();
  const ts = nowPast();

  await assertSucceeds(
    adminDb.collection("config").doc("platform").set({
      upiId: "shreetulasi@oksbi",
      focusMode: "EXAM",
      freeTokens: 10000000,
      basicTokens: 1000000000,
      basicFirstPrice: 99,
      basicMonthlyPrice: 199,
      proFirstPrice: 299,
      proMonthlyPrice: 399,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    adminDb.collection("auditLogs").doc("log_1").set({
      actorUid: ADMIN_UID,
      actorEmail: "bharadwajashok289@gmail.com",
      action: "CHANGE_MODE",
      targetId: "platform",
      details: "Switched NORMAL -> EXAM",
      createdAt: ts,
    })
  );

  // Audit logs are immutable
  await assertFails(
    adminDb.collection("auditLogs").doc("log_1").update({ details: "tampered" })
  );
});

test("ID card private docs are visible ONLY to owner and verified admins", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "bharadwajashok289@gmail.com",
    email_verified: true,
  }).firestore();
  const ts = nowPast();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("idCard").set({
      uid: ALICE_UID,
      email: "alice@example.com",
      age: 16,
      guardianConsent: true,
      idCardBase64: "base64_stub",
      ocrName: "Alice Rao",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("idCard").get());
  await assertSucceeds(adminDb.collection("users").doc(ALICE_UID).collection("private").doc("idCard").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("private").doc("idCard").get());
});

test("UPI payment requests require 12-digit UTR, reject duplicates, and block student auto-approval", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "bharadwajashok289@gmail.com",
    email_verified: true,
  }).firestore();
  const ts = nowPast();

  // Valid PENDING request
  await assertSucceeds(
    aliceDb.collection("paymentRequests").doc("123456789012").set({
      uid: ALICE_UID,
      userName: "Alice Rao",
      userEmail: "alice@example.com",
      plan: "PRO",
      amountInr: 299,
      utr: "123456789012",
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Student cannot self-approve
  await assertFails(
    aliceDb.collection("paymentRequests").doc("123456789012").update({
      status: "APPROVED",
      updatedAt: nowPast(),
    })
  );

  // Duplicate UTR rejected by create rule
  await assertFails(
    bobDb.collection("paymentRequests").doc("123456789012").set({
      uid: BOB_UID,
      userName: "Bob",
      userEmail: "bob@example.com",
      plan: "BASIC",
      amountInr: 99,
      utr: "123456789012",
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Admin can approve
  await assertSucceeds(
    adminDb.collection("paymentRequests").doc("123456789012").update({
      status: "APPROVED",
      reviewedBy: "bharadwajashok289@gmail.com",
      updatedAt: nowPast(),
    })
  );
});

test("Teacher without ID creates admin notice; only admin can read notices", async () => {
  const teacherDb = testEnv.authenticatedContext(TEACHER_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "manaskakkunuri55@gmail.com",
    email_verified: true,
  }).firestore();
  const ts = nowPast();

  await assertSucceeds(
    teacherDb.collection("adminNotices").doc("notice_teacher_1").set({
      uid: TEACHER_UID,
      noticeType: "TEACHER_NO_ID",
      title: "Teacher signed in without ID card",
      message: "Verify teacher before unlocking school tools.",
      schoolId: "school_1",
      resolved: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(aliceDb.collection("adminNotices").get());
  await assertSucceeds(adminDb.collection("adminNotices").get());
});

test("Classroom isolation and immutable parent-only diary e-signatures", async () => {
  const teacherDb = testEnv.authenticatedContext(TEACHER_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const parentDb = testEnv.authenticatedContext(PARENT_UID).firestore();
  const ts = nowPast();

  await assertSucceeds(
    teacherDb.collection("classes").doc("cls_1").set({
      schoolId: "school_1",
      name: "Physics 10A",
      section: "A",
      subject: "Physics",
      joinCode: "PHY10A",
      teacherUid: TEACHER_UID,
      teacherName: "Prof. Rao",
      memberUids: [TEACHER_UID, ALICE_UID],
      archived: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob (outside class) cannot read class
  await assertFails(bobDb.collection("classes").doc("cls_1").get());

  // Teacher posts diary entry
  await assertSucceeds(
    teacherDb.collection("classes").doc("cls_1").collection("items").doc("diary_1").set({
      schoolId: "school_1",
      classId: "cls_1",
      authorUid: TEACHER_UID,
      authorName: "Prof. Rao",
      teacherUid: TEACHER_UID,
      memberUids: [TEACHER_UID, ALICE_UID],
      itemType: "DIARY",
      title: "Ch 4 Homework",
      body: "Complete numericals 1-10",
      status: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Student cannot sign diary
  await assertFails(
    aliceDb.collection("classes").doc("cls_1").collection("items").doc("diary_1")
      .collection("signatures").doc("sig_student").set({
        schoolId: "school_1",
        classId: "cls_1",
        entryId: "diary_1",
        signerUid: ALICE_UID,
        signerName: "Alice",
        signerRole: "STUDENT",
        signatureData: "Alice",
        signedAt: ts,
      })
  );

  // Parent signs diary, and signature is immutable
  await assertSucceeds(
    parentDb.collection("classes").doc("cls_1").collection("items").doc("diary_1")
      .collection("signatures").doc("sig_parent").set({
        schoolId: "school_1",
        classId: "cls_1",
        entryId: "diary_1",
        signerUid: PARENT_UID,
        signerName: "Parent Rao",
        signerRole: "PARENT",
        signatureData: "Parent Rao",
        signedAt: ts,
      })
  );

  await assertFails(
    parentDb.collection("classes").doc("cls_1").collection("items").doc("diary_1")
      .collection("signatures").doc("sig_parent").update({ signerName: "Changed" })
  );
});

test("ChatMessage persists imageBase64 and imagePrompt for owner only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  const ts = nowPast();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").set({
      uid: ALICE_UID,
      title: "Plant Cell Diagram",
      language: "English",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1")
      .collection("messages").doc("msg_1").set({
        uid: ALICE_UID,
        sender: "model",
        text: "Generated study visual for: plant cell",
        imageBase64: "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJ",
        imagePrompt: "Labeled structure of a plant cell",
        tokensCharged: 450,
        createdAt: ts,
      })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1")
      .collection("messages").doc("msg_1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1")
      .collection("messages").doc("msg_1").get()
  );
});

test("Admins, usageLogs, usageDaily, and activity rules enforce zero-trust isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "bharadwajashok289@gmail.com",
    email_verified: true,
  }).firestore();
  const ts = nowPast();

  // /admins/{email}: admin-only read and write
  await assertFails(aliceDb.collection("admins").doc("bharadwajashok289@gmail.com").get());
  await assertSucceeds(
    adminDb.collection("admins").doc("bharadwajashok289@gmail.com").set({
      name: "Ashok Bharadwaj",
      createdAt: ts,
    })
  );
  await assertSucceeds(adminDb.collection("admins").doc("bharadwajashok289@gmail.com").get());

  // /usageLogs/{logId}: write-once by owner, admin-read only
  await assertSucceeds(
    aliceDb.collection("usageLogs").doc("ulog_1").set({
      uid: ALICE_UID,
      role: "STUDENT",
      schoolId: "school_1",
      feature: "IMAGE",
      tokensCharged: 450,
      createdAt: ts,
    })
  );
  await assertFails(aliceDb.collection("usageLogs").doc("ulog_1").get());
  await assertFails(aliceDb.collection("usageLogs").doc("ulog_1").update({ tokensCharged: 1 }));
  await assertSucceeds(adminDb.collection("usageLogs").doc("ulog_1").get());

  // /usageDaily/{dateKey}: student can increment tokens/users only (0 revenue), admin can read & add revenue
  await assertSucceeds(
    aliceDb.collection("usageDaily").doc("2026-12-11").set({
      totalTokens: 450,
      activeUsers: 1,
      newUsers: 1,
      paymentsApproved: 0,
      revenueInr: 0,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("usageDaily").doc("2026-12-12").set({
      totalTokens: 100,
      activeUsers: 1,
      newUsers: 0,
      paymentsApproved: 1,
      revenueInr: 299,
      updatedAt: ts,
    })
  );
  await assertFails(aliceDb.collection("usageDaily").doc("2026-12-11").get());
  await assertSucceeds(
    adminDb.collection("usageDaily").doc("2026-12-11").update({
      paymentsApproved: 1,
      revenueInr: 299,
      updatedAt: nowPast(),
    })
  );
  await assertSucceeds(adminDb.collection("usageDaily").doc("2026-12-11").get());

  // /users/{uid}/activity/{activityId}: owner-only & single XP award lock
  const aliceActRef = aliceDb.collection("users").doc(ALICE_UID).collection("activity").doc("sim_projectile");
  await assertSucceeds(
    aliceActRef.set({
      uid: ALICE_UID,
      activityType: "SIM",
      title: "Projectile Sim",
      progressJson: "{\"angleDeg\":45}",
      bestScore: 80,
      xpAwarded: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceActRef.update({
      bestScore: 95,
      xpAwarded: true,
      updatedAt: nowPast(),
    })
  );
  // Cannot reset xpAwarded from true back to false
  await assertFails(
    aliceActRef.update({
      xpAwarded: false,
      updatedAt: nowPast(),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("activity").doc("sim_projectile").get()
  );
});

test("Ultron AI Engine collections: memories, learningReports, analyticsEvents, tokenUsage, plans", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "bharadwajashok289@gmail.com",
    email_verified: true,
  }).firestore();
  const ts = nowPast();

  // /users/{uid}/memories: owner-only
  const memRef = aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1");
  await assertSucceeds(
    memRef.set({
      uid: ALICE_UID,
      fact: "Preparing for JEE Physics kinematics",
      category: "GOAL",
      importance: 5,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(memRef.get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").get());

  // /users/{uid}/learningReports: owner-only
  const repRef = aliceDb.collection("users").doc(ALICE_UID).collection("learningReports").doc("2026-W50");
  await assertSucceeds(
    repRef.set({
      uid: ALICE_UID,
      weekKey: "2026-W50",
      topicsStudied: ["Kinematics", "Calculus"],
      weakAreas: ["Electrostatics"],
      suggestions: ["Review Gauss law problems"],
      summary: "Steady progress this week",
      sessionsCount: 4,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(repRef.get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("learningReports").doc("2026-W50").get());

  // /analyticsEvents: owner create, immutable, admin-read only
  await assertSucceeds(
    aliceDb.collection("analyticsEvents").doc("evt_1").set({
      uid: ALICE_UID,
      provider: "GEMINI_FIREBASE",
      model: "gemini-3.5-flash-lite",
      category: "REASONING_MATHS",
      persona: "math_tutor",
      tokensEstimated: 40,
      tokensCharged: 120,
      latencyMs: 650,
      success: true,
      errorCode: 0,
      errorMessage: "",
      createdAt: ts,
    })
  );
  await assertFails(aliceDb.collection("analyticsEvents").doc("evt_1").get());
  await assertFails(aliceDb.collection("analyticsEvents").doc("evt_1").update({ tokensCharged: 0 }));
  await assertSucceeds(adminDb.collection("analyticsEvents").doc("evt_1").get());

  // /tokenUsage: owner create, owner or admin read, immutable
  await assertSucceeds(
    aliceDb.collection("tokenUsage").doc("tu_1").set({
      uid: ALICE_UID,
      feature: "CHAT",
      provider: "GEMINI_FIREBASE",
      model: "gemini-3.5-flash-lite",
      tokensEstimated: 40,
      tokensCharged: 120,
      createdAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("tokenUsage").doc("tu_1").get());
  await assertFails(bobDb.collection("tokenUsage").doc("tu_1").get());
  await assertSucceeds(adminDb.collection("tokenUsage").doc("tu_1").get());

  // /plans/{planId}: signed-in read, admin-only write
  await assertFails(
    aliceDb.collection("plans").doc("BASIC").set({
      name: "BASIC",
      monthlyTokenLimit: 1000000000,
      firstMonthInr: 99,
      monthlyInr: 199,
      upRedeemCost: 350,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    adminDb.collection("plans").doc("BASIC").set({
      name: "BASIC",
      monthlyTokenLimit: 1000000000,
      firstMonthInr: 99,
      monthlyInr: 199,
      upRedeemCost: 350,
      updatedAt: ts,
    })
  );
  await assertSucceeds(aliceDb.collection("plans").doc("BASIC").get());
});

test("Atomic UP plan redemption (350 UP -> BASIC, 600 UP -> PRO) and account delete with xpLedger cleanup", async () => {
  const ts = nowPast();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      fullName: "Alice Rao",
      nickname: "Alice",
      role: "STUDENT",
      schoolId: "school_1",
      schoolName: "Sunrise School",
      language: "English",
      verificationStatus: "VERIFIED",
      plan: "FREE",
      tokensUsed: 500,
      tokensLimit: 10000000,
      xp: 120,
      ultronPoints: 650,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(BOB_UID).set({
      uid: BOB_UID,
      fullName: "Bob",
      nickname: "Bob",
      role: "STUDENT",
      schoolId: "school_1",
      schoolName: "Sunrise School",
      language: "English",
      verificationStatus: "VERIFIED",
      plan: "FREE",
      tokensUsed: 0,
      tokensLimit: 10000000,
      xp: 20,
      ultronPoints: 100,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(ALICE_UID).collection("xpLedger").doc("task_1").set({
      uid: ALICE_UID,
      sourceType: "TASK",
      sourceId: "1",
      xp: 10,
      ultronPoints: 3,
      createdAt: ts,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();

  // Bob has only 100 UP, cannot redeem BASIC (350 UP)
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).update({
      plan: "BASIC",
      tokensLimit: 1000000000,
      tokensUsed: 0,
      ultronPoints: 0,
      updatedAt: nowPast(),
    })
  );

  // Alice has 650 UP: can redeem PRO (600 UP -> 50 UP remaining)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      plan: "PRO",
      tokensLimit: 1000000000000,
      tokensUsed: 0,
      ultronPoints: 50,
      updatedAt: nowPast(),
    })
  );

  // xpLedger cannot be deleted while user doc exists, but CAN be deleted after user deletes profile
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).collection("xpLedger").doc("task_1").delete());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).delete());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("xpLedger").doc("task_1").delete());
});

