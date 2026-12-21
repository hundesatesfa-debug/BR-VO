/**
 * One-time admin script to seed official answer keys from bundled exam JSON assets
 * into the server-only /exam_answer_keys/{examId} Firestore collection.
 *
 * Usage:
 *   export GOOGLE_APPLICATION_CREDENTIALS=/path/to/serviceAccountKey.json
 *   export FIRESTORE_DATABASE_ID=ai-studio-android-apex12ex-57584956-0098-44c4-8180-7b2a01be45c2
 *   node seed-answer-keys.js
 */

const fs = require("node:fs");
const path = require("node:path");
const { initializeApp } = require("firebase-admin/app");
const { getFirestore, FieldValue } = require("firebase-admin/firestore");

const DATABASE_ID =
  process.env.FIRESTORE_DATABASE_ID ||
  "ai-studio-android-apex12ex-57584956-0098-44c4-8180-7b2a01be45c2";

const ASSETS_DIR = path.resolve(__dirname, "../app/src/main/assets");

const ASSET_FILES = [
  { file: "physics_exams.json", defaultSubjectId: "physics" },
  { file: "biology_exams.json", defaultSubjectId: "biology" },
  { file: "geography_exams.json", defaultSubjectId: "geography" },
];

async function main() {
  initializeApp();
  const db = getFirestore(DATABASE_ID);
  let batch = db.batch();
  let count = 0;

  for (const { file, defaultSubjectId } of ASSET_FILES) {
    const filePath = path.join(ASSETS_DIR, file);
    const parsed = JSON.parse(fs.readFileSync(filePath, "utf8"));
    const exams = Array.isArray(parsed) ? parsed : parsed.exams || [];

    for (const exam of exams) {
      const examId = String(exam.id || "").trim();
      const examTitle = String(exam.title || examId).trim().slice(0, 120);
      const subjectId = String(exam.subjectId || defaultSubjectId).trim() || defaultSubjectId;
      const questions = Array.isArray(exam.questions) ? exam.questions : [];
      const answers = {};

      for (const q of questions) {
        const num = Number(q.number);
        const correct = String(q.correctAnswer || "").trim().toUpperCase();
        if (Number.isInteger(num) && num >= 1 && num <= 200 && correct.length > 0) {
          answers[String(num)] = correct;
        }
      }

      const ref = db.collection("exam_answer_keys").doc(examId);
      batch.set(ref, {
        examId,
        examTitle,
        subjectId,
        totalQuestions: Object.keys(answers).length,
        answers,
        updatedAt: FieldValue.serverTimestamp(),
      });
      count += 1;

      if (count % 400 === 0) {
        await batch.commit();
        batch = db.batch();
      }
    }
  }

  if (count % 400 !== 0) {
    await batch.commit();
  }

  console.log(`Seeded ${count} official exam answer keys into ${DATABASE_ID}.`);
}

main().catch((err) => {
  console.error("Failed to seed answer keys:", err);
  process.exit(1);
});
