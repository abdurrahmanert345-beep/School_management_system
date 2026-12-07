# Free Firebase setup

## One-time setup

1. Install the Firebase CLI and sign in with an account that can administer the project.
2. Select the Firebase project used by `app/google-services.json`:

   ```powershell
   firebase login
   firebase use --add
   ```

3. In Firebase Console, enable Email/Password under Authentication.
4. Create a Cloud Firestore database in production mode. Choose a location near your users; the database location cannot be changed later.
5. Create `teacher_signup_codes/{CODE}` in Firestore with only the boolean field `active: true`. Use an uppercase, hard-to-guess document ID and share it only with authorized teachers; do not put the code in the Android app.

## Free-plan behavior

- File attachments are not uploaded to Firebase Storage. Firebase Storage requires Blaze for bucket access; use an external resource link (for example, a shared Google Drive link) for study materials instead.
- Profile pictures and class logos are JPEG-compressed and resized in the app, then stored as Base64 strings in the existing user and class documents. Firestore rules limit each image field to 450,000 Base64 characters; no Firebase Storage or paid service is used.
- Assignment deadlines are stored as Firestore `Timestamp` values in `dueAt`. New student submissions and resubmissions are rejected by Firestore rules after that timestamp. Older assignments are upgraded from their existing `dueDate` value when a teacher opens the class Assignments tab; students should not submit these assignments until the teacher has opened that tab and the deadline has been upgraded.

## Deploy Firestore rules and indexes

Attendance uses the existing `attendance` collection for one record per student and
date. Record IDs are deterministic (`classId_studentId_YYYY-MM-DD`), so editing a
date updates the existing records. A matching `attendance_sessions` document
(`classId_YYYY-MM-DD`) records the session state. Session documents are first
written as `saving` and changed to `complete` only after all student records save;
this lets the student view hide partially written sessions. Session documents
contain class/date/status metadata, not attendance counts or student records.
Attendance records use Firestore timestamps for `savedAt` and `updatedAt`; the
date boundary and 7:00 AM opening time are calculated in `Asia/Karachi`. Student
attendance queries are constrained to their own UID.

Class results are stored in `results/{resultId}` with individual marks in
`results/{resultId}/marks/{studentId}`. Each result is written as a draft while
its marks are saved in bounded batches, then published only after every batch
succeeds. Editing a result reuses its result and student document IDs. Students
can query published results for their active classes and read only their own
mark document; teachers can manage results only for classes they own.
Percentages are calculated from obtained and total marks when displayed; no
letter-grade scale is stored. The results list requires the `classId` + `status`
composite index, and teacher assignment submission details require the
`classId` + `assignmentId` submissions index declared in
`firestore.indexes.json`.

Deploy the updated rules before using attendance or results. Existing attendance
records remain readable and are not deleted by the new workflow. The student
attendance history screen lists published attendance records only; dates without
a published session are not included in that list.

These Firestore resources do not require enabling paid Cloud Functions or Storage:

```powershell
Set-Location C:\Users\nn\SchoolManagementSystem
firebase login
firebase deploy --only firestore --project school-management-app-c906d
```

Firebase plan references: [pricing plans](https://firebase.google.com/docs/projects/billing/firebase-pricing-plans), [Cloud Functions billing requirement](https://firebase.google.com/docs/functions/faq-and-troubleshooting), and [Cloud Storage billing changes](https://firebase.google.com/docs/storage/faqs-storage-changes-announced-sept-2024).
