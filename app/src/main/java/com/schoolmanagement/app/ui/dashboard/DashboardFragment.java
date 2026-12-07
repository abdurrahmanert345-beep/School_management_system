package com.schoolmanagement.app.ui.dashboard;

import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.Timestamp;

import com.schoolmanagement.app.R;
import com.schoolmanagement.app.ui.classes.ClassWorkspaceActivity;
import com.schoolmanagement.app.ui.common.ImageStorage;
import com.schoolmanagement.app.ui.common.SchoolUi;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;

public class DashboardFragment extends Fragment {
    private static final int MAX_DASHBOARD_CLASSES = 4;
    private final String role;

    public DashboardFragment(String role) {
        this.role = role;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        boolean teacher = role.equals("teacher");
        boolean student = role.equals("student");
        int layout = teacher ? R.layout.fragment_teacher_dashboard
                : student ? R.layout.fragment_student_dashboard : R.layout.fragment_content;
        View view = inflater.inflate(layout,
                container, false);
        LinearLayout containerView = teacher
                ? view.findViewById(R.id.teacherClassList)
                : student ? view.findViewById(R.id.studentClassList)
                : view.findViewById(R.id.contentContainer);
        if (!teacher && !student) addState(containerView, "Loading", "Loading your dashboard...");

        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) {
            if (teacher) {
                setTeacherClassState(view, "Session expired. Please sign in again.");
            } else if (student) {
                setStudentClassState(view, "Session expired. Please sign in again.");
            } else {
                containerView.removeAllViews();
                addState(containerView, "Session expired", "Please sign in again.");
            }
            return view;
        }
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        if (teacher) {
            setupTeacherDashboard(view, db, uid);
            return view;
        }
        if (student) {
            setupStudentDashboard(view, db, uid);
            return view;
        }
        db.collection("users").document(uid).get().addOnSuccessListener(profile -> {
            containerView.removeAllViews();
            String name = profile.getString("fullName");
            String profileImageBase64 = profile.getString("profileImageUrl");
            ImageStorage.syncMembershipProfileImage(db, uid,
                    profileImageBase64 == null ? "" : profileImageBase64)
                    .addOnFailureListener(error -> {
                        if (isAdded()) {
                            android.widget.Toast.makeText(requireContext(),
                                    "Could not update your class-list photo: "
                                            + error.getMessage(),
                                    android.widget.Toast.LENGTH_LONG).show();
                        }
                    });
            addCard(containerView, "Welcome back", name == null ? "Student" : name);
            addStudentData(containerView, db, uid);
            FloatingActionButton fab = view.findViewById(R.id.fab);
            fab.setVisibility(View.VISIBLE);
            fab.setContentDescription("Join class");
            fab.setOnClickListener(v -> showJoinDialog());
        }).addOnFailureListener(error -> {
            containerView.removeAllViews();
            addState(containerView, "Unable to load", error.getMessage());
        });
        return view;
    }

    private void setupStudentDashboard(View view, FirebaseFirestore db, String uid) {
        ImageView avatar = view.findViewById(R.id.studentProfilePhoto);
        avatar.setColorFilter(requireContext().getColor(R.color.dashboard_green));
        TextView studentName = view.findViewById(R.id.studentProfileName);
        LinearLayout statsRow = view.findViewById(R.id.studentDashboardStats);

        StatCard joinedClasses = new StatCard(requireContext(), "Joined classes",
                R.drawable.ic_school_cap, R.color.dashboard_blue_light,
                R.color.dashboard_blue);
        StatCard pendingAssignments = new StatCard(requireContext(), "Pending assignments",
                R.drawable.ic_clipboard, R.color.dashboard_orange_light,
                R.color.dashboard_orange);
        LinearLayout.LayoutParams statParams = new LinearLayout.LayoutParams(
                0, dp(158), 1f);
        statsRow.addView(joinedClasses, statParams);
        LinearLayout.LayoutParams pendingParams = new LinearLayout.LayoutParams(
                0, dp(158), 1f);
        pendingParams.setMarginStart(dp(12));
        statsRow.addView(pendingAssignments, pendingParams);

        view.findViewById(R.id.studentViewAllClasses)
                .setOnClickListener(v -> selectMainTab(R.id.nav_classes));

        db.collection("users").document(uid).get()
                .addOnSuccessListener(profile -> {
                    if (!isAdded()) return;
                    String name = profile.getString("fullName");
                    String profilePhoto = profile.getString("profileImageUrl");
                    studentName.setText(TextUtils.isEmpty(name) ? "Student" : name);
                    int imagePadding = TextUtils.isEmpty(profilePhoto) ? dp(15) : 0;
                    avatar.setPadding(imagePadding, imagePadding, imagePadding, imagePadding);
                    ImageStorage.showImage(avatar, profilePhoto, R.drawable.ic_profile);
                    ImageStorage.syncMembershipProfileImage(db, uid,
                            profilePhoto == null ? "" : profilePhoto)
                            .addOnFailureListener(error -> {
                                if (isAdded()) {
                                    android.widget.Toast.makeText(requireContext(),
                                            "Could not update your class-list photo: "
                                                    + error.getMessage(),
                                            android.widget.Toast.LENGTH_LONG).show();
                                }
                            });
                })
                .addOnFailureListener(error -> {
                    if (isAdded()) {
                        android.widget.Toast.makeText(requireContext(),
                                "Could not load student profile: " + error.getMessage(),
                                android.widget.Toast.LENGTH_LONG).show();
                    }
                });
        loadStudentMemberships(view, db, uid, joinedClasses, pendingAssignments);
    }

    private void loadStudentMemberships(View view, FirebaseFirestore db, String uid,
                                        StatCard joinedClasses, StatCard pendingAssignments) {
        db.collection("class_members").whereEqualTo("studentId", uid).get()
                .addOnSuccessListener(snapshot -> {
                    if (!isAdded()) return;
                    List<String> classIds = new ArrayList<>();
                    Set<String> uniqueClassIds = new HashSet<>();
                    for (DocumentSnapshot membership : snapshot.getDocuments()) {
                        String classId = membership.getString("classId");
                        if ("active".equals(membership.getString("membershipStatus"))
                                && !TextUtils.isEmpty(classId)
                                && uniqueClassIds.add(classId)) {
                            classIds.add(classId);
                        }
                    }

                    joinedClasses.setValue(String.valueOf(classIds.size()));
                    if (classIds.isEmpty()) {
                        pendingAssignments.setValue("0");
                        renderStudentClassCards(view, Collections.emptyList(),
                                "No classes joined yet. Use View all to join a class.");
                        return;
                    }
                    loadStudentClassCards(view, db, classIds);
                    loadPendingAssignmentCount(view, db, uid, classIds, pendingAssignments);
                })
                .addOnFailureListener(error -> {
                    if (!isAdded()) return;
                    joinedClasses.setValue("—");
                    pendingAssignments.setValue("—");
                    setStudentClassState(view,
                            "Could not load your classes: " + error.getMessage());
                });
    }

    private void loadStudentClassCards(View view, FirebaseFirestore db, List<String> classIds) {
        List<Task<DocumentSnapshot>> classRequests = new ArrayList<>();
        for (String classId : classIds) {
            classRequests.add(db.collection("classes").document(classId).get());
        }
        Tasks.whenAllSuccess(classRequests).addOnSuccessListener(results -> {
            if (!isAdded()) return;
            List<StudentClassCardModel> classes = new ArrayList<>();
            for (int i = 0; i < results.size(); i++) {
                DocumentSnapshot classDocument = (DocumentSnapshot) results.get(i);
                if (!classDocument.exists()) continue;
                classes.add(new StudentClassCardModel(classIds.get(i),
                        safe(classDocument.getString("className")),
                        safe(classDocument.getString("subject")),
                        safe(classDocument.getString("teacherName")),
                        safe(classDocument.getString("classImageBase64"))));
            }
            renderStudentClassCards(view, classes, "");
        }).addOnFailureListener(error -> {
            if (isAdded()) {
                setStudentClassState(view,
                        "Could not load class details: " + error.getMessage());
            }
        });
    }

    private void loadPendingAssignmentCount(View view, FirebaseFirestore db, String uid,
                                            List<String> classIds, StatCard pendingAssignments) {
        List<Task<?>> requests = new ArrayList<>();
        for (String classId : classIds) {
            requests.add(db.collection("assignments").whereEqualTo("classId", classId).get());
        }
        requests.add(db.collection("submissions").whereEqualTo("studentId", uid).get());
        Tasks.whenAllSuccess(requests).addOnSuccessListener(results -> {
            if (!isAdded()) return;
            Set<String> submittedAssignmentIds = new HashSet<>();
            QuerySnapshot submissions = (QuerySnapshot) results.get(results.size() - 1);
            for (DocumentSnapshot submission : submissions.getDocuments()) {
                String assignmentId = submission.getString("assignmentId");
                if (!TextUtils.isEmpty(assignmentId)) submittedAssignmentIds.add(assignmentId);
            }
            Set<String> countedPendingIds = new HashSet<>();
            for (int i = 0; i < classIds.size(); i++) {
                QuerySnapshot assignments = (QuerySnapshot) results.get(i);
                for (DocumentSnapshot assignment : assignments.getDocuments()) {
                    String status = assignment.getString("status");
                    if (status != null && !"active".equals(status)) continue;
                    if (!submittedAssignmentIds.contains(assignment.getId())) {
                        countedPendingIds.add(assignment.getId());
                    }
                }
            }
            pendingAssignments.setValue(String.valueOf(countedPendingIds.size()));
        }).addOnFailureListener(error -> {
            if (!isAdded()) return;
            pendingAssignments.setValue("—");
            android.widget.Toast.makeText(requireContext(),
                    "Could not load pending assignments: " + error.getMessage(),
                    android.widget.Toast.LENGTH_LONG).show();
        });
    }

    private void renderStudentClassCards(View view, List<StudentClassCardModel> classes,
                                         String stateMessage) {
        LinearLayout list = view.findViewById(R.id.studentClassList);
        TextView state = view.findViewById(R.id.studentClassListState);
        list.removeAllViews();
        if (classes.isEmpty()) {
            setStudentClassState(view, TextUtils.isEmpty(stateMessage)
                    ? "No classes joined yet." : stateMessage);
            return;
        }
        state.setVisibility(TextUtils.isEmpty(stateMessage) ? View.GONE : View.VISIBLE);
        if (!TextUtils.isEmpty(stateMessage)) state.setText(stateMessage);
        for (int i = 0; i < Math.min(MAX_DASHBOARD_CLASSES, classes.size()); i++) {
            addStudentClassCard(list, classes.get(i));
        }
    }

    private void addStudentClassCard(LinearLayout list, StudentClassCardModel classModel) {
        String title = TextUtils.isEmpty(classModel.className)
                ? classModel.subject : classModel.className;
        String teacher = TextUtils.isEmpty(classModel.teacherName)
                ? "Class teacher" : classModel.teacherName;

        MaterialCardView card = new MaterialCardView(requireContext());
        card.setRadius(dp(17));
        card.setCardElevation(dp(1));
        card.setStrokeWidth(dp(1));
        card.setStrokeColor(requireContext().getColor(R.color.dashboard_card_border));
        card.setCardBackgroundColor(requireContext().getColor(R.color.surface));
        card.setClickable(true);
        card.setFocusable(true);

        LinearLayout row = new LinearLayout(requireContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(12), dp(11), dp(12));
        card.addView(row);

        SubjectStyle style = subjectStyle(classModel.subject);
        GradientDrawable imageBackground = new GradientDrawable();
        imageBackground.setColor(requireContext().getColor(style.backgroundColor));
        imageBackground.setCornerRadius(dp(14));
        ImageView classImage = new ImageView(requireContext());
        classImage.setBackground(imageBackground);
        classImage.setClipToOutline(true);
        int imagePadding = TextUtils.isEmpty(classModel.classImageBase64) ? dp(15) : 0;
        classImage.setPadding(imagePadding, imagePadding, imagePadding, imagePadding);
        classImage.setColorFilter(requireContext().getColor(style.iconColor));
        ImageStorage.showImage(classImage, classModel.classImageBase64, style.icon);
        row.addView(classImage, new LinearLayout.LayoutParams(dp(62), dp(62)));

        LinearLayout labels = new LinearLayout(requireContext());
        labels.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams labelsParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        labelsParams.setMarginStart(dp(13));
        row.addView(labels, labelsParams);

        TextView className = new TextView(requireContext());
        className.setText(title);
        className.setTextColor(requireContext().getColor(R.color.text_primary));
        className.setTextSize(17);
        className.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        className.setMaxLines(1);
        className.setEllipsize(android.text.TextUtils.TruncateAt.END);
        labels.addView(className);

        TextView teacherName = new TextView(requireContext());
        teacherName.setText(teacher);
        teacherName.setTextColor(requireContext().getColor(R.color.text_secondary));
        teacherName.setTextSize(14);
        teacherName.setMaxLines(1);
        teacherName.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams teacherParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        teacherParams.topMargin = dp(3);
        labels.addView(teacherName, teacherParams);

        TextView arrow = new TextView(requireContext());
        arrow.setText("›");
        arrow.setTextColor(requireContext().getColor(R.color.text_secondary));
        arrow.setTextSize(28);
        arrow.setGravity(Gravity.CENTER);
        row.addView(arrow, new LinearLayout.LayoutParams(dp(23), dp(42)));

        card.setOnClickListener(v -> openClass(classModel.classId));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.bottomMargin = dp(12);
        list.addView(card, cardParams);
    }

    private void setupTeacherDashboard(View view, FirebaseFirestore db, String uid) {
        ImageView avatar = view.findViewById(R.id.teacherProfilePhoto);
        avatar.setColorFilter(requireContext().getColor(R.color.dashboard_blue));
        TextView teacherName = view.findViewById(R.id.teacherProfileName);
        TextView totalClasses = view.findViewById(R.id.teacherTotalClasses);
        TextView totalStudents = view.findViewById(R.id.teacherTotalStudents);
        ((ImageView) view.findViewById(R.id.teacherClassesIcon))
                .setColorFilter(requireContext().getColor(R.color.dashboard_blue));
        ((ImageView) view.findViewById(R.id.teacherStudentsIcon))
                .setColorFilter(requireContext().getColor(R.color.dashboard_green));

        view.findViewById(R.id.teacherViewAllClasses)
                .setOnClickListener(v -> selectMainTab(R.id.nav_classes));

        db.collection("users").document(uid).get()
                .addOnSuccessListener(profile -> {
                    if (!isAdded()) return;
                    String name = profile.getString("fullName");
                    String profilePhoto = profile.getString("profileImageUrl");
                    teacherName.setText(TextUtils.isEmpty(name) ? "Teacher" : name);
                    int imagePadding = TextUtils.isEmpty(profilePhoto) ? dp(15) : 0;
                    avatar.setPadding(imagePadding, imagePadding, imagePadding, imagePadding);
                    ImageStorage.showImage(avatar, profilePhoto, R.drawable.ic_profile);
                })
                .addOnFailureListener(error -> {
                    if (isAdded()) {
                        android.widget.Toast.makeText(requireContext(),
                                "Could not load teacher profile: " + error.getMessage(),
                                android.widget.Toast.LENGTH_LONG).show();
                    }
                });
        loadTeacherClasses(view, db, uid, totalClasses, totalStudents);
    }

    private void loadTeacherClasses(View view, FirebaseFirestore db, String uid,
                                    TextView totalClasses, TextView totalStudents) {
        db.collection("classes").whereEqualTo("teacherId", uid).get()
                .addOnSuccessListener(snapshot -> {
                    if (!isAdded()) return;
                    List<DocumentSnapshot> classes = new ArrayList<>(snapshot.getDocuments());
                    Collections.sort(classes, (left, right) ->
                            safe(left.getString("subject"))
                                    .compareToIgnoreCase(safe(right.getString("subject"))));
                    totalClasses.setText(String.valueOf(classes.size()));
                    if (classes.isEmpty()) {
                        totalStudents.setText("0");
                        setTeacherClassState(view,
                                "No classes yet. Use View all to create your first class.");
                        return;
                    }

                    List<Task<QuerySnapshot>> memberRequests = new ArrayList<>();
                    for (DocumentSnapshot classDocument : classes) {
                        memberRequests.add(db.collection("class_members")
                                .whereEqualTo("classId", classDocument.getId()).get());
                    }
                    Tasks.whenAllSuccess(memberRequests)
                            .addOnSuccessListener(results -> {
                                if (!isAdded()) return;
                                Map<String, Integer> studentCounts = new HashMap<>();
                                Set<String> uniqueStudents = new HashSet<>();
                                for (int i = 0; i < classes.size(); i++) {
                                    QuerySnapshot members = (QuerySnapshot) results.get(i);
                                    Set<String> classStudents = new HashSet<>();
                                    for (DocumentSnapshot member : members.getDocuments()) {
                                        String studentId = member.getString("studentId");
                                        if ("active".equals(member.getString("membershipStatus"))
                                                && !TextUtils.isEmpty(studentId)) {
                                            classStudents.add(studentId);
                                            if ("active".equals(
                                                    classes.get(i).getString("status"))) {
                                                uniqueStudents.add(studentId);
                                            }
                                        }
                                    }
                                    studentCounts.put(classes.get(i).getId(),
                                            classStudents.size());
                                }
                                totalStudents.setText(String.valueOf(uniqueStudents.size()));
                                renderTeacherClasses(view, classes, studentCounts);
                            })
                            .addOnFailureListener(error -> {
                                if (!isAdded()) return;
                                totalStudents.setText("—");
                                renderTeacherClasses(view, classes, Collections.emptyMap());
                                setTeacherClassState(view,
                                        "Student counts unavailable: " + error.getMessage());
                            });
                })
                .addOnFailureListener(error -> {
                    if (!isAdded()) return;
                    totalClasses.setText("—");
                    totalStudents.setText("—");
                    setTeacherClassState(view,
                            "Could not load classes: " + error.getMessage());
                });
    }

    private void renderTeacherClasses(View view, List<DocumentSnapshot> classes,
                                      Map<String, Integer> studentCounts) {
        LinearLayout list = view.findViewById(R.id.teacherClassList);
        TextView state = view.findViewById(R.id.teacherClassListState);
        list.removeAllViews();
        state.setVisibility(View.GONE);
        int shown = Math.min(MAX_DASHBOARD_CLASSES, classes.size());
        for (int i = 0; i < shown; i++) {
            DocumentSnapshot classDocument = classes.get(i);
            addTeacherClassCard(list, classDocument,
                    studentCounts.get(classDocument.getId()));
        }
    }

    private void addTeacherClassCard(LinearLayout list, DocumentSnapshot classDocument,
                                    Integer studentCount) {
        String subject = safe(classDocument.getString("subject"));
        String title = TextUtils.isEmpty(subject)
                ? safe(classDocument.getString("className")) : subject;
        String grade = safe(classDocument.getString("grade"));
        String section = safe(classDocument.getString("section"));
        String classLabel = TextUtils.isEmpty(grade)
                ? safe(classDocument.getString("className")) : "Class " + grade;
        if (!TextUtils.isEmpty(section) && !TextUtils.isEmpty(grade)) {
            classLabel += " " + section;
        }
        String countLabel = studentCount == null ? "— students"
                : studentCount + (studentCount == 1 ? " student" : " students");

        MaterialCardView card = new MaterialCardView(requireContext());
        card.setRadius(dp(18));
        card.setCardElevation(dp(1));
        card.setStrokeWidth(dp(1));
        card.setStrokeColor(requireContext().getColor(R.color.secondary));
        card.setCardBackgroundColor(requireContext().getColor(R.color.surface));
        card.setClickable(true);
        card.setFocusable(true);

        LinearLayout row = new LinearLayout(requireContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(13), dp(12), dp(13), dp(12));
        card.addView(row);

        SubjectStyle style = subjectStyle(subject);
        FrameLayout iconTile = new FrameLayout(requireContext());
        GradientDrawable tileBackground = new GradientDrawable();
        tileBackground.setColor(requireContext().getColor(style.backgroundColor));
        tileBackground.setCornerRadius(dp(14));
        iconTile.setBackground(tileBackground);
        ImageView subjectIcon = new ImageView(requireContext());
        subjectIcon.setImageResource(style.icon);
        subjectIcon.setColorFilter(requireContext().getColor(style.iconColor));
        FrameLayout.LayoutParams iconParams = new FrameLayout.LayoutParams(
                dp(27), dp(27), Gravity.CENTER);
        iconTile.addView(subjectIcon, iconParams);
        row.addView(iconTile, new LinearLayout.LayoutParams(dp(58), dp(58)));

        LinearLayout labels = new LinearLayout(requireContext());
        labels.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams labelsParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        labelsParams.setMarginStart(dp(14));
        row.addView(labels, labelsParams);

        TextView subjectName = new TextView(requireContext());
        subjectName.setText(title);
        subjectName.setTextColor(requireContext().getColor(R.color.text_primary));
        subjectName.setTextSize(17);
        subjectName.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        subjectName.setMaxLines(1);
        subjectName.setEllipsize(android.text.TextUtils.TruncateAt.END);
        labels.addView(subjectName);

        TextView details = new TextView(requireContext());
        details.setText(classLabel + " · " + countLabel);
        details.setTextColor(requireContext().getColor(R.color.text_secondary));
        details.setTextSize(14);
        details.setMaxLines(1);
        details.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams detailsParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        detailsParams.topMargin = dp(3);
        labels.addView(details, detailsParams);

        TextView arrow = new TextView(requireContext());
        arrow.setText("›");
        arrow.setTextColor(requireContext().getColor(R.color.text_secondary));
        arrow.setTextSize(28);
        arrow.setGravity(Gravity.CENTER);
        row.addView(arrow, new LinearLayout.LayoutParams(dp(22), dp(40)));

        card.setOnClickListener(v -> openClass(classDocument.getId()));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.bottomMargin = dp(12);
        list.addView(card, cardParams);
    }

    private SubjectStyle subjectStyle(String subject) {
        String key = subject.toLowerCase(Locale.US);
        if (key.contains("math")) {
            return new SubjectStyle(R.drawable.ic_math, R.color.card_purple,
                    R.color.primary);
        }
        if (key.contains("science") || key.contains("chem") || key.contains("biology")
                || key.contains("physics")) {
            return new SubjectStyle(R.drawable.ic_flask, R.color.dashboard_teal_light,
                    R.color.dashboard_teal);
        }
        if (key.contains("english") || key.contains("language")
                || key.contains("literature") || key.contains("urdu")) {
            return new SubjectStyle(R.drawable.ic_subject_book, R.color.card_amber,
                    R.color.accent_amber);
        }
        if (key.contains("computer") || key.contains("technology") || key.contains("ict")) {
            return new SubjectStyle(R.drawable.ic_computer, R.color.dashboard_pink_light,
                    R.color.dashboard_pink);
        }
        return new SubjectStyle(R.drawable.ic_classes, R.color.card_blue,
                R.color.dashboard_blue);
    }

    private void selectMainTab(int itemId) {
        if (getActivity() == null) return;
        BottomNavigationView navigation = requireActivity().findViewById(R.id.bottomNavigation);
        if (navigation != null) navigation.setSelectedItemId(itemId);
    }

    private static void setTeacherClassState(View view, String message) {
        TextView state = view.findViewById(R.id.teacherClassListState);
        state.setText(message);
        state.setVisibility(View.VISIBLE);
    }

    private static void setStudentClassState(View view, String message) {
        TextView state = view.findViewById(R.id.studentClassListState);
        state.setText(message);
        state.setVisibility(View.VISIBLE);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void addStudentData(LinearLayout container, FirebaseFirestore db, String uid) {
        LinearLayout attendanceSection = newSection(container);
        addHeading(attendanceSection, "Attendance overview");
        LinearLayout classesSection = newSection(container);
        LinearLayout assignmentsSection = newSection(container);
        db.collection("attendance").whereEqualTo("studentId", uid).get()
                .addOnSuccessListener(records -> {
                    int present = 0;
                    int absent = 0;
                    int leave = 0;
                    for (DocumentSnapshot record : records.getDocuments()) {
                        String status = record.getString("status");
                        if ("present".equals(status)) present++;
                        else if ("absent".equals(status)) absent++;
                        else if ("leave".equals(status)) leave++;
                    }
                    int countedDays = present + absent;
                    double percentage = countedDays == 0 ? 0 : 100.0 * present / countedDays;
                    TextView[] attendanceMetrics = SchoolUi.addMetricRow(attendanceSection,
                            "Attendance rate", "Present", "Absent");
                    attendanceMetrics[0].setText(String.format(java.util.Locale.US, "%.0f%%", percentage));
                    attendanceMetrics[1].setText(String.valueOf(present));
                    attendanceMetrics[2].setText(String.valueOf(absent));
                    SchoolUi.addAttendanceChart(attendanceSection, present, absent, leave);
                })
                .addOnFailureListener(error -> addState(attendanceSection,
                        "Attendance unavailable", error.getMessage()));

        db.collection("class_members").whereEqualTo("studentId", uid).get()
                .addOnSuccessListener(memberships -> {
                    TextView[] classMetrics = SchoolUi.addMetricRow(classesSection, "Joined classes");
                    classMetrics[0].setText(String.valueOf(memberships.size()));
                    if (memberships.isEmpty()) {
                        addState(classesSection, "No joined classes",
                                "Use the Join Class action to enter a class code.");
                        return;
                    }
                    addHeading(classesSection, "My classes");
                    for (DocumentSnapshot member : memberships.getDocuments()) {
                        String classId = member.getString("classId");
                        if (classId == null) continue;
                        db.collection("classes").document(classId).get().addOnSuccessListener(doc -> {
                            if (doc.exists() && isAdded()) {
                                String joinedClassName = doc.getString("className");
                                TextView classCard = addCard(classesSection, joinedClassName,
                                        doc.getString("subject") + "  |  Grade " + doc.getString("grade"));
                                ImageStorage.setCardImage(classCard, doc.getString("classImageBase64"),
                                        R.drawable.ic_classes);
                                classCard.setOnClickListener(v -> openClass(classId));
                            }
                        }).addOnFailureListener(error -> addState(classesSection,
                                "Class details unavailable", error.getMessage()));
                    }
                    loadStudentAssignments(assignmentsSection, db, uid, memberships.getDocuments());
                })
                .addOnFailureListener(error -> addState(classesSection,
                        "Classes unavailable", error.getMessage()));
    }

    private void loadStudentAssignments(LinearLayout container, FirebaseFirestore db, String uid,
                                        List<DocumentSnapshot> memberships) {
        addHeading(container, "Upcoming assignments");
        List<Task<QuerySnapshot>> requests = new ArrayList<>();
        List<String> classIds = new ArrayList<>();
        for (DocumentSnapshot member : memberships) {
            String classId = member.getString("classId");
            if (classId == null) continue;
            classIds.add(classId);
            requests.add(db.collection("assignments").whereEqualTo("classId", classId).get());
        }
        if (requests.isEmpty()) {
            addCard(container, "No upcoming assignments",
                    "Join a class to receive your assignments.");
            return;
        }
        Tasks.whenAllSuccess(requests).addOnSuccessListener(results -> {
            List<DashboardAssignment> items = new ArrayList<>();
            List<Task<DocumentSnapshot>> submissionRequests = new ArrayList<>();
            for (int i = 0; i < results.size(); i++) {
                QuerySnapshot assignments = (QuerySnapshot) results.get(i);
                for (DocumentSnapshot assignment : assignments.getDocuments()) {
                    items.add(new DashboardAssignment(assignment, classIds.get(i), "", null));
                    submissionRequests.add(db.collection("submissions")
                            .document(uid + "_" + assignment.getId()).get());
                }
            }
            if (items.isEmpty()) {
                addCard(container, "No assignments yet", "New class assignments will appear here.");
                return;
            }
            Tasks.whenAllSuccess(submissionRequests).addOnSuccessListener(submissions -> {
                for (int i = 0; i < items.size(); i++) {
                    items.get(i).submission = (DocumentSnapshot) submissions.get(i);
                }
                Collections.sort(items, (left, right) -> {
                    Date leftDue = assignmentDeadline(left.assignment);
                    Date rightDue = assignmentDeadline(right.assignment);
                    if (leftDue == null) return rightDue == null ? 0 : 1;
                    if (rightDue == null) return -1;
                    return leftDue.compareTo(rightDue);
                });
                int shown = 0;
                for (DashboardAssignment item : items) {
                    addStudentAssignment(container, item);
                    if (++shown == 8) break;
                }
            }).addOnFailureListener(error -> addState(container,
                    "Assignment status unavailable", error.getMessage()));
        }).addOnFailureListener(error -> addState(container,
                "Assignments unavailable", error.getMessage()));
    }

    private void addStudentAssignment(LinearLayout container, DashboardAssignment item) {
        DocumentSnapshot submission = item.submission;
        if (submission == null) return;
        String status = submission.exists() ? "Submitted" : "Pending";
        String dueDate = safe(item.assignment.getString("dueDate"));
        Date due = assignmentDeadline(item.assignment);
        if (!submission.exists() && due != null && due.before(new Date())) status = "Overdue";
        String classLabel = TextUtils.isEmpty(item.className) ? "" : item.className + " · ";
        TextView card = addCard(container, safe(item.assignment.getString("title")),
                classLabel + "Due " + dueDate + " · " + status);
        card.setOnClickListener(v -> openClass(item.classId));
    }

    private static LinearLayout newSection(LinearLayout parent) {
        LinearLayout section = new LinearLayout(parent.getContext());
        section.setOrientation(LinearLayout.VERTICAL);
        section.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        parent.addView(section);
        return section;
    }

    private static Date parseDueDate(String value) {
        if (TextUtils.isEmpty(value)) return null;
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
        format.setLenient(false);
        try {
            return format.parse(value);
        } catch (ParseException ignored) {
            return null;
        }
    }

    private static Date assignmentDeadline(DocumentSnapshot assignment) {
        Timestamp dueAt = assignment.getTimestamp("dueAt");
        return dueAt == null ? parseDueDate(assignment.getString("dueDate")) : dueAt.toDate();
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    private static void addHeading(LinearLayout container, String title) {
        SchoolUi.addHeading(container, title);
    }

    private static final class DashboardAssignment {
        private final DocumentSnapshot assignment;
        private final String classId;
        private final String className;
        private DocumentSnapshot submission;

        private DashboardAssignment(DocumentSnapshot assignment, String classId,
                                   String className, DocumentSnapshot submission) {
            this.assignment = assignment;
            this.classId = classId;
            this.className = className;
            this.submission = submission;
        }
    }

    private static final class SubjectStyle {
        private final int icon;
        private final int backgroundColor;
        private final int iconColor;

        private SubjectStyle(int icon, int backgroundColor, int iconColor) {
            this.icon = icon;
            this.backgroundColor = backgroundColor;
            this.iconColor = iconColor;
        }
    }

    private static final class StudentClassCardModel {
        private final String classId;
        private final String className;
        private final String subject;
        private final String teacherName;
        private final String classImageBase64;
        private StudentClassCardModel(String classId, String className, String subject,
                                      String teacherName, String classImageBase64) {
            this.classId = classId;
            this.className = className;
            this.subject = subject;
            this.teacherName = teacherName;
            this.classImageBase64 = classImageBase64;
        }
    }

    private static final class StatCard extends MaterialCardView {
        private final TextView value;

        private StatCard(Context context, String label, int iconResource, int backgroundColor,
                         int accentColor) {
            super(context);
            int background = context.getColor(backgroundColor);
            int accent = context.getColor(accentColor);
            setRadius(toDp(context, 20));
            setCardElevation(0);
            setStrokeWidth(toDp(context, 1));
            setStrokeColor(background);
            setCardBackgroundColor(background);

            LinearLayout content = new LinearLayout(context);
            content.setGravity(Gravity.CENTER_VERTICAL);
            content.setOrientation(LinearLayout.VERTICAL);
            content.setPadding(toDp(context, 16), toDp(context, 14),
                    toDp(context, 16), toDp(context, 12));
            addView(content);

            ImageView icon = new ImageView(context);
            icon.setImageResource(iconResource);
            icon.setColorFilter(accent);
            content.addView(icon, new LinearLayout.LayoutParams(
                    toDp(context, 28), toDp(context, 28)));

            value = new TextView(context);
            value.setText("—");
            value.setTextColor(accent);
            value.setTextSize(32);
            value.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            LinearLayout.LayoutParams valueParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            valueParams.topMargin = toDp(context, 10);
            content.addView(value, valueParams);

            TextView title = new TextView(context);
            title.setText(label);
            title.setTextColor(accent);
            title.setTextSize(14);
            title.setMaxLines(2);
            title.setEllipsize(android.text.TextUtils.TruncateAt.END);
            content.addView(title);
        }

        private void setValue(String count) {
            value.setText(count);
        }

        private static int toDp(Context context, int value) {
            return Math.round(value * context.getResources().getDisplayMetrics().density);
        }
    }

    private void showJoinDialog() {
        TextInputEditText codeInput = new TextInputEditText(requireContext());
        codeInput.setSingleLine(true);
        codeInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        com.google.android.material.textfield.TextInputLayout inputLayout =
                new com.google.android.material.textfield.TextInputLayout(requireContext());
        inputLayout.setBoxBackgroundMode(
                com.google.android.material.textfield.TextInputLayout.BOX_BACKGROUND_OUTLINE);
        inputLayout.setHint("Class join code");
        inputLayout.addView(codeInput);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Join a class")
                .setMessage("Enter the code shared by your teacher.")
                .setView(inputLayout)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Join", (dialog, which) -> {
                    String code = codeInput.getText() == null ? "" : codeInput.getText().toString().trim();
                    if (TextUtils.isEmpty(code)) {
                        android.widget.Toast.makeText(requireContext(), "Enter a class join code",
                                android.widget.Toast.LENGTH_SHORT).show();
                        return;
                    }
                    String uid = FirebaseAuth.getInstance().getUid();
                    FirebaseFirestore db = FirebaseFirestore.getInstance();
                    if (uid == null) return;
                    db.collection("class_codes").document(code.toUpperCase()).get()
                            .addOnSuccessListener(codeDoc -> {
                                if (!codeDoc.exists()) {
                                    android.widget.Toast.makeText(requireContext(),
                                            "No active class found for this code", android.widget.Toast.LENGTH_LONG).show();
                                    return;
                                }
                                String classId = codeDoc.getString("classId");
                                if (classId == null) return;
                                if (!"active".equals(codeDoc.getString("status"))) {
                                    android.widget.Toast.makeText(requireContext(),
                                            "This class is archived or unavailable", android.widget.Toast.LENGTH_LONG).show();
                                    return;
                                }
                                    String membershipId = uid + "_" + classId;
                                    db.collection("class_members").document(membershipId).get()
                                            .addOnSuccessListener(existing -> {
                                                if (existing.exists()) {
                                                    android.widget.Toast.makeText(requireContext(),
                                                            "You are already in this class",
                                                            android.widget.Toast.LENGTH_LONG).show();
                                                    return;
                                                }
                                                db.collection("users").document(uid).get()
                                                        .addOnSuccessListener(profile -> {
                                                            Map<String, Object> membership = new HashMap<>();
                                                            membership.put("membershipId", membershipId);
                                                            membership.put("classId", classId);
                                                            membership.put("studentId", uid);
                                                            membership.put("studentName", profile.getString("fullName"));
                                                            membership.put("studentProfileImageBase64",
                                                                    safe(profile.getString("profileImageUrl")));
                                                            membership.put("rollNumber", "");
                                                            membership.put("joinedAt", Timestamp.now());
                                                            membership.put("membershipStatus", "active");
                                                            membership.put("joinCode", code.toUpperCase());
                                                            db.collection("class_members").document(membershipId)
                                                                    .set(membership)
                                                                    .addOnSuccessListener(v -> {
                                                                        android.widget.Toast.makeText(requireContext(),
                                                                                "Joined " + codeDoc.getString("className"),
                                                                                android.widget.Toast.LENGTH_LONG).show();
                                                                    })
                                                                    .addOnFailureListener(error ->
                                                                            android.widget.Toast.makeText(
                                                                                    requireContext(),
                                                                                    "Could not join: " +
                                                                                            error.getMessage(),
                                                                                    android.widget.Toast.LENGTH_LONG)
                                                                                    .show());
                                                        })
                                                        .addOnFailureListener(error ->
                                                                android.widget.Toast.makeText(requireContext(),
                                                                        "Could not load student profile: " +
                                                                                error.getMessage(),
                                                                        android.widget.Toast.LENGTH_LONG).show());
                                            }).addOnFailureListener(error ->
                                            android.widget.Toast.makeText(requireContext(),
                                                    "Could not check class membership: " + error.getMessage(),
                                                    android.widget.Toast.LENGTH_LONG).show());
                            });
                }).show();
    }

    private void openClass(String classId) {
        Intent intent = new Intent(requireContext(), ClassWorkspaceActivity.class);
        intent.putExtra("classId", classId);
        intent.putExtra("role", role);
        startActivity(intent);
    }

    private static TextView addCard(LinearLayout container, String title, String body) {
        return SchoolUi.addCard(container, title, body);
    }

    private static void addState(LinearLayout container, String title, String body) {
        addCard(container, title, body == null ? "" : body);
    }
}
