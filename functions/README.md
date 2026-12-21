# BR@VO Server-Verified Exam Grading Backend

This directory contains the production Cloud Function (`gradeExamSubmission`) that moves exam grading and score recording off the Android client onto a trusted Firebase backend.

> **Important status note**: Cloud Functions deployment requires the Firebase **Blaze** (pay-as-you-go) plan and cannot be executed from this Android build sandbox. Until you deploy these functions, the live `firestore.rules` enforces immutable attempts, monotonic progress, exact server timestamps, and strict arithmetic/percent checks on client writes.

## Deployment Steps

1. Install dependencies:
   ```bash
   cd functions && npm install
   ```
2. Seed the server-only `/exam_answer_keys/{examId}` collection using a service account:
   ```bash
   export GOOGLE_APPLICATION_CREDENTIALS=/path/to/serviceAccountKey.json
   export FIRESTORE_DATABASE_ID=ai-studio-android-apex12ex-57584956-0098-44c4-8180-7b2a01be45c2
   node seed-answer-keys.js
   ```
3. Deploy the Cloud Function:
   ```bash
   firebase deploy --only functions
   ```
4. Update the Android app (`ProgressRepository`) to call `Firebase.functions.getHttpsCallable("gradeExamSubmission")` with `{ examId, selectedAnswers, durationSeconds }` (never passing client-computed scores).
5. Switch Firestore rules to strict server-only grading mode:
   ```bash
   cp firestore.rules.functions-mode firestore.rules
   firebase deploy --only firestore:rules
   ```

Once step 5 is complete, direct client writes to `/users/{userId}/attempts/*` and `/users/{userId}/progress/*` are completely disabled.
