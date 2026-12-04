package com.adamOmar.fixora.repositories;

import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.HashMap;
import java.util.Map;

public class AuthRepository {
    private final FirebaseAuth auth = FirebaseAuth.getInstance();
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    public Task<AuthResult> login(String email, String password) {
        return auth.signInWithEmailAndPassword(email, password);
    }

    public Task<Void> register(String name, String email, String password, String institutionalId, String role) {
        if (!"student".equals(role) && !"teacher".equals(role)) {
            throw new IllegalArgumentException("Rôle invalide");
        }
        return auth.createUserWithEmailAndPassword(email, password)
                .continueWithTask(task -> {
                    if (!task.isSuccessful()) {
                        throw task.getException();
                    }
                    String uid = task.getResult().getUser().getUid();
                    Map<String, Object> user = new HashMap<>();
                    user.put("fullName", name);
                    user.put("email", email);
                    user.put("role", role);
                    user.put("institutionalId", institutionalId);
                    user.put("verified", false);
                    return db.collection("users").document(uid).set(user);
                });
    }

    public void logout() {
        auth.signOut();
    }
}
