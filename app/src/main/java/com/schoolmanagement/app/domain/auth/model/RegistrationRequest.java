package com.schoolmanagement.app.domain.auth.model;

public final class RegistrationRequest {
    private final String email;
    private final String password;
    private final String fullName;
    private final String role;
    private final String profileImageBase64;
    private final String teacherCode;

    public RegistrationRequest(String email, String password, String fullName, String role,
                               String profileImageBase64, String teacherCode) {
        this.email = email;
        this.password = password;
        this.fullName = fullName;
        this.role = role;
        this.profileImageBase64 = profileImageBase64;
        this.teacherCode = teacherCode;
    }

    public String getEmail() {
        return email;
    }

    public String getPassword() {
        return password;
    }

    public String getFullName() {
        return fullName;
    }

    public String getRole() {
        return role;
    }

    public String getProfileImageBase64() {
        return profileImageBase64;
    }

    public String getTeacherCode() {
        return teacherCode;
    }
}
