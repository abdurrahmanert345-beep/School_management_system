package com.schoolmanagement.app.ui.classes;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.WriteBatch;
import com.google.firebase.Timestamp;

import com.schoolmanagement.app.R;
import com.schoolmanagement.app.ui.common.ImageStorage;
import com.schoolmanagement.app.ui.common.SchoolUi;

import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Map;

public class CreateClassActivity extends AppCompatActivity {
    private String editClassId;
    private String editClassCode;
    private String editTeacherId;
    private String editStatus;
    private String classImageBase64 = "";
    private boolean imageProcessing;
    private ImageView classImagePreview;
    private View removeClassImageButton;
    private ActivityResultLauncher<String> classImagePicker;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_class);
        SchoolUi.animateIn(findViewById(R.id.classFormCard));

        classImagePreview = findViewById(R.id.classImagePreview);
        removeClassImageButton = findViewById(R.id.removeClassImageButton);
        classImagePicker = registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
            if (uri == null) return;
            imageProcessing = true;
            findViewById(R.id.classImageButton).setEnabled(false);
            findViewById(R.id.saveClassButton).setEnabled(false);
            ImageStorage.encodeImageAsync(this, uri, new ImageStorage.Callback() {
                @Override public void onSuccess(String base64) {
                    imageProcessing = false;
                    classImageBase64 = base64;
                    ImageStorage.showImage(classImagePreview, base64, R.drawable.ic_classes);
                    removeClassImageButton.setVisibility(View.VISIBLE);
                    findViewById(R.id.classImageButton).setEnabled(true);
                    findViewById(R.id.saveClassButton).setEnabled(true);
                }

                @Override public void onFailure(Exception error) {
                    imageProcessing = false;
                    findViewById(R.id.classImageButton).setEnabled(true);
                    findViewById(R.id.saveClassButton).setEnabled(true);
                    Toast.makeText(CreateClassActivity.this,
                            "Could not use that image: " + error.getMessage(), Toast.LENGTH_LONG).show();
                }
            });
        });
        findViewById(R.id.classImageButton).setOnClickListener(v -> classImagePicker.launch("image/*"));
        removeClassImageButton.setOnClickListener(v -> {
            classImageBase64 = "";
            ImageStorage.showImage(classImagePreview, "", R.drawable.ic_classes);
            removeClassImageButton.setVisibility(View.GONE);
        });

        MaterialToolbar toolbar = findViewById(R.id.createClassToolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        editClassId = getIntent().getStringExtra("classId");
        if (editClassId != null) {
            toolbar.setTitle("Edit class");
            FirebaseFirestore.getInstance().collection("classes").document(editClassId).get()
                    .addOnSuccessListener(this::populateFields)
                    .addOnFailureListener(error -> Toast.makeText(this,
                            "Could not load class: " + error.getMessage(), Toast.LENGTH_LONG).show());
        }

        MaterialButton save = findViewById(R.id.saveClassButton);
        save.setOnClickListener(v -> saveClass());
        findViewById(R.id.cancelClassButton).setOnClickListener(v -> finish());
    }

    private void saveClass() {
        if (imageProcessing) {
            Toast.makeText(this, "Please wait for the image to finish processing",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        TextInputEditText name = findViewById(R.id.classNameInput);
        TextInputEditText grade = findViewById(R.id.gradeInput);
        TextInputEditText section = findViewById(R.id.sectionInput);
        TextInputEditText subject = findViewById(R.id.subjectInput);
        TextInputEditText year = findViewById(R.id.academicYearInput);
        TextInputEditText description = findViewById(R.id.descriptionInput);

        if (TextUtils.isEmpty(value(name))) {
            name.setError("Class name is required");
            return;
        }
        if (TextUtils.isEmpty(value(grade))) {
            grade.setError("Grade is required");
            return;
        }
        if (TextUtils.isEmpty(value(subject))) {
            subject.setError("Subject is required");
            return;
        }

        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) {
            Toast.makeText(this, "Please sign in again", Toast.LENGTH_LONG).show();
            return;
        }
        Map<String, Object> data = new HashMap<>();
        data.put("grade", value(grade));
        data.put("section", value(section));
        data.put("subject", value(subject));
        data.put("academicYear", value(year));
        data.put("description", value(description));
        data.put("classImageBase64", classImageBase64);
        data.put("updatedAt", Timestamp.now());

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        if (editClassId != null) {
            data.put("className", value(name));
            WriteBatch batch = db.batch();
            batch.update(db.collection("classes").document(editClassId), data);
            if (editClassCode != null) {
                Map<String, Object> codeData = new HashMap<>();
                codeData.put("classId", editClassId);
                codeData.put("teacherId", editTeacherId);
                codeData.put("className", value(name));
                codeData.put("status", editStatus);
                batch.set(db.collection("class_codes").document(editClassCode), codeData, SetOptions.merge());
            }
            batch.commit()
                    .addOnSuccessListener(v -> {
                        Toast.makeText(this, "Class updated", Toast.LENGTH_LONG).show();
                        finish();
                    })
                    .addOnFailureListener(error -> Toast.makeText(this,
                            "Could not update class: " + error.getMessage(), Toast.LENGTH_LONG).show());
            return;
        }
        String classId = db.collection("classes").document().getId();
        String classCode = generateCode();
        data.put("classId", classId);
        data.put("teacherId", uid);
        data.put("className", value(name));
        data.put("classCode", classCode);
        data.put("status", "active");
        data.put("createdAt", Timestamp.now());
        db.collection("users").document(uid).get()
                .addOnSuccessListener(profile -> {
                    data.put("teacherName", profile.getString("fullName") == null
                            ? "" : profile.getString("fullName"));
                    WriteBatch batch = db.batch();
                    batch.set(db.collection("classes").document(classId), data);
                    Map<String, Object> codeData = new HashMap<>();
                    codeData.put("classId", classId);
                    codeData.put("teacherId", uid);
                    codeData.put("className", value(name));
                    codeData.put("status", "active");
                    codeData.put("createdAt", Timestamp.now());
                    batch.set(db.collection("class_codes").document(classCode), codeData);
                    batch.commit().addOnSuccessListener(v -> {
                                Toast.makeText(this, "Class created. Join code: " + classCode,
                                        Toast.LENGTH_LONG).show();
                                finish();
                            })
                            .addOnFailureListener(error -> Toast.makeText(this,
                                    "Could not create class: " + error.getMessage(),
                                    Toast.LENGTH_LONG).show());
                })
                .addOnFailureListener(error -> Toast.makeText(this,
                        "Could not load teacher profile: " + error.getMessage(),
                        Toast.LENGTH_LONG).show());
    }

    private void populateFields(com.google.firebase.firestore.DocumentSnapshot doc) {
        if (!doc.exists()) {
            Toast.makeText(this, "Class not found", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        ((TextInputEditText) findViewById(R.id.classNameInput)).setText(doc.getString("className"));
        ((TextInputEditText) findViewById(R.id.gradeInput)).setText(doc.getString("grade"));
        ((TextInputEditText) findViewById(R.id.sectionInput)).setText(doc.getString("section"));
        ((TextInputEditText) findViewById(R.id.subjectInput)).setText(doc.getString("subject"));
        ((TextInputEditText) findViewById(R.id.academicYearInput)).setText(doc.getString("academicYear"));
        ((TextInputEditText) findViewById(R.id.descriptionInput)).setText(doc.getString("description"));
        classImageBase64 = doc.getString("classImageBase64");
        if (classImageBase64 == null) classImageBase64 = "";
        ImageStorage.showImage(classImagePreview, classImageBase64, R.drawable.ic_classes);
        removeClassImageButton.setVisibility(classImageBase64.isEmpty() ? View.GONE : View.VISIBLE);
        editClassCode = doc.getString("classCode");
        editTeacherId = doc.getString("teacherId");
        editStatus = doc.getString("status");
    }

    private static String value(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }

    private static String generateCode() {
        char[] chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();
        SecureRandom random = new SecureRandom();
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < 8; i++) code.append(chars[random.nextInt(chars.length)]);
        return code.toString();
    }
}
