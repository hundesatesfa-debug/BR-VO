/**
 * Trusted server-side exam grading Cloud Function for BR@VO.
 *
 * Security guarantees when deployed alongside firestore.rules.functions-mode:
 *  - Requires authenticated Firebase user (request.auth.uid).
 *  - Enforces Firebase App Check (enforceAppCheck: true) to block spoofed clients.
 *  - Never accepts scores, correctCount, wrongCount, or skippedCount from the client.
 *  - Loads the authoritative answer key from /exam_answer_keys/{examId} (server-only).
 *  - Validates examId, submitted answers map, and durationSeconds strictly.
 *  - Grades every question on the server and writes both the immutable attempt record
 *    and monotonic progress summary inside a single atomic Firestore transaction.
 */

const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");

initializeApp();

const DATABASE_ID =
  process.env.FIRESTORE_DATABASE_ID ||
  "ai-studio-android-apex12ex-57584956-0098-44c4-8180-7b2a01be45c2";

const VALID_ID_RE = /^[a-zA-Z0-9_-]{1,64}$/;
const VALID_SUBJECTS = new Set(["physics", "biology", "geography"]);
const VALID_OPTIONS = new Set(["A", "B", "C", "D", "E", "F", "G", "H"]);

exports.gradeExamSubmission = onCall(
  {
    enforceAppCheck: true,
    cors: false,
    maxInstances: 10,
    timeoutSeconds: 30,
  },
  async (request) => {
    if (!request.auth || !request.auth.uid) {
      throw new HttpsError("unauthenticated", "Sign in with Google to submit an exam.");
    }

    const uid = request.auth.uid;
    const data = request.data || {};
    const examId = typeof data.examId === "string" ? data.examId.trim() : "";
    const durationRaw = data.durationSeconds;
    const submittedAnswers = data.selectedAnswers;

    if (!VALID_ID_RE.test(examId)) {
      throw new HttpsError("invalid-argument", "Invalid examId.");
    }

    if (
      typeof durationRaw !== "number" ||
      !Number.isInteger(durationRaw) ||
      durationRaw < 0 ||
      durationRaw > 86400
    ) {
      throw new HttpsError("invalid-argument", "Invalid durationSeconds.");
    }

    if (
      submittedAnswers === null ||
      typeof submittedAnswers !== "object" ||
      Array.isArray(submittedAnswers)
    ) {
      throw new HttpsError("invalid-argument", "selectedAnswers must be an object map.");
    }

    const submittedEntries = Object.entries(submittedAnswers);
    if (submittedEntries.length > 200) {
      throw new HttpsError("invalid-argument", "Too many submitted answers.");
    }

    const normalizedAnswers = {};
    for (const [rawNum, rawChoice] of submittedEntries) {
      const qNum = Number(rawNum);
      if (!Number.isInteger(qNum) || qNum < 1 || qNum > 200) {
        throw new HttpsError("invalid-argument", `Invalid question number: ${rawNum}`);
      }
      if (typeof rawChoice !== "string") {
        throw new HttpsError("invalid-argument", `Invalid option type for Q${qNum}`);
      }
      const letter = rawChoice.trim().toUpperCase();
      if (letter.length > 0 && !VALID_OPTIONS.has(letter)) {
        throw new HttpsError("invalid-argument", `Invalid option '${letter}' for Q${qNum}`);
      }
      if (letter.length > 0) {
        normalizedAnswers[String(qNum)] = letter;
      }
    }

    const db = getFirestore(DATABASE_ID);
    const keySnap = await db.collection("exam_answer_keys").doc(examId).get();
    if (!keySnap.exists) {
      throw new HttpsError("not-found", "Official answer key not found for this exam.");
    }

    const keyDoc = keySnap.data();
    const subjectId = typeof keyDoc.subjectId === "string" ? keyDoc.subjectId : "";
    const examTitle = typeof keyDoc.examTitle === "string" ? keyDoc.examTitle.slice(0, 120) : examId;
    const answerMap = keyDoc.answers;

    if (!VALID_SUBJECTS.has(subjectId) || !answerMap || typeof answerMap !== "object") {
      throw new HttpsError("internal", "Answer key document is malformed.");
    }

    const keyEntries = Object.entries(answerMap).filter(
      ([, expected]) => typeof expected === "string" && expected.trim().length > 0
    );
    const totalQuestions = keyEntries.length;
    if (totalQuestions < 1 || totalQuestions > 200) {
      throw new HttpsError("internal", "Answer key question count out of bounds.");
    }

    let correctCount = 0;
    let wrongCount = 0;
    let skippedCount = 0;

    for (const [qNum, rawExpected] of keyEntries) {
      const expected = rawExpected.trim().toUpperCase();
      const picked = normalizedAnswers[qNum];
      if (!picked) {
        skippedCount += 1;
      } else if (picked === expected) {
        correctCount += 1;
      } else {
        wrongCount += 1;
      }
    }

    const score = correctCount;
    const percent = Math.min(100, Math.max(0, Math.round((score / totalQuestions) * 100)));

    const userRef = db.collection("users").doc(uid);
    const attemptRef = userRef.collection("attempts").doc();
    const progressRef = userRef.collection("progress").doc(examId);

    const txResult = await db.runTransaction(async (tx) => {
      const existingProgressSnap = await tx.get(progressRef);
      const now = FieldValue.serverTimestamp();

      tx.set(attemptRef, {
        userId: uid,
        examId,
        examTitle,
        subjectId,
        score,
        totalQuestions,
        correctCount,
        wrongCount,
        skippedCount,
        durationSeconds: durationRaw,
        completedAt: now,
        updatedAt: now,
      });

      let bestScore = score;
      let bestPercent = percent;
      let attemptsCount = 1;

      if (!existingProgressSnap.exists) {
        tx.set(progressRef, {
          userId: uid,
          examId,
          bestScore,
          totalQuestions,
          bestPercent,
          attemptsCount,
          lastScore: score,
          createdAt: now,
          updatedAt: now,
        });
      } else {
        const prev = existingProgressSnap.data() || {};
        const prevBest = Number.isInteger(prev.bestScore) ? prev.bestScore : 0;
        const prevBestPercent = Number.isInteger(prev.bestPercent) ? prev.bestPercent : 0;
        const prevAttempts = Number.isInteger(prev.attemptsCount) ? prev.attemptsCount : 0;

        bestScore = Math.min(totalQuestions, Math.max(prevBest, score));
        bestPercent = Math.min(100, Math.max(prevBestPercent, percent));
        attemptsCount = Math.min(10000, prevAttempts + 1);

        tx.update(progressRef, {
          bestScore,
          totalQuestions,
          bestPercent,
          attemptsCount,
          lastScore: score,
          updatedAt: now,
        });
      }

      return { bestScore, bestPercent, attemptsCount };
    });

    return {
      attemptId: attemptRef.id,
      examId,
      examTitle,
      subjectId,
      score,
      totalQuestions,
      correctCount,
      wrongCount,
      skippedCount,
      percent,
      bestScore: txResult.bestScore,
      bestPercent: txResult.bestPercent,
      attemptsCount: txResult.attemptsCount,
      durationSeconds: durationRaw,
    };
  }
);
