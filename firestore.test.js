const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const path = require("node:path");

// Resolve compat FieldValue from @firebase/rules-unit-testing's bundled firebase package
const rulesUnitBase = path.dirname(require.resolve("@firebase/rules-unit-testing/package.json"));
const firebaseCompat = require(require.resolve("firebase/compat/app", { paths: [rulesUnitBase] }));
require(require.resolve("firebase/compat/firestore", { paths: [rulesUnitBase] }));
const serverTimestamp = () => firebaseCompat.default.firestore.FieldValue.serverTimestamp();

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const ADMIN_EMAIL = "hundesatesfa@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validAttemptPayload(overrides = {}) {
  return {
    userId: ALICE_UID,
    examId: "physics_exam_1",
    examTitle: "Physics Exam 1",
    subjectId: "physics",
    score: 52,
    totalQuestions: 65,
    correctCount: 52,
    wrongCount: 8,
    skippedCount: 5,
    durationSeconds: 1450,
    completedAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
    ...overrides,
  };
}

function validProgressPayload(overrides = {}) {
  return {
    userId: ALICE_UID,
    examId: "physics_exam_2",
    bestScore: 28,
    totalQuestions: 37,
    bestPercent: 76,
    attemptsCount: 1,
    lastScore: 28,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
    ...overrides,
  };
}

function validExplanationPayload(overrides = {}) {
  return {
    cacheKey: "bio_part_1_q2",
    examId: "bio_part_1",
    questionNumber: 2,
    subjectId: "biology",
    correctAnswer: "B",
    explanation: "A scientific hypothesis must be testable so experiments can support or reject it.",
    model: "gemini-3.5-flash-lite",
    createdBy: ALICE_UID,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
    ...overrides,
  };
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

test("Unauthenticated users cannot read or write any protected collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("attempts").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("progress").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("bookmarks").get());
  await assertFails(unauthDb.collection("explanations").doc("bio_part_1_q2").get());
  await assertFails(unauthDb.collection("exam_answer_keys").doc("physics_exam_1").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("attempts").doc("att_1").set(validAttemptPayload())
  );
});

test("exam_answer_keys collection is strictly server-only even for verified admin", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("exam_answer_keys").doc("physics_exam_1").set({
      examId: "physics_exam_1",
      subjectId: "physics",
      totalQuestions: 65,
      answers: { "1": "A" },
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertFails(aliceDb.collection("exam_answer_keys").doc("physics_exam_1").get());
  await assertFails(aliceDb.collection("exam_answer_keys").doc("physics_exam_1").set({ examId: "physics_exam_1" }));
  await assertFails(adminDb.collection("exam_answer_keys").doc("physics_exam_1").get());
  await assertFails(adminDb.collection("exam_answer_keys").get());
  await assertFails(adminDb.collection("exam_answer_keys").doc("physics_exam_1").delete());
});

test("Attempts enforce server timestamps, arithmetic consistency, subject allowlist, and immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const attempts = aliceDb.collection("users").doc(ALICE_UID).collection("attempts");
  const past = new Date(Date.now() - 60000);

  await assertSucceeds(attempts.doc("att_valid").set(validAttemptPayload()));
  await assertSucceeds(attempts.get());

  // Tampering after creation is strictly denied
  await assertFails(attempts.doc("att_valid").update({ score: 65, updatedAt: serverTimestamp() }));
  await assertFails(attempts.doc("att_valid").delete());

  // Extra unexpected field denied
  await assertFails(attempts.doc("att_extra").set(validAttemptPayload({ id: "att_extra" })));

  // Score mismatch with correctCount denied
  await assertFails(attempts.doc("att_mismatch").set(validAttemptPayload({ score: 60, correctCount: 52 })));

  // Sum exceeding totalQuestions denied
  await assertFails(attempts.doc("att_overflow").set(validAttemptPayload({ score: 50, correctCount: 50, wrongCount: 15, skippedCount: 5, totalQuestions: 65 })));

  // Invalid subjectId denied
  await assertFails(attempts.doc("att_subject").set(validAttemptPayload({ subjectId: "chemistry" })));

  // Spoofed/backdated timestamp denied
  await assertFails(attempts.doc("att_backdated").set(validAttemptPayload({ completedAt: past })));
});

