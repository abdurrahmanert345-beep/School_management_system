package com.schoolmanagement.app.ui.assignments;

import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.inputmethod.InputMethodManager;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.Timestamp;

import com.schoolmanagement.app.R;
import com.schoolmanagement.app.ui.components.SchoolCard;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

public class StudentAssignmentDetailsActivity extends AppCompatActivity {
    private FirebaseFirestore db;
    private LinearLayout content;
    private String classId;
    private String assignmentId;
    private String studentId;
    private DocumentSnapshot assignment;
    private DocumentSnapshot submission;
    private TextInputLayout answerLayout;
    private TextInputEditText answerInput;
    private MaterialButton submitButton;
    private boolean submitting;
    private final Handler deadlineHandler = new Handler(Looper.getMainLooper());
    private final Runnable deadlineCheck = new Runnable() {
        @Override
        public void run() {
            refreshDeadlineState();
            scheduleDeadlineCheck();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_student_assignment_details);
        db = FirebaseFirestore.getInstance();
        content = findViewById(R.id.studentAssignmentDetailsContent);
        classId = getIntent().getStringExtra("classId");
        assignmentId = getIntent().getStringExtra("assignmentId");
        studentId = FirebaseAuth.getInstance().getUid();

        MaterialToolbar toolbar = findViewById(R.id.studentAssignmentDetailsToolbar);
        toolbar.setTitle("Assignment Details");
        toolbar.setNavigationOnClickListener(v -> finish());

        if (TextUtils.isEmpty(classId) || TextUtils.isEmpty(assignmentId)
                || TextUtils.isEmpty(studentId)) {
            showMessage("Assignment details are unavailable. Sign in again and reopen it.");
            return;
        }
        showLoading();
        loadAssignment();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshDeadlineState();
        scheduleDeadlineCheck();
    }

    @Override
    protected void onPause() {
        deadlineHandler.removeCallbacks(deadlineCheck);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        deadlineHandler.removeCallbacks(deadlineCheck);
        super.onDestroy();
    }

