package com.schoolmanagement.app.domain.auth.usecase;

import com.schoolmanagement.app.domain.auth.repository.AuthRepository;
import com.schoolmanagement.app.domain.common.UseCaseCallback;

public final class SignInUseCase {
    private final AuthRepository repository;

    public SignInUseCase(AuthRepository repository) {
        this.repository = repository;
    }

    public void execute(String email, String password, UseCaseCallback<String> callback) {
        repository.signIn(email, password, callback);
    }
}
