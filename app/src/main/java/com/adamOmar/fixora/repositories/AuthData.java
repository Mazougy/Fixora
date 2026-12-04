package com.adamOmar.fixora.repositories;

import com.adamOmar.fixora.models.User;

import java.util.List;

/** Opérations d'authentification et de gestion des profils utilisées par les écrans. */
public interface AuthData {
    // Un résultat null indique des identifiants incorrects.
    User login(String email, String password) throws Exception;

    void register(String name, String email, String password, String institutionalId, String role)
            throws Exception;

    // Un résultat null indique l'absence de session.
    User getCurrentUser() throws Exception;

    void logout() throws Exception;

    List<User> getUnverifiedUsers() throws Exception;

    void verifyUser(String userId) throws Exception;
}
