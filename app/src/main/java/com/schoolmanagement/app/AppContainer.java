package com.schoolmanagement.app;

import android.content.Context;

import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.schoolmanagement.app.data.auth.FirebaseAuthRepository;
import com.schoolmanagement.app.domain.auth.usecase.AuthUseCases;

/**
 * AppContainer: Dependency Injection (DI) Container / Service Locator.
 * Yeh class application ke core dependencies (Firebase, Repositories, UseCases) ko initialize aur manage karti hai.
 */
public final class AppContainer {
    // Auth Use Cases ka object jo pure app me authentication functions handle karta hai
    private final AuthUseCases authUseCases;

    public AppContainer(Context context) {
        // 1. Firebase SDK ko Context ke sath initialize karna
        FirebaseApp.initializeApp(context);

        // 2. Firebase Auth aur Firestore database ke instances lena
        FirebaseAuth auth = FirebaseAuth.getInstance();
        FirebaseFirestore firestore = FirebaseFirestore.getInstance();

        // 3. FirebaseAuthRepository ko AuthUseCases ke andar inject karna (Dependency Injection)
        authUseCases = new AuthUseCases(new FirebaseAuthRepository(auth, firestore));
    }

    // App ke baqi parts is method se AuthUseCases access karte hain
    public AuthUseCases getAuthUseCases() {
        return authUseCases;
    }
}