test("Cross-user isolation blocks Bob from reading or writing Alice data", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const now = new Date();
    await ctx.firestore().collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice Student",
      phoneNumber: "0911223344",
      stream: "natural",
      grade: 12,
      createdAt: now,
      updatedAt: now,
    });
    await ctx.firestore().collection("users").doc(ALICE_UID).collection("progress").doc("physics_exam_1").set({
      userId: ALICE_UID,
      examId: "physics_exam_1",
      bestScore: 60,
      totalQuestions: 65,
      bestPercent: 92,
      attemptsCount: 2,
      lastScore: 60,
      createdAt: now,
      updatedAt: now,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("progress").doc("physics_exam_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("progress").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("attempts").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("bookmarks").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("progress").doc("physics_exam_1").update({
      bestScore: 65,
      bestPercent: 100,
      lastScore: 65,
      attemptsCount: 3,
      updatedAt: serverTimestamp(),
    })
  );
});

test("Progress enforces monotonic bestScore, exact attempt increment, percent consistency, and no deletes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const progRef = aliceDb.collection("users").doc(ALICE_UID).collection("progress").doc("physics_exam_2");

  // Bad initial attemptsCount or mismatched best/last denied
  await assertFails(progRef.set(validProgressPayload({ attemptsCount: 5 })));
  await assertFails(progRef.set(validProgressPayload({ bestScore: 30, lastScore: 28, bestPercent: 81 })));
  await assertFails(progRef.set(validProgressPayload({ bestPercent: 100 })));

  // Valid initial create
  await assertSucceeds(progRef.set(validProgressPayload()));

  // Valid higher retry (28 -> 33 / 37 = 89%)
  await assertSucceeds(
    progRef.update({
      bestScore: 33,
      bestPercent: 89,
      attemptsCount: 2,
      lastScore: 33,
      updatedAt: serverTimestamp(),
    })
  );

  // Valid lower retry keeps bestScore=33, bestPercent=89, updates lastScore=20, attemptsCount=3
  await assertSucceeds(
    progRef.update({
      bestScore: 33,
      bestPercent: 89,
      attemptsCount: 3,
      lastScore: 20,
      updatedAt: serverTimestamp(),
    })
  );

  // Decreasing bestScore denied
  await assertFails(
    progRef.update({
      bestScore: 25,
      bestPercent: 68,
      attemptsCount: 4,
      lastScore: 25,
      updatedAt: serverTimestamp(),
    })
  );

  // Skipping attemptsCount denied
  await assertFails(
    progRef.update({
      bestScore: 35,
      bestPercent: 95,
      attemptsCount: 10,
      lastScore: 35,
      updatedAt: serverTimestamp(),
    })
  );

  // Changing totalQuestions denied
  await assertFails(
    progRef.update({
      totalQuestions: 50,
      bestScore: 33,
      bestPercent: 66,
      attemptsCount: 4,
      lastScore: 33,
      updatedAt: serverTimestamp(),
    })
  );

  // Forging bestScore without matching lastScore denied
  await assertFails(
    progRef.update({
      bestScore: 37,
      bestPercent: 100,
      attemptsCount: 4,
      lastScore: 20,
      updatedAt: serverTimestamp(),
    })
  );

  // Mutating createdAt denied
  await assertFails(
    progRef.update({
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  // Delete denied
  await assertFails(progRef.delete());
});

test("Bookmarks validate server timestamp and allow owner create/delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bmRef = aliceDb.collection("users").doc(ALICE_UID).collection("bookmarks").doc("physics_exam_2_q5");

  await assertFails(
    bmRef.set({
      userId: ALICE_UID,
      examId: "physics_exam_2",
      examTitle: "Physics Exam 2",
      questionNumber: 5,
      questionPreview: "Which statement is false about transformer?",
      createdAt: new Date(Date.now() - 60000),
    })
  );

  await assertSucceeds(
    bmRef.set({
      userId: ALICE_UID,
      examId: "physics_exam_2",
      examTitle: "Physics Exam 2",
      questionNumber: 5,
      questionPreview: "Which statement is false about transformer?",
      createdAt: serverTimestamp(),
    })
  );
  await assertSucceeds(bmRef.delete());
});

test("Shared explanation cache supports Biology F/H, binds cacheKey, blocks tamper, and allows admin delete", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  const valid = validExplanationPayload();
  await assertFails(unauthDb.collection("explanations").doc("bio_part_1_q2").get());
  await assertFails(unauthDb.collection("explanations").doc("bio_part_1_q2").set(valid));

  // Canonical key mismatch denied
  await assertFails(
    aliceDb.collection("explanations").doc("bio_part_1_q99").set(validExplanationPayload({ cacheKey: "bio_part_1_q99" }))
  );
  // Invalid subjectId denied
  await assertFails(
    aliceDb.collection("explanations").doc("bio_part_1_q2").set(validExplanationPayload({ subjectId: "civics" }))
  );
  // Invalid answer option 'Z' denied
  await assertFails(
    aliceDb.collection("explanations").doc("bio_part_1_q2").set(validExplanationPayload({ correctAnswer: "Z" }))
  );
  // Backdated createdAt denied
  await assertFails(
    aliceDb.collection("explanations").doc("bio_part_1_q2").set(validExplanationPayload({ createdAt: new Date(Date.now() - 60000) }))
  );

  // Standard answer and Biology F/H answers succeed
  await assertSucceeds(aliceDb.collection("explanations").doc("bio_part_1_q2").set(valid));
  await assertSucceeds(
    aliceDb.collection("explanations").doc("bio_part_4_q58").set(
      validExplanationPayload({
        cacheKey: "bio_part_4_q58",
        examId: "bio_part_4",
        questionNumber: 58,
        correctAnswer: "F",
      })
    )
  );
  await assertSucceeds(
    aliceDb.collection("explanations").doc("bio_part_4_q86").set(
      validExplanationPayload({
        cacheKey: "bio_part_4_q86",
        examId: "bio_part_4",
        questionNumber: 86,
        correctAnswer: "H",
      })
    )
  );

  await assertSucceeds(bobDb.collection("explanations").doc("bio_part_1_q2").get());
  await assertFails(bobDb.collection("explanations").get());
  await assertFails(
    bobDb.collection("explanations").doc("bio_part_1_q2").update({
      explanation: "Tampered text",
      updatedAt: serverTimestamp(),
    })
  );
  await assertFails(bobDb.collection("explanations").doc("bio_part_1_q2").delete());

  await assertSucceeds(adminDb.collection("explanations").get());
  await assertSucceeds(adminDb.collection("explanations").doc("bio_part_1_q2").delete());
});

