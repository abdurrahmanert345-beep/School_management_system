package com.schoolmanagement.app.ui.notifications;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.WriteBatch;

import com.schoolmanagement.app.R;
import com.schoolmanagement.app.ui.classes.ClassWorkspaceActivity;
import com.schoolmanagement.app.ui.common.SchoolUi;

public class NotificationsFragment extends Fragment {
    private final String role;
    public NotificationsFragment(String role) { this.role = role; }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_content, container, false);
        LinearLayout list = view.findViewById(R.id.contentContainer);
        addCard(list, "Loading notifications", "Please wait...");
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) {
            list.removeAllViews();
            addCard(list, "Session expired", "Sign in again to view notifications.");
            return view;
        }
        FirebaseFirestore.getInstance().collection("notifications")
                .whereEqualTo("userId", uid)
                .orderBy("createdAt", Query.Direction.DESCENDING).limit(30).get()
                .addOnSuccessListener(snapshots -> {
                    list.removeAllViews();
                    if (snapshots.isEmpty()) {
                        addCard(list, "No notifications", "You are all caught up.");
                        return;
                    }
                    TextView markAll = addCard(list, "Mark all as read", "Tap to clear unread status.");
                    markAll.setOnClickListener(v -> {
                        WriteBatch batch = FirebaseFirestore.getInstance().batch();
                        for (DocumentSnapshot doc : snapshots.getDocuments()) {
                            batch.update(doc.getReference(), "readStatus", true);
                        }
                        batch.commit().addOnSuccessListener(done -> {
                            markAll.setText("All notifications read");
                            for (int i = 1; i < list.getChildCount(); i++) {
                                ViewGroup cardSurface = (ViewGroup) list.getChildAt(i);
                                TextView card = (TextView) cardSurface.getChildAt(0);
                                card.setText(card.getText() + "\nRead");
                            }
                        }).addOnFailureListener(error -> addCard(list, "Could not update",
                                error.getMessage()));
                    });
                    for (DocumentSnapshot doc : snapshots.getDocuments()) {
                        boolean read = Boolean.TRUE.equals(doc.getBoolean("readStatus"));
                        TextView card = addCard(list, doc.getString("title"),
                                doc.getString("message") + (read ? "\nRead" : "\nUnread — tap to mark read"));
                        if (!read) {
                            card.setOnClickListener(v -> doc.getReference().update("readStatus", true)
                                    .addOnSuccessListener(done -> {
                                        card.setText(doc.getString("title") + "\n" +
                                                doc.getString("message") + "\nRead");
                                        openRelatedClass(doc);
                                    })
                                    .addOnFailureListener(error -> addCard(list, "Could not update",
                                            error.getMessage())));
                        } else {
                            card.setOnClickListener(v -> openRelatedClass(doc));
                        }
                    }
                })
                .addOnFailureListener(error -> {
                    list.removeAllViews();
                    addCard(list, "Notifications unavailable", error.getMessage());
                });
        return view;
    }

    private void openRelatedClass(DocumentSnapshot notification) {
        String classId = notification.getString("classId");
        if (classId == null || !isAdded()) return;
        Intent intent = new Intent(requireContext(), ClassWorkspaceActivity.class);
        intent.putExtra("classId", classId);
        intent.putExtra("role", role);
        startActivity(intent);
    }

    private static TextView addCard(LinearLayout container, String title, String body) {
        return SchoolUi.addCard(container, title, body);
    }
}
