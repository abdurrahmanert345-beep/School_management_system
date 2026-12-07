package com.schoolmanagement.app.ui.attendance;

import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;
import com.google.firebase.Timestamp;

import com.schoolmanagement.app.R;
import com.schoolmanagement.app.ui.common.ImageStorage;
import com.schoolmanagement.app.ui.common.SchoolUi;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

public class TeacherAttendanceMarkingActivity extends AppCompatActivity {
    private FirebaseFirestore db;
    private LinearLayout content;
    private LinearLayout studentsContainer;
    private LinearLayout rosterLoadingRow;
    private TextView countersSummary;
    private TextInputEditText searchInput;
    private String classId;
    private String className;
    private String date;
    private String teacherId;
    private boolean compactRows;
    private final List<StudentAttendance> students = new ArrayList<>();
    private final Map<String, DocumentSnapshot> existingRecords = new HashMap<>();
    private MaterialButton saveButton;
    private boolean saving;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_attendance_marking);
        db = FirebaseFirestore.getInstance();
        content = findViewById(R.id.attendanceContent);
        classId = getIntent().getStringExtra("classId");
        className = getIntent().getStringExtra("className");
        date = getIntent().getStringExtra("date");
        teacherId = FirebaseAuth.getInstance().getUid();
        compactRows = getResources().getConfiguration().screenWidthDp < 380;

        com.google.android.material.appbar.MaterialToolbar toolbar =
                findViewById(R.id.attendanceToolbar);
        toolbar.setTitle("Mark Attendance");
        toolbar.setNavigationOnClickListener(v -> finish());
        saveButton = findViewById(R.id.saveAttendance);
        saveButton.setOnClickListener(v -> confirmSave());

        if (classId == null || date == null || teacherId == null || !isValidDate(date)) {
            showError("Attendance session unavailable",
                    "The class, date, or signed-in teacher information is missing.");
            return;
        }
        addScreenContents();
        addRosterLoading();
        loadClassRoster();
    }

    private void addScreenContents() {
        MaterialCardView dateCard = new MaterialCardView(this);
        dateCard.setRadius(dp(17));
        dateCard.setCardElevation(dp(1));
        dateCard.setStrokeWidth(dp(1));
        dateCard.setStrokeColor(0xFFD8CCFF);
        dateCard.setCardBackgroundColor(getColor(R.color.surface));
        LinearLayout.LayoutParams dateParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(58));
        dateParams.bottomMargin = dp(9);
        content.addView(dateCard, dateParams);
        LinearLayout dateRow = new LinearLayout(this);
        dateRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        dateRow.setPadding(dp(13), dp(7), dp(13), dp(7));
        dateCard.addView(dateRow);
        ImageView calendar = new ImageView(this);
        calendar.setImageResource(R.drawable.ic_calendar);
        calendar.setColorFilter(getColor(R.color.results_purple));
        dateRow.addView(calendar, new LinearLayout.LayoutParams(dp(29), dp(29)));
        TextView dateText = new TextView(this);
        dateText.setText(displayDate(date));
        dateText.setTextColor(getColor(R.color.text_primary));
        dateText.setTextSize(15);
        dateText.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams dateTextParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dateTextParams.setMarginStart(dp(12));
        dateRow.addView(dateText, dateTextParams);

        TextInputLayout searchLayout = new TextInputLayout(this);
        searchLayout.setHint("Search student...");
        searchLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        searchLayout.setBoxCornerRadii(dp(25), dp(25), dp(25), dp(25));
        searchLayout.setStartIconDrawable(android.R.drawable.ic_menu_search);
        searchLayout.setStartIconTintList(android.content.res.ColorStateList.valueOf(
                getColor(R.color.results_purple)));
        searchInput = new TextInputEditText(this);
        searchInput.setSingleLine(true);
        searchInput.setTextSize(16);
        searchInput.setMinHeight(dp(52));
        searchInput.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        searchLayout.addView(searchInput);
        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        searchParams.bottomMargin = dp(10);
        content.addView(searchLayout, searchParams);
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterStudents(s == null ? "" : s.toString());
            }
            @Override public void afterTextChanged(Editable s) { }
        });

        LinearLayout headingRow = new LinearLayout(this);
        headingRow.setOrientation(compactRows
                ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        headingRow.setGravity(compactRows
                ? android.view.Gravity.START : android.view.Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams headingParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        headingParams.bottomMargin = dp(7);
        content.addView(headingRow, headingParams);
        TextView heading = new TextView(this);
        heading.setText("Student List");
        heading.setTextColor(getColor(R.color.text_primary));
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        heading.setTextSize(16);
        headingRow.addView(heading, compactRows
                ? new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT)
                : new LinearLayout.LayoutParams(0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        countersSummary = new TextView(this);
        countersSummary.setTextColor(getColor(R.color.text_secondary));
        countersSummary.setTextSize(12);
        countersSummary.setGravity(android.view.Gravity.END);
        countersSummary.setPadding(dp(9), dp(6), dp(9), dp(6));
        GradientDrawable counterBackground = new GradientDrawable();
        counterBackground.setColor(getColor(R.color.results_purple_light));
        counterBackground.setCornerRadius(dp(18));
        countersSummary.setBackground(counterBackground);
        if (compactRows) {
            LinearLayout.LayoutParams countersParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            countersParams.topMargin = dp(6);
            headingRow.addView(countersSummary, countersParams);
        } else {
            headingRow.addView(countersSummary);
        }

        MaterialCardView tableCard = new MaterialCardView(this);
        tableCard.setRadius(dp(16));
        tableCard.setCardElevation(dp(1));
        tableCard.setStrokeWidth(dp(1));
        tableCard.setStrokeColor(0xFFE8E1F7);
        tableCard.setCardBackgroundColor(getColor(R.color.surface));
        content.addView(tableCard, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout table = new LinearLayout(this);
        table.setOrientation(LinearLayout.VERTICAL);
        tableCard.addView(table);
        addAttendanceTableHeader(table);
        addHorizontalDivider(table);

        studentsContainer = new LinearLayout(this);
        studentsContainer.setOrientation(LinearLayout.VERTICAL);
        table.addView(studentsContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        refreshCounters();
    }

    private void addAttendanceTableHeader(LinearLayout table) {
        LinearLayout header = new LinearLayout(this);
        header.setGravity(android.view.Gravity.CENTER_VERTICAL);
        header.setPadding(dp(7), 0, dp(7), 0);
        header.setBackgroundColor(0xFFF3EFFF);
        table.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));

        if (compactRows) {
            addHeaderCell(header, "Student attendance", 1f, android.view.Gravity.START);
            return;
        }
        addHeaderCell(header, "Student Name", 0.46f, android.view.Gravity.START);
        addVerticalDivider(header);
        addHeaderCell(header, "Present", 0.27f, android.view.Gravity.CENTER);
        addVerticalDivider(header);
        addHeaderCell(header, "Absent", 0.27f, android.view.Gravity.CENTER);
    }

    private void addHeaderCell(LinearLayout row, String label, float weight, int gravity) {
        TextView text = new TextView(this);
        text.setText(label);
        text.setTextColor(getColor(R.color.text_primary));
        text.setTextSize(11);
        text.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        text.setGravity(gravity | android.view.Gravity.CENTER_VERTICAL);
        if (gravity == android.view.Gravity.START) {
            text.setPadding(dp(7), 0, dp(3), 0);
        }
        row.addView(text, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, weight));
    }

    private void addVerticalDivider(LinearLayout row) {
        View divider = new View(this);
        divider.setBackgroundColor(0xFFE5DDF1);
        row.addView(divider, new LinearLayout.LayoutParams(dp(1),
                ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void addHorizontalDivider(LinearLayout parent) {
        View divider = new View(this);
        divider.setBackgroundColor(0xFFE8E1F7);
        parent.addView(divider, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
    }

    private void addRosterLoading() {
        rosterLoadingRow = new LinearLayout(this);
        rosterLoadingRow.setOrientation(LinearLayout.VERTICAL);
        rosterLoadingRow.setGravity(android.view.Gravity.CENTER);
        rosterLoadingRow.setPadding(dp(14), dp(20), dp(14), dp(20));
        ProgressBar progress = new ProgressBar(this);
        rosterLoadingRow.addView(progress, new LinearLayout.LayoutParams(dp(30), dp(30)));
        TextView message = new TextView(this);
        message.setText("Loading students...");
        message.setTextColor(getColor(R.color.text_secondary));
        message.setTextSize(12);
        LinearLayout.LayoutParams messageParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        messageParams.topMargin = dp(6);
        rosterLoadingRow.addView(message, messageParams);
        studentsContainer.addView(rosterLoadingRow);
    }

    private void removeRosterLoading() {
        if (rosterLoadingRow != null && rosterLoadingRow.getParent() instanceof ViewGroup) {
            ((ViewGroup) rosterLoadingRow.getParent()).removeView(rosterLoadingRow);
        }
        rosterLoadingRow = null;
    }

    private void loadClassRoster() {
        db.collection("class_members").whereEqualTo("classId", classId).get()
                .addOnSuccessListener(members -> {
                    if (isFinishing()) return;
                    List<DocumentSnapshot> activeMembers = new ArrayList<>();
                    for (DocumentSnapshot member : members.getDocuments()) {
                        if ("active".equals(member.getString("membershipStatus"))
                                && member.getString("studentId") != null) {
                            activeMembers.add(member);
                        }
                    }
                    db.collection("attendance").whereEqualTo("classId", classId)
                            .whereEqualTo("date", date).get()
                            .addOnSuccessListener(records -> {
                                if (isFinishing()) return;
                                removeRosterLoading();
                                if (isToday(date) && !isAttendanceAvailable()
                                        && records.isEmpty()) {
                                    showError("Attendance is not open",
                                            "Today's attendance becomes available at "
                                                    + "7:00 AM Pakistan time.");
                                    return;
                                }
                                for (DocumentSnapshot record : records.getDocuments()) {
                                    String studentId = record.getString("studentId");
                                    if (studentId != null) existingRecords.put(studentId, record);
                                }
                                if (activeMembers.isEmpty()) {
                                    studentsContainer.removeAllViews();
                                    message(studentsContainer, "No enrolled students",
                                            "Students can join this class with its class code.");
                                    refreshCounters();
                                    refreshSaveButton();
                                    return;
                                }
                                studentsContainer.removeAllViews();
                                for (DocumentSnapshot member : activeMembers) {
                                    String studentId = member.getString("studentId");
                                    DocumentSnapshot existing = existingRecords.get(studentId);
                                    String status = existing == null ? ""
                                            : safe(existing.getString("status"));
                                    StudentAttendance student = new StudentAttendance(
                                            studentId,
                                            displayName(member, studentId),
                                            safe(member.getString("rollNumber")),
                                            safe(member.getString("studentProfileImageBase64")),
                                            status);
                                    students.add(student);
                                    createStudentRow(student);
                                }
                                filterStudents(searchInput == null ? "" : searchInput.getText().toString());
                                refreshCounters();
                                refreshSaveButton();
                            }).addOnFailureListener(error -> {
                                if (isFinishing()) return;
                                removeRosterLoading();
                                showError("Attendance unavailable", error.getMessage());
                            });
                }).addOnFailureListener(error -> {
                    if (isFinishing()) return;
                    removeRosterLoading();
                    showError("Students unavailable", error.getMessage());
                });
    }

    private void createStudentRow(StudentAttendance student) {
        LinearLayout rowGroup = new LinearLayout(this);
        rowGroup.setOrientation(LinearLayout.VERTICAL);
        if (compactRows) {
            GradientDrawable cardBackground = new GradientDrawable();
            cardBackground.setColor(getColor(R.color.surface));
            cardBackground.setCornerRadius(dp(14));
            cardBackground.setStroke(dp(1), 0xFFE7E0F1);
            rowGroup.setBackground(cardBackground);
            rowGroup.setPadding(dp(5), dp(3), dp(5), dp(2));
        }
        LinearLayout.LayoutParams rowGroupParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        if (compactRows) rowGroupParams.bottomMargin = dp(8);
        studentsContainer.addView(rowGroup, rowGroupParams);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(dp(7), dp(4), dp(7), dp(4));
        rowGroup.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, compactRows ? dp(50) : dp(62)));

        LinearLayout studentCell = new LinearLayout(this);
        studentCell.setGravity(android.view.Gravity.CENTER_VERTICAL);
        studentCell.setPadding(dp(4), 0, dp(5), 0);
        row.addView(studentCell, new LinearLayout.LayoutParams(
                compactRows ? ViewGroup.LayoutParams.MATCH_PARENT : 0,
                ViewGroup.LayoutParams.MATCH_PARENT, compactRows ? 1f : 0.46f));
        ImageView avatar = new ImageView(this);
        GradientDrawable avatarBackground = new GradientDrawable();
        avatarBackground.setShape(GradientDrawable.OVAL);
        avatarBackground.setColor(0xFFE9E2FF);
        avatar.setBackground(avatarBackground);
        avatar.setClipToOutline(true);
        avatar.setImageResource(R.drawable.ic_profile);
        avatar.setColorFilter(getColor(R.color.results_purple));
        avatar.setPadding(dp(5), dp(5), dp(5), dp(5));
        int avatarSize = compactRows ? 36 : 34;
        studentCell.addView(avatar, new LinearLayout.LayoutParams(dp(avatarSize), dp(avatarSize)));
        ImageStorage.showImage(avatar, student.profileImageBase64, R.drawable.ic_profile);

        TextView name = new TextView(this);
        name.setText(student.name);
        name.setTextColor(getColor(R.color.text_primary));
        name.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        name.setTextSize(13);
        name.setMaxLines(1);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        nameParams.setMarginStart(dp(6));
        studentCell.addView(name, nameParams);

        MaterialButton present = createStatusButton("Present", true);
        MaterialButton absent = createStatusButton("Absent", false);
        if (compactRows) {
            LinearLayout statusRow = new LinearLayout(this);
            statusRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams statusRowParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(46));
            statusRowParams.setMargins(dp(4), 0, dp(4), dp(5));
            rowGroup.addView(statusRow, statusRowParams);
            addStatusCell(statusRow, present, 0.5f);
            addStatusCell(statusRow, absent, 0.5f);
        } else {
            addVerticalDivider(row);
            addStatusCell(row, present, 0.27f);
            addVerticalDivider(row);
            addStatusCell(row, absent, 0.27f);
            addHorizontalDivider(rowGroup);
        }

        student.presentButton = present;
        student.absentButton = absent;
        student.row = rowGroup;
        present.setOnClickListener(v -> selectStatus(student, "present"));
        absent.setOnClickListener(v -> selectStatus(student, "absent"));
        updateStatusButtons(student);
    }

    private void addStatusCell(LinearLayout row, MaterialButton button, float weight) {
        android.widget.FrameLayout cell = new android.widget.FrameLayout(this);
        row.addView(cell, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, weight));
        android.widget.FrameLayout.LayoutParams buttonParams =
                new android.widget.FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(38),
                        android.view.Gravity.CENTER);
        buttonParams.setMargins(dp(4), 0, dp(4), 0);
        cell.addView(button, buttonParams);
    }

    private MaterialButton createStatusButton(String label, boolean present) {
        MaterialButton button = new MaterialButton(this,
                null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        button.setText(label);
        button.setTextSize(11);
        button.setMinWidth(0);
        button.setMinHeight(dp(38));
        button.setInsetTop(0);
        button.setInsetBottom(0);
        button.setCornerRadius(dp(20));
        button.setPadding(dp(2), 0, dp(2), 0);
        button.setAllCaps(false);
        button.setStrokeWidth(dp(1));
        button.setTag(present ? "present" : "absent");
        return button;
    }

    private void selectStatus(StudentAttendance student, String status) {
        student.status = status;
        updateStatusButtons(student);
        refreshCounters();
        refreshSaveButton();
    }

    private void updateStatusButtons(StudentAttendance student) {
        boolean present = "present".equals(student.status);
        boolean absent = "absent".equals(student.status);
        styleStatusButton(student.presentButton, present, true);
        styleStatusButton(student.absentButton, absent, false);
    }

    private void styleStatusButton(MaterialButton button, boolean selected, boolean present) {
        int textColor = getColor(selected ? R.color.surface : R.color.text_secondary);
        int selectedColor = getColor(present ? R.color.success : R.color.error);
        int fillColor = selected ? selectedColor : getColor(R.color.surface);
        int borderColor = selected ? selectedColor : getColor(R.color.secondary);
        button.setTextColor(textColor);
        button.setBackgroundTintList(ColorStateList.valueOf(fillColor));
        button.setStrokeColor(ColorStateList.valueOf(borderColor));
    }

    private void filterStudents(String text) {
        String filter = text.trim().toLowerCase(Locale.US);
        for (StudentAttendance student : students) {
            boolean visible = student.name.toLowerCase(Locale.US).contains(filter)
                    || student.rollNumber.toLowerCase(Locale.US).contains(filter);
            student.row.setVisibility(visible ? View.VISIBLE : View.GONE);
        }
    }

    private void refreshCounters() {
        if (countersSummary == null) return;
        int present = 0;
        int absent = 0;
        for (StudentAttendance student : students) {
            if ("present".equals(student.status)) present++;
            else if ("absent".equals(student.status)) absent++;
        }
        countersSummary.setText("Present " + present + "  ·  Absent " + absent
                + "  ·  Total " + students.size());
    }

    private void refreshSaveButton() {
        boolean complete = !students.isEmpty();
        for (StudentAttendance student : students) {
            if (!"present".equals(student.status) && !"absent".equals(student.status)) {
                complete = false;
                break;
            }
        }
        saveButton.setText(saving ? "Saving Attendance..." : "Save Attendance");
        saveButton.setEnabled(complete && !saving);
    }

    private void confirmSave() {
        if (saving || students.isEmpty()) return;
        for (StudentAttendance student : students) {
            if (!"present".equals(student.status) && !"absent".equals(student.status)) {
                Toast.makeText(this, "Mark every student present or absent first",
                        Toast.LENGTH_LONG).show();
                return;
            }
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle("Save attendance?")
                .setMessage("Save attendance for " + students.size() + " students on "
                        + displayDate(date) + "?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (dialog, which) -> saveAttendance())
                .show();
    }

    private void saveAttendance() {
        saving = true;
        refreshSaveButton();
        Timestamp now = Timestamp.now();
        List<Map<String, Object>> records = new ArrayList<>();
        for (StudentAttendance student : students) {
            String attendanceId = classId + "_" + student.studentId + "_" + date;
            Map<String, Object> record = new HashMap<>();
            record.put("attendanceId", attendanceId);
            record.put("classId", classId);
            record.put("teacherId", teacherId);
            record.put("studentId", student.studentId);
            record.put("studentName", student.name);
            record.put("date", date);
            record.put("period", "");
            record.put("status", student.status);
            record.put("markedBy", teacherId);
            DocumentSnapshot existing = existingRecords.get(student.studentId);
            Object savedAt = existing == null ? null : existing.get("savedAt");
            record.put("savedAt", savedAt instanceof Timestamp ? savedAt : now);
            record.put("updatedAt", now);
            records.add(record);
        }
        Map<String, Object> session = new HashMap<>();
        session.put("attendanceId", classId + "_" + date);
        session.put("classId", classId);
        session.put("teacherId", teacherId);
        session.put("date", date);
        session.put("status", "saving");
        Object sessionSavedAt = now;
        for (StudentAttendance student : students) {
            DocumentSnapshot existing = existingRecords.get(student.studentId);
            Object existingSavedAt = existing == null ? null : existing.get("savedAt");
            if (existingSavedAt instanceof Timestamp) {
                sessionSavedAt = existingSavedAt;
                break;
            }
        }
        session.put("savedAt", sessionSavedAt);
        session.put("updatedAt", now);
        String sessionId = classId + "_" + date;
        db.collection("attendance_sessions").document(sessionId).set(session)
                .addOnSuccessListener(unused -> writeAttendanceChunk(records, 0, sessionId))
                .addOnFailureListener(error -> saveFailed(
                        "Could not open the attendance session: " + error.getMessage()));
    }

    private void writeAttendanceChunk(List<Map<String, Object>> records, int start,
                                      String sessionId) {
        if (start >= records.size()) {
            db.collection("attendance_sessions").document(sessionId)
                    .update("status", "complete", "updatedAt", Timestamp.now())
                    .addOnSuccessListener(unused -> {
                        Toast.makeText(this, "Attendance saved", Toast.LENGTH_SHORT).show();
                        setResult(RESULT_OK);
                        finish();
                    })
                    .addOnFailureListener(error -> saveFailed(
                            "Student records saved, but the session summary failed: "
                                    + error.getMessage()));
            return;
        }
        int end = Math.min(start + 16, records.size());
        WriteBatch batch = db.batch();
        for (int i = start; i < end; i++) {
            Map<String, Object> record = records.get(i);
            String id = (String) record.get("attendanceId");
            batch.set(db.collection("attendance").document(id), record);
        }
        batch.commit().addOnSuccessListener(unused ->
                writeAttendanceChunk(records, end, sessionId))
                .addOnFailureListener(error ->
                        saveFailed("Could not save all student records: " + error.getMessage()));
    }

    private void saveFailed(String message) {
        saving = false;
        refreshSaveButton();
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private TextView message(String title, String detail) {
        return message(content, title, detail);
    }

    private TextView message(LinearLayout container, String title, String detail) {
        TextView view = SchoolUi.addCard(container, title, detail);
        view.setTextColor(getColor(R.color.text_secondary));
        return view;
    }

    private void showError(String title, String detail) {
        content.removeAllViews();
        message(title, detail == null ? "Please try again." : detail);
        saveButton.setEnabled(false);
    }

    private String displayName(DocumentSnapshot member, String studentId) {
        String name = safe(member.getString("studentName"));
        return name.isEmpty() ? studentId : name;
    }

    private boolean isValidDate(String value) {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        format.setLenient(false);
        format.setTimeZone(TimeZone.getTimeZone("Asia/Karachi"));
        try {
            Date parsed = format.parse(value);
            return parsed != null && value.equals(format.format(parsed));
        } catch (ParseException error) {
            return false;
        }
    }

    private String displayDate(String value) {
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

    private boolean isToday(String value) {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        format.setTimeZone(TimeZone.getTimeZone("Asia/Karachi"));
        return value.equals(format.format(new Date()));
    }

    private boolean isAttendanceAvailable() {
        return java.util.Calendar.getInstance(TimeZone.getTimeZone("Asia/Karachi"))
                .get(java.util.Calendar.HOUR_OF_DAY) >= 7;
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static final class StudentAttendance {
        private final String studentId;
        private final String name;
        private final String rollNumber;
        private final String profileImageBase64;
        private String status;
        private View row;
        private MaterialButton presentButton;
        private MaterialButton absentButton;

        private StudentAttendance(String studentId, String name, String rollNumber,
                                  String profileImageBase64, String status) {
            this.studentId = studentId;
            this.name = name;
            this.rollNumber = rollNumber;
            this.profileImageBase64 = profileImageBase64;
            this.status = status;
        }
    }
}
