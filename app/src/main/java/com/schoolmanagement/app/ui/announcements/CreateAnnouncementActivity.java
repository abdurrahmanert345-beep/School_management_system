package com.schoolmanagement.app.ui.announcements;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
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
import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class CreateAnnouncementActivity extends AppCompatActivity {
    private FirebaseFirestore db;
    private String classId;
    private String className;
    private String classSubject;
    private String category = "General";
    private TextInputLayout titleLayout;
    private TextInputLayout messageLayout;
    private TextInputLayout examTitleLayout;
    private TextInputLayout examSubjectLayout;
    private TextInputLayout examDateLayout;
    private TextInputLayout examTimeLayout;
    private TextInputEditText titleInput;
    private TextInputEditText messageInput;
    private TextInputEditText resourceUrlInput;
    private TextInputEditText examTitleInput;
    private TextInputEditText examSubjectInput;
    private TextInputEditText examDateInput;
    private TextInputEditText examTimeInput;
    private TextInputEditText examVenueInput;
    private TextInputEditText syllabusInput;
    private TextInputEditText examInstructionsInput;
    private TextView categoryValue;
    private LinearLayout examFields;
    private MaterialButton postButton;
    private boolean posting;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_announcement);
        db = FirebaseFirestore.getInstance();
        classId = getIntent().getStringExtra("classId");
        className = getIntent().getStringExtra("className");
        classSubject = getIntent().getStringExtra("classSubject");
        LinearLayout content = findViewById(R.id.createAnnouncementContent);
        MaterialToolbar toolbar = findViewById(R.id.createAnnouncementToolbar);
        toolbar.setTitle("Create Announcement");
        toolbar.setNavigationOnClickListener(v -> finish());

        if (TextUtils.isEmpty(classId)) {
            showMessage(content, "Class information is missing.");
            return;
        }
        buildForm(content);
    }

    private void buildForm(LinearLayout content) {
        MaterialCardView formCard = new MaterialCardView(this);
        formCard.setRadius(dp(22));
        formCard.setCardElevation(dp(2));
        formCard.setStrokeWidth(dp(1));
        formCard.setStrokeColor(0xFFE6DEFF);
        formCard.setCardBackgroundColor(getColor(R.color.surface));
        LinearLayout.LayoutParams formParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        formParams.setMargins(dp(1), dp(2), dp(1), dp(8));
        content.addView(formCard, formParams);

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(12), dp(12), dp(12), dp(10));
        formCard.addView(form);

        addLabel(form, "Class", false);
        addClassSelector(form);

        addLabel(form, "Title *", true);
        titleLayout = createInputLayout("Enter announcement title");
        titleInput = createEditText(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        titleInput.setSingleLine(true);
        titleInput.setFilters(new InputFilter[]{new InputFilter.LengthFilter(120)});
        titleLayout.addView(titleInput);
        addInput(form, titleLayout, 8);

        addLabel(form, "Message *", true);
        messageLayout = createInputLayout("Write your announcement...");
        messageLayout.setCounterEnabled(true);
        messageLayout.setCounterMaxLength(500);
        messageInput = createEditText(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        messageInput.setMinLines(4);
        messageInput.setMaxLines(6);
        messageInput.setGravity(Gravity.TOP | Gravity.START);
        messageInput.setFilters(new InputFilter[]{new InputFilter.LengthFilter(500)});
        messageLayout.addView(messageInput);
        addInput(form, messageLayout, 8);

        TextView optionalToggle = new TextView(this);
        optionalToggle.setText("Optional details  +");
        optionalToggle.setTextColor(getColor(R.color.results_purple));
        optionalToggle.setTextSize(12);
        optionalToggle.setTypeface(null, android.graphics.Typeface.BOLD);
        optionalToggle.setPadding(dp(2), dp(8), dp(2), dp(7));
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

        addLabel(optionalDetails, "Category", false);
        categoryValue = new TextView(this);
        categoryValue.setText(category + "  v");
        categoryValue.setTextColor(getColor(R.color.text_primary));
        categoryValue.setTextSize(14);
        categoryValue.setPadding(dp(14), dp(12), dp(14), dp(12));
        categoryValue.setBackground(createOutlineBackground());
        optionalDetails.addView(categoryValue, matchParams(0, dp(7)));
        categoryValue.setOnClickListener(v -> chooseCategory());

        resourceUrlInput = addOptionalField(optionalDetails, "External Resource URL",
                "Optional link", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);

        examFields = new LinearLayout(this);
        examFields.setOrientation(LinearLayout.VERTICAL);
        examFields.setVisibility(View.GONE);
        optionalDetails.addView(examFields);
        examTitleLayout = createInputLayout("Exam title");
        examTitleInput = addOptionalInput(examFields, examTitleLayout,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        examSubjectLayout = createInputLayout("Exam subject");
        examSubjectInput = addOptionalInput(examFields, examSubjectLayout,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        examDateLayout = createInputLayout("Exam date");
        examDateInput = addOptionalInput(examFields, examDateLayout,
                InputType.TYPE_CLASS_TEXT);
        examDateInput.setFocusable(false);
        examDateInput.setOnClickListener(v -> chooseDate(examDateInput));
        examTimeLayout = createInputLayout("Exam time");
        examTimeInput = addOptionalInput(examFields, examTimeLayout,
                InputType.TYPE_CLASS_TEXT);
        examTimeInput.setFocusable(false);
        examTimeInput.setOnClickListener(v -> chooseTime(examTimeInput));
        examVenueInput = addOptionalField(examFields, "Exam venue", "Optional venue",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        syllabusInput = addOptionalField(examFields, "Syllabus", "Optional syllabus",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE, true);
        examInstructionsInput = addOptionalField(examFields, "Exam instructions",
                "Optional instructions", InputType.TYPE_CLASS_TEXT
                        | InputType.TYPE_TEXT_FLAG_MULTI_LINE, true);

        MaterialButton postButton = new MaterialButton(this);
        this.postButton = postButton;
        postButton.setText("Post Announcement");
        postButton.setTextColor(0xFFFFFFFF);
        postButton.setTextSize(15);
        postButton.setAllCaps(false);
        postButton.setIconResource(R.drawable.ic_send);
        postButton.setIconTint(ColorStateList.valueOf(0xFFFFFFFF));
        postButton.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
        postButton.setIconPadding(dp(9));
        postButton.setBackgroundResource(R.drawable.results_button_gradient);
        postButton.setBackgroundTintList(null);
        postButton.setCornerRadius(dp(22));
        postButton.setMinHeight(dp(52));
        postButton.setOnClickListener(v -> postAnnouncement());
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
        buttonParams.setMargins(dp(1), dp(4), dp(1), dp(4));
        content.addView(postButton, buttonParams);

        ImageView book = new ImageView(this);
        book.setImageResource(R.drawable.ic_open_book);
        book.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams bookParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(128));
        bookParams.gravity = Gravity.CENTER_HORIZONTAL;
        bookParams.topMargin = dp(1);
        content.addView(book, bookParams);
    }

    private void addClassSelector(LinearLayout parent) {
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(15));
        card.setCardElevation(dp(1));
        card.setStrokeWidth(dp(1));
        card.setStrokeColor(0xFFE0D7FF);
        card.setCardBackgroundColor(0xFFF0EBFF);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
        params.setMargins(0, dp(4), 0, dp(11));
        parent.addView(card, params);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), 0, dp(10), 0);
        card.addView(row);

        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.ic_classes);
        icon.setColorFilter(0xFF5522D4);
        row.addView(icon, new LinearLayout.LayoutParams(dp(24), dp(24)));

        TextView selectedClass = new TextView(this);
        String selection = TextUtils.isEmpty(className) ? "Selected class" : className;
        if (!TextUtils.isEmpty(classSubject)) selection += " - " + classSubject;
        selectedClass.setText(selection);
        selectedClass.setTextColor(0xFF241653);
        selectedClass.setTextSize(12);
        selectedClass.setMaxLines(1);
        selectedClass.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        labelParams.setMarginStart(dp(9));
        row.addView(selectedClass, labelParams);

        TextView arrow = new TextView(this);
        arrow.setText("v");
        arrow.setTextColor(0xFF5522D4);
        arrow.setTextSize(17);
        arrow.setTypeface(null, android.graphics.Typeface.BOLD);
        row.addView(arrow);
    }

    private void addLabel(LinearLayout parent, String text, boolean required) {
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextColor(getColor(R.color.text_primary));
        label.setTextSize(14);
        label.setTypeface(null, android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        if (required) params.topMargin = dp(4);
        parent.addView(label, params);
    }

    private TextInputEditText addOptionalField(LinearLayout parent, String hint,
                                               String placeholder, int inputType) {
        TextInputLayout layout = createInputLayout(hint);
        TextInputEditText input = createEditText(inputType);
        input.setHint(placeholder);
        layout.addView(input);
        addInput(parent, layout, 8);
        return input;
    }

    private TextInputEditText addOptionalField(LinearLayout parent, String hint,
                                               String placeholder, int inputType,
                                               boolean multiline) {
        TextInputEditText input = addOptionalField(parent, hint, placeholder, inputType);
        if (multiline) {
            input.setMinLines(2);
            input.setMaxLines(4);
        }
        return input;
    }

    private TextInputEditText addOptionalInput(LinearLayout parent, TextInputLayout layout,
                                               int inputType) {
        TextInputEditText input = createEditText(inputType);
        layout.addView(input);
        addInput(parent, layout, 8);
        return input;
    }

    private void addInput(LinearLayout parent, TextInputLayout layout, int bottomMargin) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, 0, 0, dp(bottomMargin));
        parent.addView(layout, params);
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

    private LinearLayout.LayoutParams matchParams(int topMargin, int bottomMargin) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.setMargins(0, dp(topMargin), 0, dp(bottomMargin));
        return params;
    }

    private GradientDrawable createOutlineBackground() {
        GradientDrawable background = new GradientDrawable();
        background.setColor(0xFFFFFFFF);
        background.setCornerRadius(dp(14));
        background.setStroke(dp(1), 0xFFD8CCFF);
        return background;
    }

    private void chooseCategory() {
        String[] categories = {"General", "Important", "Holiday", "Exam Announcement"};
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle("Announcement category")
                .setItems(categories, (dialog, which) -> {
                    category = categories[which];
                    categoryValue.setText(category + "  v");
                    examFields.setVisibility("Exam Announcement".equals(category)
                            ? View.VISIBLE : View.GONE);
                }).show();
    }

    private void chooseDate(TextInputEditText input) {
        Calendar initial = Calendar.getInstance();
        new DatePickerDialog(this, (picker, year, month, day) -> {
            Calendar selected = Calendar.getInstance();
            selected.set(year, month, day);
            input.setText(new SimpleDateFormat("yyyy-MM-dd", Locale.US)
                    .format(selected.getTime()));
        }, initial.get(Calendar.YEAR), initial.get(Calendar.MONTH),
                initial.get(Calendar.DAY_OF_MONTH)).show();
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

    private void postAnnouncement() {
        if (posting) return;
        titleLayout.setError(null);
        messageLayout.setError(null);
        examTitleLayout.setError(null);
        examSubjectLayout.setError(null);
        examDateLayout.setError(null);
        examTimeLayout.setError(null);

        String title = value(titleInput);
        String message = value(messageInput);
        if (title.isEmpty()) {
            titleLayout.setError("Title is required");
            titleInput.requestFocus();
            return;
        }
        if (message.isEmpty()) {
            messageLayout.setError("Message is required");
            messageInput.requestFocus();
            return;
        }
        String externalUrl = value(resourceUrlInput);
        if (!externalUrl.isEmpty()
                && !android.util.Patterns.WEB_URL.matcher(externalUrl).matches()) {
            Toast.makeText(this, "Enter a valid external URL", Toast.LENGTH_LONG).show();
            return;
        }
        if ("Exam Announcement".equals(category)) {
            if (value(examTitleInput).isEmpty()) {
                examTitleLayout.setError("Exam title is required");
                return;
            }
            if (value(examSubjectInput).isEmpty()) {
                examSubjectLayout.setError("Exam subject is required");
                return;
            }
            if (value(examDateInput).isEmpty()) {
                examDateLayout.setError("Exam date is required");
                return;
            }
            if (value(examTimeInput).isEmpty()) {
                examTimeLayout.setError("Exam time is required");
                return;
            }
        }
        String teacherId = FirebaseAuth.getInstance().getUid();
        if (teacherId == null) {
            Toast.makeText(this, "Sign in again before posting an announcement.",
                    Toast.LENGTH_LONG).show();
            return;
        }

        posting = true;
        postButton.setEnabled(false);
        postButton.setText("Posting...");
        String announcementId = db.collection("announcements").document().getId();
        Timestamp now = Timestamp.now();
        Map<String, Object> data = new HashMap<>();
        data.put("announcementId", announcementId);
        data.put("classId", classId);
        data.put("teacherId", teacherId);
        data.put("title", title);
        data.put("message", message);
        data.put("category", category);
        data.put("externalResourceUrl", externalUrl);
        data.put("createdAt", now);
        data.put("updatedAt", now);
        if ("Exam Announcement".equals(category)) {
            data.put("examTitle", value(examTitleInput));
            data.put("examSubject", value(examSubjectInput));
            data.put("examDate", value(examDateInput));
            data.put("examTime", value(examTimeInput));
            data.put("examVenue", value(examVenueInput));
            data.put("syllabus", value(syllabusInput));
            data.put("instructions", value(examInstructionsInput));
        }

        db.collection("announcements").document(announcementId).set(data)
                .addOnSuccessListener(unused -> {
                    Toast.makeText(this, "Announcement posted", Toast.LENGTH_SHORT).show();
                    setResult(RESULT_OK);
                    finish();
                })
                .addOnFailureListener(error -> {
                    posting = false;
                    postButton.setEnabled(true);
                    postButton.setText("Post Announcement");
                    Toast.makeText(this, "Could not post announcement: "
                            + error.getMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private String value(TextInputEditText input) {
        return input == null || input.getText() == null
                ? "" : input.getText().toString().trim();
    }

    private void showMessage(LinearLayout parent, String message) {
        TextView text = new TextView(this);
        text.setText(message);
        text.setTextColor(getColor(R.color.text_secondary));
        text.setTextSize(14);
        text.setPadding(dp(8), dp(16), dp(8), dp(16));
        parent.addView(text);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
