package com.schoolmanagement.app.domain.auth.usecase;

import com.schoolmanagement.app.domain.auth.model.RegistrationRequest;
import com.schoolmanagement.app.domain.auth.repository.AuthRepository;
import com.schoolmanagement.app.domain.common.UseCaseCallback;

public final class RegisterUserUseCase {
    private final AuthRepository repository;

    public RegisterUserUseCase(AuthRepository repository) {
        this.repository = repository;
    }

    public void execute(RegistrationRequest request, UseCaseCallback<String> callback) {
        repository.register(request, callback);
    }
}
