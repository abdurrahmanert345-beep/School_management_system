package com.schoolmanagement.app.domain.auth.usecase;

import com.schoolmanagement.app.domain.auth.repository.AuthRepository;
import com.schoolmanagement.app.domain.common.UseCaseCallback;

public final class VerifyTeacherCodeUseCase {
    private final AuthRepository repository;

    public VerifyTeacherCodeUseCase(AuthRepository repository) {
        this.repository = repository;
    }

    public void execute(String code, UseCaseCallback<Boolean> callback) {
        repository.verifyTeacherCode(code, callback);
    }
}
