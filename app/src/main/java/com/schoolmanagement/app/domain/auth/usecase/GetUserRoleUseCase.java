package com.schoolmanagement.app.domain.auth.usecase;

import com.schoolmanagement.app.domain.auth.repository.AuthRepository;
import com.schoolmanagement.app.domain.common.UseCaseCallback;

public final class GetUserRoleUseCase {
    private final AuthRepository repository;

    public GetUserRoleUseCase(AuthRepository repository) {
        this.repository = repository;
    }

    public void execute(String userId, UseCaseCallback<String> callback) {
        repository.getUserRole(userId, callback);
    }
}
