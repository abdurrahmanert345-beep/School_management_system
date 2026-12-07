package com.schoolmanagement.app.domain.auth.usecase;

import com.schoolmanagement.app.domain.auth.repository.AuthRepository;

/**
 * AuthUseCases Container:
 * Authentication domain se related tamam individual Use Cases ko ek jagah group karta hai.
 */
public final class AuthUseCases {
    public final GetCurrentUserIdUseCase getCurrentUserId;  // Current user UID pane ke liye
    public final SignInUseCase signIn;                      // Sign in perform karne ke liye
    public final RegisterUserUseCase registerUser;          // Account creation ke liye
    public final VerifyTeacherCodeUseCase verifyTeacherCode; // Teacher signup code check ke liye
    public final SendPasswordResetUseCase sendPasswordReset; // Forgot password email ke liye
    public final GetUserRoleUseCase getUserRole;            // User ka role check karne ke liye

    public AuthUseCases(AuthRepository repository) {
        // Har usecase ko Repository pass karke initialize karte hain
        getCurrentUserId = new GetCurrentUserIdUseCase(repository);
        signIn = new SignInUseCase(repository);
        registerUser = new RegisterUserUseCase(repository);
        verifyTeacherCode = new VerifyTeacherCodeUseCase(repository);
        sendPasswordReset = new SendPasswordResetUseCase(repository);
        getUserRole = new GetUserRoleUseCase(repository);
    }
}

