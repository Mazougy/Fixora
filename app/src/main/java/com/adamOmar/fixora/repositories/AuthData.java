package com.adamOmar.fixora.repositories;

import com.adamOmar.fixora.models.User;

import java.util.List;

public interface AuthData {
    User login(String email, String password);
    void register(String name, String email, String password, String institutionalId, String role);
    User getCurrentUser();
    void logout();
    List<User> getUnverifiedUsers();
    void verifyUser(String userId);
}
