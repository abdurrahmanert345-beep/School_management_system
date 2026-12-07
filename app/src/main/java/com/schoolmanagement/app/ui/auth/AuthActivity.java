package com.schoolmanagement.app.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import com.schoolmanagement.app.AppContainer;
import com.schoolmanagement.app.domain.auth.model.RegistrationException;
import com.schoolmanagement.app.domain.auth.model.RegistrationRequest;
import com.schoolmanagement.app.domain.auth.usecase.AuthUseCases;
import com.schoolmanagement.app.domain.common.UseCaseCallback;
import com.schoolmanagement.app.R;
import com.schoolmanagement.app.ui.MainActivity;
import com.schoolmanagement.app.ui.common.ImageStorage;
import com.schoolmanagement.app.ui.common.SchoolUi;

public class AuthActivity extends AppCompatActivity {
    private TextInputEditText nameInput, emailInput, passwordInput, confirmInput;
    private TextInputEditText teacherCodeInput;
    private TextInputLayout nameLayout, emailLayout, passwordLayout, confirmLayout, teacherCodeLayout;
    private MaterialAutoCompleteTextView roleInput;
    private View submitButton, forgotButton, toggleButton;
    private AuthUseCases authUseCases;
    private boolean registrationMode;
    private boolean passwordResetMode;
    private boolean awaitingTeacherCode;
    private boolean registrationReady;
    private boolean imageProcessing;
    private String verifiedTeacherCode;
    private String profileImageBase64 = "";
    private ActivityResultLauncher<String> profilePhotoPicker;
    private ImageView profilePhotoPreview;
    private View removeProfilePhotoButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_auth);
        SchoolUi.animateIn(findViewById(R.id.authCard));
        constrainAuthCardWidth();

        profilePhotoPreview = findViewById(R.id.profilePhotoPreview);
        removeProfilePhotoButton = findViewById(R.id.removeProfilePhotoButton);
        profilePhotoPicker = registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
            if (uri == null) return;
            imageProcessing = true;
            submitButton.setEnabled(false);
            findViewById(R.id.profilePhotoButton).setEnabled(false);
            ImageStorage.encodeImageAsync(this, uri, new ImageStorage.Callback() {
                @Override public void onSuccess(String base64) {
                    imageProcessing = false;
                    profileImageBase64 = base64;
                    ImageStorage.showImage(profilePhotoPreview, base64, R.drawable.ic_profile);
                    removeProfilePhotoButton.setVisibility(View.VISIBLE);
                    findViewById(R.id.profilePhotoButton).setEnabled(true);
                    submitButton.setEnabled(authUseCases != null);
                }

                @Override public void onFailure(Exception error) {
                    imageProcessing = false;
                    findViewById(R.id.profilePhotoButton).setEnabled(true);
                    submitButton.setEnabled(authUseCases != null);
                    android.widget.Toast.makeText(AuthActivity.this,
                            "Could not use that image: " + error.getMessage(),
                            android.widget.Toast.LENGTH_LONG).show();
                }
            });
        });
        findViewById(R.id.profilePhotoButton).setOnClickListener(v ->
                profilePhotoPicker.launch("image/*"));
        removeProfilePhotoButton.setOnClickListener(v -> {
            profileImageBase64 = "";
            ImageStorage.showImage(profilePhotoPreview, "", R.drawable.ic_profile);
            removeProfilePhotoButton.setVisibility(View.GONE);
        });

        nameLayout = findViewById(R.id.nameLayout);
        emailLayout = findViewById(R.id.emailLayout);
        passwordLayout = findViewById(R.id.passwordLayout);
        confirmLayout = findViewById(R.id.confirmLayout);
        teacherCodeLayout = findViewById(R.id.teacherCodeLayout);
        nameInput = findViewById(R.id.nameInput);
        emailInput = findViewById(R.id.emailInput);
        passwordInput = findViewById(R.id.passwordInput);
        confirmInput = findViewById(R.id.confirmInput);
        teacherCodeInput = findViewById(R.id.teacherCodeInput);
        roleInput = findViewById(R.id.roleInput);
        submitButton = findViewById(R.id.submitButton);
        forgotButton = findViewById(R.id.forgotButton);
        toggleButton = findViewById(R.id.toggleButton);

        roleInput.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1,
                new String[]{"Student", "Teacher"}));
        roleInput.setText("Student", false);
        findViewById(R.id.roleLayout).setVisibility(View.GONE);
        teacherCodeLayout.setVisibility(View.GONE);

        try {
            authUseCases = new AppContainer(this).getAuthUseCases();
            String currentUserId = authUseCases.getCurrentUserId.execute();
            if (currentUserId != null) {
                openRoleDashboard(currentUserId);
                return;
            }
        } catch (Exception error) {
            submitButton.setEnabled(false);
            android.widget.Toast.makeText(this,
                    "Firebase is not configured. Add google-services.json.", android.widget.Toast.LENGTH_LONG).show();
        }

        submitButton.setOnClickListener(v -> submit());
        toggleButton.setOnClickListener(v -> {
            if (passwordResetMode) setPasswordResetMode(false);
            else setRegistrationMode(!registrationMode);
        });
        forgotButton.setOnClickListener(v -> setPasswordResetMode(true));
    }

    private void setRegistrationMode(boolean enabled) {
        passwordResetMode = false;
        registrationMode = enabled;
        awaitingTeacherCode = false;
        registrationReady = false;
        verifiedTeacherCode = null;
        roleInput.setEnabled(true);
        roleInput.setText("Student", false);
        nameLayout.setVisibility(View.GONE);
        confirmLayout.setVisibility(View.GONE);
        findViewById(R.id.profilePhotoSection).setVisibility(View.GONE);
        teacherCodeLayout.setVisibility(View.GONE);
        emailLayout.setVisibility(enabled ? View.GONE : View.VISIBLE);
        passwordLayout.setVisibility(enabled ? View.GONE : View.VISIBLE);
        findViewById(R.id.roleLayout).setVisibility(enabled ? View.VISIBLE : View.GONE);
        forgotButton.setVisibility(enabled ? View.GONE : View.VISIBLE);
        submitButton.setEnabled(authUseCases != null);
        ((TextView) submitButton).setText(enabled ? "Continue" : "Sign in");
        ((TextView) toggleButton).setText(enabled ? "Already have an account? Sign in" : "Create an account");
        ((TextView) findViewById(R.id.authSubtitle)).setText(enabled
                ? "Choose Student or Teacher to continue"
                : "Sign in to your school community");
    }

    private void submit() {
        if (imageProcessing) {
            android.widget.Toast.makeText(this, "Please wait for the image to finish processing",
                    android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        if (passwordResetMode) {
            resetPassword();
            return;
        }
        if (registrationMode) {
            if (!registrationReady) {
                if (selectedRole().equals("teacher")) {
                    if (!awaitingTeacherCode) {
                        awaitingTeacherCode = true;
                        findViewById(R.id.roleLayout).setVisibility(View.GONE);
                        teacherCodeLayout.setVisibility(View.VISIBLE);
                        ((TextView) submitButton).setText("Verify school code");
                    } else {
                        verifyTeacherCode();
                    }
                } else {
                    showRegistrationFields();
                }
                return;
            }
            String email = text(emailInput);
            String password = text(passwordInput);
            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                emailInput.setError("Enter a valid email");
                return;
            }
            if (password.length() < 6) {
                passwordInput.setError("Password must be at least 6 characters");
                return;
            }
            register(email, password);
            return;
        }

        String email = text(emailInput);
        String password = text(passwordInput);
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailInput.setError("Enter a valid email");
            return;
        }
        if (password.length() < 6) {
            passwordInput.setError("Password must be at least 6 characters");
            return;
        }
        submitButton.setEnabled(false);
        authUseCases.signIn.execute(email, password, new UseCaseCallback<String>() {
            @Override
            public void onSuccess(String userId) {
                openRoleDashboard(userId);
            }

            @Override
            public void onFailure(Exception error) {
                submitButton.setEnabled(true);
                android.widget.Toast.makeText(AuthActivity.this, error.getMessage(),
                        android.widget.Toast.LENGTH_LONG).show();
            }
        });
    }

    private void register(String email, String password) {
        String name = text(nameInput);
        String confirmation = text(confirmInput);
        if (TextUtils.isEmpty(name)) {
            nameInput.setError("Full name is required");
            submitButton.setEnabled(true);
            return;
        }
        if (!password.equals(confirmation)) {
            confirmInput.setError("Passwords do not match");
            return;
        }
        submitButton.setEnabled(false);
        String role = selectedRole();
        RegistrationRequest request = new RegistrationRequest(email, password, name, role,
                profileImageBase64, verifiedTeacherCode);
        authUseCases.registerUser.execute(request, new UseCaseCallback<String>() {
            @Override
            public void onSuccess(String userId) {
                openRoleDashboard(userId);
            }

            @Override
            public void onFailure(Exception error) {
                submitButton.setEnabled(true);
                boolean accountCreated = error instanceof RegistrationException
                        && ((RegistrationException) error).isAccountCreated();
                String prefix = accountCreated
                        ? "Account created, but profile setup failed: " : "";
                android.widget.Toast.makeText(AuthActivity.this,
                        prefix + error.getMessage(), android.widget.Toast.LENGTH_LONG).show();
            }
        });
    }

    private void verifyTeacherCode() {
        String code = text(teacherCodeInput).toUpperCase(java.util.Locale.US);
        if (TextUtils.isEmpty(code)) {
            teacherCodeInput.setError("Enter the code provided by your school");
            return;
        }
        submitButton.setEnabled(false);
        authUseCases.verifyTeacherCode.execute(code, new UseCaseCallback<Boolean>() {
            @Override
            public void onSuccess(Boolean active) {
                if (!Boolean.TRUE.equals(active)) {
                    submitButton.setEnabled(true);
                    teacherCodeInput.setError("Invalid or inactive school code");
                    return;
                }
                verifiedTeacherCode = code;
                showRegistrationFields();
            }

            @Override
            public void onFailure(Exception error) {
                submitButton.setEnabled(true);
                android.widget.Toast.makeText(AuthActivity.this,
                        "Could not verify school code: " + error.getMessage(),
                        android.widget.Toast.LENGTH_LONG).show();
            }
        });
    }

    private void showRegistrationFields() {
        registrationReady = true;
        nameLayout.setVisibility(View.VISIBLE);
        findViewById(R.id.profilePhotoSection).setVisibility(View.VISIBLE);
        emailLayout.setVisibility(View.VISIBLE);
        passwordLayout.setVisibility(View.VISIBLE);
        confirmLayout.setVisibility(View.VISIBLE);
        teacherCodeLayout.setVisibility(View.GONE);
        findViewById(R.id.roleLayout).setVisibility(View.GONE);
        roleInput.setEnabled(false);
        ((TextView) submitButton).setText(selectedRole().equals("teacher")
                ? "Create teacher account" : "Create student account");
        ((TextView) findViewById(R.id.authSubtitle)).setText(selectedRole().equals("teacher")
                ? "School code verified. Enter your details."
                : "Register your student account.");
        submitButton.setEnabled(true);
    }

    private String selectedRole() {
        return "Teacher".equals(roleInput.getText().toString()) ? "teacher" : "student";
    }

    private void resetPassword() {
        String email = text(emailInput);
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailInput.setError("Enter your account email");
            return;
        }
        submitButton.setEnabled(false);
        authUseCases.sendPasswordReset.execute(email, new UseCaseCallback<Void>() {
            @Override
            public void onSuccess(Void unused) {
                android.widget.Toast.makeText(AuthActivity.this,
                        "Password reset email sent", android.widget.Toast.LENGTH_LONG).show();
                setPasswordResetMode(false);
            }

            @Override
            public void onFailure(Exception error) {
                submitButton.setEnabled(true);
                android.widget.Toast.makeText(AuthActivity.this,
                        error.getMessage(), android.widget.Toast.LENGTH_LONG).show();
            }
        });
    }

    private void setPasswordResetMode(boolean enabled) {
        passwordResetMode = enabled;
        if (!enabled) {
            setRegistrationMode(false);
            return;
        }
        registrationMode = false;
        awaitingTeacherCode = false;
        registrationReady = false;
        nameLayout.setVisibility(View.GONE);
        confirmLayout.setVisibility(View.GONE);
        findViewById(R.id.profilePhotoSection).setVisibility(View.GONE);
        teacherCodeLayout.setVisibility(View.GONE);
        findViewById(R.id.roleLayout).setVisibility(View.GONE);
        emailLayout.setVisibility(View.VISIBLE);
        passwordLayout.setVisibility(View.GONE);
        forgotButton.setVisibility(View.GONE);
        submitButton.setEnabled(authUseCases != null);
        ((TextView) submitButton).setText("Send reset link");
        ((TextView) toggleButton).setText("Back to sign in");
        ((TextView) findViewById(R.id.authSubtitle)).setText(
                "Enter your account email and we will send you a password reset link.");
    }

    private void constrainAuthCardWidth() {
        View authCard = findViewById(R.id.authCard);
        authCard.post(() -> {
            int maxWidth = dp(520);
            if (authCard.getWidth() > maxWidth) {
                ViewGroup.LayoutParams params = authCard.getLayoutParams();
                params.width = maxWidth;
                authCard.setLayoutParams(params);
            }
        });
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void openRoleDashboard(String uid) {
        authUseCases.getUserRole.execute(uid, new UseCaseCallback<String>() {
            @Override
            public void onSuccess(String role) {
                Intent intent = new Intent(AuthActivity.this, MainActivity.class);
                intent.putExtra("role", role == null ? "student" : role);
                startActivity(intent);
                finish();
            }

            @Override
            public void onFailure(Exception error) {
                android.widget.Toast.makeText(AuthActivity.this,
                        "Could not load your profile", android.widget.Toast.LENGTH_LONG).show();
            }
        });
    }

    private static String text(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }
}
