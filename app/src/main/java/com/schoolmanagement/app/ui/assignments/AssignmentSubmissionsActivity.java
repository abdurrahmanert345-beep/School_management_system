package com.schoolmanagement.app.ui.assignments;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.Timestamp;

import com.schoolmanagement.app.R;
import com.schoolmanagement.app.ui.common.ImageStorage;
import com.schoolmanagement.app.ui.components.SchoolCard;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

public class AssignmentSubmissionsActivity extends AppCompatActivity {
    private FirebaseFirestore db;
    private LinearLayout content;
    private LinearLayout submissionsList;
    private TextView submissionsHeading;
    private String classId;
    private String assignmentId;
    private DocumentSnapshot assignment;
    private ListenerRegistration submissionsListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_assignment_submissions);
        db = FirebaseFirestore.getInstance();
        content = findViewById(R.id.assignmentSubmissionsContent);
        MaterialToolbar toolbar = findViewById(R.id.assignmentSubmissionsToolbar);
        toolbar.setTitle("Assignment Details");
        toolbar.setNavigationOnClickListener(v -> finish());
        classId = getIntent().getStringExtra("classId");
        assignmentId = getIntent().getStringExtra("assignmentId");

        if (TextUtils.isEmpty(classId) || TextUtils.isEmpty(assignmentId)) {
            showMessage("Assignment details are unavailable.");
            return;
        }
        showLoading();
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (TextUtils.isEmpty(classId) || TextUtils.isEmpty(assignmentId)) return;
        if (assignment == null) loadAssignment();
        else attachSubmissionsListener();
    }

    @Override
    protected void onStop() {
        removeSubmissionsListener();
        super.onStop();
    }

    private void loadAssignment() {
        db.collection("assignments").document(assignmentId).get()
                .addOnSuccessListener(document -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (!document.exists() || !classId.equals(document.getString("classId"))) {
                        showMessage("Assignment is unavailable for this class.");
                        return;
                    }
                    assignment = document;
                    content.removeAllViews();
                    renderAssignmentHeader();
                    createSubmissionsSection();
                    attachSubmissionsListener();
                })
                .addOnFailureListener(error -> {
                    if (!isFinishing()) {
                        showMessage("Could not load assignment: " + error.getMessage());
                    }
                });
    }

    private void renderAssignmentHeader() {
        MaterialCardView card = new SchoolCard(
                this, 0xFFF4F0FF, 0xFFE0D6FF, 18, 2);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.setMargins(dp(2), dp(2), dp(2), dp(12));
        content.addView(card, cardParams);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(13), dp(12), dp(13), dp(12));
        card.addView(body);

        LinearLayout summary = new LinearLayout(this);
        summary.setGravity(android.view.Gravity.CENTER_VERTICAL);
        body.addView(summary);

        ImageView assignmentIcon = new ImageView(this);
        GradientDrawable iconBackground = new GradientDrawable();
        iconBackground.setColor(0xFF743DE0);
        iconBackground.setCornerRadius(dp(12));
        assignmentIcon.setBackground(iconBackground);
        assignmentIcon.setImageResource(R.drawable.ic_assignment);
        assignmentIcon.setColorFilter(0xFFFFFFFF);
        assignmentIcon.setPadding(dp(9), dp(9), dp(9), dp(9));
        summary.addView(assignmentIcon, new LinearLayout.LayoutParams(dp(46), dp(46)));

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams labelsParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        labelsParams.setMarginStart(dp(12));
        summary.addView(labels, labelsParams);

        TextView title = new TextView(this);
        title.setText(safe(assignment.getString("title"), "Assignment"));
        title.setTextColor(getColor(R.color.text_primary));
        title.setTextSize(17);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setMaxLines(2);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        labels.addView(title);

        String subjectValue = safe(assignment.getString("subject"), "");
        if (!subjectValue.isEmpty()) {
            TextView subject = new TextView(this);
            subject.setText(subjectValue);
            subject.setTextColor(getColor(R.color.text_secondary));
            subject.setTextSize(13);
            LinearLayout.LayoutParams subjectParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            subjectParams.topMargin = dp(2);
            labels.addView(subject, subjectParams);
        }

        LinearLayout dueRow = new LinearLayout(this);
        dueRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams dueRowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dueRowParams.topMargin = dp(12);
        body.addView(dueRow, dueRowParams);

        ImageView calendar = new ImageView(this);
        calendar.setImageResource(R.drawable.ic_calendar);
        calendar.setColorFilter(getColor(R.color.results_purple));
        dueRow.addView(calendar, new LinearLayout.LayoutParams(dp(17), dp(17)));

        TextView due = new TextView(this);
        due.setText("Due: " + dueDateText());
        due.setTextColor(getColor(R.color.text_primary));
        due.setTextSize(12);
        due.setMaxLines(1);
        due.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams dueParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        dueParams.setMarginStart(dp(7));
        dueRow.addView(due, dueParams);
    }

    private void createSubmissionsSection() {
        LinearLayout header = new LinearLayout(this);
        header.setGravity(android.view.Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams headerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        headerParams.setMargins(dp(2), dp(1), dp(2), dp(6));
        content.addView(header, headerParams);

        submissionsHeading = new TextView(this);
        submissionsHeading.setText("Submissions (0)");
        submissionsHeading.setTextColor(getColor(R.color.text_primary));
        submissionsHeading.setTextSize(18);
        submissionsHeading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        header.addView(submissionsHeading);

        submissionsList = new LinearLayout(this);
        submissionsList.setOrientation(LinearLayout.VERTICAL);
        content.addView(submissionsList, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void attachSubmissionsListener() {
        if (submissionsListener != null || assignment == null) return;
        submissionsListener = db.collection("submissions")
                .whereEqualTo("classId", classId)
                .whereEqualTo("assignmentId", assignmentId)
                .addSnapshotListener((snapshot, error) -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (error != null) {
                        showMessage("Could not load submissions: " + error.getMessage());
                        return;
                    }
                    List<DocumentSnapshot> submissions = snapshot == null
                            ? new ArrayList<>() : new ArrayList<>(snapshot.getDocuments());
                    Collections.sort(submissions, (left, right) ->
                            studentName(left).compareToIgnoreCase(studentName(right)));
                    loadStudentPhotos(submissions);
                });
    }

    private void loadStudentPhotos(List<DocumentSnapshot> submissions) {
        if (submissions.isEmpty()) {
            renderSubmissions(submissions, Collections.emptyMap());
            return;
        }
        db.collection("class_members").whereEqualTo("classId", classId).get()
                .addOnSuccessListener(members -> {
                    if (isFinishing() || isDestroyed()) return;
                    Map<String, String> photos = new HashMap<>();
                    for (DocumentSnapshot member : members.getDocuments()) {
                        String studentId = member.getString("studentId");
                        String image = member.getString("studentProfileImageBase64");
                        if (!TextUtils.isEmpty(studentId) && !TextUtils.isEmpty(image)) {
                            photos.put(studentId, image);
                        }
                    }
                    renderSubmissions(submissions, photos);
                })
                .addOnFailureListener(error -> {
                    if (isFinishing() || isDestroyed()) return;
                    android.widget.Toast.makeText(this,
                            "Could not load student photos: " + error.getMessage(),
                            android.widget.Toast.LENGTH_LONG).show();
                    renderSubmissions(submissions, Collections.emptyMap());
                });
    }

    private void renderSubmissions(
            List<DocumentSnapshot> submissions, Map<String, String> studentPhotos) {
        if (submissionsList == null || submissionsHeading == null) return;
        submissionsList.removeAllViews();
        submissionsHeading.setText("Submissions (" + submissions.size() + ")");
        if (submissions.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No submissions yet.");
            empty.setTextColor(getColor(R.color.text_secondary));
            empty.setTextSize(13);
            empty.setPadding(dp(4), dp(10), dp(4), dp(10));
            submissionsList.addView(empty);
            return;
        }
        for (DocumentSnapshot submission : submissions) {
            addSubmissionRow(submission, studentPhotos);
        }
    }

    private void addSubmissionRow(
            DocumentSnapshot submission, Map<String, String> studentPhotos) {
        MaterialCardView card = new SchoolCard(
                this, getColor(R.color.surface), 0xFFE4DEEF, 16, 1);
        card.setClickable(true);
        card.setFocusable(true);
        card.setRippleColor(ColorStateList.valueOf(0x1F5B21B6));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.setMargins(dp(1), dp(3), dp(1), dp(8));
        submissionsList.addView(card, cardParams);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(10), dp(10), dp(10));
        row.setMinimumHeight(dp(68));
        card.addView(row);

        ImageView avatar = new ImageView(this);
        GradientDrawable avatarBackground = new GradientDrawable();
        avatarBackground.setShape(GradientDrawable.OVAL);
        avatarBackground.setColor(0xFFEDE7FA);
        avatar.setBackground(avatarBackground);
        avatar.setClipToOutline(true);
        row.addView(avatar, new LinearLayout.LayoutParams(dp(46), dp(46)));
        avatar.setColorFilter(getColor(R.color.results_purple));
        String studentId = submission.getString("studentId");
        String image = studentPhotos.get(studentId);
        ImageStorage.showImage(avatar, image, R.drawable.ic_profile);

        TextView name = new TextView(this);
        name.setText(studentName(submission));
        name.setTextColor(getColor(R.color.text_primary));
        name.setTextSize(15);
        name.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        name.setMaxLines(1);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        nameParams.setMarginStart(dp(9));
        row.addView(name, nameParams);

        TextView arrow = new TextView(this);
        arrow.setText("›");
        arrow.setTextColor(getColor(R.color.results_purple));
        arrow.setTextSize(26);
        arrow.setGravity(android.view.Gravity.CENTER);
        LinearLayout.LayoutParams arrowParams = new LinearLayout.LayoutParams(
                dp(28), ViewGroup.LayoutParams.MATCH_PARENT);
        row.addView(arrow, arrowParams);
        card.setOnClickListener(v -> openSubmissionDetails(submission));
    }

    private void openSubmissionDetails(DocumentSnapshot submission) {
        Intent intent = new Intent(this, TeacherSubmissionDetailsActivity.class);
        intent.putExtra("assignmentTitle", safe(assignment.getString("title"), "Assignment"));
        intent.putExtra("studentName", studentName(submission));
        intent.putExtra("answerText", safe(submission.getString("answerText"),
                "No written answer was submitted."));
        Timestamp submittedAt = submission.getTimestamp("submittedAt");
        if (submittedAt != null) {
            SimpleDateFormat format = new SimpleDateFormat("dd MMM yyyy - h:mm a", Locale.US);
            format.setTimeZone(TimeZone.getTimeZone("Asia/Karachi"));
            intent.putExtra("submittedAt", format.format(submittedAt.toDate()));
        }
        startActivity(intent);
    }

    private String dueDateText() {
        Timestamp dueAt = assignment.getTimestamp("dueAt");
        if (dueAt != null) {
            SimpleDateFormat format = new SimpleDateFormat(
                    "dd MMM yyyy · hh:mm a", Locale.US);
            format.setTimeZone(TimeZone.getTimeZone("Asia/Karachi"));
            return format.format(dueAt.toDate());
        }
        return safe(assignment.getString("dueDate"), "Not specified");
    }

    private String studentName(DocumentSnapshot submission) {
        return safe(submission.getString("studentName"),
                safe(submission.getString("studentId"), "Student"));
    }

    private String safe(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value;
    }

    private void showLoading() {
        content.removeAllViews();
        ProgressBar loading = new ProgressBar(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(36), dp(36));
        params.gravity = android.view.Gravity.CENTER_HORIZONTAL;
        params.topMargin = dp(20);
        content.addView(loading, params);
    }

    private void showMessage(String message) {
        content.removeAllViews();
        TextView error = new TextView(this);
        error.setText(message);
        error.setTextColor(getColor(R.color.text_secondary));
        error.setTextSize(14);
        error.setPadding(dp(8), dp(16), dp(8), dp(16));
        content.addView(error, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void removeSubmissionsListener() {
        if (submissionsListener != null) {
            submissionsListener.remove();
            submissionsListener = null;
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
