package com.schoolmanagement.app.domain.common;

public interface UseCaseCallback<T> {
    void onSuccess(T value);

    void onFailure(Exception error);
}
