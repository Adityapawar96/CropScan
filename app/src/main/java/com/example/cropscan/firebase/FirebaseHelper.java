package com.example.cropscan.firebase;

import android.net.Uri;

import androidx.annotation.NonNull;

import com.example.cropscan.database.ScanRecord;
import com.example.cropscan.models.UserProfile;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class FirebaseHelper {

    private static final FirebaseFirestore firestore = FirebaseFirestore.getInstance();

    public interface CompletionCallback {
        void onComplete(boolean success);
    }

    public interface UserCallback {
        void onUser(UserProfile userProfile);
    }

    public static void saveUserProfile(String uid, UserProfile profile, CompletionCallback callback) {
        firestore.collection("users").document(uid).set(profile)
                .addOnSuccessListener(unused -> callback.onComplete(true))
                .addOnFailureListener(e -> callback.onComplete(false));
    }

    public static void getUserProfile(@NonNull String uid, UserCallback callback) {
        firestore.collection("users").document(uid).get()
                .addOnSuccessListener(snapshot -> {
                    UserProfile profile = snapshot.toObject(UserProfile.class);
                    callback.onUser(profile);
                })
                .addOnFailureListener(e -> callback.onUser(null));
    }

    public static void pushScanToCloud(ScanRecord scan, CompletionCallback callback) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            callback.onComplete(false);
            return;
        }
        Map<String, Object> scanMap = new HashMap<>();
        scanMap.put("imagePath", scan.imagePath);
        scanMap.put("result", scan.diseaseName);
        scanMap.put("confidence", scan.confidence);
        scanMap.put("date", scan.date);
        scanMap.put("cropType", scan.cropType);

        firestore.collection("users")
                .document(user.getUid())
                .collection("scans")
                .add(scanMap)
                .addOnSuccessListener(ref -> callback.onComplete(true))
                .addOnFailureListener(e -> callback.onComplete(false));
    }

    public static void updateUserProfile(String uid, String name, Uri profileUri, CompletionCallback callback) {
        Map<String, Object> updates = new HashMap<>();
        updates.put("name", name);
        if (profileUri != null) {
            updates.put("profilePicUrl", profileUri.toString());
        }
        firestore.collection("users").document(uid)
                .set(updates, com.google.firebase.firestore.SetOptions.merge())
                .addOnSuccessListener(unused -> callback.onComplete(true))
                .addOnFailureListener(e -> callback.onComplete(false));
    }
}
