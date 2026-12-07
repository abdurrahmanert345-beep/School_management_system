package com.schoolmanagement.app.domain.auth.usecase;

import com.schoolmanagement.app.domain.auth.repository.AuthRepository;

public final class GetCurrentUserIdUseCase {
    private final AuthRepository repository;

    public GetCurrentUserIdUseCase(AuthRepository repository) {
        this.repository = repository;
    }

    public String execute() {
        return repository.getCurrentUserId();
    }
}
