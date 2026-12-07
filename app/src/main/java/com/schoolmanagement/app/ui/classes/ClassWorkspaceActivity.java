package com.schoolmanagement.app.ui.classes;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.tabs.TabLayout;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.WriteBatch;
import com.google.firebase.Timestamp;

import com.schoolmanagement.app.R;
import com.schoolmanagement.app.ui.announcements.CreateAnnouncementActivity;
import com.schoolmanagement.app.ui.announcements.StudentAnnouncementDetailsActivity;
import com.schoolmanagement.app.ui.assignments.AssignmentSubmissionsActivity;
import com.schoolmanagement.app.ui.assignments.CreateAssignmentActivity;
import com.schoolmanagement.app.ui.assignments.StudentAssignmentDetailsActivity;
import com.schoolmanagement.app.ui.attendance.StudentAttendanceHistoryActivity;
import com.schoolmanagement.app.ui.attendance.TeacherAttendanceMarkingActivity;
import com.schoolmanagement.app.ui.common.ImageStorage;
import com.schoolmanagement.app.ui.common.SchoolUi;
import com.schoolmanagement.app.ui.marks.TeacherResultEditorActivity;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

public class ClassWorkspaceActivity extends AppCompatActivity {
    private FirebaseFirestore db;
    private LinearLayout content;
    private String classId;
    private String role;
    private String className;
    private String classSubject;
    private String classGrade;
    private String classSection;
    private String classCode;
    private String classDescription;
    private String classImageBase64;
    private int renderGeneration;
    private String attendanceDate;
    private boolean showAllTeacherAttendance;
    private TextView teacherAttendanceHistoryAction;
    private ListenerRegistration studentAttendanceListener;
    private ListenerRegistration studentSessionListener;
    private List<DocumentSnapshot> latestStudentAttendance;
    private final Set<String> completedAttendanceDates = new HashSet<>();
    private boolean studentSessionsLoaded;
    private String studentSessionError;
    private final Map<String, String> currentAttendanceStatuses = new HashMap<>();
    private final Map<String, String> currentAttendanceNames = new HashMap<>();
    private final Map<String, String> stagedAttendance = new HashMap<>();
    private final List<View> attendanceControls = new ArrayList<>();
    private MaterialButton saveAttendanceButton;
    private LinearLayout resultHistoryContent;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_workspace);
        db = FirebaseFirestore.getInstance();
        content = findViewById(R.id.workspaceContent);
        attendanceDate = formatPakistanDate("yyyy-MM-dd", new Date());
        classId = getIntent().getStringExtra("classId");
        role = getIntent().getStringExtra("role");
        if (role == null) role = "student";
        MaterialToolbar toolbar = findViewById(R.id.workspaceToolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        if (classId == null) {
            showMessage("Class not found", "Go back and select a class.");
            return;
        }
        showMessage("Loading class", "Please wait...");
        db.collection("classes").document(classId).get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        showMessage("Class unavailable", "This class may have been archived or removed.");
                        return;
                    }
                    className = safe(doc.getString("className"));
                    classSubject = safe(doc.getString("subject"));
                    classGrade = safe(doc.getString("grade"));
                    classSection = safe(doc.getString("section"));
                    classCode = safe(doc.getString("classCode"));
                    classDescription = safe(doc.getString("description"));
                    classImageBase64 = safe(doc.getString("classImageBase64"));
                    toolbar.setTitle(className);
                    setupTabs();
                })
                .addOnFailureListener(error -> showMessage("Could not load class", error.getMessage()));
    }

    @Override
    protected void onResume() {
        super.onResume();
        String today = formatPakistanDate("yyyy-MM-dd", new Date());
        if (!today.equals(attendanceDate)) {
            attendanceDate = today;
        }
        TabLayout tabs = findViewById(R.id.workspaceTabs);
        if (tabs != null && className != null) {
            int position = tabs.getSelectedTabPosition();
            if (position == 0 || position == 1 || position == 3 || position == 6
                    || (role.equals("teacher") && position == 7)) {
                renderTab(position);
            }
        }
    }

    @Override
    protected void onPause() {
        stopStudentAttendanceListener();
        super.onPause();
    }

    private void setupTabs() {
        TabLayout tabs = findViewById(R.id.workspaceTabs);
        String[] tabNames = role.equals("teacher")
                ? new String[]{"Stream", "Assignments", "People", "Attendance",
                "Materials", "Timetable", "Results", "Settings"}
                : new String[]{"Announcements", "Assignments", "People", "Attendance",
                "Materials", "Timetable", "My Results"};
        for (String name : tabNames) tabs.addTab(tabs.newTab().setText(name));
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                renderTab(tab.getPosition());
            }

            @Override public void onTabUnselected(TabLayout.Tab tab) { }
            @Override public void onTabReselected(TabLayout.Tab tab) {
                renderTab(tab.getPosition());
            }
        });
        tabs.selectTab(tabs.getTabAt(0));
        renderTab(0);
    }

    private void renderTab(int position) {
        if (role.equals("teacher") || position != 3) {
            stopStudentAttendanceListener();
        }
        renderGeneration++;
        content.removeAllViews();
        if (position != 3 && position != 1
                && !(position == 0 && (role.equals("teacher") || role.equals("student")))) {
            TextView classHeader = addCard(className, classSubject + "  |  Grade " + classGrade + " " + classSection +
                    (role.equals("teacher") ? "\nJoin code: " + classCode : ""));
            ImageStorage.setCardImage(classHeader, classImageBase64, R.drawable.ic_classes);
        }
        if (position == 0) {
            if (role.equals("teacher")) loadTeacherAnnouncements();
            else loadStudentClassAnnouncements();
        } else if (position == 1) {
            loadAssignments();
        } else if (position == 2) {
            if (role.equals("teacher")) loadStudents();
            else addCard("Class members", "Your teacher manages this class.");
        } else if (position == 3) {
            if (role.equals("teacher")) {
                addTeacherAttendanceClassCard();
                loadTeacherAttendance();
            } else {
                loadStudentAttendance();
            }
        } else if (position == 4) {
            loadSection("materials", "Study materials", "title", "description");
            if (role.equals("teacher")) addButton("Add study material", v -> createMaterial());
        } else if (position == 5) {
            loadSection("timetable", "Weekly timetable", "day", "subject");
            if (role.equals("teacher")) addButton("Add timetable entry", v -> createTimetable());
        } else if (position == 6) {
            if (role.equals("teacher")) loadTeacherResults();
            else loadStudentResults();
        } else if (position == 7 && role.equals("teacher")) {
            addCard("Class settings", classDescription.isEmpty()
                    ? "Manage this class and its join code." : classDescription);
            addCard("Join code", classCode);
            addButton("Edit class details", v -> editClass());
            addButton("Archive class", v -> archiveClass());
        }
    }

    private void loadTeacherResults() {
        int generation = renderGeneration;
        SchoolUi.addHeading(content, "Marks & Results");
        addResultActions();
        SchoolUi.addHeading(content, "Result History");
        resultHistoryContent = new LinearLayout(this);
        resultHistoryContent.setOrientation(LinearLayout.VERTICAL);
        content.addView(resultHistoryContent);
        ProgressBar loading = new ProgressBar(this);
        LinearLayout.LayoutParams loadingParams = new LinearLayout.LayoutParams(
                dp(36), dp(36));
        loadingParams.gravity = android.view.Gravity.CENTER_HORIZONTAL;
        loadingParams.topMargin = dp(18);
        resultHistoryContent.addView(loading, loadingParams);
        db.collection("results").whereEqualTo("classId", classId).get()
                .addOnSuccessListener(snapshot -> {
                    if (isFinishing() || generation != renderGeneration
                            || resultHistoryContent == null) return;
                    resultHistoryContent.removeAllViews();
                    List<DocumentSnapshot> results = new ArrayList<>(snapshot.getDocuments());
                    Collections.sort(results, (left, right) ->
                            safe(right.getString("resultDate")).compareTo(safe(left.getString("resultDate"))));
                    if (results.isEmpty()) {
                        addCard(resultHistoryContent, "No results yet",
                                "Create and publish a result to see it in this history.");
                        return;
                    }
                    for (DocumentSnapshot result : results) {
                        String status = "published".equals(result.getString("status"))
                                ? "Published" : "Draft";
                        String date = safe(result.getString("resultDate"));
                        int studentCount = result.getLong("studentCount") == null
                                ? 0 : result.getLong("studentCount").intValue();
                        String summary = safe(result.getString("subject")) + "  ·  " + date
                                + "\n" + studentCount + " students  ·  " + status;
                        TextView card = addCard(resultHistoryContent,
                                safe(result.getString("title")).isEmpty()
                                        ? "Untitled result" : result.getString("title"), summary);
                        card.setOnClickListener(v -> openResultEditor(result.getId()));
                    }
                })
                .addOnFailureListener(error -> {
                    if (generation == renderGeneration && resultHistoryContent != null) {
                        resultHistoryContent.removeAllViews();
                        addCard(resultHistoryContent, "Could not load results",
                                error.getMessage() == null ? "Check your connection and try again."
                                        : error.getMessage());
                    }
                });
    }

    private void addResultActions() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowParams.bottomMargin = dp(12);
        content.addView(row, rowParams);
        addResultActionCard(row, "Add New Result", "Enter marks and publish",
                R.drawable.ic_assignment, 0xFF6D28D9, 0xFFF3E8FF,
                v -> openResultEditor(null));
        addResultActionCard(row, "Result History", "View published results",
                R.drawable.ic_calendar, 0xFF6D28D9, 0xFFF3E8FF,
                v -> {
                    if (resultHistoryContent != null) {
                        resultHistoryContent.post(() -> {
                            View parent = resultHistoryContent.getParent() instanceof View
                                    ? (View) resultHistoryContent.getParent() : resultHistoryContent;
                            if (parent.getParent() instanceof ScrollView) {
                                ((ScrollView) parent.getParent()).smoothScrollTo(
                                        0, parent.getTop() + resultHistoryContent.getTop());
                            }
                        });
                    }
                });
    }

    private void addResultActionCard(LinearLayout row, String title, String subtitle,
                                     int iconRes, int accent, int background,
                                     View.OnClickListener listener) {
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(18));
        card.setCardElevation(dp(2));
        card.setStrokeWidth(dp(1));
        card.setStrokeColor(0x1F6D28D9);
        card.setCardBackgroundColor(background);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                0, dp(134), 1f);
        cardParams.setMargins(dp(4), dp(5), dp(4), dp(8));
        row.addView(card, cardParams);
        LinearLayout inner = new LinearLayout(this);
        inner.setGravity(android.view.Gravity.CENTER_VERTICAL);
        inner.setOrientation(LinearLayout.VERTICAL);
        inner.setPadding(dp(14), dp(12), dp(10), dp(12));
        card.addView(inner);
        android.widget.ImageView icon = new android.widget.ImageView(this);
        icon.setImageResource(iconRes);
        icon.setColorFilter(accent);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(26), dp(26));
        iconParams.bottomMargin = dp(8);
        inner.addView(icon, iconParams);
        TextView heading = new TextView(this);
        heading.setText(title);
        heading.setTextColor(getColor(R.color.text_primary));
        heading.setTextSize(14);
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        inner.addView(heading);
        TextView detail = new TextView(this);
        detail.setText(subtitle);
        detail.setTextColor(getColor(R.color.text_secondary));
        detail.setTextSize(11);
        LinearLayout.LayoutParams detailParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        detailParams.topMargin = dp(3);
        inner.addView(detail, detailParams);
        card.setOnClickListener(listener);
    }

    private void openResultEditor(String resultId) {
        Intent intent = new Intent(this, TeacherResultEditorActivity.class);
        intent.putExtra("classId", classId);
        intent.putExtra("className", className);
        intent.putExtra("classSubject", classSubject);
        if (resultId != null) intent.putExtra("resultId", resultId);
        startActivity(intent);
    }

    private void loadStudentResults() {
        int generation = renderGeneration;
        SchoolUi.addHeading(content, "My Results");
        TextView loadingText = addCard(content, "Loading results",
                "Published marks for this class will appear here.");
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) {
            loadingText.setText("Sign in to view your results.");
            return;
        }
        db.collection("class_members").whereEqualTo("studentId", uid).get()
                .addOnSuccessListener(members -> {
                    if (isFinishing() || generation != renderGeneration) return;
                    List<String> activeClassIds = new ArrayList<>();
                    for (DocumentSnapshot member : members.getDocuments()) {
                        if ("active".equals(member.getString("membershipStatus"))) {
                            String memberClassId = member.getString("classId");
                            if (memberClassId != null) activeClassIds.add(memberClassId);
                        }
                    }
                    if (activeClassIds.isEmpty()) {
                        loadingText.setText("No active classes found.");
                        return;
                    }
                    List<Task<QuerySnapshot>> resultQueries = new ArrayList<>();
                    for (String memberClassId : activeClassIds) {
                        resultQueries.add(db.collection("results")
                                .whereEqualTo("classId", memberClassId)
                                .whereEqualTo("status", "published").get());
                    }
                    Tasks.whenAllSuccess(resultQueries).addOnSuccessListener(queryResults -> {
                        if (isFinishing() || generation != renderGeneration) return;
                        List<DocumentSnapshot> results = new ArrayList<>();
                        for (Object value : queryResults) {
                            results.addAll(((QuerySnapshot) value).getDocuments());
                        }
                        if (results.isEmpty()) {
                            loadingText.setText("No published results yet.");
                            return;
                        }
                        List<Task<DocumentSnapshot>> markQueries = new ArrayList<>();
                        for (DocumentSnapshot result : results) {
                            markQueries.add(db.collection("results").document(result.getId())
                                    .collection("marks").document(uid).get());
                        }
                        Tasks.whenAllSuccess(markQueries).addOnSuccessListener(markResults -> {
                            if (isFinishing() || generation != renderGeneration) return;
                            List<StudentResultItem> studentResults = new ArrayList<>();
                            for (int i = 0; i < markResults.size(); i++) {
                                DocumentSnapshot mark = (DocumentSnapshot) markResults.get(i);
                                if (mark.exists()) {
                                    studentResults.add(new StudentResultItem(results.get(i), mark));
                                }
                            }
                            Collections.sort(studentResults, (left, right) ->
                                    safe(right.result.getString("resultDate"))
                                            .compareTo(safe(left.result.getString("resultDate"))));
                            if (studentResults.isEmpty()) {
                                loadingText.setText("No results have been published for you yet.");
                                return;
                            }
                            content.removeView(loadingText);
                            for (StudentResultItem item : studentResults) {
                                addStudentResultCard(item);
                            }
                        }).addOnFailureListener(error -> loadingText.setText(
                                "Could not load your marks: " + error.getMessage()));
                    }).addOnFailureListener(error -> loadingText.setText(
                            "Could not load published results: " + error.getMessage()));
                })
                .addOnFailureListener(error -> loadingText.setText(
                        "Could not load your classes: " + error.getMessage()));
    }

    private void addStudentResultCard(StudentResultItem item) {
        DocumentSnapshot result = item.result;
        DocumentSnapshot mark = item.mark;
        double obtained = mark.getDouble("obtainedMarks") == null
                ? 0 : mark.getDouble("obtainedMarks");
        double total = result.getDouble("totalMarks") == null
                ? 0 : result.getDouble("totalMarks");
        int percentage = total <= 0 ? 0 : (int) Math.round(obtained * 100d / total);
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(18));
        card.setCardElevation(dp(2));
        card.setStrokeWidth(dp(1));
        card.setStrokeColor(0x336D28D9);
        card.setCardBackgroundColor(getColor(R.color.results_purple_light));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.bottomMargin = dp(12);
        content.addView(card, cardParams);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(18), dp(16), dp(18), dp(16));
        card.addView(body);
        TextView title = new TextView(this);
        title.setText(safe(result.getString("title")));
        title.setTextColor(getColor(R.color.text_primary));
        title.setTextSize(17);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        body.addView(title);
        TextView details = new TextView(this);
        details.setText(safe(result.getString("subject")) + "  ·  "
                + safe(result.getString("resultDate")));
        details.setTextColor(getColor(R.color.text_secondary));
        details.setTextSize(13);
        LinearLayout.LayoutParams detailsParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        detailsParams.topMargin = dp(4);
        body.addView(details, detailsParams);
        TextView percentageText = new TextView(this);
        percentageText.setText(percentage + "%");
        percentageText.setTextColor(getColor(R.color.results_purple));
        percentageText.setTextSize(25);
        percentageText.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams percentageParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        percentageParams.topMargin = dp(12);
        body.addView(percentageText, percentageParams);
        ProgressBar progress = new ProgressBar(this, null,
                android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setProgress(percentage);
        progress.setProgressTintList(ColorStateList.valueOf(getColor(R.color.results_purple)));
        progress.setProgressBackgroundTintList(ColorStateList.valueOf(0x336D28D9));
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(8));
        progressParams.topMargin = dp(6);
        body.addView(progress, progressParams);
        TextView marks = new TextView(this);
        marks.setText(formatMarks(obtained) + " / " + formatMarks(total) + " marks");
        marks.setTextColor(getColor(R.color.text_primary));
        marks.setTextSize(14);
        LinearLayout.LayoutParams marksParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        marksParams.topMargin = dp(9);
        body.addView(marks, marksParams);
        String feedback = mark.getString("feedback");
        if (feedback != null && !feedback.trim().isEmpty()) {
            TextView feedbackText = new TextView(this);
            feedbackText.setText("Teacher feedback: " + feedback);
            feedbackText.setTextColor(getColor(R.color.text_secondary));
            feedbackText.setTextSize(13);
            LinearLayout.LayoutParams feedbackParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            feedbackParams.topMargin = dp(7);
            body.addView(feedbackText, feedbackParams);
        }
    }

    private String formatMarks(double value) {
        if (value == Math.rint(value)) return String.valueOf((long) value);
        return String.format(Locale.US, "%.2f", value);
    }

    private static final class StudentResultItem {
        private final DocumentSnapshot result;
        private final DocumentSnapshot mark;

        private StudentResultItem(DocumentSnapshot result, DocumentSnapshot mark) {
            this.result = result;
            this.mark = mark;
        }
    }

    private void editClass() {
        Intent intent = new Intent(this, CreateClassActivity.class);
        intent.putExtra("classId", classId);
        startActivity(intent);
    }

    private void archiveClass() {
        new MaterialAlertDialogBuilder(this).setTitle("Archive class?")
                .setMessage("Students will not be able to join this class after it is archived.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Archive", (dialog, which) -> {
                    WriteBatch batch = db.batch();
                    batch.update(db.collection("classes").document(classId),
                            "status", "archived", "updatedAt", Timestamp.now());
                    Map<String, Object> codeData = new HashMap<>();
                    codeData.put("classId", classId);
                    codeData.put("teacherId", FirebaseAuth.getInstance().getUid());
                    codeData.put("className", className);
                    codeData.put("status", "archived");
                    batch.set(db.collection("class_codes").document(classCode), codeData,
                            com.google.firebase.firestore.SetOptions.merge());
                    batch.commit().addOnSuccessListener(done -> {
                        toast("Class archived");
                        finish();
                    }).addOnFailureListener(error -> toast("Could not archive: " + error.getMessage()));
                }).show();
    }

    private void loadStudentClassAnnouncements() {
        int generation = renderGeneration;
        addStudentAnnouncementClassCard();

        ProgressBar loading = new ProgressBar(this);
        LinearLayout.LayoutParams loadingParams = new LinearLayout.LayoutParams(dp(34), dp(34));
        loadingParams.gravity = Gravity.CENTER_HORIZONTAL;
        loadingParams.topMargin = dp(18);
        content.addView(loading, loadingParams);

        db.collection("announcements").whereEqualTo("classId", classId).limit(100).get()
                .addOnSuccessListener(records -> {
                    if (generation != renderGeneration || isFinishing()) return;
                    content.removeView(loading);
                    List<DocumentSnapshot> announcements = new ArrayList<>(records.getDocuments());
                    Collections.sort(announcements, (left, right) -> {
                        Timestamp leftDate = left.getTimestamp("createdAt");
                        Timestamp rightDate = right.getTimestamp("createdAt");
                        if (leftDate == null) return rightDate == null ? 0 : 1;
                        if (rightDate == null) return -1;
                        return rightDate.compareTo(leftDate);
                    });
                    if (announcements.isEmpty()) {
                        addCard("No announcements yet",
                                "Your teacher's class updates will appear here.");
                        return;
                    }
                    for (DocumentSnapshot announcement : announcements) {
                        addStudentAnnouncementCard(announcement);
                    }
                })
                .addOnFailureListener(error -> {
                    if (generation != renderGeneration || isFinishing()) return;
                    content.removeView(loading);
                    addCard("Announcements unavailable", error.getMessage());
                });
    }

    private void addStudentAnnouncementClassCard() {
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(20));
        card.setCardElevation(dp(2));
        card.setStrokeWidth(dp(1));
        card.setStrokeColor(0xFFD8CCFF);
        card.setCardBackgroundColor(0xFFF0EAFE);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.setMargins(0, dp(1), 0, dp(12));
        content.addView(card, cardParams);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        card.addView(row);

        LinearLayout iconContainer = new LinearLayout(this);
        iconContainer.setGravity(Gravity.CENTER);
        GradientDrawable iconBackground = new GradientDrawable();
        iconBackground.setShape(GradientDrawable.OVAL);
        iconBackground.setColor(0xFFE2D8FF);
        iconContainer.setBackground(iconBackground);
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_classes);
        icon.setColorFilter(0xFF5522D4);
        iconContainer.addView(icon, new LinearLayout.LayoutParams(dp(31), dp(31)));
        row.addView(iconContainer, new LinearLayout.LayoutParams(dp(52), dp(52)));

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams labelsParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        labelsParams.setMarginStart(dp(11));
        row.addView(labels, labelsParams);

        TextView name = new TextView(this);
        name.setText(className);
        name.setTextColor(0xFF21134C);
        name.setTextSize(15);
        name.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        labels.addView(name);
        TextView subject = new TextView(this);
        subject.setText(classSubject);
        subject.setTextColor(0xFF655A91);
        subject.setTextSize(12);
        labels.addView(subject);
    }

    private void addStudentAnnouncementCard(DocumentSnapshot announcement) {
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(21));
        card.setCardElevation(dp(2));
        card.setStrokeWidth(dp(1));
        card.setStrokeColor(0xFFE5DFFF);
        card.setCardBackgroundColor(0xFFFFFFFF);
        card.setRippleColor(ColorStateList.valueOf(0x247C3AED));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.setMargins(0, dp(2), 0, dp(9));
        content.addView(card, cardParams);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), dp(9), dp(9), dp(9));
        card.addView(row);

        LinearLayout iconContainer = new LinearLayout(this);
        iconContainer.setGravity(Gravity.CENTER);
        GradientDrawable iconBackground = new GradientDrawable();
        iconBackground.setShape(GradientDrawable.OVAL);
        iconBackground.setColor(0xFFF0EBFF);
        iconContainer.setBackground(iconBackground);
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_announcement);
        icon.setColorFilter(0xFF6D28D9);
        iconContainer.addView(icon, new LinearLayout.LayoutParams(dp(30), dp(30)));
        row.addView(iconContainer, new LinearLayout.LayoutParams(dp(54), dp(54)));

        LinearLayout details = new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams detailsParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        detailsParams.setMargins(dp(10), 0, dp(6), 0);
        row.addView(details, detailsParams);

        TextView title = new TextView(this);
        title.setText(safe(announcement.getString("title")).isEmpty()
                ? "Announcement" : safe(announcement.getString("title")));
        title.setTextColor(0xFF21134C);
        title.setTextSize(14);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setMaxLines(1);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        details.addView(title);

        TextView message = new TextView(this);
        message.setText(safe(announcement.getString("message")));
        message.setTextColor(0xFF514778);
        message.setTextSize(11);
        message.setMaxLines(2);
        message.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams messageParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        messageParams.topMargin = dp(2);
        details.addView(message, messageParams);

        LinearLayout dateRow = new LinearLayout(this);
        dateRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams dateRowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dateRowParams.topMargin = dp(3);
        details.addView(dateRow, dateRowParams);
        ImageView calendar = new ImageView(this);
        calendar.setImageResource(R.drawable.ic_calendar);
        calendar.setColorFilter(0xFF6D28D9);
        dateRow.addView(calendar, new LinearLayout.LayoutParams(dp(14), dp(14)));
        TextView date = new TextView(this);
        date.setText(formatAnnouncementDate(announcement.getTimestamp("createdAt")));
        date.setTextColor(0xFF493A92);
        date.setTextSize(10);
        LinearLayout.LayoutParams dateParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dateParams.setMarginStart(dp(5));
        dateRow.addView(date, dateParams);

        TextView arrow = new TextView(this);
        arrow.setText(">");
        arrow.setTextColor(0xFF5522D4);
        arrow.setTextSize(23);
        arrow.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        row.addView(arrow);
        card.setOnClickListener(v -> openStudentAnnouncementDetails(announcement));
    }

    private void loadSection(String collection, String heading, String titleField, String bodyField) {
        int generation = renderGeneration;
        addHeading(heading);
        db.collection(collection).whereEqualTo("classId", classId).limit(30).get().addOnSuccessListener(records -> {
            if (generation != renderGeneration || isFinishing()) return;
            if (records.isEmpty()) {
                addCard("Nothing here yet", heading + " will appear here.");
                return;
            }
            for (DocumentSnapshot record : records.getDocuments()) {
                String body = safe(record.getString(bodyField));
                if (collection.equals("materials")) {
                    body += "\n" + safe(record.getString("subject"));
                    String url = record.getString("externalResourceUrl");
                    if (!TextUtils.isEmpty(url)) body += "\nOpen resource";
                    TextView card = addCard(safe(record.getString(titleField)), body);
                    if (!TextUtils.isEmpty(url)) card.setOnClickListener(v -> openUrl(url));
                } else if (collection.equals("timetable")) {
                    addCard(safe(record.getString("day")) + " — " + safe(record.getString("subject")),
                            safe(record.getString("startTime")) + " - " +
                                    safe(record.getString("endTime")) + "  |  Room " +
                                    safe(record.getString("room")));
                } else {
                    String announcementUrl = record.getString("externalResourceUrl");
                    String title = safe(record.getString(titleField));
                    if (collection.equals("announcements")) {
                        String category = safe(record.getString("category"));
                        if (!category.isEmpty()) title = category.toUpperCase(Locale.US) + " · " + title;
                        if (!TextUtils.isEmpty(announcementUrl)) body += "\nOpen resource";
                        if ("Exam Announcement".equalsIgnoreCase(category)) {
                            body += "\nExam: " + safe(record.getString("examTitle"))
                                    + "\nSubject: " + safe(record.getString("examSubject"))
                                    + "\nDate/Time: " + safe(record.getString("examDate"))
                                    + " " + safe(record.getString("examTime"))
                                    + "\nVenue: " + safe(record.getString("examVenue"))
                                    + "\nSyllabus: " + safe(record.getString("syllabus"))
                                    + "\nInstructions: " + safe(record.getString("instructions"));
                        }
                    }
                    TextView card = addCard(title, body);
                    if (collection.equals("announcements") && role.equals("student")) {
                        card.setOnClickListener(v -> openStudentAnnouncementDetails(record));
                    } else if (!TextUtils.isEmpty(announcementUrl)) {
                        card.setOnClickListener(v -> openUrl(announcementUrl));
                    }
                }
            }
        }).addOnFailureListener(error -> {
            if (generation == renderGeneration && !isFinishing()) {
                addCard(heading + " unavailable", error.getMessage());
            }
        });
    }

    private void openStudentAnnouncementDetails(DocumentSnapshot announcement) {
        Intent intent = new Intent(this, StudentAnnouncementDetailsActivity.class);
        intent.putExtra("classId", classId);
        intent.putExtra("className", className);
        intent.putExtra("announcementId", announcement.getId());
        startActivity(intent);
    }

    private void loadTeacherAnnouncements() {
        int generation = renderGeneration;
        addTeacherClassCard();
        addTeacherPostAnnouncementButton();
        addTeacherAnnouncementsHeading();

        ProgressBar loading = new ProgressBar(this);
        LinearLayout.LayoutParams loadingParams = new LinearLayout.LayoutParams(dp(34), dp(34));
        loadingParams.gravity = Gravity.CENTER_HORIZONTAL;
        loadingParams.topMargin = dp(18);
        content.addView(loading, loadingParams);

        db.collection("announcements").whereEqualTo("classId", classId).limit(100).get()
                .addOnSuccessListener(records -> {
                    if (generation != renderGeneration || isFinishing()) return;
                    content.removeView(loading);
                    List<DocumentSnapshot> documents = new ArrayList<>(records.getDocuments());
                    Collections.sort(documents, (left, right) -> {
                        Timestamp leftCreated = left.getTimestamp("createdAt");
                        Timestamp rightCreated = right.getTimestamp("createdAt");
                        if (leftCreated == null) return rightCreated == null ? 0 : 1;
                        if (rightCreated == null) return -1;
                        return rightCreated.compareTo(leftCreated);
                    });
                    if (documents.isEmpty()) {
                        addCard("No announcements yet",
                                "Post an announcement to share updates with your class.");
                    } else {
                        for (DocumentSnapshot announcement : documents) {
                            addTeacherAnnouncementCard(announcement);
                        }
                    }
                    addTeacherBookIllustration();
                })
                .addOnFailureListener(error -> {
                    if (generation != renderGeneration || isFinishing()) return;
                    content.removeView(loading);
                    addCard("Announcements unavailable", error.getMessage());
                    addTeacherBookIllustration();
                });
    }

    private void addTeacherPostAnnouncementButton() {
        MaterialButton button = new MaterialButton(this);
        button.setText("Post Announcement");
        button.setTextColor(0xFFFFFFFF);
        button.setTextSize(15);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setAllCaps(false);
        button.setIconResource(R.drawable.ic_send);
        button.setIconTint(ColorStateList.valueOf(0xFFFFFFFF));
        button.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
        button.setIconPadding(dp(9));
        button.setBackgroundResource(R.drawable.results_button_gradient);
        button.setBackgroundTintList(null);
        button.setCornerRadius(dp(22));
        button.setMinHeight(dp(52));
        button.setOnClickListener(v -> createAnnouncement());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
        params.setMargins(dp(2), 0, dp(2), dp(13));
        content.addView(button, params);
    }

    private void addTeacherAnnouncementsHeading() {
        LinearLayout heading = new LinearLayout(this);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(dp(4), dp(1), dp(2), dp(7));
        content.addView(heading, params);

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_announcement);
        icon.setColorFilter(0xFF5522D4);
        heading.addView(icon, new LinearLayout.LayoutParams(dp(23), dp(23)));

        TextView title = new TextView(this);
        title.setText("Announcements");
        title.setTextColor(0xFF251650);
        title.setTextSize(17);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleParams.setMargins(dp(9), 0, dp(10), 0);
        heading.addView(title, titleParams);

        View divider = new View(this);
        divider.setBackgroundColor(0xFFD9D0F5);
        heading.addView(divider, new LinearLayout.LayoutParams(0, dp(2), 1f));
    }

    private void addTeacherAnnouncementCard(DocumentSnapshot announcement) {
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(21));
        card.setCardElevation(dp(2));
        card.setStrokeWidth(dp(1));
        card.setStrokeColor(0xFFE5DFFF);
        card.setCardBackgroundColor(0xFFFFFFFF);
        card.setRippleColor(ColorStateList.valueOf(0x247C3AED));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.setMargins(0, dp(2), 0, dp(8));
        content.addView(card, cardParams);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), dp(10), dp(9), dp(10));
        card.addView(row);

        LinearLayout iconContainer = new LinearLayout(this);
        iconContainer.setGravity(Gravity.CENTER);
        GradientDrawable iconBackground = new GradientDrawable();
        iconBackground.setShape(GradientDrawable.OVAL);
        iconBackground.setColor(0xFFF0EBFF);
        iconContainer.setBackground(iconBackground);
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_announcement);
        icon.setColorFilter(0xFF5522D4);
        iconContainer.addView(icon, new LinearLayout.LayoutParams(dp(29), dp(29)));
        row.addView(iconContainer, new LinearLayout.LayoutParams(dp(56), dp(56)));

        LinearLayout details = new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams detailsParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        detailsParams.setMargins(dp(11), 0, dp(7), 0);
        row.addView(details, detailsParams);

        TextView title = new TextView(this);
        String titleText = safe(announcement.getString("title"));
        title.setText(titleText.isEmpty() ? "Announcement" : titleText);
        title.setTextColor(0xFF21134C);
        title.setTextSize(14);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setMaxLines(1);
        title.setEllipsize(TextUtils.TruncateAt.END);
        details.addView(title);

        TextView message = new TextView(this);
        message.setText(safe(announcement.getString("message")));
        message.setTextColor(0xFF514778);
        message.setTextSize(12);
        message.setMaxLines(2);
        message.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams messageParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        messageParams.topMargin = dp(2);
        details.addView(message, messageParams);

        LinearLayout meta = new LinearLayout(this);
        meta.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams metaParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        metaParams.topMargin = dp(4);
        details.addView(meta, metaParams);
        TextView category = new TextView(this);
        String categoryText = safe(announcement.getString("category"));
        category.setText(categoryText.isEmpty() ? "General" : categoryText);
        category.setTextColor(0xFF5C36B5);
        category.setTextSize(10);
        category.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        meta.addView(category);
        TextView date = new TextView(this);
        date.setText(formatAnnouncementDate(announcement.getTimestamp("createdAt")));
        date.setTextColor(0xFF71698A);
        date.setTextSize(10);
        LinearLayout.LayoutParams dateParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        dateParams.setMarginStart(dp(8));
        meta.addView(date, dateParams);

        TextView arrow = new TextView(this);
        arrow.setText(">");
        arrow.setTextColor(0xFF5522D4);
        arrow.setTextSize(23);
        arrow.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        row.addView(arrow);
        card.setOnClickListener(v -> showAnnouncementDetails(announcement));
    }

    private String formatAnnouncementDate(Timestamp createdAt) {
        if (createdAt == null) return "Date unavailable";
        SimpleDateFormat format = new SimpleDateFormat("dd MMM yyyy - h:mm a", Locale.US);
        format.setTimeZone(TimeZone.getTimeZone("Asia/Karachi"));
        return format.format(createdAt.toDate());
    }

    private void showAnnouncementDetails(DocumentSnapshot announcement) {
        String category = safe(announcement.getString("category"));
        if (category.isEmpty()) category = "General";
        StringBuilder message = new StringBuilder(category)
                .append("\n").append(formatAnnouncementDate(announcement.getTimestamp("createdAt")))
                .append("\n\n").append(safe(announcement.getString("message")));
        if ("Exam Announcement".equalsIgnoreCase(category)) {
            appendAnnouncementDetail(message, "Exam", announcement.getString("examTitle"));
            appendAnnouncementDetail(message, "Subject", announcement.getString("examSubject"));
            appendAnnouncementDetail(message, "Date", announcement.getString("examDate"));
            appendAnnouncementDetail(message, "Time", announcement.getString("examTime"));
            appendAnnouncementDetail(message, "Venue", announcement.getString("examVenue"));
            appendAnnouncementDetail(message, "Syllabus", announcement.getString("syllabus"));
            appendAnnouncementDetail(message, "Instructions", announcement.getString("instructions"));
        }
        String url = announcement.getString("externalResourceUrl");
        com.google.android.material.dialog.MaterialAlertDialogBuilder dialog =
                new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                        .setTitle(safe(announcement.getString("title")).isEmpty()
                                ? "Announcement" : safe(announcement.getString("title")))
                        .setMessage(message.toString())
                        .setNegativeButton("Close", null);
        if (!TextUtils.isEmpty(url)) {
            dialog.setPositiveButton("Open resource",
                    (view, which) -> openUrl(url));
        }
        dialog.show();
    }

    private void appendAnnouncementDetail(StringBuilder builder, String label, String value) {
        if (!TextUtils.isEmpty(value)) builder.append("\n").append(label).append(": ").append(value);
    }

    private void loadAssignments() {
        int generation = renderGeneration;
        if ("teacher".equals(role)) {
            loadTeacherAssignments(generation);
            return;
        }
        loadStudentAssignments(generation);
    }

    private void loadStudentAssignments(int generation) {
        addStudentAssignmentsHeading();
        ProgressBar loading = new ProgressBar(this);
        LinearLayout.LayoutParams loadingParams = new LinearLayout.LayoutParams(dp(34), dp(34));
        loadingParams.gravity = Gravity.CENTER_HORIZONTAL;
        loadingParams.topMargin = dp(18);
        content.addView(loading, loadingParams);

        db.collection("assignments").whereEqualTo("classId", classId)
                .limit(100).get()
                .addOnSuccessListener(records -> {
                    if (generation != renderGeneration || isFinishing()) return;
                    content.removeView(loading);
                    if (records.isEmpty()) {
                        addCard("No assignments yet", "New class assignments will appear here.");
                        addStudentBookIllustration();
                        return;
                    }
                    List<DocumentSnapshot> documents = new ArrayList<>(records.getDocuments());
                    Collections.sort(documents, (left, right) -> {
                        Date leftDue = assignmentDeadline(left);
                        Date rightDue = assignmentDeadline(right);
                        if (leftDue == null) return rightDue == null ? 0 : 1;
                        if (rightDue == null) return -1;
                        return leftDue.compareTo(rightDue);
                    });
                    for (DocumentSnapshot assignment : documents) {
                        addStudentAssignmentCard(assignment);
                    }
                    addStudentBookIllustration();
                }).addOnFailureListener(error -> {
                    if (generation == renderGeneration && !isFinishing()) {
                        content.removeView(loading);
                        addCard("Assignments unavailable", error.getMessage());
                        addStudentBookIllustration();
                    }
                });
    }

    private void addStudentAssignmentsHeading() {
        TextView heading = new TextView(this);
        heading.setText("My Assignments");
        heading.setTextColor(0xFF21134C);
        heading.setTextSize(20);
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(dp(2), dp(2), dp(2), dp(11));
        content.addView(heading, params);
    }

    private void addStudentAssignmentCard(DocumentSnapshot assignment) {
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(22));
        card.setCardElevation(dp(2));
        card.setStrokeWidth(dp(1));
        card.setStrokeColor(0xFFE5DFFF);
        card.setCardBackgroundColor(0xFFFFFFFF);
        card.setRippleColor(ColorStateList.valueOf(0x247C3AED));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.setMargins(0, dp(1), 0, dp(9));
        content.addView(card, cardParams);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), dp(9), dp(11), dp(9));
        card.addView(row);

        LinearLayout iconContainer = new LinearLayout(this);
        iconContainer.setGravity(Gravity.CENTER);
        GradientDrawable iconBackground = new GradientDrawable();
        iconBackground.setShape(GradientDrawable.OVAL);
        iconBackground.setColor(0xFFF0EBFF);
        iconContainer.setBackground(iconBackground);
        ImageView assignmentIcon = new ImageView(this);
        assignmentIcon.setImageResource(R.drawable.ic_assignment);
        assignmentIcon.setColorFilter(0xFF5522D4);
        iconContainer.addView(assignmentIcon, new LinearLayout.LayoutParams(dp(31), dp(31)));
        row.addView(iconContainer, new LinearLayout.LayoutParams(dp(58), dp(58)));

        LinearLayout details = new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams detailsParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        detailsParams.setMargins(dp(12), 0, dp(7), 0);
        row.addView(details, detailsParams);

        String titleText = assignment.getString("title");
        TextView title = new TextView(this);
        title.setText(TextUtils.isEmpty(titleText) ? "Assignment" : titleText);
        title.setTextColor(0xFF21134C);
        title.setTextSize(15);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setMaxLines(1);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        details.addView(title);

        String assignmentSubject = assignment.getString("subject");
        TextView subject = new TextView(this);
        subject.setText(TextUtils.isEmpty(assignmentSubject)
                ? (TextUtils.isEmpty(classSubject) ? "Subject not set" : classSubject)
                : assignmentSubject);
        subject.setTextColor(0xFF493A92);
        subject.setTextSize(13);
        LinearLayout.LayoutParams subjectParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subjectParams.topMargin = dp(2);
        details.addView(subject, subjectParams);

        LinearLayout dueRow = new LinearLayout(this);
        dueRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams dueRowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dueRowParams.topMargin = dp(3);
        details.addView(dueRow, dueRowParams);
        ImageView calendar = new ImageView(this);
        calendar.setImageResource(R.drawable.ic_calendar);
        calendar.setColorFilter(0xFF6D28D9);
        dueRow.addView(calendar, new LinearLayout.LayoutParams(dp(15), dp(15)));
        TextView due = new TextView(this);
        due.setText("Due: " + formatAssignmentDeadline(assignmentDeadline(assignment)));
        due.setTextColor(0xFF493A92);
        due.setTextSize(11);
        due.setMaxLines(1);
        due.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams dueParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        dueParams.setMarginStart(dp(5));
        dueRow.addView(due, dueParams);

        TextView arrow = new TextView(this);
        arrow.setText(">");
        arrow.setTextColor(0xFF5522D4);
        arrow.setTextSize(24);
        arrow.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        row.addView(arrow);

        card.setOnClickListener(v -> submitAssignment(assignment));
    }

    private void addStudentBookIllustration() {
        LinearLayout artwork = new LinearLayout(this);
        artwork.setGravity(Gravity.CENTER_HORIZONTAL);
        artwork.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams artworkParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        artworkParams.topMargin = dp(7);
        artworkParams.bottomMargin = dp(2);
        content.addView(artwork, artworkParams);

        ImageView graduationCap = new ImageView(this);
        graduationCap.setImageResource(R.drawable.ic_school_cap);
        LinearLayout.LayoutParams capParams = new LinearLayout.LayoutParams(dp(54), dp(54));
        capParams.bottomMargin = 0;
        artwork.addView(graduationCap, capParams);

        ImageView illustration = new ImageView(this);
        illustration.setImageResource(R.drawable.ic_open_book);
        illustration.setScaleType(ImageView.ScaleType.FIT_CENTER);
        artwork.addView(illustration, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(138)));
    }

    private void loadTeacherAssignments(int generation) {
        addTeacherClassCard();
        addTeacherCreateButton();
        addTeacherAssignmentsHeading();

        ProgressBar loading = new ProgressBar(this);
        LinearLayout.LayoutParams loadingParams = new LinearLayout.LayoutParams(dp(34), dp(34));
        loadingParams.gravity = Gravity.CENTER_HORIZONTAL;
        loadingParams.topMargin = dp(18);
        loadingParams.bottomMargin = dp(10);
        content.addView(loading, loadingParams);

        db.collection("assignments").whereEqualTo("classId", classId).limit(100).get()
                .addOnSuccessListener(records -> {
                    if (generation != renderGeneration || isFinishing()) return;
                    content.removeView(loading);
                    List<DocumentSnapshot> documents = new ArrayList<>(records.getDocuments());
                    Collections.sort(documents, (left, right) -> {
                        Date leftDue = assignmentDeadline(left);
                        Date rightDue = assignmentDeadline(right);
                        if (leftDue == null) return rightDue == null ? 0 : 1;
                        if (rightDue == null) return -1;
                        return rightDue.compareTo(leftDue);
                    });
                    if (documents.isEmpty()) {
                        addTeacherEmptyAssignments();
                    } else {
                        for (DocumentSnapshot assignment : documents) {
                            if (assignment.getTimestamp("dueAt") == null) {
                                Date legacyDue = parseDueDate(assignment.getString("dueDate"));
                                if (legacyDue != null) {
                                    assignment.getReference().update("dueAt", new Timestamp(legacyDue),
                                            "updatedAt", Timestamp.now())
                                            .addOnFailureListener(error -> toast(
                                                    "Could not update assignment deadline: "
                                                            + error.getMessage()));
                                }
                            }
                            addTeacherAssignmentCard(assignment);
                        }
                    }
                    addTeacherBookIllustration();
                })
                .addOnFailureListener(error -> {
                    if (generation != renderGeneration || isFinishing()) return;
                    content.removeView(loading);
                    addCard("Assignments unavailable", error.getMessage());
                    addTeacherBookIllustration();
                });
    }

    private void addTeacherClassCard() {
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(22));
        card.setCardElevation(dp(2));
        card.setStrokeWidth(dp(1));
        card.setStrokeColor(0xFFD8CCFF);
        card.setCardBackgroundColor(0xFFF0EAFE);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.setMargins(0, dp(1), 0, dp(10));
        content.addView(card, cardParams);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(10), dp(13), dp(10));
        card.addView(row);

        View iconSurface = new View(this);
        GradientDrawable iconBackground = new GradientDrawable();
        iconBackground.setShape(GradientDrawable.OVAL);
        iconBackground.setColor(0xFFE2D8FF);
        iconSurface.setBackground(iconBackground);
        ImageView classIcon = new ImageView(this);
        classIcon.setImageResource(R.drawable.ic_classes);
        classIcon.setColorFilter(0xFF5522D4);
        LinearLayout iconContainer = new LinearLayout(this);
        iconContainer.setGravity(Gravity.CENTER);
        iconContainer.setBackground(iconBackground);
        iconContainer.addView(classIcon, new LinearLayout.LayoutParams(dp(34), dp(34)));
        row.addView(iconContainer, new LinearLayout.LayoutParams(dp(54), dp(54)));

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams labelsParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        labelsParams.setMargins(dp(12), 0, dp(8), 0);
        row.addView(labels, labelsParams);

        TextView name = new TextView(this);
        name.setText(TextUtils.isEmpty(className) ? "Class" : className);
        name.setTextColor(0xFF21134C);
        name.setTextSize(17);
        name.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        labels.addView(name);

        TextView subject = new TextView(this);
        subject.setText(TextUtils.isEmpty(classSubject) ? "Subject not set" : classSubject);
        subject.setTextColor(0xFF655A91);
        subject.setTextSize(13);
        LinearLayout.LayoutParams subjectParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subjectParams.topMargin = dp(2);
        labels.addView(subject, subjectParams);

        TextView arrow = new TextView(this);
        arrow.setText("v");
        arrow.setTextColor(0xFF5522D4);
        arrow.setTextSize(20);
        arrow.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        row.addView(arrow);
    }

    private void addTeacherCreateButton() {
        MaterialButton button = new MaterialButton(this);
        button.setText("Create Assignment");
        button.setTextColor(0xFFFFFFFF);
        button.setTextSize(15);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setAllCaps(false);
        button.setIconResource(R.drawable.ic_add_white);
        button.setIconTint(ColorStateList.valueOf(0xFFFFFFFF));
        button.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
        button.setIconPadding(dp(10));
        button.setBackgroundResource(R.drawable.results_button_gradient);
        button.setBackgroundTintList(null);
        button.setCornerRadius(dp(24));
        button.setMinHeight(dp(52));
        button.setOnClickListener(v -> createAssignment());
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
        buttonParams.setMargins(dp(2), 0, dp(2), dp(13));
        content.addView(button, buttonParams);
    }

    private void addTeacherAssignmentsHeading() {
        LinearLayout heading = new LinearLayout(this);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams headingParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        headingParams.setMargins(dp(4), dp(1), dp(2), dp(7));
        content.addView(heading, headingParams);

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_assignment);
        icon.setColorFilter(0xFF5522D4);
        heading.addView(icon, new LinearLayout.LayoutParams(dp(23), dp(23)));

        TextView title = new TextView(this);
        title.setText("Assignment");
        title.setTextColor(0xFF251650);
        title.setTextSize(17);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleParams.setMargins(dp(9), 0, dp(10), 0);
        heading.addView(title, titleParams);

        View divider = new View(this);
        divider.setBackgroundColor(0xFFD9D0F5);
        heading.addView(divider, new LinearLayout.LayoutParams(0, dp(2), 1f));
    }

    private void addTeacherAssignmentCard(DocumentSnapshot assignment) {
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(22));
        card.setCardElevation(dp(2));
        card.setStrokeWidth(dp(1));
        card.setStrokeColor(0xFFE5DFFF);
        card.setCardBackgroundColor(0xFFFFFFFF);
        card.setRippleColor(ColorStateList.valueOf(0x247C3AED));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.setMargins(0, dp(2), 0, dp(8));
        content.addView(card, cardParams);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), dp(9), dp(9), dp(9));
        card.addView(row);

        LinearLayout iconContainer = new LinearLayout(this);
        iconContainer.setGravity(Gravity.CENTER);
        GradientDrawable iconBackground = new GradientDrawable();
        iconBackground.setShape(GradientDrawable.OVAL);
        iconBackground.setColor(0xFFF0EBFF);
        iconContainer.setBackground(iconBackground);
        ImageView assignmentIcon = new ImageView(this);
        assignmentIcon.setImageResource(R.drawable.ic_assignment);
        assignmentIcon.setColorFilter(0xFF5522D4);
        iconContainer.addView(assignmentIcon, new LinearLayout.LayoutParams(dp(30), dp(30)));
        row.addView(iconContainer, new LinearLayout.LayoutParams(dp(58), dp(58)));

        LinearLayout details = new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams detailsParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        detailsParams.setMargins(dp(11), 0, dp(6), 0);
        row.addView(details, detailsParams);

        String titleText = assignment.getString("title");
        TextView title = new TextView(this);
        title.setText(TextUtils.isEmpty(titleText) ? "Untitled assignment" : titleText);
        title.setTextColor(0xFF21134C);
        title.setTextSize(14);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setMaxLines(1);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        details.addView(title);

        String assignmentSubject = assignment.getString("subject");
        TextView subject = new TextView(this);
        subject.setText(TextUtils.isEmpty(assignmentSubject)
                ? (TextUtils.isEmpty(classSubject) ? "Subject not set" : classSubject)
                : assignmentSubject);
        subject.setTextColor(0xFF6B6388);
        subject.setTextSize(11);
        LinearLayout.LayoutParams subjectParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subjectParams.topMargin = dp(2);
        details.addView(subject, subjectParams);

        LinearLayout dueRow = new LinearLayout(this);
        dueRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams dueRowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dueRowParams.topMargin = dp(3);
        details.addView(dueRow, dueRowParams);
        ImageView calendar = new ImageView(this);
        calendar.setImageResource(R.drawable.ic_calendar);
        calendar.setColorFilter(0xFF6D28D9);
        dueRow.addView(calendar, new LinearLayout.LayoutParams(dp(14), dp(14)));
        TextView due = new TextView(this);
        due.setText("Due: " + formatAssignmentDeadline(assignmentDeadline(assignment)));
        due.setTextColor(0xFF665A91);
        due.setTextSize(10);
        due.setMaxLines(1);
        due.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams dueParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        dueParams.setMarginStart(dp(4));
        dueRow.addView(due, dueParams);

        boolean active = TextUtils.isEmpty(assignment.getString("status"))
                || "active".equalsIgnoreCase(assignment.getString("status"));
        TextView status = new TextView(this);
        status.setText(active ? "Active" : capitalize(assignment.getString("status")));
        status.setTextColor(active ? 0xFF168456 : 0xFF7A6B99);
        status.setTextSize(11);
        status.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        status.setGravity(Gravity.CENTER);
        status.setPadding(dp(10), dp(6), dp(10), dp(6));
        GradientDrawable statusBackground = new GradientDrawable();
        statusBackground.setColor(active ? 0xFFDDF7EC : 0xFFF0EDF6);
        statusBackground.setCornerRadius(dp(20));
        status.setBackground(statusBackground);
        row.addView(status);

        TextView arrow = new TextView(this);
        arrow.setText(">");
        arrow.setTextColor(0xFF5522D4);
        arrow.setTextSize(23);
        arrow.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        arrow.setPadding(dp(7), 0, dp(1), 0);
        row.addView(arrow);

        card.setOnClickListener(v -> showAssignmentSubmissions(assignment));
    }

    private String formatAssignmentDeadline(Date deadline) {
        if (deadline == null) return "Date unavailable";
        SimpleDateFormat format = new SimpleDateFormat("dd MMM yyyy - h:mm a", Locale.US);
        format.setTimeZone(TimeZone.getTimeZone("Asia/Karachi"));
        return format.format(deadline);
    }

    private String capitalize(String value) {
        if (TextUtils.isEmpty(value)) return "Inactive";
        return value.substring(0, 1).toUpperCase(Locale.US)
                + value.substring(1).toLowerCase(Locale.US);
    }

    private void addTeacherEmptyAssignments() {
        TextView empty = addCard("No assignments yet",
                "Create an assignment and it will appear here.");
        empty.setOnClickListener(null);
    }

    private void addTeacherBookIllustration() {
        ImageView illustration = new ImageView(this);
        illustration.setImageResource(R.drawable.ic_open_book);
        illustration.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(128));
        params.gravity = Gravity.CENTER_HORIZONTAL;
        params.topMargin = dp(1);
        params.bottomMargin = dp(4);
        content.addView(illustration, params);
    }

    private void createAnnouncement() {
        Intent intent = new Intent(this, CreateAnnouncementActivity.class);
        intent.putExtra("classId", classId);
        intent.putExtra("className", className);
        intent.putExtra("classSubject", classSubject);
        startActivity(intent);
    }

    private void createAssignment() {
        Intent intent = new Intent(this, CreateAssignmentActivity.class);
        intent.putExtra("classId", classId);
        intent.putExtra("subject", classSubject);
        startActivity(intent);
    }

    private void chooseDate(TextInputEditText input) {
        Calendar initial = Calendar.getInstance();
        DatePickerDialog picker = new DatePickerDialog(this, (dialog, year, month, day) -> {
            Calendar selected = Calendar.getInstance();
            selected.set(year, month, day);
            input.setText(new SimpleDateFormat("yyyy-MM-dd", Locale.US)
                    .format(selected.getTime()));
        }, initial.get(Calendar.YEAR), initial.get(Calendar.MONTH),
                initial.get(Calendar.DAY_OF_MONTH));
        picker.show();
    }

    private void chooseTime(TextInputEditText input) {
        Calendar initial = Calendar.getInstance();
        new TimePickerDialog(this, (picker, hour, minute) -> {
            Calendar selected = Calendar.getInstance();
            selected.set(Calendar.HOUR_OF_DAY, hour);
            selected.set(Calendar.MINUTE, minute);
            input.setText(new SimpleDateFormat("HH:mm", Locale.US).format(selected.getTime()));
        }, initial.get(Calendar.HOUR_OF_DAY), initial.get(Calendar.MINUTE), true).show();
    }

    private void createMaterial() {
        TextInputEditText[] fields = fields("Title", "Description", "Subject", "External resource URL");
        showForm("Add study material", fields, values -> {
            if (empty(values[0])) {
                toast("Title is required");
                return;
            }
            if (!empty(values[3]) && !android.util.Patterns.WEB_URL.matcher(values[3]).matches()) {
                toast("Enter a valid external URL");
                return;
            }
            Map<String, Object> data = baseRecord();
            data.put("title", values[0]);
            data.put("description", values[1]);
            data.put("subject", values[2]);
            data.put("externalResourceUrl", values[3]);
            saveClassRecord("materials", data);
        });
    }

    private void createTimetable() {
        TextInputEditText[] fields = fields("Day", "Subject", "Start time", "End time", "Room");
        showForm("Add timetable entry", fields, values -> {
            if (empty(values[0]) || empty(values[1]) || empty(values[2]) || empty(values[3])) {
                toast("Day, subject, and times are required");
                return;
            }
            Map<String, Object> data = baseRecord();
            data.put("day", values[0]);
            data.put("subject", values[1]);
            data.put("startTime", values[2]);
            data.put("endTime", values[3]);
            data.put("room", values[4]);
            saveClassRecord("timetable", data);
        });
    }

    private void submitAssignment(DocumentSnapshot assignment) {
        Intent intent = new Intent(this, StudentAssignmentDetailsActivity.class);
        intent.putExtra("classId", classId);
        intent.putExtra("className", className);
        intent.putExtra("classSubject", classSubject);
        intent.putExtra("assignmentId", assignment.getId());
        startActivity(intent);
    }

    private void showAssignmentSubmissions(DocumentSnapshot assignment) {
        openAssignmentSubmissions(assignment.getId());
    }

    private void reviewSubmissions() {
        db.collection("assignments").whereEqualTo("classId", classId).get()
                .addOnSuccessListener(assignments -> {
                    if (assignments.isEmpty()) {
                        toast("No assignments to review");
                        return;
                    }
                    List<String> options = new ArrayList<>();
                    List<DocumentSnapshot> documents = assignments.getDocuments();
                    for (DocumentSnapshot assignment : documents) {
                        options.add(safe(assignment.getString("title")));
                    }
                    new MaterialAlertDialogBuilder(this).setTitle("Select assignment")
                            .setItems(options.toArray(new String[0]), (dialog, which) ->
                                    openAssignmentSubmissions(documents.get(which).getId())).show();
                }).addOnFailureListener(error ->
                        toast("Could not load assignments: " + error.getMessage()));
    }

    private void openAssignmentSubmissions(String assignmentId) {
        Intent intent = new Intent(this, AssignmentSubmissionsActivity.class);
        intent.putExtra("classId", classId);
        intent.putExtra("assignmentId", assignmentId);
        startActivity(intent);
    }

    private void loadStudents() {
        int generation = renderGeneration;
        addHeading("Class students");
        db.collection("class_members").whereEqualTo("classId", classId).limit(100).get()
                .addOnSuccessListener(members -> {
                    if (generation != renderGeneration || isFinishing()) return;
                    if (members.isEmpty()) {
                        addCard("No students", "Students can join with the class code.");
                        return;
                    }
                    for (DocumentSnapshot member : members.getDocuments()) {
                        if (!"active".equals(member.getString("membershipStatus"))) continue;
                        String name = member.getString("studentName");
                        if (TextUtils.isEmpty(name)) name = member.getString("studentId");
                        String displayName = name;
                        TextView studentCard = addCard(displayName,
                                "Roll number: " + safe(member.getString("rollNumber")) +
                                        "\nTap for class member actions");
                        ImageStorage.setCardImage(studentCard,
                                member.getString("studentProfileImageBase64"), R.drawable.ic_profile);
                        studentCard.setOnClickListener(v -> showStudentActions(member, displayName));
                    }
                }).addOnFailureListener(error -> {
                    if (generation == renderGeneration && !isFinishing()) {
                        addCard("Students unavailable", error.getMessage());
                    }
                });
    }

    private void showStudentActions(DocumentSnapshot member, String studentName) {
        new MaterialAlertDialogBuilder(this).setTitle(studentName)
                .setItems(new String[]{"Edit roll number", "Remove from class"}, (dialog, which) -> {
                    if (which == 0) editRollNumber(member, studentName);
                    else confirmRemoveStudent(member, studentName);
                }).show();
    }

    private void editRollNumber(DocumentSnapshot member, String studentName) {
        TextInputEditText input = new TextInputEditText(this);
        input.setHint("Roll number");
        input.setText(member.getString("rollNumber"));
        new MaterialAlertDialogBuilder(this).setTitle("Roll number · " + studentName)
                .setView(input).setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (dialog, which) ->
                        member.getReference().update("rollNumber", value(input))
                                .addOnSuccessListener(v -> renderTab(2))
                                .addOnFailureListener(error ->
                                        toast("Could not save roll number: " + error.getMessage())))
                .show();
    }

    private void confirmRemoveStudent(DocumentSnapshot member, String studentName) {
        new MaterialAlertDialogBuilder(this).setTitle("Remove student?")
                .setMessage(studentName + " will lose access to this class and its class materials.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Remove", (dialog, which) -> member.getReference().delete()
                        .addOnSuccessListener(v -> {
                            toast("Student removed from class");
                            renderTab(2);
                        })
                        .addOnFailureListener(error ->
                                toast("Could not remove student: " + error.getMessage())))
                .show();
    }

    private Date parseDate(String value, String pattern) {
        SimpleDateFormat format = new SimpleDateFormat(pattern, Locale.US);
        format.setLenient(false);
        format.setTimeZone(TimeZone.getTimeZone("Asia/Karachi"));
        try {
            return format.parse(value);
        } catch (ParseException error) {
            return null;
        }
    }

    private void addTeacherAttendanceClassCard() {
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(18));
        card.setCardElevation(dp(2));
        card.setStrokeWidth(dp(1));
        card.setStrokeColor(0xFFE2D7FF);
        card.setCardBackgroundColor(0xFFF9F7FF);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.setMargins(dp(2), dp(3), dp(2), dp(9));
        content.addView(card, cardParams);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(8), dp(13), dp(8));
        card.addView(row);

        ImageView classIcon = new ImageView(this);
        GradientDrawable iconBackground = new GradientDrawable();
        iconBackground.setShape(GradientDrawable.OVAL);
        iconBackground.setColor(0xFFE3D8FF);
        classIcon.setBackground(iconBackground);
        classIcon.setImageResource(R.drawable.ic_classes);
        classIcon.setColorFilter(getColor(R.color.results_purple));
        classIcon.setPadding(dp(8), dp(8), dp(8), dp(8));
        row.addView(classIcon, new LinearLayout.LayoutParams(dp(46), dp(46)));

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams labelsParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        labelsParams.setMarginStart(dp(11));
        row.addView(labels, labelsParams);

        TextView name = new TextView(this);
        name.setText(className);
        name.setTextColor(getColor(R.color.text_primary));
        name.setTextSize(14);
        name.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        labels.addView(name);

        TextView subject = new TextView(this);
        String details = classSubject;
        if (details.isEmpty()) {
            details = ("Grade " + classGrade + " " + classSection).trim();
        }
        subject.setText(details);
        subject.setTextColor(getColor(R.color.text_secondary));
        subject.setTextSize(12);
        LinearLayout.LayoutParams subjectParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subjectParams.topMargin = dp(2);
        labels.addView(subject, subjectParams);
    }

    private TextView[] addAttendanceMetrics(LinearLayout container, String totalLabel) {
        String[] labels = {"Present", "Absent", totalLabel};
        int[] backgrounds = {0xFFE0F8EC, 0xFFFFE6EC, 0xFFE4F0FF};
        int[] strokes = {0xFFB6E9CE, 0xFFFFC7D3, 0xFFC9DFFF};
        int[] accents = {0xFF16834A, 0xFFD52F4A, 0xFF2257C7};

        LinearLayout row = new LinearLayout(this);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rowParams.setMargins(0, 0, 0, dp(8));
        container.addView(row, rowParams);

        TextView[] values = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            MaterialCardView tile = new MaterialCardView(this);
            tile.setRadius(dp(16));
            tile.setCardElevation(dp(1));
            tile.setStrokeWidth(dp(1));
            tile.setStrokeColor(strokes[i]);
            tile.setCardBackgroundColor(backgrounds[i]);

            LinearLayout body = new LinearLayout(this);
            body.setGravity(android.view.Gravity.CENTER);
            body.setOrientation(LinearLayout.VERTICAL);
            body.setPadding(dp(5), dp(8), dp(5), dp(8));
            tile.addView(body);

            if (i == 2) {
                ImageView icon = new ImageView(this);
                icon.setImageResource(R.drawable.ic_profile);
                icon.setColorFilter(accents[i]);
                body.addView(icon, new LinearLayout.LayoutParams(dp(19), dp(19)));
            } else {
                TextView icon = new TextView(this);
                icon.setText(i == 0 ? "✓" : "×");
                icon.setTextColor(0xFFFFFFFF);
                icon.setTextSize(13);
                icon.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                icon.setGravity(android.view.Gravity.CENTER);
                GradientDrawable iconBackground = new GradientDrawable();
                iconBackground.setShape(GradientDrawable.OVAL);
                iconBackground.setColor(accents[i]);
                icon.setBackground(iconBackground);
                body.addView(icon, new LinearLayout.LayoutParams(dp(19), dp(19)));
            }

            TextView value = new TextView(this);
            value.setText("0");
            value.setTextColor(getColor(R.color.text_primary));
            value.setTextSize(17);
            value.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            LinearLayout.LayoutParams valueParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            valueParams.topMargin = dp(2);
            body.addView(value, valueParams);

            TextView label = new TextView(this);
            label.setText(labels[i]);
            label.setTextColor(accents[i]);
            label.setTextSize(11);
            label.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            body.addView(label);

            LinearLayout.LayoutParams tileParams = new LinearLayout.LayoutParams(
                    0, dp(82), 1f);
            tileParams.setMargins(dp(3), 0, dp(3), 0);
            row.addView(tile, tileParams);
            values[i] = value;
        }
        return values;
    }

    private void loadTeacherAttendance() {
        int generation = renderGeneration;
        String today = formatPakistanDate("yyyy-MM-dd", new Date());
        TextView[] metrics = addAttendanceMetrics(content, "Total");
        ProgressBar loading = new ProgressBar(this);
        LinearLayout.LayoutParams loadingParams = new LinearLayout.LayoutParams(
                dp(36), dp(36));
        loadingParams.gravity = android.view.Gravity.CENTER_HORIZONTAL;
        loadingParams.bottomMargin = dp(12);
        content.addView(loading, loadingParams);

        db.collection("class_members").whereEqualTo("classId", classId).get()
                .addOnSuccessListener(members -> {
                    if (generation != renderGeneration || isFinishing()) return;
                    int total = 0;
                    Set<String> activeStudentIds = new HashSet<>();
                    for (DocumentSnapshot member : members.getDocuments()) {
                        String studentId = member.getString("studentId");
                        if ("active".equals(member.getString("membershipStatus"))
                                && studentId != null) {
                            total++;
                            activeStudentIds.add(studentId);
                        }
                    }
                    final int activeTotal = total;
                    db.collection("attendance").whereEqualTo("classId", classId).get()
                            .addOnSuccessListener(allRecords -> {
                                if (generation != renderGeneration || isFinishing()) return;
                                content.removeView(loading);
                                int present = 0;
                                int absent = 0;
                                Set<String> markedStudents = new HashSet<>();
                                for (DocumentSnapshot record : allRecords.getDocuments()) {
                                    if (!today.equals(record.getString("date"))) continue;
                                    String studentId = record.getString("studentId");
                                    if (studentId == null || !activeStudentIds.contains(studentId)) {
                                        continue;
                                    }
                                    if ("present".equals(record.getString("status"))) present++;
                                    else if ("absent".equals(record.getString("status"))) absent++;
                                    if ("present".equals(record.getString("status"))
                                            || "absent".equals(record.getString("status"))) {
                                        markedStudents.add(studentId);
                                    }
                                }
                                final int dailyPresent = present;
                                final int dailyAbsent = absent;
                                metrics[0].setText(String.valueOf(present));
                                metrics[1].setText(String.valueOf(absent));
                                metrics[2].setText(String.valueOf(activeTotal));

                                boolean allStudentsMarked = activeTotal > 0
                                        && markedStudents.size() >= activeTotal;
                                boolean available = isAttendanceAvailable();
                                TeacherAttendanceTodayCard todayCard =
                                        addTeacherAttendanceTodayCard(today);
                                updateTodayAttendanceCard(todayCard, present, absent, activeTotal,
                                        available, false);
                                todayCard.surface.setOnClickListener(v -> {
                                    boolean canMark = isAttendanceAvailable();
                                    boolean isComplete = Boolean.TRUE.equals(v.getTag());
                                    if (!canMark && !isComplete) {
                                        Toast.makeText(this,
                                                "Attendance opens at 7:00 AM Pakistan time",
                                                Toast.LENGTH_LONG).show();
                                        return;
                                    }
                                    openAttendanceForm(today);
                                });
                                if (activeTotal == 0) {
                                    addCard("No enrolled students",
                                            "Students can join this class with its class code.");
                                }

                                LinearLayout historyHeader = new LinearLayout(this);
                                historyHeader.setGravity(android.view.Gravity.CENTER_VERTICAL);
                                LinearLayout.LayoutParams historyHeaderParams =
                                        new LinearLayout.LayoutParams(
                                                ViewGroup.LayoutParams.MATCH_PARENT,
                                                ViewGroup.LayoutParams.WRAP_CONTENT);
                                historyHeaderParams.setMargins(dp(2), dp(5), dp(2), dp(6));
                                content.addView(historyHeader, historyHeaderParams);
                                TextView historyTitle = new TextView(this);
                                historyTitle.setText("Attendance History");
                                historyTitle.setTextColor(getColor(R.color.text_primary));
                                historyTitle.setTextSize(15);
                                historyTitle.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
                                historyHeader.addView(historyTitle, new LinearLayout.LayoutParams(
                                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                                teacherAttendanceHistoryAction = new TextView(this);
                                teacherAttendanceHistoryAction.setTextColor(
                                        getColor(R.color.results_purple));
                                teacherAttendanceHistoryAction.setTextSize(12);
                                teacherAttendanceHistoryAction.setTypeface(
                                        Typeface.DEFAULT, Typeface.BOLD);
                                teacherAttendanceHistoryAction.setPadding(
                                        dp(8), dp(8), dp(2), dp(8));
                                historyHeader.addView(teacherAttendanceHistoryAction);

                                TextInputLayout searchLayout = new TextInputLayout(this);
                                searchLayout.setHint("Search by date (YYYY-MM-DD)");
                                searchLayout.setBoxBackgroundMode(
                                        TextInputLayout.BOX_BACKGROUND_OUTLINE);
                                searchLayout.setBoxCornerRadii(dp(16), dp(16), dp(16), dp(16));
                                TextInputEditText search = new TextInputEditText(this);
                                search.setHint("Search attendance history");
                                search.setSingleLine(true);
                                searchLayout.addView(search);
                                LinearLayout.LayoutParams searchParams =
                                        new LinearLayout.LayoutParams(
                                                ViewGroup.LayoutParams.MATCH_PARENT,
                                                ViewGroup.LayoutParams.WRAP_CONTENT);
                                searchParams.bottomMargin = dp(6);
                                content.addView(searchLayout, searchParams);
                                searchLayout.setVisibility(showAllTeacherAttendance
                                        ? View.VISIBLE : View.GONE);

                                LinearLayout history = new LinearLayout(this);
                                history.setOrientation(LinearLayout.VERTICAL);
                                content.addView(history);
                                addTeacherAttendanceTipCard();
                                db.collection("attendance_sessions")
                                        .whereEqualTo("classId", classId).get()
                                        .addOnSuccessListener(sessions -> {
                                                        if (generation != renderGeneration
                                                                || isFinishing()) return;
                                                                        DocumentSnapshot todaySession = null;
                                                                        for (DocumentSnapshot session
                                                                                : sessions.getDocuments()) {
                                                                            if (today.equals(session.getString("date"))) {
                                                                                todaySession = session;
                                                                                break;
                                                                            }
                                                                        }
                                                                        boolean sessionComplete =
                                                                                todaySession == null
                                                                                        ? allStudentsMarked
                                                                                        : "complete".equals(
                                                                                        todaySession.getString(
                                                                                                "status"));
                                                                        updateTodayAttendanceCard(todayCard,
                                                                                dailyPresent, dailyAbsent, activeTotal,
                                                                                available, sessionComplete);
                                                        Map<String, AttendanceDay> days =
                                                                buildAttendanceDays(
                                                                        allRecords.getDocuments(),
                                                                        sessions.getDocuments());
                                                        bindTeacherAttendanceHistory(history, days,
                                                                search, searchLayout, activeTotal);
                                                    })
                                                    .addOnFailureListener(error -> {
                                                        if (generation != renderGeneration
                                                                || isFinishing()) return;
                                                        addCard("Session summaries unavailable",
                                                                safe(error.getMessage()));
                                                        updateTodayAttendanceCard(todayCard,
                                                                dailyPresent, dailyAbsent, activeTotal,
                                                                available, false);
                                                        Map<String, AttendanceDay> days =
                                                                buildAttendanceDays(
                                                                        allRecords.getDocuments(),
                                                                        Collections.emptyList());
                                                        bindTeacherAttendanceHistory(history, days,
                                                                search, searchLayout, activeTotal);
                                                    });
                            }).addOnFailureListener(error -> {
                                if (generation == renderGeneration && !isFinishing()) {
                                    content.removeView(loading);
                                    addCard("Attendance unavailable", safe(error.getMessage()));
                                }
                            });
                }).addOnFailureListener(error -> {
                    if (generation == renderGeneration && !isFinishing()) {
                        content.removeView(loading);
                        addCard("Students unavailable", safe(error.getMessage()));
                    }
                });
    }

    private TeacherAttendanceTodayCard addTeacherAttendanceTodayCard(String date) {
        TeacherAttendanceTodayCard card = new TeacherAttendanceTodayCard();
        card.surface = new MaterialCardView(this);
        card.surface.setRadius(dp(18));
        card.surface.setCardElevation(dp(2));
        card.surface.setStrokeWidth(dp(1));
        card.surface.setStrokeColor(0xFFD8CCFF);
        card.surface.setCardBackgroundColor(0xFFF5F0FF);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.setMargins(dp(2), dp(1), dp(2), dp(10));
        content.addView(card.surface, cardParams);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), dp(9), dp(10), dp(9));
        card.surface.addView(row);

        ImageView calendar = new ImageView(this);
        GradientDrawable iconBackground = new GradientDrawable();
        iconBackground.setShape(GradientDrawable.OVAL);
        iconBackground.setColor(0xFFE7DEFF);
        calendar.setBackground(iconBackground);
        calendar.setImageResource(R.drawable.ic_calendar);
        calendar.setColorFilter(getColor(R.color.results_purple));
        calendar.setPadding(dp(7), dp(7), dp(7), dp(7));
        row.addView(calendar, new LinearLayout.LayoutParams(dp(38), dp(38)));

        LinearLayout details = new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams detailsParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        detailsParams.setMarginStart(dp(8));
        row.addView(details, detailsParams);

        TextView title = new TextView(this);
        title.setText("Today's Attendance");
        title.setTextColor(getColor(R.color.text_primary));
        title.setTextSize(13);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        details.addView(title);

        card.date = new TextView(this);
        card.date.setText(displayAttendanceDate(date));
        card.date.setTextColor(getColor(R.color.text_secondary));
        card.date.setTextSize(10);
        LinearLayout.LayoutParams dateParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dateParams.topMargin = dp(2);
        details.addView(card.date, dateParams);

        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(android.view.Gravity.END | android.view.Gravity.CENTER_VERTICAL);
        actions.setOrientation(LinearLayout.VERTICAL);
        row.addView(actions);

        card.status = new TextView(this);
        card.status.setTextSize(9);
        card.status.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        card.status.setGravity(android.view.Gravity.CENTER);
        card.status.setPadding(dp(8), dp(5), dp(8), dp(5));
        actions.addView(card.status);

        card.action = new TextView(this);
        card.action.setText("View Details  ›");
        card.action.setTextColor(getColor(R.color.results_purple));
        card.action.setTextSize(10);
        card.action.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        card.action.setGravity(android.view.Gravity.END);
        LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        actionParams.topMargin = dp(4);
        actions.addView(card.action, actionParams);
        return card;
    }

    private void updateTodayAttendanceCard(TeacherAttendanceTodayCard card, int present,
                                           int absent, int total, boolean available,
                                           boolean complete) {
        card.surface.setTag(complete);
        card.surface.setContentDescription("Today's attendance for "
                + card.date.getText() + ": " + present + " present, " + absent
                + " absent, " + total + " total. "
                + (complete ? "Complete" : "Not marked"));
        card.status.setText(complete ? "Complete" : "Not Marked");
        int foreground = getColor(complete ? R.color.accent_green : R.color.accent_amber);
        int background = getColor(complete ? R.color.card_green : R.color.card_amber);
        card.status.setTextColor(foreground);
        GradientDrawable badge = new GradientDrawable();
        badge.setColor(background);
        badge.setCornerRadius(dp(18));
        card.status.setBackground(badge);
        card.action.setAlpha(available || complete ? 1f : 0.65f);
    }

    private void bindTeacherAttendanceHistory(LinearLayout history,
                                             Map<String, AttendanceDay> days,
                                             TextInputEditText search,
                                             TextInputLayout searchLayout,
                                             int currentClassSize) {
        teacherAttendanceHistoryAction.setText(
                showAllTeacherAttendance ? "Show Less  ↑" : "View All  ›");
        teacherAttendanceHistoryAction.setVisibility(days.size() > 3
                ? View.VISIBLE : View.GONE);
        teacherAttendanceHistoryAction.setOnClickListener(v -> {
            showAllTeacherAttendance = !showAllTeacherAttendance;
            if (!showAllTeacherAttendance) search.setText("");
            searchLayout.setVisibility(showAllTeacherAttendance ? View.VISIBLE : View.GONE);
            teacherAttendanceHistoryAction.setText(
                    showAllTeacherAttendance ? "Show Less  ↑" : "View All  ›");
            renderAttendanceHistory(history, days, search.getText(), currentClassSize);
        });
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                renderAttendanceHistory(history, days, s, currentClassSize);
            }
            @Override
            public void afterTextChanged(Editable s) { }
        });
        renderAttendanceHistory(history, days, search.getText(), currentClassSize);
    }

    private void renderAttendanceHistory(LinearLayout history,
                                         Map<String, AttendanceDay> days,
                                         CharSequence query, int currentClassSize) {
        history.removeAllViews();
        String filter = query == null ? "" : query.toString().trim();
        int shown = 0;
        for (Map.Entry<String, AttendanceDay> entry : days.entrySet()) {
            if (!entry.getKey().contains(filter)) continue;
            if (!showAllTeacherAttendance && shown >= 3) break;
            AttendanceDay day = entry.getValue();
            boolean complete = day.complete || (!day.requiresSession && currentClassSize > 0
                    && day.total >= currentClassSize);
            addTeacherAttendanceHistoryCard(history, entry.getKey(), day, complete);
            shown++;
        }
        if (shown == 0) {
            addCard(history, filter.isEmpty() ? "No attendance history" : "No matching dates",
                    filter.isEmpty() ? "Saved class sessions will appear here."
                            : "Try another date or clear the search.");
        }
    }

    private void addTeacherAttendanceHistoryCard(LinearLayout history, String date,
                                                 AttendanceDay day, boolean complete) {
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(16));
        card.setCardElevation(dp(1));
        card.setStrokeWidth(dp(1));
        card.setStrokeColor(0xFFE5DDF4);
        card.setCardBackgroundColor(getColor(R.color.surface));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.setMargins(dp(2), dp(2), dp(2), dp(6));
        history.addView(card, cardParams);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(dp(8), dp(7), dp(8), dp(7));
        card.addView(row);

        ImageView calendar = new ImageView(this);
        GradientDrawable iconBackground = new GradientDrawable();
        iconBackground.setShape(GradientDrawable.OVAL);
        iconBackground.setColor(0xFFEAE3FF);
        calendar.setBackground(iconBackground);
        calendar.setImageResource(R.drawable.ic_calendar);
        calendar.setColorFilter(getColor(R.color.results_purple));
        calendar.setPadding(dp(6), dp(6), dp(6), dp(6));
        row.addView(calendar, new LinearLayout.LayoutParams(dp(34), dp(34)));

        LinearLayout details = new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams detailsParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        detailsParams.setMarginStart(dp(8));
        row.addView(details, detailsParams);

        TextView dateText = new TextView(this);
        dateText.setText(displayAttendanceDate(date));
        dateText.setTextColor(getColor(R.color.text_primary));
        dateText.setTextSize(12);
        dateText.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        details.addView(dateText);

        TextView summary = new TextView(this);
        summary.setText(day.present + " Present · " + day.absent + " Absent");
        summary.setTextColor(getColor(R.color.text_secondary));
        summary.setTextSize(10);
        LinearLayout.LayoutParams summaryParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        summaryParams.topMargin = dp(2);
        details.addView(summary, summaryParams);

        TextView status = new TextView(this);
        status.setText(complete ? "Complete" : "Incomplete");
        status.setTextColor(getColor(complete ? R.color.accent_green : R.color.accent_amber));
        status.setTextSize(9);
        status.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        status.setPadding(dp(8), dp(5), dp(8), dp(5));
        GradientDrawable statusBackground = new GradientDrawable();
        statusBackground.setColor(getColor(complete ? R.color.card_green : R.color.card_amber));
        statusBackground.setCornerRadius(dp(16));
        status.setBackground(statusBackground);
        row.addView(status);

        card.setOnClickListener(v -> openAttendanceForm(date));
    }

    private void addTeacherAttendanceTipCard() {
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(18));
        card.setCardElevation(dp(1));
        card.setStrokeWidth(dp(1));
        card.setStrokeColor(0xFFE6DCFF);
        card.setCardBackgroundColor(0xFFF4F0FF);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.setMargins(dp(2), dp(4), dp(2), dp(8));
        content.addView(card, cardParams);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(9), dp(12), dp(9));
        card.addView(row);

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_calendar);
        icon.setColorFilter(getColor(R.color.results_purple));
        icon.setPadding(dp(5), dp(5), dp(5), dp(5));
        row.addView(icon, new LinearLayout.LayoutParams(dp(38), dp(38)));

        TextView message = new TextView(this);
        message.setText("Track attendance\nfor better progress");
        message.setTextColor(getColor(R.color.results_purple));
        message.setTextSize(12);
        message.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams messageParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        messageParams.setMarginStart(dp(10));
        row.addView(message, messageParams);
    }

    private Map<String, AttendanceDay> buildAttendanceDays(
            List<DocumentSnapshot> records, List<DocumentSnapshot> sessions) {
        Map<String, AttendanceDay> days = new java.util.TreeMap<>(Collections.reverseOrder());
        for (DocumentSnapshot record : records) {
            String date = record.getString("date");
            if (date == null) continue;
            AttendanceDay day = days.get(date);
            if (day == null) {
                day = new AttendanceDay();
                days.put(date, day);
            }
            day.total++;
            day.requiresSession = day.requiresSession || record.contains("savedAt");
            if ("present".equals(record.getString("status"))) day.present++;
            else if ("absent".equals(record.getString("status"))) day.absent++;
        }
        for (DocumentSnapshot session : sessions) {
            String date = session.getString("date");
            if (date == null) continue;
            AttendanceDay day = days.get(date);
            if (day == null) {
                day = new AttendanceDay();
                days.put(date, day);
            }
            Long present = session.getLong("presentCount");
            Long absent = session.getLong("absentCount");
            Long total = session.getLong("totalStudents");
            if (present != null) day.present = present.intValue();
            if (absent != null) day.absent = absent.intValue();
            if (total != null) day.total = total.intValue();
            day.complete = "complete".equals(session.getString("status"));
        }
        return days;
    }

    private TextView addCard(LinearLayout container, String title, String body) {
        TextView card = SchoolUi.addCard(container, title, body);
        return card;
    }

    private void openAttendanceForm(String date) {
        Intent intent = new Intent(this, TeacherAttendanceMarkingActivity.class);
        intent.putExtra("classId", classId);
        intent.putExtra("className", className);
        intent.putExtra("date", date);
        startActivity(intent);
    }

    private boolean isAttendanceAvailable() {
        Calendar now = Calendar.getInstance(TimeZone.getTimeZone("Asia/Karachi"));
        return now.get(Calendar.HOUR_OF_DAY) >= 7;
    }

    private String displayAttendanceDate(String isoDate) {
        Date parsed = parseDate(isoDate, "yyyy-MM-dd");
        if (parsed == null) return isoDate;
        SimpleDateFormat display = new SimpleDateFormat("dd MMMM yyyy", Locale.US);
        display.setTimeZone(TimeZone.getTimeZone("Asia/Karachi"));
        return display.format(parsed);
    }

    private String formatPakistanDate(String pattern, Date date) {
        SimpleDateFormat format = new SimpleDateFormat(pattern, Locale.US);
        format.setTimeZone(TimeZone.getTimeZone("Asia/Karachi"));
        return format.format(date);
    }

    private static final class AttendanceDay {
        private int present;
        private int absent;
        private int total;
        private boolean complete;
        private boolean requiresSession;
    }

    private static final class TeacherAttendanceTodayCard {
        private MaterialCardView surface;
        private TextView date;
        private TextView status;
        private TextView action;
    }

    private void addAttendanceStudentRow(DocumentSnapshot member, String currentStatus) {
        String studentId = member.getString("studentId");
        if (studentId == null) return;

        String memberName = safe(member.getString("studentName"));
        final String name = memberName.isEmpty() ? studentId : memberName;
        MaterialCardView surface = new MaterialCardView(this);
        surface.setRadius(dp(18));
        surface.setCardElevation(dp(2));
        surface.setStrokeWidth(dp(1));
        surface.setStrokeColor(getColor(R.color.secondary));
        surface.setCardBackgroundColor(getColor(R.color.surface));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(16), dp(14), dp(16), dp(14));

        LinearLayout header = new LinearLayout(this);
        header.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView identity = new TextView(this);
        identity.setText(name + "\nRoll number: " + safe(member.getString("rollNumber")));
        identity.setTextSize(14);
        identity.setTextColor(getColor(R.color.text_primary));
        identity.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams identityParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        header.addView(identity, identityParams);

        TextView badge = new TextView(this);
        badge.setText(attendanceLabel(currentStatus));
        badge.setTextSize(11);
        badge.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        badge.setTextColor(attendanceColor(currentStatus));
        badge.setPadding(dp(10), dp(6), dp(10), dp(6));
        GradientDrawable badgeBackground = new GradientDrawable();
        badgeBackground.setColor(attendanceSurfaceColor(currentStatus));
        badgeBackground.setCornerRadius(dp(18));
        badge.setBackground(badgeBackground);
        header.addView(badge);

        MaterialButton clearButton = new MaterialButton(this,
                null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        clearButton.setText("Clear mark");
        clearButton.setTextSize(11);
        clearButton.setMinHeight(dp(34));
        clearButton.setInsetTop(0);
        clearButton.setInsetBottom(0);
        clearButton.setVisibility(TextUtils.isEmpty(currentStatus) ? View.GONE : View.VISIBLE);
        LinearLayout.LayoutParams clearParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clearParams.setMarginStart(dp(6));
        header.addView(clearButton, clearParams);
        row.addView(header);

        LinearLayout choices = new LinearLayout(this);
        choices.setGravity(android.view.Gravity.CENTER_VERTICAL);
        MaterialCheckBox present = attendanceCheckBox("Present", R.color.success);
        MaterialCheckBox absent = attendanceCheckBox("Absent", R.color.error);
        MaterialCheckBox leave = attendanceCheckBox("Leave", R.color.warning);
        choices.addView(present, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        choices.addView(absent, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        choices.addView(leave, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams choicesParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        choicesParams.topMargin = dp(12);
        row.addView(choices, choicesParams);
        surface.addView(row);

        LinearLayout.LayoutParams surfaceParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        surfaceParams.setMargins(dp(2), dp(2), dp(2), dp(12));
        surface.setLayoutParams(surfaceParams);
        content.addView(surface);
        SchoolUi.animateIn(surface);

        TextView statusBadge = badge;
        clearButton.setOnClickListener(v -> {
            present.setChecked(false);
            absent.setChecked(false);
            leave.setChecked(false);
            updateAttendanceBadge(statusBadge, badgeBackground, "");
            clearButton.setVisibility(View.GONE);
            stageAttendance(studentId, "");
        });
        setAttendanceChoice(present, absent, leave, "present",
                studentId, statusBadge, badgeBackground, clearButton);
        setAttendanceChoice(absent, present, leave, "absent",
                studentId, statusBadge, badgeBackground, clearButton);
        setAttendanceChoice(leave, present, absent, "leave",
                studentId, statusBadge, badgeBackground, clearButton);
        present.setChecked("present".equals(currentStatus));
        absent.setChecked("absent".equals(currentStatus));
        leave.setChecked("leave".equals(currentStatus));
        attendanceControls.add(present);
        attendanceControls.add(absent);
        attendanceControls.add(leave);
        attendanceControls.add(clearButton);
    }

    private MaterialCheckBox attendanceCheckBox(String label, int tintColor) {
        MaterialCheckBox checkBox = new MaterialCheckBox(this);
        checkBox.setText(label);
        checkBox.setTextSize(12);
        checkBox.setButtonTintList(ColorStateList.valueOf(getColor(tintColor)));
        checkBox.setMinHeight(dp(48));
        return checkBox;
    }

    private void setAttendanceChoice(MaterialCheckBox selected, MaterialCheckBox firstOther,
                                     MaterialCheckBox secondOther, String status, String studentId,
                                     TextView badge, GradientDrawable badgeBackground,
                                     MaterialButton clearButton) {
        selected.setOnClickListener(v -> {
            if (!selected.isChecked()) selected.setChecked(true);
            firstOther.setChecked(false);
            secondOther.setChecked(false);
            updateAttendanceBadge(badge, badgeBackground, status);
            clearButton.setVisibility(View.VISIBLE);
            stageAttendance(studentId, status);
        });
    }

    private void updateAttendanceBadge(TextView badge, GradientDrawable background, String status) {
        badge.setText(attendanceLabel(status));
        badge.setTextColor(attendanceColor(status));
        background.setColor(attendanceSurfaceColor(status));
    }

    private void stageAttendance(String studentId, String status) {
        String originalStatus = currentAttendanceStatuses.get(studentId);
        if (originalStatus == null) originalStatus = "";
        if (status.equals(originalStatus)) stagedAttendance.remove(studentId);
        else stagedAttendance.put(studentId, status);
        refreshAttendanceSaveButton();
    }

    private void refreshAttendanceSaveButton() {
        if (saveAttendanceButton != null) saveAttendanceButton.setEnabled(!stagedAttendance.isEmpty());
    }

    private void saveAttendanceBatch() {
        if (stagedAttendance.isEmpty()) {
            toast("There are no attendance changes to save");
            return;
        }
        String teacherId = FirebaseAuth.getInstance().getUid();
        if (teacherId == null) {
            toast("Please sign in again");
            return;
        }
        List<Map.Entry<String, String>> changes = new ArrayList<>(stagedAttendance.entrySet());
        saveAttendanceButton.setEnabled(false);
        for (View control : attendanceControls) control.setEnabled(false);
        commitAttendanceChunk(changes, 0, teacherId);
    }

    private void commitAttendanceChunk(List<Map.Entry<String, String>> changes,
                                       int startIndex, String teacherId) {
        if (startIndex >= changes.size()) {
            toast("Attendance saved");
            renderTab(3);
            return;
        }
        int endIndex = Math.min(startIndex + 450, changes.size());
        WriteBatch batch = db.batch();
        for (int i = startIndex; i < endIndex; i++) {
            Map.Entry<String, String> entry = changes.get(i);
            String studentId = entry.getKey();
            String status = entry.getValue();
            String attendanceId = classId + "_" + studentId + "_" + attendanceDate;
            com.google.firebase.firestore.DocumentReference reference =
                    db.collection("attendance").document(attendanceId);
            if (status.isEmpty()) {
                batch.delete(reference);
                continue;
            }
            Map<String, Object> record = new HashMap<>();
            record.put("attendanceId", attendanceId);
            record.put("classId", classId);
            record.put("studentId", studentId);
            record.put("studentName", safe(currentAttendanceNames.get(studentId)));
            record.put("date", attendanceDate);
            record.put("period", "");
            record.put("status", status);
            record.put("markedBy", teacherId);
            record.put("updatedAt", Timestamp.now());
            batch.set(reference, record);
        }
        batch.commit().addOnSuccessListener(v ->
                commitAttendanceChunk(changes, endIndex, teacherId))
                .addOnFailureListener(error -> {
                    toast(startIndex == 0
                            ? "Could not save attendance: " + error.getMessage()
                            : "Some marks were saved, but the remaining changes failed: "
                                    + error.getMessage());
                    renderTab(3);
                });
    }

    private String attendanceLabel(String status) {
        if ("present".equals(status)) return "Present";
        if ("absent".equals(status)) return "Absent";
        if ("leave".equals(status)) return "Leave";
        return "Not marked";
    }

    private int attendanceColor(String status) {
        if ("present".equals(status)) return getColor(R.color.success);
        if ("absent".equals(status)) return getColor(R.color.error);
        if ("leave".equals(status)) return getColor(R.color.warning);
        return getColor(R.color.text_secondary);
    }

    private int attendanceSurfaceColor(String status) {
        if ("present".equals(status)) return getColor(R.color.card_green);
        if ("absent".equals(status)) return getColor(R.color.card_rose);
        if ("leave".equals(status)) return getColor(R.color.card_amber);
        return getColor(R.color.card_blue);
    }

    private void loadStudentAttendance() {
        stopStudentAttendanceListener();
        int generation = renderGeneration;
        String uid = FirebaseAuth.getInstance().getUid();
        LinearLayout attendancePanel = new LinearLayout(this);
        attendancePanel.setOrientation(LinearLayout.VERTICAL);
        content.addView(attendancePanel);
        ProgressBar loading = new ProgressBar(this);
        LinearLayout.LayoutParams loadingParams = new LinearLayout.LayoutParams(dp(36), dp(36));
        loadingParams.gravity = android.view.Gravity.CENTER_HORIZONTAL;
        loadingParams.bottomMargin = dp(12);
        attendancePanel.addView(loading, loadingParams);
        studentAttendanceListener = db.collection("attendance")
                .whereEqualTo("studentId", uid)
                .whereEqualTo("classId", classId)
                .addSnapshotListener((records, error) -> {
                    if (generation != renderGeneration || isFinishing()) return;
                    if (error != null) {
                        attendancePanel.removeAllViews();
                        addCard(attendancePanel, "Attendance unavailable", error.getMessage());
                        return;
                    }
                    if (records == null) return;
                    latestStudentAttendance = new ArrayList<>(records.getDocuments());
                    if (studentSessionsLoaded) {
                        renderStudentAttendanceData(attendancePanel, latestStudentAttendance,
                                completedAttendanceDates);
                    }
                });
        studentSessionListener = db.collection("attendance_sessions")
                .whereEqualTo("classId", classId)
                .addSnapshotListener((sessions, error) -> {
                    if (generation != renderGeneration || isFinishing()) return;
                    if (error != null) {
                        studentSessionError = safe(error.getMessage());
                        showStudentSessionError(attendancePanel);
                        return;
                    }
                    studentSessionError = null;
                    studentSessionsLoaded = true;
                    completedAttendanceDates.clear();
                    if (sessions != null) {
                        for (DocumentSnapshot session : sessions.getDocuments()) {
                            if ("complete".equals(session.getString("status"))) {
                                String completedDate = session.getString("date");
                                if (completedDate != null) {
                                    completedAttendanceDates.add(completedDate);
                                }
                            }
                        }
                    }
                    if (latestStudentAttendance != null) {
                        renderStudentAttendanceData(attendancePanel, latestStudentAttendance,
                                completedAttendanceDates);
                    }
                });
    }

    private void stopStudentAttendanceListener() {
        if (studentAttendanceListener != null) {
            studentAttendanceListener.remove();
            studentAttendanceListener = null;
        }
        if (studentSessionListener != null) {
            studentSessionListener.remove();
            studentSessionListener = null;
        }
        studentSessionsLoaded = false;
        latestStudentAttendance = null;
        completedAttendanceDates.clear();
        studentSessionError = null;
    }

    private void renderStudentAttendanceData(LinearLayout panel,
                                             List<DocumentSnapshot> records,
                                             Set<String> completedDates) {
        panel.removeAllViews();
        if (studentSessionError != null) {
            showStudentSessionError(panel);
            return;
        }
        Map<String, String> allSavedStatuses = new HashMap<>();
        AttendanceCounts overall = new AttendanceCounts();
        for (DocumentSnapshot record : records) {
            String recordDate = record.getString("date");
            String status = record.getString("status");
            if (recordDate == null || status == null) continue;
            if (record.contains("savedAt") && !completedDates.contains(recordDate)) continue;
            overall.add(status);
            allSavedStatuses.put(recordDate, status);
        }
        int countedDays = overall.present + overall.absent;
        int percentage = countedDays == 0 ? 0
                : Math.round(100f * overall.present / countedDays);
        addStudentOverallAttendanceCard(panel, percentage);

        TextView[] metrics = addAttendanceMetrics(panel, "Total");
        metrics[0].setText(String.valueOf(overall.present));
        metrics[1].setText(String.valueOf(overall.absent));
        metrics[2].setText(String.valueOf(countedDays));

        addStudentAttendanceHistoryHeader(panel);
        renderStudentRecentAttendance(panel, allSavedStatuses);
    }

    private void addStudentOverallAttendanceCard(LinearLayout panel, int percentage) {
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(17));
        card.setCardElevation(dp(1));
        card.setStrokeWidth(dp(1));
        card.setStrokeColor(0xFFE5DDF4);
        card.setCardBackgroundColor(getColor(R.color.surface));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.setMargins(dp(2), dp(2), dp(2), dp(8));
        panel.addView(card, cardParams);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(13), dp(10), dp(13), dp(11));
        card.addView(body);

        TextView heading = new TextView(this);
        heading.setText("Overall Attendance");
        heading.setTextColor(getColor(R.color.text_primary));
        heading.setTextSize(13);
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        body.addView(heading);

        TextView value = new TextView(this);
        value.setText(percentage + "%");
        value.setTextColor(getColor(R.color.accent_green));
        value.setTextSize(30);
        value.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams valueParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        valueParams.topMargin = dp(1);
        body.addView(value, valueParams);

        ProgressBar progress = new ProgressBar(this, null,
                android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setProgress(percentage);
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(
                getColor(R.color.accent_green)));
        progress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(
                getColor(R.color.secondary)));
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(9));
        progressParams.topMargin = dp(2);
        body.addView(progress, progressParams);
    }

    private void addStudentAttendanceHistoryHeader(LinearLayout panel) {
        LinearLayout header = new LinearLayout(this);
        header.setGravity(android.view.Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams headerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        headerParams.setMargins(dp(2), dp(3), dp(2), dp(5));
        panel.addView(header, headerParams);

        TextView title = new TextView(this);
        title.setText("Recent Attendance");
        title.setTextColor(getColor(R.color.text_primary));
        title.setTextSize(15);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        header.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView action = new TextView(this);
        action.setText("View All  ›");
        action.setTextColor(getColor(R.color.results_purple));
        action.setTextSize(12);
        action.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        action.setPadding(dp(8), dp(8), dp(2), dp(8));
        header.addView(action);
        action.setOnClickListener(v -> openStudentAttendanceHistory());
    }

    private void openStudentAttendanceHistory() {
        Intent intent = new Intent(this, StudentAttendanceHistoryActivity.class);
        intent.putExtra("classId", classId);
        intent.putExtra("className", className);
        startActivity(intent);
    }

    private void renderStudentRecentAttendance(LinearLayout panel,
                                               Map<String, String> savedStatuses) {
        Map<String, String> sorted = new java.util.TreeMap<>(Collections.reverseOrder());
        sorted.putAll(savedStatuses);
        int displayed = 0;
        MaterialCardView list = new MaterialCardView(this);
        list.setRadius(dp(16));
        list.setCardElevation(dp(1));
        list.setStrokeWidth(dp(1));
        list.setStrokeColor(0xFFE5DDF4);
        list.setCardBackgroundColor(getColor(R.color.surface));

        LinearLayout rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        list.addView(rows);
        for (Map.Entry<String, String> entry : sorted.entrySet()) {
            if (displayed >= 4) break;
            String status = entry.getValue();
            if (!"present".equals(status) && !"absent".equals(status)
                    && !"leave".equals(status)) continue;

            LinearLayout row = new LinearLayout(this);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(7), dp(10), dp(7));
            rows.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));

            ImageView calendar = new ImageView(this);
            calendar.setImageResource(R.drawable.ic_calendar);
            calendar.setColorFilter(getColor(R.color.results_purple));
            row.addView(calendar, new LinearLayout.LayoutParams(dp(23), dp(23)));

            TextView date = new TextView(this);
            date.setText(displayAttendanceDate(entry.getKey()));
            date.setTextColor(getColor(R.color.text_primary));
            date.setTextSize(12);
            date.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            LinearLayout.LayoutParams dateParams = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            dateParams.setMarginStart(dp(11));
            row.addView(date, dateParams);

            TextView badge = new TextView(this);
            String label = "leave".equals(status) ? "Leave"
                    : "present".equals(status) ? "Present" : "Absent";
            boolean present = "present".equals(status);
            int foreground = getColor(present ? R.color.accent_green
                    : "absent".equals(status) ? R.color.error : R.color.accent_amber);
            int background = getColor(present ? R.color.card_green
                    : "absent".equals(status) ? R.color.card_rose : R.color.card_amber);
            badge.setText(label);
            badge.setTextColor(foreground);
            badge.setTextSize(10);
            badge.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            badge.setGravity(android.view.Gravity.CENTER);
            badge.setPadding(dp(9), dp(4), dp(9), dp(4));
            GradientDrawable badgeBackground = new GradientDrawable();
            badgeBackground.setColor(background);
            badgeBackground.setCornerRadius(dp(16));
            badge.setBackground(badgeBackground);
            row.addView(badge);

            if (displayed < 3) {
                View divider = new View(this);
                divider.setBackgroundColor(0xFFEAE5F5);
                rows.addView(divider, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
            }
            displayed++;
        }

        if (displayed == 0) {
            addCard(panel, "No attendance yet",
                    "Published attendance will appear here.");
            return;
        }
        LinearLayout.LayoutParams listParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        listParams.setMargins(dp(2), dp(2), dp(2), dp(8));
        panel.addView(list, listParams);
    }

    private void showStudentSessionError(LinearLayout panel) {
        panel.removeAllViews();
        addCard(panel, "Session status unavailable",
                studentSessionError == null ? "Please try again."
                        : studentSessionError);
    }

    private static final class AttendanceCounts {
        private int present;
        private int absent;
        private int leave;

        private void add(String status) {
            if ("present".equals(status)) present++;
            else if ("absent".equals(status)) absent++;
            else if ("leave".equals(status)) leave++;
        }
    }

    private void leaveClass() {
        new MaterialAlertDialogBuilder(this).setTitle("Leave this class?")
                .setMessage("You will lose access to its assignments, announcements and materials.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Leave", (dialog, which) -> {
                    String uid = FirebaseAuth.getInstance().getUid();
                    db.collection("class_members").document(uid + "_" + classId).delete()
                            .addOnSuccessListener(v -> {
                                toast("You left " + className);
                                finish();
                            })
                            .addOnFailureListener(error -> toast("Could not leave class: " + error.getMessage()));
                }).show();
    }

    private void saveClassRecord(String collection, Map<String, Object> data) {
        String id = db.collection(collection).document().getId();
        String idField;
        if ("announcements".equals(collection)) idField = "announcementId";
        else if ("assignments".equals(collection)) idField = "assignmentId";
        else if ("materials".equals(collection)) idField = "materialId";
        else idField = "timetableId";
        data.put(idField, id);
        db.collection(collection).document(id).set(data)
                .addOnSuccessListener(v -> {
                    toast("Saved");
                    if ("announcements".equals(collection)) renderTab(0);
                    else if ("assignments".equals(collection)) renderTab(1);
                    else if ("materials".equals(collection)) renderTab(4);
                    else if ("timetable".equals(collection)) renderTab(5);
                })
                .addOnFailureListener(error -> toast("Save failed: " + error.getMessage()));
    }

    private Map<String, Object> baseRecord() {
        Map<String, Object> data = new HashMap<>();
        data.put("classId", classId);
        data.put("teacherId", FirebaseAuth.getInstance().getUid());
        data.put("createdAt", Timestamp.now());
        data.put("updatedAt", Timestamp.now());
        return data;
    }

    private TextInputEditText[] fields(String... hints) {
        TextInputEditText[] inputs = new TextInputEditText[hints.length];
        for (int i = 0; i < hints.length; i++) {
            inputs[i] = new TextInputEditText(this);
            inputs[i].setHint(hints[i]);
            inputs[i].setSingleLine(false);
            inputs[i].setMinLines(1);
        }
        return inputs;
    }

    private void showForm(String title, TextInputEditText[] fields, FormAction action) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(4), dp(6), dp(4), dp(6));
        for (TextInputEditText field : fields) {
            TextInputLayout inputLayout = new TextInputLayout(this);
            inputLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
            inputLayout.setHint(field.getHint());
            field.setHint(null);
            inputLayout.addView(field);
            LinearLayout.LayoutParams fieldParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            fieldParams.bottomMargin = dp(10);
            form.addView(inputLayout, fieldParams);
        }
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(form);
        new MaterialAlertDialogBuilder(this).setTitle(title).setView(scroll)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (dialog, which) -> {
                    String[] values = new String[fields.length];
                    for (int i = 0; i < fields.length; i++) values[i] = value(fields[i]);
                    action.save(values);
                }).show();
    }

    private interface FormAction { void save(String[] values); }

    private void addHeading(String title) {
        SchoolUi.addHeading(content, title);
    }

    private TextView addCard(String title, String body) {
        return SchoolUi.addCard(content, title, body);
    }

    private MaterialButton addButton(String text, View.OnClickListener listener) {
        MaterialButton button = new MaterialButton(this);
        button.setText(text);
        button.setOnClickListener(listener);
        button.setMinHeight(dp(48));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(8);
        button.setLayoutParams(params);
        content.addView(button);
        return button;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void openUrl(String url) {
        try {
            String normalized = url.startsWith("http://") || url.startsWith("https://")
                    ? url : "https://" + url;
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(normalized)));
        } catch (Exception error) {
            toast("Could not open this link");
        }
    }

    private static Date parseDueDate(String value) {
        if (TextUtils.isEmpty(value)) return null;
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
        format.setLenient(false);
        try {
            return format.parse(value);
        } catch (ParseException error) {
            return null;
        }
    }

    private static Date assignmentDeadline(DocumentSnapshot assignment) {
        Timestamp dueAt = assignment.getTimestamp("dueAt");
        return dueAt == null ? parseDueDate(assignment.getString("dueDate")) : dueAt.toDate();
    }

    private void showMessage(String title, String message) {
        content.removeAllViews();
        addCard(title, message);
    }

    private static String value(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }

    private static String safe(String value) { return value == null ? "" : value; }
    private static boolean empty(String value) { return TextUtils.isEmpty(value == null ? "" : value.trim()); }
    private void toast(String message) { Toast.makeText(this, message, Toast.LENGTH_LONG).show(); }

}
