package com.schoolmanagement.app.domain.auth.usecase;

import com.schoolmanagement.app.domain.auth.repository.AuthRepository;
import com.schoolmanagement.app.domain.common.UseCaseCallback;

public final class SendPasswordResetUseCase {
    private final AuthRepository repository;

    public SendPasswordResetUseCase(AuthRepository repository) {
        this.repository = repository;
    }

    public void execute(String email, UseCaseCallback<Void> callback) {
        repository.sendPasswordResetEmail(email, callback);
    }
}
