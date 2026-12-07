package com.schoolmanagement.app.ui.marks;

import android.app.DatePickerDialog;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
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
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.WriteBatch;
import com.google.firebase.Timestamp;

import com.schoolmanagement.app.R;
import com.schoolmanagement.app.ui.common.ImageStorage;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

public class TeacherResultEditorActivity extends AppCompatActivity {
    private static final int WRITE_BATCH_SIZE = 16;
    private FirebaseFirestore db;
    private String classId;
    private String className;
    private String classSubject;
    private String resultId;
    private String teacherId;
    private String selectedDate;
    private String selectedSubject;
    private Timestamp createdAt;
    private LinearLayout content;
    private LinearLayout studentsContainer;
    private LinearLayout rosterLoadingRow;
    private TextView resultSubjectValue;
    private TextView resultClassValue;
    private TextView resultDateValue;
    private TextInputEditText titleInput;
    private TextInputEditText totalInput;
    private MaterialButton publishButton;
    private final List<StudentMark> students = new ArrayList<>();
    private boolean compactInputFields;
    private boolean loading = true;
    private boolean saving;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_teacher_result_editor);
        db = FirebaseFirestore.getInstance();
        classId = getIntent().getStringExtra("classId");
        className = safe(getIntent().getStringExtra("className"));
        classSubject = safe(getIntent().getStringExtra("classSubject"));
        resultId = getIntent().getStringExtra("resultId");
        teacherId = FirebaseAuth.getInstance().getUid();
        createdAt = Timestamp.now();
        selectedSubject = classSubject;
        selectedDate = formatIsoDate(pakistanCalendar());
        compactInputFields = getResources().getConfiguration().screenWidthDp < 380;
        content = findViewById(R.id.resultEditorContent);
        publishButton = findViewById(R.id.publishResultButton);
        MaterialToolbar toolbar = findViewById(R.id.resultEditorToolbar);
        toolbar.setTitle(resultId == null ? "Create Class Result" : "Edit Class Result");
        toolbar.setNavigationOnClickListener(v -> finish());
        if (classId == null || teacherId == null) {
            showErrorAndFinish("Class or teacher account is unavailable.");
            return;
        }
        buildForm();
        publishButton.setOnClickListener(v -> confirmPublish());
        if (resultId == null) {
            loadStudents(Collections.emptyMap());
        } else {
            loadExistingResult();
        }
    }

    private void buildForm() {
        addClassSummary();

        LinearLayout fieldsRow = new LinearLayout(this);
        fieldsRow.setOrientation(compactInputFields
                ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams fieldsRowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fieldsRowParams.topMargin = dp(10);
        fieldsRowParams.bottomMargin = dp(9);
        content.addView(fieldsRow, fieldsRowParams);
        titleInput = addMetaField(fieldsRow, "Result Title", "e.g. Mid Term Exam",
                InputType.TYPE_CLASS_TEXT, R.drawable.ic_assignment, 1.05f);
        totalInput = addMetaField(fieldsRow, "Total Marks", "100",
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL,
                R.drawable.ic_trophy, 0.95f);

        MaterialCardView table = new MaterialCardView(this);
        table.setRadius(dp(18));
        table.setCardElevation(dp(1));
        table.setStrokeWidth(dp(1));
        table.setStrokeColor(0xFFD9CCFF);
        table.setCardBackgroundColor(getColor(R.color.surface));
        LinearLayout.LayoutParams tableParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tableParams.topMargin = dp(1);
        content.addView(table, tableParams);

        LinearLayout tableContent = new LinearLayout(this);
        tableContent.setOrientation(LinearLayout.VERTICAL);
        table.addView(tableContent);
        LinearLayout tableHeader = new LinearLayout(this);
        tableHeader.setGravity(Gravity.CENTER_VERTICAL);
        tableHeader.setBackgroundColor(getColor(R.color.results_table_header));
        tableHeader.setPadding(dp(7), dp(11), dp(7), dp(11));
        tableContent.addView(tableHeader);
        addTableHeaderCell(tableHeader, "#", 0.13f, Gravity.CENTER);
        addTableHeaderCell(tableHeader, "Student Name", 0.52f, Gravity.START);
        addTableHeaderCell(tableHeader, "Marks Obtained", 0.35f, Gravity.CENTER);

        studentsContainer = new LinearLayout(this);
        studentsContainer.setOrientation(LinearLayout.VERTICAL);
        tableContent.addView(studentsContainer);
        addLoadingRow();

        addResultDateCard();

        TextWatcher validationWatcher = watcher(this::updatePublishButton);
        titleInput.addTextChangedListener(validationWatcher);
        totalInput.addTextChangedListener(watcher(() -> {
            validateStudentMarks();
            updatePublishButton();
        }));
        updatePublishButton();
    }

    private void addClassSummary() {
        MaterialCardView summary = new MaterialCardView(this);
        summary.setRadius(dp(20));
        summary.setCardElevation(dp(2));
        summary.setStrokeWidth(dp(1));
        summary.setStrokeColor(0xFFDCCFFF);
        summary.setCardBackgroundColor(getColor(R.color.results_purple_light));
        summary.setMinimumHeight(dp(96));
        content.addView(summary, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(13), dp(9), dp(14), dp(9));
        summary.addView(row);
        LinearLayout iconCircle = new LinearLayout(this);
        iconCircle.setGravity(Gravity.CENTER);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(0xFFD8C8FF);
        iconCircle.setBackground(circle);
        ImageView trophy = new ImageView(this);
        trophy.setImageResource(R.drawable.ic_trophy);
        iconCircle.addView(trophy, new LinearLayout.LayoutParams(dp(42), dp(42)));
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(76), dp(76));
        iconParams.setMarginEnd(dp(13));
        row.addView(iconCircle, iconParams);

        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        row.addView(text, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView subjectLabel = new TextView(this);
        subjectLabel.setText("Subject");
        subjectLabel.setTextColor(getColor(R.color.text_secondary));
        subjectLabel.setTextSize(13);
        text.addView(subjectLabel);
        resultSubjectValue = new TextView(this);
        resultSubjectValue.setText(selectedSubject);
        resultSubjectValue.setTextColor(getColor(R.color.text_primary));
        resultSubjectValue.setTextSize(19);
        resultSubjectValue.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        resultSubjectValue.setMaxLines(1);
        resultSubjectValue.setEllipsize(android.text.TextUtils.TruncateAt.END);
        text.addView(resultSubjectValue);
        resultClassValue = new TextView(this);
        resultClassValue.setText(className + "  ·  " + classSubject);
        resultClassValue.setTextColor(getColor(R.color.results_purple));
        resultClassValue.setTextSize(13);
        resultClassValue.setMaxLines(2);
        resultClassValue.setEllipsize(android.text.TextUtils.TruncateAt.END);
        text.addView(resultClassValue);
    }

    private TextInputEditText addMetaField(LinearLayout parent, String label, String hint,
                                            int inputType, int iconRes, float weight) {
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(17));
        card.setCardElevation(dp(1));
        card.setStrokeWidth(dp(1));
        card.setStrokeColor(0xFFDCCFFF);
        card.setCardBackgroundColor(getColor(R.color.surface));
        LinearLayout.LayoutParams cardParams = compactInputFields
                ? new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT)
                : new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight);
        if (parent.getChildCount() > 0) {
            if (compactInputFields) cardParams.topMargin = dp(8);
            else cardParams.setMarginStart(dp(7));
        }
        parent.addView(card, cardParams);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(9), dp(8), dp(9), dp(8));
        card.addView(body);
        LinearLayout labelRow = new LinearLayout(this);
        labelRow.setGravity(Gravity.CENTER_VERTICAL);
        body.addView(labelRow);
        ImageView icon = new ImageView(this);
        icon.setImageResource(iconRes);
        icon.setColorFilter(getColor(R.color.results_purple));
        labelRow.addView(icon, new LinearLayout.LayoutParams(dp(16), dp(16)));
        TextView labelView = new TextView(this);
        labelView.setText(label);
        labelView.setTextColor(getColor(R.color.text_secondary));
        labelView.setTextSize(12);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        labelParams.setMarginStart(dp(7));
        labelRow.addView(labelView, labelParams);

        TextInputLayout inputLayout = new TextInputLayout(this);
        inputLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        inputLayout.setBoxCornerRadii(dp(11), dp(11), dp(11), dp(11));
        LinearLayout.LayoutParams inputLayoutParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        inputLayoutParams.topMargin = dp(4);
        body.addView(inputLayout, inputLayoutParams);
        TextInputEditText input = new TextInputEditText(this);
        input.setHint(hint);
        input.setInputType(inputType);
        input.setSingleLine(true);
        input.setTextSize(16);
        input.setMinHeight(dp(48));
        input.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        inputLayout.addView(input);
        return input;
    }

    private void addTableHeaderCell(LinearLayout row, String label, float weight, int gravity) {
        TextView cell = new TextView(this);
        cell.setText(label);
        cell.setTextColor(getColor(R.color.text_primary));
        cell.setTextSize(12);
        cell.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        cell.setGravity(gravity | Gravity.CENTER_VERTICAL);
        row.addView(cell, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, weight));
    }

    private void addLoadingRow() {
        rosterLoadingRow = new LinearLayout(this);
        rosterLoadingRow.setGravity(Gravity.CENTER);
        rosterLoadingRow.setOrientation(LinearLayout.VERTICAL);
        rosterLoadingRow.setPadding(dp(12), dp(16), dp(12), dp(16));
        ProgressBar progress = new ProgressBar(this);
        rosterLoadingRow.addView(progress, new LinearLayout.LayoutParams(dp(28), dp(28)));
        TextView text = new TextView(this);
        text.setText("Loading students...");
        text.setTextColor(getColor(R.color.text_secondary));
        text.setTextSize(13);
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        textParams.topMargin = dp(6);
        rosterLoadingRow.addView(text, textParams);
        studentsContainer.addView(rosterLoadingRow);
    }

    private void addResultDateCard() {
        MaterialCardView dateCard = new MaterialCardView(this);
        dateCard.setRadius(dp(18));
        dateCard.setCardElevation(dp(1));
        dateCard.setStrokeWidth(dp(1));
        dateCard.setStrokeColor(0xFFE6DEFA);
        dateCard.setCardBackgroundColor(0xFFF2EEFF);
        LinearLayout.LayoutParams dateParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dateCard.setMinimumHeight(dp(64));
        dateParams.topMargin = dp(10);
        content.addView(dateCard, dateParams);
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(8), dp(14), dp(8));
        dateCard.addView(row);
        ImageView calendar = new ImageView(this);
        calendar.setImageResource(R.drawable.ic_calendar);
        calendar.setColorFilter(getColor(R.color.results_purple));
        row.addView(calendar, new LinearLayout.LayoutParams(dp(30), dp(30)));
        LinearLayout dateText = new LinearLayout(this);
        dateText.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        textParams.setMarginStart(dp(12));
        row.addView(dateText, textParams);
        TextView label = new TextView(this);
        label.setText("Result Date");
        label.setTextColor(getColor(R.color.text_secondary));
        label.setTextSize(12);
        dateText.addView(label);
        resultDateValue = new TextView(this);
        resultDateValue.setTextColor(getColor(R.color.text_primary));
        resultDateValue.setTextSize(15);
        resultDateValue.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        resultDateValue.setMaxLines(1);
        resultDateValue.setEllipsize(android.text.TextUtils.TruncateAt.END);
        dateText.addView(resultDateValue);
        dateCard.setOnClickListener(v -> showDatePicker());
        updateDateField();
    }

    private void loadExistingResult() {
        db.collection("results").document(resultId).get()
                .addOnSuccessListener(result -> {
                    if (isFinishing()) return;
                    if (!result.exists() || !classId.equals(result.getString("classId"))) {
                        showErrorAndFinish("This result is unavailable for the selected class.");
                        return;
                    }
                    titleInput.setText(safe(result.getString("title")));
                    selectedSubject = safe(result.getString("subject"));
                    resultSubjectValue.setText(selectedSubject);
                    resultClassValue.setText(className + "  ·  " + classSubject);
                    Double total = result.getDouble("totalMarks");
                    totalInput.setText(total == null ? "" : formatMarks(total));
                    selectedDate = safe(result.getString("resultDate"));
                    updateDateField();
                    Timestamp storedCreatedAt = result.getTimestamp("createdAt");
                    if (storedCreatedAt != null) createdAt = storedCreatedAt;
                    db.collection("results").document(resultId).collection("marks").get()
                            .addOnSuccessListener(marks -> {
                                Map<String, DocumentSnapshot> existing = new HashMap<>();
                                for (DocumentSnapshot mark : marks.getDocuments()) {
                                    existing.put(mark.getId(), mark);
                                }
                                loadStudents(existing);
                            })
                            .addOnFailureListener(error -> showLoadError(
                                    "Could not load saved student marks.", error));
                })
                .addOnFailureListener(error -> showLoadError(
                        "Could not load this result.", error));
    }

    private void loadStudents(Map<String, DocumentSnapshot> existingMarks) {
        db.collection("class_members").whereEqualTo("classId", classId).get()
                .addOnSuccessListener(snapshot -> {
                    if (isFinishing()) return;
                    students.clear();
                    for (DocumentSnapshot member : snapshot.getDocuments()) {
                        String studentId = member.getString("studentId");
                        if (!"active".equals(member.getString("membershipStatus"))
                                || TextUtils.isEmpty(studentId)) continue;
                        DocumentSnapshot saved = existingMarks.get(studentId);
                        String name = safe(member.getString("studentName"));
                        if (name.isEmpty()) name = studentId;
                        String profileImageBase64 =
                                safe(member.getString("studentProfileImageBase64"));
                        Double obtained = saved == null ? null : saved.getDouble("obtainedMarks");
                        String feedback = saved == null ? "" : safe(saved.getString("feedback"));
                        Timestamp markCreatedAt = saved == null
                                ? null : saved.getTimestamp("createdAt");
                        students.add(new StudentMark(studentId, name,
                                profileImageBase64,
                                obtained == null ? "" : formatMarks(obtained),
                                feedback, markCreatedAt));
                    }
                    Collections.sort(students, (left, right) ->
                            left.name.compareToIgnoreCase(right.name));
                    loading = false;
                    studentsContainer.removeAllViews();
                    rosterLoadingRow = null;
                    if (students.isEmpty()) {
                        addRosterMessage("No active students are enrolled in this class.");
                    }
                    for (int i = 0; i < students.size(); i++) {
                        addStudentRow(students.get(i), i + 1);
                    }
                    updatePublishButton();
                })
                .addOnFailureListener(error -> showLoadError(
                        "Could not load the class roster.", error));
    }

    private void addStudentRow(StudentMark student, int rowNumber) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(54));
        row.setPadding(dp(6), dp(4), dp(6), dp(4));
        studentsContainer.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView number = new TextView(this);
        number.setText(String.valueOf(rowNumber));
        number.setTextColor(getColor(R.color.text_primary));
        number.setTextSize(14);
        number.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        number.setGravity(Gravity.CENTER);
        row.addView(number, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0.13f));

        LinearLayout studentCell = new LinearLayout(this);
        studentCell.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(studentCell, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0.52f));
        ImageView avatar = new ImageView(this);
        GradientDrawable avatarBackground = new GradientDrawable();
        avatarBackground.setShape(GradientDrawable.OVAL);
        avatarBackground.setColor(0xFFE7DEFF);
        avatar.setBackground(avatarBackground);
        avatar.setClipToOutline(true);
        avatar.setImageResource(R.drawable.ic_profile);
        avatar.setColorFilter(getColor(R.color.results_purple));
        avatar.setPadding(dp(5), dp(5), dp(5), dp(5));
        studentCell.addView(avatar, new LinearLayout.LayoutParams(dp(34), dp(34)));
        ImageStorage.showImage(avatar, student.profileImageBase64, R.drawable.ic_profile);

        LinearLayout nameColumn = new LinearLayout(this);
        nameColumn.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams nameColumnParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        nameColumnParams.setMarginStart(dp(7));
        studentCell.addView(nameColumn, nameColumnParams);
        TextView name = new TextView(this);
        name.setText(student.name);
        name.setTextColor(getColor(R.color.text_primary));
        name.setTextSize(14);
        name.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        name.setMaxLines(2);
        name.setContentDescription("Edit optional feedback for " + student.name);
        name.setOnClickListener(v -> editStudentFeedback(student));
        nameColumn.addView(name);
        TextView feedbackIndicator = new TextView(this);
        feedbackIndicator.setText("Feedback added");
        feedbackIndicator.setTextColor(getColor(R.color.results_purple));
        feedbackIndicator.setTextSize(10);
        feedbackIndicator.setVisibility(student.feedback.isEmpty() ? View.GONE : View.VISIBLE);
        nameColumn.addView(feedbackIndicator);
        student.feedbackIndicator = feedbackIndicator;

        LinearLayout marksCell = new LinearLayout(this);
        marksCell.setGravity(Gravity.CENTER);
        row.addView(marksCell, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0.35f));
        TextInputLayout marksLayout = new TextInputLayout(this);
        marksLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        marksLayout.setBoxCornerRadii(dp(10), dp(10), dp(10), dp(10));
        marksCell.addView(marksLayout, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(48)));
        TextInputEditText marksInput = new TextInputEditText(marksLayout.getContext());
        marksInput.setHint("0");
        marksInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        marksInput.setSingleLine(true);
        marksInput.setGravity(Gravity.CENTER);
        marksInput.setTextSize(16);
        marksInput.setMinHeight(dp(46));
        marksInput.setPadding(dp(4), 0, dp(4), 0);
        if (!student.obtained.isEmpty()) marksInput.setText(student.obtained);
        marksLayout.addView(marksInput);
        student.marksLayout = marksLayout;
        student.marksInput = marksInput;
        student.row = row;
        marksInput.addTextChangedListener(watcher(() -> {
            student.obtained = value(marksInput);
            validateStudentMarks();
            updatePublishButton();
        }));
        View divider = new View(this);
        divider.setBackgroundColor(0xFFE9E3F7);
        studentsContainer.addView(divider, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
    }

    private void editStudentFeedback(StudentMark student) {
        TextInputLayout layout = new TextInputLayout(this);
        layout.setHint("Optional teacher feedback");
        layout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        TextInputEditText input = new TextInputEditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setMinLines(2);
        input.setMaxLines(4);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(2000)});
        input.setText(student.feedback);
        layout.addView(input);
        new MaterialAlertDialogBuilder(this).setTitle("Feedback · " + student.name)
                .setView(layout).setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (dialog, which) -> {
                    student.feedback = value(input).trim();
                    if (student.feedbackIndicator != null) {
                        student.feedbackIndicator.setVisibility(student.feedback.isEmpty()
                                ? View.GONE : View.VISIBLE);
                    }
                    updatePublishButton();
                }).show();
    }

    private void addRosterMessage(String message) {
        TextView status = new TextView(this);
        status.setText(message);
        status.setTextColor(getColor(R.color.text_secondary));
        status.setTextSize(13);
        status.setGravity(Gravity.CENTER);
        status.setPadding(dp(12), dp(18), dp(12), dp(18));
        studentsContainer.addView(status);
    }

    private void validateStudentMarks() {
        Double total = parseNumber(value(totalInput));
        for (StudentMark student : students) {
            if (student.marksLayout == null) continue;
            String entered = value(student.marksInput).trim();
            String error = null;
            if (!entered.isEmpty()) {
                Double obtained = parseNumber(entered);
                if (obtained == null || obtained < 0) error = "Enter a valid non-negative mark";
                else if (total != null && obtained > total) error = "Cannot exceed total marks";
                else if (total == null || total <= 0) error = "Enter total marks first";
            }
            student.marksLayout.setError(error);
            student.obtained = entered;
        }
    }

    private void updatePublishButton() {
        if (publishButton == null) return;
        Double total = parseNumber(value(totalInput));
        boolean valid = !loading && !saving && !students.isEmpty()
                && !value(titleInput).trim().isEmpty()
                && !TextUtils.isEmpty(selectedSubject)
                && selectedDate != null && selectedDate.matches("\\d{4}-\\d{2}-\\d{2}")
                && total != null && total > 0;
        if (valid) {
            for (StudentMark student : students) {
                Double obtained = parseNumber(value(student.marksInput));
                if (obtained == null || obtained < 0 || obtained > total
                        || student.feedback.length() > 2000) {
                    valid = false;
                    break;
                }
            }
        }
        publishButton.setEnabled(valid);
        publishButton.setText(saving ? "Saving Result..." : "Save Result");
    }

    private void confirmPublish() {
        if (!isFormValid()) {
            Toast.makeText(this, "Complete all student marks and correct validation errors.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(resultId == null ? "Publish this result?" : "Save result changes?")
                .setMessage("Students will be able to view their own marks after publishing.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Save & Publish", (dialog, which) -> saveResult())
                .show();
    }

    private boolean isFormValid() {
        if (loading || saving || students.isEmpty()
                || value(titleInput).trim().isEmpty()
                || TextUtils.isEmpty(selectedSubject)
                || selectedDate == null) return false;
        Double total = parseNumber(value(totalInput));
        if (total == null || total <= 0) return false;
        for (StudentMark student : students) {
            Double obtained = parseNumber(value(student.marksInput));
            if (obtained == null || obtained < 0 || obtained > total
                    || student.feedback.length() > 2000) return false;
        }
        return true;
    }

    private void saveResult() {
        if (!isFormValid()) return;
        saving = true;
        updatePublishButton();
        if (resultId == null) resultId = db.collection("results").document().getId();
        Timestamp now = Timestamp.now();
        double total = parseNumber(value(totalInput));
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("resultId", resultId);
        metadata.put("classId", classId);
        metadata.put("className", className);
        metadata.put("teacherId", teacherId);
        metadata.put("title", value(titleInput).trim());
        metadata.put("subject", selectedSubject.trim());
        metadata.put("totalMarks", total);
        metadata.put("resultDate", selectedDate);
        metadata.put("studentCount", students.size());
        metadata.put("status", "draft");
        metadata.put("createdAt", createdAt);
        metadata.put("updatedAt", now);
        db.collection("results").document(resultId).set(metadata)
                .addOnSuccessListener(unused -> writeStudentMarks(0, now))
                .addOnFailureListener(error -> saveFailed("Could not save result details.", error));
    }

    private void writeStudentMarks(int start, Timestamp now) {
        int end = Math.min(start + WRITE_BATCH_SIZE, students.size());
        WriteBatch batch = db.batch();
        double total = parseNumber(value(totalInput));
        for (int i = start; i < end; i++) {
            StudentMark student = students.get(i);
            Map<String, Object> mark = new HashMap<>();
            mark.put("resultId", resultId);
            mark.put("classId", classId);
            mark.put("teacherId", teacherId);
            mark.put("studentId", student.studentId);
            mark.put("studentName", student.name);
            mark.put("obtainedMarks", parseNumber(value(student.marksInput)));
            mark.put("totalMarks", total);
            mark.put("resultDate", selectedDate);
            mark.put("feedback", student.feedback.trim());
            mark.put("createdAt", student.createdAt == null ? now : student.createdAt);
            mark.put("updatedAt", now);
            batch.set(db.collection("results").document(resultId)
                    .collection("marks").document(student.studentId), mark);
        }
        batch.commit().addOnSuccessListener(unused -> {
            if (end < students.size()) writeStudentMarks(end, now);
            else publishResult(now);
        }).addOnFailureListener(error -> saveFailed(
                "Some marks could not be saved. The result remains a draft; reopen it to retry.",
                error));
    }

    private void publishResult(Timestamp now) {
        db.collection("results").document(resultId)
                .update("status", "published", "updatedAt", now, "publishedAt", now)
                .addOnSuccessListener(unused -> finishPublishedResult())
                .addOnFailureListener(error -> saveFailed(
                        "Marks were saved, but publishing failed. Reopen this draft to retry.",
                        error));
    }

    private void finishPublishedResult() {
        Toast.makeText(this, "Result published successfully.", Toast.LENGTH_LONG).show();
        setResult(RESULT_OK);
        finish();
    }

    private void saveFailed(String message, Exception error) {
        saving = false;
        updatePublishButton();
        String detail = error.getMessage();
        Toast.makeText(this, message + (TextUtils.isEmpty(detail) ? "" : "\n" + detail),
                Toast.LENGTH_LONG).show();
    }

    private void showDatePicker() {
        Calendar calendar = parseDate(selectedDate);
        DatePickerDialog picker = new DatePickerDialog(this,
                (view, year, month, dayOfMonth) -> {
                    Calendar chosen = Calendar.getInstance(TimeZone.getTimeZone("Asia/Karachi"),
                            Locale.US);
                    chosen.clear();
                    chosen.set(year, month, dayOfMonth);
                    selectedDate = formatIsoDate(chosen);
                    updateDateField();
                    updatePublishButton();
                }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH));
        picker.show();
    }

    private void updateDateField() {
        if (resultDateValue != null) resultDateValue.setText(displayDate(selectedDate));
    }

    private String displayDate(String isoDate) {
        try {
            SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            iso.setTimeZone(TimeZone.getTimeZone("Asia/Karachi"));
            Date parsed = iso.parse(isoDate);
            if (parsed == null) return isoDate;
            SimpleDateFormat display = new SimpleDateFormat("dd MMMM yyyy", Locale.US);
            display.setTimeZone(TimeZone.getTimeZone("Asia/Karachi"));
            return display.format(parsed);
        } catch (ParseException error) {
            return isoDate;
        }
    }

    private Calendar parseDate(String isoDate) {
        Calendar calendar = pakistanCalendar();
        try {
            SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            iso.setTimeZone(TimeZone.getTimeZone("Asia/Karachi"));
            Date parsed = iso.parse(isoDate);
            if (parsed != null) calendar.setTime(parsed);
        } catch (ParseException ignored) {
            // The currently selected date remains the safe fallback.
        }
        return calendar;
    }

    private Calendar pakistanCalendar() {
        return Calendar.getInstance(TimeZone.getTimeZone("Asia/Karachi"), Locale.US);
    }

    private String formatIsoDate(Calendar calendar) {
        SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        iso.setTimeZone(TimeZone.getTimeZone("Asia/Karachi"));
        return iso.format(calendar.getTime());
    }

    private TextWatcher watcher(Runnable action) {
        return new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                action.run();
            }
            @Override public void afterTextChanged(Editable s) { }
        };
    }

    private Double parseNumber(String text) {
        try {
            if (TextUtils.isEmpty(text)) return null;
            double value = Double.parseDouble(text.trim());
            return Double.isNaN(value) || Double.isInfinite(value) ? null : value;
        } catch (NumberFormatException error) {
            return null;
        }
    }

    private String formatMarks(double value) {
        if (value == Math.rint(value)) return String.valueOf((long) value);
        return String.format(Locale.US, "%.2f", value);
    }

    private String value(TextInputEditText input) {
        return input == null || input.getText() == null ? "" : input.getText().toString();
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }

    private void showLoadError(String message, Exception error) {
        loading = false;
        if (studentsContainer != null) {
            studentsContainer.removeAllViews();
            rosterLoadingRow = null;
            addRosterMessage(message);
        }
        updatePublishButton();
        String detail = error.getMessage();
        Toast.makeText(this, message + (TextUtils.isEmpty(detail) ? "" : "\n" + detail),
                Toast.LENGTH_LONG).show();
    }

    private void showErrorAndFinish(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        finish();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static final class StudentMark {
        private final String studentId;
        private final String name;
        private final String profileImageBase64;
        private String obtained;
        private String feedback;
        private final Timestamp createdAt;
        private TextInputLayout marksLayout;
        private TextInputEditText marksInput;
        private LinearLayout row;
        private TextView feedbackIndicator;

        private StudentMark(String studentId, String name, String profileImageBase64,
                            String obtained,
                            String feedback, Timestamp createdAt) {
            this.studentId = studentId;
            this.name = name;
            this.profileImageBase64 = profileImageBase64;
            this.obtained = obtained;
            this.feedback = feedback;
            this.createdAt = createdAt;
        }
    }
}
