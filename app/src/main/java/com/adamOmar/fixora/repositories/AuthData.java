package com.adamOmar.fixora.repositories;

import com.adamOmar.fixora.models.User;

import java.util.List;

public interface AuthData {
    User login(String email, String password);
    void register(String name, String email, String password, String institutionalId, String role);
    User getCurrentUser();
    void logout();
    List<User> getUnverifiedUsers();
    List<User> getUsersForAdmin();
    List<User> getTechniciansForAdmin();
    User getPublicUser(String userId);
    void updateProfile(String userId, String fullName, String email);
    void verifyUser(String userId);
    void rejectUser(String userId);
    void promoteToTechnician(String userId);
    void updateUserRole(String userId, String role);
    void deleteUser(String userId);
}
