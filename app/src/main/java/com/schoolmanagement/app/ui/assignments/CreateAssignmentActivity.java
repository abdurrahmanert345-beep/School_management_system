package com.schoolmanagement.app.ui.assignments;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.inputmethod.InputMethodManager;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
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

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class CreateAssignmentActivity extends AppCompatActivity {
    private FirebaseFirestore db;
    private String classId;
    private String subject;
    private Calendar deadline;
    private TextInputLayout titleLayout;
    private TextInputLayout instructionsLayout;
    private TextInputEditText titleInput;
    private TextInputEditText instructionsInput;
    private TextInputEditText subjectInput;
    private TextInputEditText totalMarksInput;
    private TextInputEditText resourceUrlInput;
    private TextView dateValue;
    private TextView timeValue;
    private MaterialButton postButton;
    private boolean posting;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_assignment);
        db = FirebaseFirestore.getInstance();
        classId = getIntent().getStringExtra("classId");
        subject = getIntent().getStringExtra("subject");
        if (subject == null) subject = "";

        MaterialToolbar toolbar = findViewById(R.id.createAssignmentToolbar);
        toolbar.setTitle("Create Assignment");
        toolbar.setNavigationOnClickListener(v -> finish());
        LinearLayout content = findViewById(R.id.createAssignmentContent);
        postButton = findViewById(R.id.postAssignmentButton);
        postButton.setOnClickListener(v -> postAssignment());

        if (classId == null || classId.trim().isEmpty()) {
            postButton.setEnabled(false);
            showMessage(content, "Class information is missing.");
            return;
        }

        deadline = Calendar.getInstance();
        deadline.add(Calendar.DAY_OF_MONTH, 1);
        deadline.set(Calendar.HOUR_OF_DAY, 10);
        deadline.set(Calendar.MINUTE, 0);
        deadline.set(Calendar.SECOND, 0);
        deadline.set(Calendar.MILLISECOND, 0);
        buildForm(content);
    }

    private void buildForm(LinearLayout content) {
        MaterialCardView formCard = new MaterialCardView(this);
        formCard.setRadius(dp(22));
        formCard.setCardElevation(dp(2));
        formCard.setStrokeWidth(dp(1));
        formCard.setStrokeColor(0xFFE6DEFF);
        formCard.setCardBackgroundColor(getColor(R.color.surface));
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardParams.setMargins(dp(1), dp(2), dp(1), dp(8));
        content.addView(formCard, cardParams);

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(13), dp(13), dp(13), dp(14));
        formCard.addView(form);

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setGravity(Gravity.TOP);
        form.addView(titleRow);

        ImageView assignmentIcon = new ImageView(this);
        GradientDrawable iconBackground = new GradientDrawable();
        iconBackground.setColor(0xFF743DE0);
        iconBackground.setCornerRadius(dp(12));
        assignmentIcon.setBackground(iconBackground);
        assignmentIcon.setImageResource(R.drawable.ic_assignment);
        assignmentIcon.setColorFilter(0xFFFFFFFF);
        assignmentIcon.setPadding(dp(9), dp(9), dp(9), dp(9));
        titleRow.addView(assignmentIcon, new LinearLayout.LayoutParams(dp(46), dp(46)));

        LinearLayout titleFields = new LinearLayout(this);
        titleFields.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams titleFieldsParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titleFieldsParams.setMarginStart(dp(11));
        titleRow.addView(titleFields, titleFieldsParams);
        addFieldLabel(titleFields, "Assignment Title");
        titleLayout = createInputLayout("Enter assignment title...");
        titleInput = createEditText(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        titleInput.setSingleLine(true);
        titleLayout.addView(titleInput);
        LinearLayout.LayoutParams titleInputParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleInputParams.topMargin = dp(4);
        titleFields.addView(titleLayout, titleInputParams);

        LinearLayout instructionsHeading = new LinearLayout(this);
        instructionsHeading.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams instructionsHeadingParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        instructionsHeadingParams.topMargin = dp(13);
        form.addView(instructionsHeading, instructionsHeadingParams);
        ImageView instructionIcon = new ImageView(this);
        instructionIcon.setImageResource(R.drawable.ic_assignment);
        instructionIcon.setColorFilter(getColor(R.color.results_purple));
        instructionsHeading.addView(instructionIcon,
                new LinearLayout.LayoutParams(dp(18), dp(18)));
        TextView instructionLabel = new TextView(this);
        instructionLabel.setText("Description / Instructions");
        instructionLabel.setTextColor(getColor(R.color.results_purple));
        instructionLabel.setTextSize(13);
        instructionLabel.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams instructionLabelParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        instructionLabelParams.setMarginStart(dp(9));
        instructionsHeading.addView(instructionLabel, instructionLabelParams);

        instructionsLayout = createInputLayout("Write assignment instructions here...");
        instructionsLayout.setCounterEnabled(true);
        instructionsLayout.setCounterMaxLength(1000);
        instructionsInput = createEditText(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        instructionsInput.setMinLines(4);
        instructionsInput.setMaxLines(5);
        instructionsInput.setGravity(Gravity.TOP | Gravity.START);
        instructionsInput.setFilters(new InputFilter[]{new InputFilter.LengthFilter(1000)});
        instructionsLayout.addView(instructionsInput);
        LinearLayout.LayoutParams instructionsParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        instructionsParams.topMargin = dp(7);
        form.addView(instructionsLayout, instructionsParams);

        LinearLayout deadlineRow = new LinearLayout(this);
        deadlineRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams deadlineRowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        deadlineRowParams.topMargin = dp(13);
        form.addView(deadlineRow, deadlineRowParams);

        MaterialCardView dateCard = createDateTimeCard(deadlineRow, R.drawable.ic_calendar,
                "Due Date");
        dateValue = (TextView) dateCard.getTag();
        dateCard.setOnClickListener(v -> chooseDate());
        MaterialCardView timeCard = createDateTimeCard(deadlineRow, R.drawable.ic_calendar,
                "Due Time");
        timeValue = (TextView) timeCard.getTag();
        timeCard.setOnClickListener(v -> chooseTime());
        updateDateTimeLabels();

        TextView optionalToggle = new TextView(this);
        optionalToggle.setText("Optional details  +");
        optionalToggle.setTextColor(getColor(R.color.results_purple));
        optionalToggle.setTextSize(12);
        optionalToggle.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        optionalToggle.setPadding(dp(2), dp(10), dp(4), dp(7));
        form.addView(optionalToggle);

        LinearLayout optionalDetails = new LinearLayout(this);
        optionalDetails.setOrientation(LinearLayout.VERTICAL);
        optionalDetails.setVisibility(View.GONE);
        form.addView(optionalDetails);
        optionalToggle.setOnClickListener(v -> {
            boolean expanded = optionalDetails.getVisibility() != View.VISIBLE;
            optionalDetails.setVisibility(expanded ? View.VISIBLE : View.GONE);
            optionalToggle.setText(expanded ? "Optional details  -" : "Optional details  +");
        });

        subjectInput = addOptionalField(optionalDetails, "Subject", "Enter subject",
                subject, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        totalMarksInput = addOptionalField(optionalDetails, "Total Marks", "Enter total marks",
                "", InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        resourceUrlInput = addOptionalField(optionalDetails, "External Resource URL",
                "Optional link", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);

        ImageView bookIllustration = new ImageView(this);
        bookIllustration.setImageResource(R.drawable.ic_open_book);
        bookIllustration.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams illustrationParams = new LinearLayout.LayoutParams(
                dp(210), dp(106));
        illustrationParams.gravity = Gravity.CENTER_HORIZONTAL;
        illustrationParams.topMargin = dp(1);
        illustrationParams.bottomMargin = dp(2);
        content.addView(bookIllustration, illustrationParams);
    }

    private MaterialCardView createDateTimeCard(LinearLayout parent, int iconResource,
                                                String label) {
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(15));
        card.setCardElevation(dp(1));
        card.setStrokeWidth(dp(1));
        card.setStrokeColor(0xFFE2D9FF);
        card.setCardBackgroundColor(0xFFFCFBFF);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                0, dp(68), 1f);
        cardParams.setMargins(dp(2), 0, dp(4), 0);
        parent.addView(card, cardParams);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(8), dp(6), dp(6), dp(6));
        card.addView(row);

        ImageView icon = new ImageView(this);
        icon.setImageResource(iconResource);
        icon.setColorFilter(getColor(R.color.results_purple));
        row.addView(icon, new LinearLayout.LayoutParams(dp(23), dp(23)));

        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams labelsParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        labelsParams.setMarginStart(dp(7));
        row.addView(labels, labelsParams);

        TextView title = new TextView(this);
        title.setText(label);
        title.setTextColor(getColor(R.color.results_purple));
        title.setTextSize(11);
        labels.addView(title);

        TextView value = new TextView(this);
        value.setTextColor(getColor(R.color.text_primary));
        value.setTextSize(12);
        value.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams valueParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        valueParams.topMargin = dp(3);
        labels.addView(value, valueParams);

        TextView arrow = new TextView(this);
        arrow.setText("v");
        arrow.setTextColor(getColor(R.color.results_purple));
        arrow.setTextSize(17);
        row.addView(arrow);
        card.setTag(value);
        return card;
    }

    private TextInputEditText addOptionalField(LinearLayout parent, String label,
                                              String hint, String initialValue, int inputType) {
        TextInputLayout inputLayout = createInputLayout(label);
        TextInputEditText input = createEditText(inputType);
        input.setHint(hint);
        if (initialValue != null && !initialValue.isEmpty()) input.setText(initialValue);
        inputLayout.addView(input);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(8);
        parent.addView(inputLayout, params);
        return input;
    }

    private TextInputLayout createInputLayout(String hint) {
        TextInputLayout layout = new TextInputLayout(this);
        layout.setHint(hint);
        layout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        layout.setBoxCornerRadii(dp(14), dp(14), dp(14), dp(14));
        layout.setBoxStrokeColor(getColor(R.color.results_purple));
        return layout;
    }

    private TextInputEditText createEditText(int inputType) {
        TextInputEditText input = new TextInputEditText(this);
        input.setInputType(inputType);
        input.setTextSize(14);
        return input;
    }

    private void addFieldLabel(LinearLayout parent, String text) {
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextColor(getColor(R.color.results_purple));
        label.setTextSize(13);
        label.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        parent.addView(label);
    }

    private void chooseDate() {
        new DatePickerDialog(this, (picker, year, month, day) -> {
            deadline.set(Calendar.YEAR, year);
            deadline.set(Calendar.MONTH, month);
            deadline.set(Calendar.DAY_OF_MONTH, day);
            updateDateTimeLabels();
        }, deadline.get(Calendar.YEAR), deadline.get(Calendar.MONTH),
                deadline.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void chooseTime() {
        new TimePickerDialog(this, (picker, hour, minute) -> {
            deadline.set(Calendar.HOUR_OF_DAY, hour);
            deadline.set(Calendar.MINUTE, minute);
            deadline.set(Calendar.SECOND, 0);
            deadline.set(Calendar.MILLISECOND, 0);
            updateDateTimeLabels();
        }, deadline.get(Calendar.HOUR_OF_DAY), deadline.get(Calendar.MINUTE), false).show();
    }

    private void updateDateTimeLabels() {
        dateValue.setText(new SimpleDateFormat("dd MMM yyyy", Locale.US)
                .format(deadline.getTime()));
        timeValue.setText(new SimpleDateFormat("h:mm a", Locale.US)
                .format(deadline.getTime()));
    }

    private void postAssignment() {
        if (posting) return;
        titleLayout.setError(null);
        instructionsLayout.setError(null);
        String title = inputValue(titleInput);
        String instructions = inputValue(instructionsInput);
        if (title.isEmpty()) {
            titleLayout.setError("Assignment title is required");
            titleInput.requestFocus();
            return;
        }
        if (instructions.isEmpty()) {
            instructionsLayout.setError("Instructions are required");
            instructionsInput.requestFocus();
            return;
        }
        Date dueDate = deadline.getTime();
        if (!dueDate.after(new Date())) {
            Toast.makeText(this, "Choose a future deadline", Toast.LENGTH_LONG).show();
            return;
        }
        String externalUrl = inputValue(resourceUrlInput);
        if (!externalUrl.isEmpty()
                && !android.util.Patterns.WEB_URL.matcher(externalUrl).matches()) {
            Toast.makeText(this, "Enter a valid external URL", Toast.LENGTH_LONG).show();
            return;
        }
        String totalMarks = inputValue(totalMarksInput);
        if (!totalMarks.isEmpty()) {
            try {
                if (Double.parseDouble(totalMarks) < 0) {
                    Toast.makeText(this, "Total marks cannot be negative",
                            Toast.LENGTH_LONG).show();
                    return;
                }
            } catch (NumberFormatException error) {
                Toast.makeText(this, "Enter valid total marks", Toast.LENGTH_LONG).show();
                return;
            }
        }
        String teacherId = FirebaseAuth.getInstance().getUid();
        if (teacherId == null) {
            Toast.makeText(this, "Sign in again before posting an assignment.",
                    Toast.LENGTH_LONG).show();
            return;
        }

        posting = true;
        postButton.setEnabled(false);
        postButton.setText("Posting Assignment...");
        hideKeyboard();

        Timestamp now = Timestamp.now();
        String assignmentId = db.collection("assignments").document().getId();
        Map<String, Object> data = new HashMap<>();
        data.put("assignmentId", assignmentId);
        data.put("classId", classId);
        data.put("teacherId", teacherId);
        data.put("title", title);
        data.put("instructions", instructions);
        data.put("subject", inputValue(subjectInput));
        data.put("dueDate", new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
                .format(dueDate));
        data.put("dueAt", new Timestamp(dueDate));
        data.put("dueTime", new SimpleDateFormat("HH:mm", Locale.US).format(dueDate));
        data.put("totalMarks", totalMarks);
        data.put("externalResourceUrl", externalUrl);
        data.put("assignedStudentIds", new ArrayList<String>());
        data.put("status", "active");
        data.put("createdAt", now);
        data.put("updatedAt", now);

        db.collection("assignments").document(assignmentId).set(data)
                .addOnSuccessListener(unused -> {
                    Toast.makeText(this, "Assignment posted", Toast.LENGTH_SHORT).show();
                    setResult(RESULT_OK);
                    finish();
                })
                .addOnFailureListener(error -> {
                    posting = false;
                    postButton.setEnabled(true);
                    postButton.setText("Post Assignment");
                    Toast.makeText(this, "Could not post assignment: "
                            + error.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void hideKeyboard() {
        View focused = getCurrentFocus();
        if (focused == null) return;
        Object service = getSystemService(Context.INPUT_METHOD_SERVICE);
        if (service instanceof InputMethodManager) {
            ((InputMethodManager) service).hideSoftInputFromWindow(focused.getWindowToken(), 0);
        }
        focused.clearFocus();
    }

    private void showMessage(LinearLayout parent, String message) {
        TextView text = new TextView(this);
        text.setText(message);
        text.setTextColor(getColor(R.color.text_secondary));
        text.setTextSize(14);
        text.setPadding(dp(8), dp(16), dp(8), dp(16));
        parent.addView(text);
    }

    private String inputValue(TextInputEditText input) {
        return input == null || input.getText() == null
                ? "" : input.getText().toString().trim();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