test("User profile and admin access require exact server timestamp and verified admin claim", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "student@example.com",
    email_verified: true,
  }).firestore();
  const unverifiedAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  // Invalid grade rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice Student",
      phoneNumber: "0911223344",
      stream: "natural",
      grade: 13,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice Student",
      phoneNumber: "0911223344",
      stream: "natural",
      grade: 12,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      grade: 11,
      updatedAt: serverTimestamp(),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      userId: BOB_UID,
      updatedAt: serverTimestamp(),
    })
  );

  await assertFails(aliceDb.collection("users").get());
  await assertFails(unverifiedAdminDb.collection("users").get());
  await assertSucceeds(adminDb.collection("users").get());
});

function validReleasePayload(overrides = {}) {
  return {
    releaseId: "rel_1001",
    releaseTitle: "Week 1 Performance Release",
    totalRankedStudents: 2,
    isReleased: true,
    releasedBy: "admin_uid",
    releasedAt: serverTimestamp(),
    ...overrides,
  };
}

function validReportPayload(userId = ALICE_UID, releaseId = "rel_1001", overrides = {}) {
  return {
    userId,
    releaseId,
    releaseTitle: "Week 1 Performance Release",
    overallRank: 1,
    totalRankedStudents: 2,
    overallAveragePercent: 85,
    overallImprovementDelta: 12,
    chronologicalTrendDelta: 10,
    totalAttempts: 3,
    uniqueExamsCount: 2,
    reportJson: JSON.stringify({ subjects: [], exams: [], advice: [] }),
    releasedBy: "admin_uid",
    releasedAt: serverTimestamp(),
    ...overrides,
  };
}

