package com.schoolmanagement.app.ui.assignments;

import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.card.MaterialCardView;

import com.schoolmanagement.app.R;
import com.schoolmanagement.app.ui.components.SchoolCard;

public class TeacherSubmissionDetailsActivity extends AppCompatActivity {
    private LinearLayout content;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_teacher_submission_details);
        content = findViewById(R.id.teacherSubmissionDetailsContent);

        MaterialToolbar toolbar = findViewById(R.id.teacherSubmissionDetailsToolbar);
        toolbar.setTitle("Submission Details");
        toolbar.setNavigationOnClickListener(v -> finish());

        String assignmentTitle = getIntent().getStringExtra("assignmentTitle");
        String studentName = getIntent().getStringExtra("studentName");
        String answerText = getIntent().getStringExtra("answerText");
        String submittedAt = getIntent().getStringExtra("submittedAt");

        addAssignmentCard(value(assignmentTitle, "Assignment"),
                value(studentName, "Student"), submittedAt);
        addAnswerCard(value(answerText, "No written answer was submitted."));
    }

    private void addAssignmentCard(String title, String student, String submittedAt) {
        MaterialCardView card = new SchoolCard(
                this, getColor(R.color.surface), 0xFFE0D6FF, 18, 2);
        addCard(card, 0, 0, 0, 12);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(15), dp(16), dp(15));
        card.addView(body, new MaterialCardView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView heading = new TextView(this);
        heading.setText(title);
        heading.setTextColor(getColor(R.color.text_primary));
        heading.setTextSize(18);
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        body.addView(heading);

        TextView studentLabel = new TextView(this);
        studentLabel.setText("Student: " + student);
        studentLabel.setTextColor(getColor(R.color.text_secondary));
        studentLabel.setTextSize(13);
        LinearLayout.LayoutParams studentParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        studentParams.topMargin = dp(8);
        body.addView(studentLabel, studentParams);

        if (!TextUtils.isEmpty(submittedAt)) {
            TextView time = new TextView(this);
            time.setText("Submitted: " + submittedAt);
            time.setTextColor(getColor(R.color.text_secondary));
            time.setTextSize(12);
            LinearLayout.LayoutParams timeParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            timeParams.topMargin = dp(4);
            body.addView(time, timeParams);
        }
    }

    private void addAnswerCard(String answerText) {
        MaterialCardView card = new SchoolCard(
                this, getColor(R.color.surface), 0xFFE0D6FF, 18, 2);
        addCard(card, 0, 0, 0, 10);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(14), dp(16), dp(16));
        card.addView(body, new MaterialCardView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView heading = new TextView(this);
        heading.setText("Submitted Text");
        heading.setTextColor(getColor(R.color.text_primary));
        heading.setTextSize(16);
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        body.addView(heading);

        TextView answer = new TextView(this);
        answer.setText(answerText);
        answer.setTextColor(getColor(R.color.text_primary));
        answer.setTextSize(15);
        answer.setLineSpacing(dp(4), 1f);
        LinearLayout.LayoutParams answerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        answerParams.topMargin = dp(9);
        body.addView(answer, answerParams);
    }

    private void addCard(MaterialCardView card, int start, int top, int end, int bottom) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(dp(start), dp(top), dp(end), dp(bottom));
        content.addView(card, params);
    }

    private String value(String text, String fallback) {
        return TextUtils.isEmpty(text) ? fallback : text;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
