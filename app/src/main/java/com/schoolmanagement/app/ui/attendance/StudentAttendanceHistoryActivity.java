package com.schoolmanagement.app.ui.attendance;

import android.graphics.drawable.GradientDrawable;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import com.schoolmanagement.app.R;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.TreeMap;

public class StudentAttendanceHistoryActivity extends AppCompatActivity {
    private FirebaseFirestore db;
    private LinearLayout attendanceList;
    private String classId;
    private String studentId;
    private ListenerRegistration attendanceListener;
    private ListenerRegistration sessionsListener;
    private List<DocumentSnapshot> attendanceRecords = Collections.emptyList();
    private final Set<String> completedDates = new HashSet<>();
    private boolean attendanceLoaded;
    private boolean sessionsLoaded;
    private String loadError;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_student_attendance_history);

        MaterialToolbar toolbar = findViewById(R.id.studentAttendanceHistoryToolbar);
        toolbar.setTitle("Attendance History");
        toolbar.setNavigationOnClickListener(v -> finish());
        attendanceList = findViewById(R.id.studentAttendanceHistoryList);
        classId = getIntent().getStringExtra("classId");
        studentId = FirebaseAuth.getInstance().getUid();
        db = FirebaseFirestore.getInstance();

        if (classId == null || classId.trim().isEmpty() || studentId == null) {
            showMessage("Attendance is unavailable");
        } else {
            showLoading();
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (classId == null || studentId == null) return;
        attachAttendanceListeners();
    }

    @Override
    protected void onStop() {
        removeAttendanceListeners();
        super.onStop();
    }

    private void attachAttendanceListeners() {
        attendanceLoaded = false;
        sessionsLoaded = false;
        loadError = null;
        completedDates.clear();
        showLoading();

        attendanceListener = db.collection("attendance")
                .whereEqualTo("studentId", studentId)
                .whereEqualTo("classId", classId)
                .addSnapshotListener((records, error) -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (error != null) {
                        loadError = error.getMessage();
                        attendanceLoaded = true;
                        renderAttendance();
                        return;
                    }
                    attendanceRecords = records == null
                            ? Collections.emptyList() : new ArrayList<>(records.getDocuments());
                    attendanceLoaded = true;
                    renderAttendance();
                });

        sessionsListener = db.collection("attendance_sessions")
                .whereEqualTo("classId", classId)
                .addSnapshotListener((sessions, error) -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (error != null) {
                        loadError = error.getMessage();
                        sessionsLoaded = true;
                        renderAttendance();
                        return;
                    }
                    completedDates.clear();
                    if (sessions != null) {
                        for (DocumentSnapshot session : sessions.getDocuments()) {
                            if (!"complete".equals(session.getString("status"))) continue;
                            String date = session.getString("date");
                            if (date != null) completedDates.add(date);
                        }
                    }
                    sessionsLoaded = true;
                    renderAttendance();
                });
    }

    private void removeAttendanceListeners() {
        if (attendanceListener != null) {
            attendanceListener.remove();
            attendanceListener = null;
        }
        if (sessionsListener != null) {
            sessionsListener.remove();
            sessionsListener = null;
        }
    }

    private void renderAttendance() {
        if (loadError != null) {
            showMessage("Could not load attendance: " + loadError);
            return;
        }
        if (!attendanceLoaded || !sessionsLoaded) return;

        Map<String, String> publishedStatuses = new TreeMap<>(Collections.reverseOrder());
        for (DocumentSnapshot record : attendanceRecords) {
            String date = record.getString("date");
            String status = record.getString("status");
            if (date == null || status == null) continue;
            if (record.contains("savedAt") && !completedDates.contains(date)) continue;
            if ("present".equals(status) || "absent".equals(status) || "leave".equals(status)) {
                publishedStatuses.put(date, status);
            }
        }

        attendanceList.removeAllViews();
        if (publishedStatuses.isEmpty()) {
            showMessage("No published attendance yet");
            return;
        }

        MaterialCardView listCard = new MaterialCardView(this);
        listCard.setRadius(dp(16));
        listCard.setCardElevation(dp(1));
        listCard.setStrokeWidth(dp(1));
        listCard.setStrokeColor(0xFFE5DDF4);
        listCard.setCardBackgroundColor(getColor(R.color.surface));
        attendanceList.addView(listCard, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        listCard.addView(rows);
        int index = 0;
        for (Map.Entry<String, String> entry : publishedStatuses.entrySet()) {
            addAttendanceRow(rows, entry.getKey(), entry.getValue());
            if (++index < publishedStatuses.size()) {
                View divider = new View(this);
                divider.setBackgroundColor(0xFFEAE5F5);
                rows.addView(divider, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
            }
        }
    }

    private void addAttendanceRow(LinearLayout container, String date, String status) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), dp(7), dp(10), dp(7));
        container.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46)));

        ImageView calendar = new ImageView(this);
        calendar.setImageResource(R.drawable.ic_calendar);
        calendar.setColorFilter(getColor(R.color.results_purple));
        row.addView(calendar, new LinearLayout.LayoutParams(dp(23), dp(23)));

        TextView dateText = new TextView(this);
        dateText.setText(displayAttendanceDate(date));
        dateText.setTextColor(getColor(R.color.text_primary));
        dateText.setTextSize(12);
        dateText.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams dateParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        dateParams.setMarginStart(dp(11));
        row.addView(dateText, dateParams);

        TextView badge = new TextView(this);
        badge.setText("leave".equals(status) ? "Leave"
                : "present".equals(status) ? "Present" : "Absent");
        badge.setTextColor(getColor("present".equals(status) ? R.color.accent_green
                : "absent".equals(status) ? R.color.error : R.color.accent_amber));
        badge.setTextSize(10);
        badge.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        badge.setGravity(android.view.Gravity.CENTER);
        badge.setPadding(dp(9), dp(4), dp(9), dp(4));
        GradientDrawable background = new GradientDrawable();
        background.setColor(getColor("present".equals(status) ? R.color.card_green
                : "absent".equals(status) ? R.color.card_rose : R.color.card_amber));
        background.setCornerRadius(dp(16));
        badge.setBackground(background);
        row.addView(badge);
    }

    private void showLoading() {
        attendanceList.removeAllViews();
        ProgressBar loading = new ProgressBar(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(34), dp(34));
        params.gravity = android.view.Gravity.CENTER_HORIZONTAL;
        params.topMargin = dp(18);
        attendanceList.addView(loading, params);
    }

    private void showMessage(String message) {
        attendanceList.removeAllViews();
        TextView empty = new TextView(this);
        empty.setText(message);
        empty.setTextColor(getColor(R.color.text_secondary));
        empty.setTextSize(14);
        empty.setGravity(android.view.Gravity.CENTER);
        empty.setPadding(dp(16), dp(24), dp(16), dp(24));
        attendanceList.addView(empty, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private String displayAttendanceDate(String value) {
        SimpleDateFormat input = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        input.setLenient(false);
        input.setTimeZone(TimeZone.getTimeZone("Asia/Karachi"));
        SimpleDateFormat output = new SimpleDateFormat("dd MMMM yyyy", Locale.US);
        output.setTimeZone(TimeZone.getTimeZone("Asia/Karachi"));
        try {
            Date parsed = input.parse(value);
            return parsed == null ? value : output.format(parsed);
        } catch (ParseException error) {
            return value;
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