test("Only verified admin can run collectionGroup attempts query", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const now = new Date();
    await ctx.firestore().collection("users").doc(ALICE_UID).collection("attempts").doc("att_1").set({
      userId: ALICE_UID,
      examId: "physics_exam_1",
      examTitle: "Physics Exam 1",
      subjectId: "physics",
      score: 50,
      totalQuestions: 65,
      correctCount: 50,
      wrongCount: 10,
      skippedCount: 5,
      durationSeconds: 1200,
      completedAt: now,
      updatedAt: now,
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const unverifiedAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertFails(unauthDb.collectionGroup("attempts").get());
  await assertFails(aliceDb.collectionGroup("attempts").get());
  await assertFails(unverifiedAdminDb.collectionGroup("attempts").get());
  await assertSucceeds(adminDb.collectionGroup("attempts").get());
});

test("analytics_release/current is writable only by verified admin and readable by signed-in users", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const unverifiedAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  // Unauth and non-admins cannot write or create other docs
  await assertFails(unauthDb.collection("analytics_release").doc("current").get());
  await assertFails(aliceDb.collection("analytics_release").doc("current").set(validReleasePayload({ releasedBy: ALICE_UID })));
  await assertFails(unverifiedAdminDb.collection("analytics_release").doc("current").set(validReleasePayload({ releasedBy: "spoof_uid" })));
  await assertFails(adminDb.collection("analytics_release").doc("other_doc").set(validReleasePayload()));

  // Verified admin creates and updates
  await assertSucceeds(adminDb.collection("analytics_release").doc("current").set(validReleasePayload()));
  await assertSucceeds(aliceDb.collection("analytics_release").doc("current").get());
  await assertFails(aliceDb.collection("analytics_release").get());
  await assertSucceeds(adminDb.collection("analytics_release").doc("current").update({
    isReleased: false,
    releasedAt: serverTimestamp(),
  }));

  // Deletes are always denied
  await assertFails(adminDb.collection("analytics_release").doc("current").delete());
});

test("Student reports are written only by verified admin, strictly private per student, and validated", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unverifiedAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const adminDb = testEnv.authenticatedContext("admin_uid", {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  const aliceReportRef = (db) => db.collection("users").doc(ALICE_UID).collection("reports").doc("rel_1001");

  // Non-admins cannot write
  await assertFails(aliceReportRef(aliceDb).set(validReportPayload(ALICE_UID, "rel_1001", { releasedBy: ALICE_UID })));
  await assertFails(aliceReportRef(unverifiedAdminDb).set(validReportPayload(ALICE_UID, "rel_1001", { releasedBy: "spoof_uid" })));

  // Validation rejects impossible ranks, percents, spoofed timestamp, or mismatched userId
  await assertFails(aliceReportRef(adminDb).set(validReportPayload(ALICE_UID, "rel_1001", { overallRank: 5, totalRankedStudents: 2 })));
  await assertFails(aliceReportRef(adminDb).set(validReportPayload(ALICE_UID, "rel_1001", { overallAveragePercent: 105 })));
  await assertFails(aliceReportRef(adminDb).set(validReportPayload(ALICE_UID, "rel_1001", { releasedAt: new Date(Date.now() - 60000) })));
  await assertFails(aliceReportRef(adminDb).set(validReportPayload(BOB_UID, "rel_1001")));

  // Admin writes valid report for Alice
  await assertSucceeds(aliceReportRef(adminDb).set(validReportPayload(ALICE_UID, "rel_1001")));

  // Alice reads her own report; Bob and unauthenticated cannot read or list
  await assertSucceeds(aliceReportRef(aliceDb).get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("reports").get());
  await assertFails(aliceReportRef(bobDb).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("reports").get());
  await assertFails(aliceReportRef(unauthDb).get());

  // Alice cannot tamper with or delete her own report
  await assertFails(aliceReportRef(aliceDb).update({ overallRank: 1, overallAveragePercent: 100, releasedAt: serverTimestamp() }));
  await assertFails(aliceReportRef(aliceDb).delete());
});

