package com.schoolmanagement.app.ui.announcements;

import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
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
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.Timestamp;

import com.schoolmanagement.app.R;
import com.schoolmanagement.app.ui.components.SchoolCard;

import java.text.SimpleDateFormat;
import java.util.Locale;
import java.util.TimeZone;

public class StudentAnnouncementDetailsActivity extends AppCompatActivity {
    private FirebaseFirestore db;
    private LinearLayout content;
    private String classId;
    private String announcementId;
    private DocumentSnapshot announcement;
    private String teacherName = "Class Teacher";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_student_announcement_details);
        db = FirebaseFirestore.getInstance();
        content = findViewById(R.id.studentAnnouncementDetailsContent);
        classId = getIntent().getStringExtra("classId");
        announcementId = getIntent().getStringExtra("announcementId");
        MaterialToolbar toolbar = findViewById(R.id.studentAnnouncementDetailsToolbar);
        toolbar.setTitle("Announcement Details");
        toolbar.setNavigationOnClickListener(v -> finish());

        if (TextUtils.isEmpty(classId) || TextUtils.isEmpty(announcementId)
                || FirebaseAuth.getInstance().getUid() == null) {
            showMessage("Announcement details are unavailable. Sign in and try again.");
            return;
        }
        showLoading();
        loadAnnouncement();
    }

    private void loadAnnouncement() {
        db.collection("announcements").document(announcementId).get()
                .addOnSuccessListener(document -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (!document.exists() || !classId.equals(document.getString("classId"))) {
                        showMessage("This announcement is unavailable for the selected class.");
                        return;
                    }
                    announcement = document;
                    db.collection("classes").document(classId).get()
                            .addOnSuccessListener(classDocument -> {
                                if (isFinishing() || isDestroyed()) return;
                                teacherName = value(classDocument.getString("teacherName"),
                                        "Class Teacher");
                                renderAnnouncement();
                            })
                            .addOnFailureListener(error -> {
                                if (isFinishing()) return;
                                Toast.makeText(this, "Teacher name unavailable: "
                                        + error.getMessage(), Toast.LENGTH_LONG).show();
                                renderAnnouncement();
                            });
                })
                .addOnFailureListener(error -> {
                    if (!isFinishing()) {
                        showMessage("Could not load announcement: " + error.getMessage());
                    }
                });
    }

    private void renderAnnouncement() {
        content.removeAllViews();
        addAnnouncementHeader();
        addMessageCard();
        addResourceButton();
    }

    private void addAnnouncementHeader() {
        MaterialCardView card = new SchoolCard(
                this, 0xFFFFFFFF, 0xFFE2D9FF, 21, 2);
        addCard(card, 0, 0, 0, 13);
        LinearLayout body = new LinearLayout(this);
        body.setPadding(dp(13), dp(14), dp(13), dp(14));
        body.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(body);

        LinearLayout iconContainer = new LinearLayout(this);
        iconContainer.setGravity(Gravity.CENTER);
        GradientDrawable iconBackground = new GradientDrawable();
        iconBackground.setShape(GradientDrawable.OVAL);
        iconBackground.setColor(0xFFEDE7FF);
        iconContainer.setBackground(iconBackground);
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_announcement);
        icon.setColorFilter(0xFF6D28D9);
        iconContainer.addView(icon, new LinearLayout.LayoutParams(dp(42), dp(42)));
        body.addView(iconContainer, new LinearLayout.LayoutParams(dp(78), dp(78)));

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams labelsParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        labelsParams.setMarginStart(dp(12));
        body.addView(labels, labelsParams);

        TextView title = new TextView(this);
        title.setText(value(announcement.getString("title"), "Announcement"));
        title.setTextColor(getColor(R.color.text_primary));
        title.setTextSize(17);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        labels.addView(title);

        addMetadataRow(labels, R.drawable.ic_calendar, announcementDate());
        addMetadataRow(labels, R.drawable.ic_profile, "By: " + teacherName);
    }

    private void addMetadataRow(LinearLayout parent, int iconResource, String text) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowParams.topMargin = dp(7);
        parent.addView(row, rowParams);

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconResource);
        icon.setColorFilter(0xFF6D28D9);
        row.addView(icon, new LinearLayout.LayoutParams(dp(17), dp(17)));
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextColor(0xFF2C205F);
        label.setTextSize(12);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        labelParams.setMarginStart(dp(7));
        row.addView(label, labelParams);
    }

    private void addMessageCard() {
        MaterialCardView card = new SchoolCard(
                this, 0xFFFFFFFF, 0xFFE2D9FF, 18, 2);
        addCard(card, 1, 0, 1, 11);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(15), dp(13), dp(15), dp(15));
        card.addView(body);

        TextView heading = new TextView(this);
        heading.setText("Message");
        heading.setTextColor(getColor(R.color.text_primary));
        heading.setTextSize(16);
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        body.addView(heading);

        TextView message = new TextView(this);
        message.setText(messageText());
        message.setTextColor(0xFF2C205F);
        message.setTextSize(15);
        message.setLineSpacing(dp(4), 1f);
        LinearLayout.LayoutParams messageParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        messageParams.topMargin = dp(8);
        body.addView(message, messageParams);
    }

    private String messageText() {
        StringBuilder text = new StringBuilder(
                value(announcement.getString("message"), "No message was provided."));
        if ("Exam Announcement".equalsIgnoreCase(announcement.getString("category"))) {
            appendDetail(text, "Exam", announcement.getString("examTitle"));
            appendDetail(text, "Subject", announcement.getString("examSubject"));
            appendDetail(text, "Date", announcement.getString("examDate"));
            appendDetail(text, "Time", announcement.getString("examTime"));
            appendDetail(text, "Venue", announcement.getString("examVenue"));
            appendDetail(text, "Syllabus", announcement.getString("syllabus"));
            appendDetail(text, "Instructions", announcement.getString("instructions"));
        }
        return text.toString();
    }

    private void appendDetail(StringBuilder builder, String label, String value) {
        if (!TextUtils.isEmpty(value)) {
            builder.append("\n\n").append(label).append(": ").append(value);
        }
    }

    private void addResourceButton() {
        String url = announcement.getString("externalResourceUrl");
        if (TextUtils.isEmpty(url)) return;
        MaterialButton button = new MaterialButton(this);
        button.setText("Open Resource");
        button.setTextColor(getColor(R.color.results_purple));
        button.setAllCaps(false);
        button.setStrokeColorResource(R.color.results_purple);
        button.setStrokeWidth(dp(1));
        button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFFFFFFF));
        button.setOnClickListener(v -> openResource(url));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
        params.setMargins(dp(2), 0, dp(2), dp(9));
        content.addView(button, params);
    }

    private void openResource(String url) {
        try {
            String normalized = url.startsWith("http://") || url.startsWith("https://")
                    ? url : "https://" + url;
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(normalized)));
        } catch (android.content.ActivityNotFoundException
                 | IllegalArgumentException error) {
            Toast.makeText(this, "Could not open this resource",
                    Toast.LENGTH_LONG).show();
        }
    }

    private String announcementDate() {
        if ("Exam Announcement".equalsIgnoreCase(announcement.getString("category"))) {
            String examDate = announcement.getString("examDate");
            if (!TextUtils.isEmpty(examDate)) return examDate;
        }
        Timestamp createdAt = announcement.getTimestamp("createdAt");
        if (createdAt == null) return "Date not available";
        SimpleDateFormat format = new SimpleDateFormat("MMM d, yyyy", Locale.US);
        format.setTimeZone(TimeZone.getTimeZone("Asia/Karachi"));
        return format.format(createdAt.toDate());
    }

    private void addCard(MaterialCardView card, int start, int top, int end, int bottom) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(dp(start), dp(top), dp(end), dp(bottom));
        content.addView(card, params);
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
        TextView text = new TextView(this);
        text.setText(message);
        text.setTextColor(getColor(R.color.text_secondary));
        text.setTextSize(15);
        text.setPadding(dp(8), dp(20), dp(8), dp(20));
        content.addView(text);
    }

    private String value(String text, String fallback) {
        return TextUtils.isEmpty(text) ? fallback : text;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
