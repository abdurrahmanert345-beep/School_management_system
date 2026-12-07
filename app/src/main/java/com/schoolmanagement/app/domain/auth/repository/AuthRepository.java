package com.schoolmanagement.app.domain.auth.repository;

import com.schoolmanagement.app.domain.auth.model.RegistrationRequest;
import com.schoolmanagement.app.domain.common.UseCaseCallback;

/**
 * AuthRepository Interface:
 * Domain layer ka contract jo define karta hai authentication ke kon kon se methods available hone chahiye.
 * Actual implementation 'data/auth/FirebaseAuthRepository.java' me hai.
 */
public interface AuthRepository {
    // Abhi logged in user ki Unique ID (UID) return karta hai
    String getCurrentUserId();

    // User ko email aur password se sign in karta hai
    void signIn(String email, String password, UseCaseCallback<String> callback);

    // Naya user (Student ya Teacher) register karta hai
    void register(RegistrationRequest request, UseCaseCallback<String> callback);
    void verifyTeacherCode(String code, UseCaseCallback<Boolean> callback);

    // User ko password reset karne ki email bhejta hai
    void sendPasswordResetEmail(String email, UseCaseCallback<Void> callback);

    // Specific userId ka role ("teacher" ya "student") Firestore se fetch karta hai
    void getUserRole(String userId, UseCaseCallback<String> callback);
}
// Teacher ka secret invite code verify karta hai (Cloud Firestore se)


