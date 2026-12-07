package com.schoolmanagement.app.ui.profile;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.imageview.ShapeableImageView;
import com.google.android.material.shape.CornerFamily;
import com.google.android.material.shape.ShapeAppearanceModel;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import com.schoolmanagement.app.R;
import com.schoolmanagement.app.ui.auth.AuthActivity;
import com.schoolmanagement.app.ui.common.ImageStorage;
import com.schoolmanagement.app.ui.common.SchoolUi;

public class ProfileFragment extends Fragment {
    private final String role;
    private ActivityResultLauncher<String> profilePhotoPicker;
    private ImageView profilePhotoView;
    private View profilePhotoButton;
    private View removePhotoButton;
    private String profileImageBase64 = "";

    public ProfileFragment(String role) { this.role = role; }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        profilePhotoPicker = registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
            if (uri != null) updateProfilePhoto(uri);
        });
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_content, container, false);
        LinearLayout list = view.findViewById(R.id.contentContainer);
        addCard(list, "Loading profile", "Please wait...");
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            list.removeAllViews();
            addCard(list, "Session expired", "Sign in again to view your profile.");
            return view;
        }
        FirebaseFirestore.getInstance().collection("users").document(user.getUid()).get()
                .addOnSuccessListener(doc -> {
                    list.removeAllViews();
                    profileImageBase64 = doc.getString("profileImageUrl");
                    if (profileImageBase64 == null) profileImageBase64 = "";
                    SchoolUi.addCard(list, "Your profile", "Keep your details up to date.");
                    ShapeableImageView avatar = new ShapeableImageView(requireContext());
                    profilePhotoView = avatar;
                    int photoSize = Math.round(120 * getResources().getDisplayMetrics().density);
                    avatar.setShapeAppearanceModel(ShapeAppearanceModel.builder()
                            .setAllCorners(CornerFamily.ROUNDED, photoSize / 2f).build());
                    avatar.setStrokeColor(android.content.res.ColorStateList.valueOf(
                            androidx.core.content.ContextCompat.getColor(requireContext(), R.color.secondary)));
                    avatar.setStrokeWidth(Math.round(2 * getResources().getDisplayMetrics().density));
                    LinearLayout.LayoutParams photoParams = new LinearLayout.LayoutParams(
                            photoSize, photoSize);
                    photoParams.gravity = android.view.Gravity.CENTER_HORIZONTAL;
                    photoParams.topMargin = Math.round(12 * getResources().getDisplayMetrics().density);
                    profilePhotoView.setLayoutParams(photoParams);
                    ImageStorage.showImage(profilePhotoView, profileImageBase64, R.drawable.ic_profile);
                    list.addView(profilePhotoView);

                    TextView photoAction = actionButton(requireContext(), "Add or change profile picture");
                    profilePhotoButton = photoAction;
                    profilePhotoButton.setOnClickListener(v -> profilePhotoPicker.launch("image/*"));
                    list.addView(profilePhotoButton);
                    removePhotoButton = actionButton(requireContext(), "Remove profile picture");
                    removePhotoButton.setVisibility(profileImageBase64.isEmpty() ? View.GONE : View.VISIBLE);
                    removePhotoButton.setOnClickListener(v -> saveProfilePhoto(""));
                    list.addView(removePhotoButton);

                    addCard(list, "Full name", doc.getString("fullName"));
                    addCard(list, "Email", user.getEmail());
                    addCard(list, "Role", role.substring(0, 1).toUpperCase() + role.substring(1));

                    TextView edit = actionButton(requireContext(), "Edit profile");
                    edit.setOnClickListener(v -> editProfile(doc.getString("fullName")));
                    list.addView(edit);
                    TextView password = actionButton(requireContext(), "Change password");
                    password.setOnClickListener(v -> FirebaseAuth.getInstance().sendPasswordResetEmail(user.getEmail())
                            .addOnSuccessListener(a -> Toast.makeText(requireContext(),
                                    "Password reset email sent", Toast.LENGTH_LONG).show())
                            .addOnFailureListener(error -> Toast.makeText(requireContext(),
                                    "Could not send reset email: " + error.getMessage(),
                                    Toast.LENGTH_LONG).show()));
                    list.addView(password);
                    TextView logout = actionButton(requireContext(), "Logout");
                    logout.setOnClickListener(v -> {
                        logout.setEnabled(false);
                        FirebaseAuth.getInstance().signOut();
                        Intent intent = new Intent(requireContext(), AuthActivity.class);
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK |
                                Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(intent);
                    });
                    list.addView(logout);
                }).addOnFailureListener(error -> {
                    list.removeAllViews();
                    addCard(list, "Profile unavailable", error.getMessage());
                });
        return view;
    }

    private void updateProfilePhoto(android.net.Uri uri) {
        if (profilePhotoButton == null || removePhotoButton == null) return;
        profilePhotoButton.setEnabled(false);
        ImageStorage.encodeImageAsync(requireContext(), uri, new ImageStorage.Callback() {
            @Override public void onSuccess(String base64) {
                saveProfilePhoto(base64);
            }

            @Override public void onFailure(Exception error) {
                if (!isAdded()) return;
                profilePhotoButton.setEnabled(true);
                Toast.makeText(requireContext(), "Could not use that image: " + error.getMessage(),
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void saveProfilePhoto(String base64) {
        if (!isAdded()) return;
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            Toast.makeText(requireContext(), "Please sign in again", Toast.LENGTH_LONG).show();
            return;
        }
        if (profilePhotoButton != null) profilePhotoButton.setEnabled(false);
        if (removePhotoButton != null) removePhotoButton.setEnabled(false);
        FirebaseFirestore.getInstance().collection("users").document(user.getUid())
                .update("profileImageUrl", base64,
                        "updatedAt", com.google.firebase.Timestamp.now())
                .addOnSuccessListener(v -> {
                    if (!isAdded()) return;
                    profileImageBase64 = base64;
                    if (profilePhotoView != null) {
                        ImageStorage.showImage(profilePhotoView, base64, R.drawable.ic_profile);
                    }
                    if (profilePhotoButton != null) profilePhotoButton.setEnabled(true);
                    if (removePhotoButton != null) {
                        removePhotoButton.setVisibility(base64.isEmpty() ? View.GONE : View.VISIBLE);
                        removePhotoButton.setEnabled(true);
                    }
                    ImageStorage.syncMembershipProfileImage(
                            FirebaseFirestore.getInstance(), user.getUid(), base64)
                            .addOnFailureListener(error -> {
                                if (isAdded()) {
                                    Toast.makeText(requireContext(),
                                            "Profile photo saved, but class lists could not be updated: "
                                                    + error.getMessage(),
                                            Toast.LENGTH_LONG).show();
                                }
                            });
                })
                .addOnFailureListener(error -> {
                    if (!isAdded()) return;
                    if (profilePhotoButton != null) profilePhotoButton.setEnabled(true);
                    if (removePhotoButton != null) removePhotoButton.setEnabled(true);
                    Toast.makeText(requireContext(),
                            "Could not update profile picture: " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private void editProfile(String currentName) {
        TextInputEditText nameInput = new TextInputEditText(requireContext());
        nameInput.setText(currentName);
        TextInputLayout nameLayout = new TextInputLayout(requireContext());
        nameLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        nameLayout.setHint("Full name");
        nameLayout.addView(nameInput);
        new MaterialAlertDialogBuilder(requireContext()).setTitle("Edit profile")
                .setView(nameLayout).setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (dialog, which) -> {
                    String updatedName = nameInput.getText() == null ? "" :
                            nameInput.getText().toString().trim();
                    if (updatedName.isEmpty()) {
                        Toast.makeText(requireContext(), "Name is required",
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
                    if (user != null) FirebaseFirestore.getInstance().collection("users")
                            .document(user.getUid()).update("fullName", updatedName,
                                    "updatedAt", com.google.firebase.Timestamp.now())
                            .addOnSuccessListener(v -> requireActivity().recreate())
                            .addOnFailureListener(error -> Toast.makeText(requireContext(),
                                    "Could not update profile: " + error.getMessage(),
                                    Toast.LENGTH_LONG).show());
                }).show();
    }

    private static void addCard(LinearLayout container, String title, String body) {
        SchoolUi.addCard(container, title, body);
    }

    private static TextView actionButton(android.content.Context context, String title) {
        MaterialButton button = new MaterialButton(context);
        button.setText(title);
        button.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        button.setMinHeight((int) (48 * context.getResources().getDisplayMetrics().density));
        return button;
    }
}
