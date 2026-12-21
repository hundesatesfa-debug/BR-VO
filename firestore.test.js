const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

test("Unauthenticated users cannot read or write attempts, progress, or bookmarks", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("attempts").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("progress").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("bookmarks").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("attempts").doc("att_1").set({
      userId: ALICE_UID,
      examId: "physics_exam_1",
      examTitle: "Physics Exam 1",
      subjectId: "physics",
      score: 50,
      totalQuestions: 65,
      correctCount: 50,
      wrongCount: 10,
      skippedCount: 5,
      durationSeconds: 1800,
      completedAt: past,
      updatedAt: past,
    })
  );
});

test("Owner can create, list, and delete valid exam attempts matching Kotlin payload", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 2000);
  const ref = aliceDb.collection("users").doc(ALICE_UID).collection("attempts").doc("att_1");

  await assertSucceeds(
    ref.set({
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
      completedAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("attempts").get());
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("attempts").doc("att_bad").set({
      id: "att_bad",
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
      completedAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("attempts").doc("att_future").set({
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
      completedAt: new Date(Date.now() + 60000),
      updatedAt: past,
    })
  );
  await assertSucceeds(ref.delete());
});

test("Cross-user isolation blocks Bob from reading or writing Alice data", async () => {
  const past = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).collection("progress").doc("physics_exam_1").set({
      userId: ALICE_UID,
      examId: "physics_exam_1",
      bestScore: 60,
      totalQuestions: 65,
      bestPercent: 92,
      attemptsCount: 2,
      lastScore: 60,
      createdAt: past,
      updatedAt: past,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("progress").doc("physics_exam_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("progress").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("progress").doc("physics_exam_1").update({
      bestScore: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Owner can create/update exam progress and toggle bookmarks with immutable checks", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const progRef = aliceDb.collection("users").doc(ALICE_UID).collection("progress").doc("physics_exam_2");

  await assertSucceeds(
    progRef.set({
      userId: ALICE_UID,
      examId: "physics_exam_2",
      bestScore: 28,
      totalQuestions: 37,
      bestPercent: 76,
      attemptsCount: 1,
      lastScore: 28,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    progRef.update({
      bestScore: 33,
      bestPercent: 89,
      attemptsCount: 2,
      lastScore: 33,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    progRef.update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  const bmRef = aliceDb.collection("users").doc(ALICE_UID).collection("bookmarks").doc("physics_exam_2_q5");
  await assertSucceeds(
    bmRef.set({
      userId: ALICE_UID,
      examId: "physics_exam_2",
      examTitle: "Physics Exam 2",
      questionNumber: 5,
      questionPreview: "Which statement is false about transformer?",
      createdAt: created,
    })
  );
  await assertSucceeds(bmRef.delete());
});
