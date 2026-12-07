package com.schoolmanagement.app.data.auth;

import com.google.firebase.Timestamp;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;
import com.schoolmanagement.app.domain.auth.model.RegistrationException;
import com.schoolmanagement.app.domain.auth.model.RegistrationRequest;
import com.schoolmanagement.app.domain.auth.repository.AuthRepository;
import com.schoolmanagement.app.domain.common.UseCaseCallback;

import java.util.HashMap;
import java.util.Map;

/**
 * FirebaseAuthRepository:
 * AuthRepository ka concrete implementation jo Firebase Auth aur Cloud Firestore ka istemal karta hai.
 */
public final class FirebaseAuthRepository implements AuthRepository {
    private final FirebaseAuth firebaseAuth;
    private final FirebaseFirestore firestore;

    public FirebaseAuthRepository(FirebaseAuth firebaseAuth, FirebaseFirestore firestore) {
        this.firebaseAuth = firebaseAuth;
        this.firestore = firestore;
    }

    // Currently logged-in user ki Firebase User ID (UID) laata hai
    @Override
    public String getCurrentUserId() {
        FirebaseUser currentUser = firebaseAuth.getCurrentUser();
        return currentUser == null ? null : currentUser.getUid();  // get ui id built in method
    }

    // Firebase Auth se email/password sign-in karta hai
    @Override
    public void signIn(String email, String password, UseCaseCallback<String> callback) {
        firebaseAuth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener(result -> {
                    String userId = userIdFrom(result);
                    if (userId == null) {
                        callback.onFailure(new IllegalStateException(
                                "Signed-in account ID is unavailable."));
                    } else {
                        // Success par userId pass hoti hai
                        callback.onSuccess(userId);
                    }
                })
                .addOnFailureListener(callback::onFailure);
    }

    // Firebase Auth me naya user account banata hai
    @Override
    public void register(RegistrationRequest request, UseCaseCallback<String> callback) {
        firebaseAuth.createUserWithEmailAndPassword(request.getEmail(), request.getPassword())
                .addOnSuccessListener(result -> {
                    String userId = userIdFrom(result);
                    if (userId == null) {
                        callback.onFailure(new RegistrationException(
                                "Created account ID is unavailable.", true, null));
                        return;
                    }
                    // Account banne ke baad, user ki profile Firestore me save hoti hai
                    saveProfile(request, userId, callback);
                })
                .addOnFailureListener(callback::onFailure);
    }

    // User ki Profile details Firestore ke "users" collection me batch write se save karta hai
    private void saveProfile(RegistrationRequest request, String userId,
                             UseCaseCallback<String> callback) {
        Map<String, Object> profile = new HashMap<>();
        profile.put("userId", userId);
        profile.put("fullName", request.getFullName());
        profile.put("email", request.getEmail());
        profile.put("role", request.getRole());
        profile.put("profileImageUrl", request.getProfileImageBase64());
        profile.put("createdAt", Timestamp.now());
        profile.put("updatedAt", Timestamp.now());
        profile.put("accountStatus", "active");

        WriteBatch batch = firestore.batch();
        // Agar teacher hai to "teacher_claims" collection me bhi claim record add karte hain
        if ("teacher".equals(request.getRole())) {
            Map<String, Object> claim = new HashMap<>();
            claim.put("userId", userId);
            claim.put("inviteCode", request.getTeacherCode());
            claim.put("claimedAt", Timestamp.now());
            batch.set(firestore.collection("teacher_claims").document(userId), claim);
        }
        // "users" document set karte hain
        batch.set(firestore.collection("users").document(userId), profile);
        
        // Batch write commit karte hain
        batch.commit()
                .addOnSuccessListener(unused -> callback.onSuccess(userId))
                .addOnFailureListener(error -> callback.onFailure(
                        new RegistrationException(error.getMessage(), true, error)));
    }

    // Teacher signup code ko "teacher_signup_codes" collection me check karta hai
    @Override
    public void verifyTeacherCode(String code, UseCaseCallback<Boolean> callback) {
        firestore.collection("teacher_signup_codes").document(code).get()
                .addOnSuccessListener(document -> callback.onSuccess(
                        document.exists() && Boolean.TRUE.equals(document.getBoolean("active"))))
                .addOnFailureListener(callback::onFailure);
    }

    // Firebase Auth ki password reset link bhejta hai
    @Override
    public void sendPasswordResetEmail(String email, UseCaseCallback<Void> callback) {
        firebaseAuth.sendPasswordResetEmail(email)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(callback::onFailure);
    }

    // User ki Role ("teacher" ya "student") Firestore ke "users" document se fetch karta hai
    @Override
    public void getUserRole(String userId, UseCaseCallback<String> callback) {
        firestore.collection("users").document(userId).get()
                .addOnSuccessListener(profile -> callback.onSuccess(profile.getString("role")))
                .addOnFailureListener(callback::onFailure);
    }

    // Helper method: AuthResult se safely UID extract karta hai
    private String userIdFrom(AuthResult result) {
        return result.getUser() == null ? null : result.getUser().getUid();
    }
}