    private void loadAssignment() {
        db.collection("assignments").document(assignmentId).get()
                .addOnSuccessListener(document -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (!document.exists() || !classId.equals(document.getString("classId"))) {
                        showMessage("This assignment is unavailable for the selected class.");
                        return;
                    }
                    assignment = document;
                    db.collection("submissions").document(studentId + "_" + assignmentId).get()
                            .addOnSuccessListener(existing -> {
                                if (isFinishing() || isDestroyed()) return;
                                submission = existing;
                                renderAssignment();
                            })
                            .addOnFailureListener(error -> {
                                if (!isFinishing()) {
                                    showMessage("Could not load your submission: "
                                            + error.getMessage());
                                }
                            });
                })
                .addOnFailureListener(error -> {
                    if (!isFinishing()) {
                        showMessage("Could not load assignment: " + error.getMessage());
                    }
                });
    }

    private void renderAssignment() {
        content.removeAllViews();
        addAssignmentHeader();
        addSectionHeading("Instructions");
        addInstructionsCard();
        addSectionHeading("Your Submission");
        addSubmissionStatus();
        addAnswerInput();
        addResourceButton();
        addSubmitButton();
        addBookIllustration();
        refreshDeadlineState();
        scheduleDeadlineCheck();
    }

    private void addAssignmentHeader() {
        MaterialCardView card = new SchoolCard(
                this, 0xFFFFFFFF, 0xFFE2D9FF, 20, 2);
        addContentCard(card, 0, 0, 0, 12);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(13), dp(12), dp(13), dp(12));
        card.addView(body);

        LinearLayout summary = new LinearLayout(this);
        summary.setGravity(Gravity.CENTER_VERTICAL);
        body.addView(summary);

        LinearLayout iconContainer = new LinearLayout(this);
        iconContainer.setGravity(Gravity.CENTER);
        GradientDrawable iconBackground = new GradientDrawable();
        iconBackground.setShape(GradientDrawable.OVAL);
        iconBackground.setColor(0xFFEDE7FF);
        iconContainer.setBackground(iconBackground);
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_assignment);
        icon.setColorFilter(0xFF5522D4);
        iconContainer.addView(icon, new LinearLayout.LayoutParams(dp(34), dp(34)));
        summary.addView(iconContainer, new LinearLayout.LayoutParams(dp(64), dp(64)));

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
        labels.addView(title);

        String subjectText = safe(assignment.getString("subject"), "");
        if (subjectText.isEmpty()) {
            subjectText = safe(getIntent().getStringExtra("classSubject"), "");
        }
        if (!subjectText.isEmpty()) {
            TextView subject = new TextView(this);
            subject.setText(subjectText);
            subject.setTextColor(0xFF493A92);
            subject.setTextSize(14);
            LinearLayout.LayoutParams subjectParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            subjectParams.topMargin = dp(2);
            labels.addView(subject, subjectParams);
        }

        LinearLayout dueRow = new LinearLayout(this);
        dueRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams dueRowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dueRowParams.topMargin = dp(9);
        body.addView(dueRow, dueRowParams);

        ImageView calendar = new ImageView(this);
        calendar.setImageResource(R.drawable.ic_calendar);
        calendar.setColorFilter(getColor(R.color.results_purple));
        dueRow.addView(calendar, new LinearLayout.LayoutParams(dp(19), dp(19)));
        TextView due = new TextView(this);
        due.setText("Due: " + dueDateText());
        due.setTextColor(getColor(R.color.text_primary));
        due.setTextSize(13);
        LinearLayout.LayoutParams dueParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dueParams.setMarginStart(dp(8));
        dueRow.addView(due, dueParams);
    }

    private void addSectionHeading(String text) {
        TextView heading = new TextView(this);
        heading.setText(text);
        heading.setTextColor(getColor(R.color.text_primary));
        heading.setTextSize(18);
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(dp(3), dp(3), dp(3), dp(7));
        content.addView(heading, params);
    }

    private void addInstructionsCard() {
        MaterialCardView card = new SchoolCard(
                this, 0xFFECE5FF, 0xFFD8CCFF, 15, 2);
        addContentCard(card, 2, 0, 2, 13);
        TextView instructions = new TextView(this);
        instructions.setText(safe(assignment.getString("instructions"),
                "No instructions were added."));
        instructions.setTextColor(0xFF261852);
        instructions.setTextSize(14);
        instructions.setLineSpacing(dp(3), 1f);
        instructions.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.addView(instructions);
    }

    private void addSubmissionStatus() {
        if (submission == null || !submission.exists()) return;
        addInfoCard("Answer submitted", 0xFFE2F6EC, 0xFFC9EBDD, 0xFF176B49);
    }

    private void addAnswerInput() {
        answerLayout = new TextInputLayout(this);
        answerLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        answerLayout.setBoxBackgroundColor(0xFFFFFFFF);
        answerLayout.setBoxCornerRadii(dp(16), dp(16), dp(16), dp(16));
        answerLayout.setBoxStrokeColor(getColor(R.color.results_purple));
        answerLayout.setHint("Type your answer here...");
        answerLayout.setCounterEnabled(true);
        answerLayout.setCounterMaxLength(2000);

        answerInput = new TextInputEditText(this);
        answerInput.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        answerInput.setMinLines(4);
        answerInput.setMaxLines(6);
        answerInput.setGravity(Gravity.TOP | Gravity.START);
        answerInput.setTextSize(15);
        answerInput.setFilters(new InputFilter[]{new InputFilter.LengthFilter(2000)});
        if (submission != null && submission.exists()) {
            answerInput.setText(submission.getString("answerText"));
        }
        answerLayout.addView(answerInput);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(dp(2), 0, dp(2), dp(11));
        content.addView(answerLayout, params);

    }

    private void addResourceButton() {
        String url = assignment.getString("externalResourceUrl");
        if (TextUtils.isEmpty(url)) return;
        MaterialButton resourceButton = new MaterialButton(this);
        resourceButton.setText("Open Resource");
        resourceButton.setTextColor(getColor(R.color.results_purple));
        resourceButton.setAllCaps(false);
        resourceButton.setStrokeColorResource(R.color.results_purple);
        resourceButton.setStrokeWidth(dp(1));
        resourceButton.setBackgroundTintList(android.content.res.ColorStateList.valueOf(
                0xFFFFFFFF));
        resourceButton.setOnClickListener(v -> openResource(url));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        params.setMargins(dp(2), 0, dp(2), dp(9));
        content.addView(resourceButton, params);
    }

    private void addSubmitButton() {
        submitButton = new MaterialButton(this);
        submitButton.setText(submissionButtonLabel());
        submitButton.setTextColor(0xFFFFFFFF);
        submitButton.setTextSize(15);
        submitButton.setAllCaps(false);
        submitButton.setIconResource(R.drawable.ic_send);
        submitButton.setIconTint(android.content.res.ColorStateList.valueOf(0xFFFFFFFF));
        submitButton.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
        submitButton.setIconPadding(dp(9));
        submitButton.setBackgroundResource(R.drawable.results_button_gradient);
        submitButton.setBackgroundTintList(null);
        submitButton.setCornerRadius(dp(20));
        submitButton.setMinHeight(dp(52));
        submitButton.setEnabled(isDeadlineOpen());
        submitButton.setOnClickListener(v -> submitAnswer());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
        params.setMargins(dp(2), 0, dp(2), dp(9));
        content.addView(submitButton, params);
    }

    private void addBookIllustration() {
        ImageView illustration = new ImageView(this);
        illustration.setImageResource(R.drawable.ic_open_book);
        illustration.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(142));
        params.gravity = Gravity.CENTER_HORIZONTAL;
        params.topMargin = dp(1);
        content.addView(illustration, params);
    }

    private void addInfoCard(String message, int background, int border, int textColor) {
        MaterialCardView card = new SchoolCard(this, background, border, 13, 2);
        addContentCard(card, 2, 0, 2, 8);
        TextView text = new TextView(this);
        text.setText(message);
        text.setTextColor(textColor);
        text.setTextSize(12);
        text.setPadding(dp(12), dp(9), dp(12), dp(9));
        card.addView(text);
    }

    private void addContentCard(MaterialCardView card, int start, int top,
                                int end, int bottom) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(dp(start), dp(top), dp(end), dp(bottom));
        content.addView(card, params);
    }

    private void submitAnswer() {
        if (submitting) return;
        if (!isDeadlineOpen()) {
            Toast.makeText(this, "The deadline has passed. Submissions are closed.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        String answer = answerInput.getText() == null
                ? "" : answerInput.getText().toString().trim();
        if (answer.isEmpty()) {
            answerLayout.setError("Write an answer before submitting");
            answerInput.requestFocus();
            return;
        }
        answerLayout.setError(null);
        hideKeyboard();
        submitting = true;
        submitButton.setEnabled(false);
        submitButton.setText("Submitting...");
        answerInput.setEnabled(false);

        String submissionId = studentId + "_" + assignmentId;
        Timestamp submittedAt = Timestamp.now();
        if (submission != null && submission.exists()) {
            Map<String, Object> updates = new HashMap<>();
            updates.put("answerText", answer);
            updates.put("submittedAt", submittedAt);
            updates.put("submissionStatus", "submitted");
            updates.put("updatedAt", submittedAt);
            db.collection("submissions").document(submissionId).update(updates)
                    .addOnSuccessListener(unused -> onSubmissionSaved())
                    .addOnFailureListener(error -> restoreSubmitButton(
                            "Submit failed: " + error.getMessage()));
            return;
        }

        db.collection("users").document(studentId).get()
                .addOnSuccessListener(profile -> {
                    Map<String, Object> data = new HashMap<>();
                    data.put("submissionId", submissionId);
                    data.put("assignmentId", assignmentId);
                    data.put("classId", classId);
                    data.put("studentId", studentId);
                    data.put("studentName", profile.getString("fullName"));
                    data.put("answerText", answer);
                    data.put("submittedAt", submittedAt);
                    data.put("submissionStatus", "submitted");
                    data.put("updatedAt", submittedAt);
                    db.collection("submissions").document(submissionId).set(data)
                            .addOnSuccessListener(unused -> onSubmissionSaved())
                            .addOnFailureListener(error -> restoreSubmitButton(
                                    "Submit failed: " + error.getMessage()));
                })
                .addOnFailureListener(error -> restoreSubmitButton(
                        "Could not load your profile: " + error.getMessage()));
    }

    private void onSubmissionSaved() {
        Toast.makeText(this, "Answer submitted", Toast.LENGTH_SHORT).show();
        setResult(RESULT_OK);
        finish();
    }

    private void restoreSubmitButton(String errorMessage) {
        submitting = false;
        refreshDeadlineState();
        Toast.makeText(this, errorMessage, Toast.LENGTH_LONG).show();
    }

    private void refreshDeadlineState() {
        if (assignment == null) return;
        boolean canSubmit = isDeadlineOpen() && !submitting;
        if (answerInput != null) answerInput.setEnabled(canSubmit);
        if (answerLayout != null) {
            answerLayout.setHelperText(isDeadlineOpen()
                    ? null : "The deadline has passed or is not available.");
        }
        if (submitButton != null) {
            submitButton.setEnabled(canSubmit);
            if (!submitting) submitButton.setText(submissionButtonLabel());
        }
    }

    private String submissionButtonLabel() {
        if (!isDeadlineOpen()) return "Submission Closed";
        return submission != null && submission.exists()
                ? "Update Submission" : "Submit Assignment";
    }

    private void scheduleDeadlineCheck() {
        deadlineHandler.removeCallbacks(deadlineCheck);
        if (assignment == null || !isDeadlineOpen()) return;
        Timestamp dueAt = assignment.getTimestamp("dueAt");
        if (dueAt == null) return;
        long delay = dueAt.toDate().getTime() - System.currentTimeMillis();
        deadlineHandler.postDelayed(deadlineCheck, Math.max(1L, delay + 10L));
    }

    private boolean isDeadlineOpen() {
        Timestamp dueAt = assignment == null ? null : assignment.getTimestamp("dueAt");
        return dueAt != null && dueAt.toDate().after(new Date());
    }

    private String dueDateText() {
        Timestamp dueAt = assignment.getTimestamp("dueAt");
        if (dueAt == null) return safe(assignment.getString("dueDate"), "Date unavailable");
        SimpleDateFormat format = new SimpleDateFormat("dd MMM yyyy - h:mm a", Locale.US);
        format.setTimeZone(TimeZone.getTimeZone("Asia/Karachi"));
        return format.format(dueAt.toDate());
    }

    private void openResource(String url) {
        try {
            String normalized = url.startsWith("http://") || url.startsWith("https://")
                    ? url : "https://" + url;
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(normalized)));
        } catch (Exception error) {
            Toast.makeText(this, "Could not open this resource",
                    Toast.LENGTH_LONG).show();
        }
    }

    private void hideKeyboard() {
        View focused = getCurrentFocus();
        if (focused == null) return;
        Object service = getSystemService(Context.INPUT_METHOD_SERVICE);
        if (service instanceof InputMethodManager) {
            ((InputMethodManager) service).hideSoftInputFromWindow(
                    focused.getWindowToken(), 0);
        }
        focused.clearFocus();
    }

    private void showLoading() {
        content.removeAllViews();
        ProgressBar loading = new ProgressBar(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(42), dp(42));
        params.gravity = Gravity.CENTER_HORIZONTAL;
        params.topMargin = dp(40);
        content.addView(loading, params);
    }

    private void showMessage(String message) {
        content.removeAllViews();
        TextView error = new TextView(this);
        error.setText(message);
        error.setTextColor(getColor(R.color.text_secondary));
        error.setTextSize(15);
        error.setPadding(dp(8), dp(20), dp(8), dp(20));
        content.addView(error);
    }

    private String safe(String value, String fallback) {
        return TextUtils.isEmpty(value) ? fallback : value;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
