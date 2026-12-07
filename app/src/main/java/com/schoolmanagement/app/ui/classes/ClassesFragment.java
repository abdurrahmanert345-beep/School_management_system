package com.schoolmanagement.app.ui.classes;

import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.inputmethod.EditorInfo;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.WriteBatch;
import com.google.firebase.Timestamp;

import com.schoolmanagement.app.R;
import com.schoolmanagement.app.ui.common.ImageStorage;
import com.schoolmanagement.app.ui.common.SchoolUi;

import java.util.HashMap;
import java.util.Map;

public class ClassesFragment extends Fragment {
    private final String role;
    private View filterEmptyCard;

    public ClassesFragment(String role) {
        this.role = role;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_content, container, false);
        LinearLayout list = view.findViewById(R.id.contentContainer);
        TextView heading = new TextView(requireContext());
        heading.setText("My Classes");
        heading.setTextColor(requireContext().getColor(R.color.text_primary));
        heading.setTextSize(24);
        heading.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams headingParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        headingParams.bottomMargin = dp(12);
        list.addView(heading, headingParams);

        TextInputLayout searchLayout = new TextInputLayout(requireContext());
        searchLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        searchLayout.setHint("Search classes...");
        searchLayout.setStartIconDrawable(android.R.drawable.ic_menu_search);
        searchLayout.setStartIconTintList(ColorStateList.valueOf(
                requireContext().getColor(R.color.results_purple)));
        searchLayout.setBoxCornerRadii(dp(26), dp(26), dp(26), dp(26));
        TextInputEditText search = new TextInputEditText(requireContext());
        search.setSingleLine(true);
        search.setTextSize(16);
        search.setMinHeight(dp(52));
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        searchLayout.addView(search);
        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        searchParams.bottomMargin = dp(8);
        list.addView(searchLayout, searchParams);

        LinearLayout filterRow = new LinearLayout(requireContext());
        filterRow.setGravity(Gravity.CENTER_VERTICAL);
        filterRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams filterParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        filterParams.bottomMargin = dp(9);
        list.addView(filterRow, filterParams);
        final String[] currentFilter = {"all"};
        MaterialButton[] filterButtons = new MaterialButton[3];
        String[] filterLabels = {"All", "Active", "Archived"};
        String[] filterValues = {"all", "active", "archived"};
        for (int i = 0; i < filterLabels.length; i++) {
            final int index = i;
            MaterialButton button = new MaterialButton(requireContext(), null,
                    com.google.android.material.R.attr.materialButtonOutlinedStyle);
            button.setText(filterLabels[i]);
            button.setTextSize(14);
            button.setAllCaps(false);
            button.setCornerRadius(dp(24));
            button.setMinHeight(dp(44));
            button.setInsetTop(0);
            button.setInsetBottom(0);
            button.setOnClickListener(v -> {
                currentFilter[0] = filterValues[index];
                updateFilterButtons(filterButtons, index);
                applyClassFilters(list, searchLayout, filterRow, search, currentFilter[0]);
            });
            LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(
                    0, dp(44), 1f);
            if (i > 0) buttonParams.setMarginStart(dp(8));
            filterRow.addView(button, buttonParams);
            filterButtons[i] = button;
        }
        updateFilterButtons(filterButtons, 0);

        MaterialButton actionButton = view.findViewById(R.id.classesActionButton);
        actionButton.setVisibility(View.VISIBLE);
        actionButton.setText(role.equals("teacher") ? "Add Class" : "Join Class");
        actionButton.setContentDescription(role.equals("teacher")
                ? "Add a class" : "Join a class");
        actionButton.setOnClickListener(v -> {
            if (role.equals("teacher")) {
                startActivity(new android.content.Intent(requireContext(), CreateClassActivity.class));
            } else {
                showJoinDialog(view);
            }
        });
        view.findViewById(R.id.fab).setVisibility(View.GONE);
        addState(list, "Loading classes", "Please wait...");

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                applyClassFilters(list, searchLayout, filterRow, search, currentFilter[0]);
            }
            @Override public void afterTextChanged(Editable s) { }
        });

        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) {
            resetClassList(list, heading, searchLayout, filterRow);
            addState(list, "Session expired", "Please sign in again.");
            return view;
        }
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        if (role.equals("teacher")) {
            db.collection("classes").whereEqualTo("teacherId", uid).get()
                    .addOnSuccessListener(snapshots -> {
                        resetClassList(list, heading, searchLayout, filterRow);
                        if (snapshots.isEmpty()) addState(list, "No classes", "Create your first class.");
                        snapshots.forEach(doc -> {
                            ClassCard card = addClassCard(list, doc);
                            card.surface.setOnClickListener(v -> openClass(doc.getId()));
                            card.surface.setOnLongClickListener(v -> {
                                new MaterialAlertDialogBuilder(requireContext())
                                                .setItems(new String[]{"Edit class", "Archive class"}, (dialog, which) -> {
                                                    if (which == 0) {
                                                        android.content.Intent intent = new android.content.Intent(
                                                                requireContext(), CreateClassActivity.class);
                                                        intent.putExtra("classId", doc.getId());
                                                        startActivity(intent);
                                                    } else {
                                                        new MaterialAlertDialogBuilder(requireContext())
                                                                .setTitle("Archive class?")
                                                                .setMessage("Students will no longer be able to join this class.")
                                                                .setNegativeButton("Cancel", null)
                                                                .setPositiveButton("Archive", (d, action) -> {
                                                                    FirebaseFirestore archiveDb = FirebaseFirestore.getInstance();
                                                                    WriteBatch archiveBatch = archiveDb.batch();
                                                                    archiveBatch.update(archiveDb.collection("classes")
                                                                                    .document(doc.getId()),
                                                                            "status", "archived", "updatedAt", Timestamp.now());
                                                                    Map<String, Object> codeData = new HashMap<>();
                                                                    codeData.put("classId", doc.getId());
                                                                    codeData.put("teacherId", doc.getString("teacherId"));
                                                                    codeData.put("className", doc.getString("className"));
                                                                    codeData.put("status", "archived");
                                                                    archiveBatch.set(archiveDb.collection("class_codes")
                                                                                    .document(doc.getString("classCode")),
                                                                            codeData, SetOptions.merge());
                                                                    archiveBatch.commit().addOnSuccessListener(done -> {
                                                                                setClassStatus(card.status, "archived");
                                                                                card.surface.setTag(
                                                                                        "class:" + classSearchText(doc, "archived"));
                                                                                applyClassFilters(list, searchLayout,
                                                                                        filterRow, search, currentFilter[0]);
                                                                                Toast.makeText(requireContext(),
                                                                                        "Class archived", Toast.LENGTH_LONG).show();
                                                                            })
                                                                            .addOnFailureListener(error -> Toast.makeText(
                                                                                    requireContext(), "Could not archive: " +
                                                                                            error.getMessage(), Toast.LENGTH_LONG).show());
                                                                })
                                                                .show();
                                                    }
                                                }).show();
                                return true;
                            });
                        });
                        applyClassFilters(list, searchLayout, filterRow, search, currentFilter[0]);
                    })
                    .addOnFailureListener(error -> {
                        resetClassList(list, heading, searchLayout, filterRow);
                        addState(list, "Could not load classes", error.getMessage());
                    });
        } else {
            db.collection("class_members").whereEqualTo("studentId", uid).get()
                    .addOnSuccessListener(memberships -> {
                        resetClassList(list, heading, searchLayout, filterRow);
                        if (memberships.isEmpty()) addState(list, "No joined classes",
                                "Use Join Class below to enter a class code.");
                        memberships.forEach(member -> {
                            String classId = member.getString("classId");
                            if (classId != null) db.collection("classes").document(classId).get()
                                    .addOnSuccessListener(doc -> {
                                        if (doc.exists()) {
                                            ClassCard card = addClassCard(list, doc);
                                            card.surface.setOnClickListener(v -> openClass(doc.getId()));
                                            applyClassFilters(list, searchLayout, filterRow,
                                                    search, currentFilter[0]);
                                        }
                                    }).addOnFailureListener(error -> addState(list,
                                            "Class details unavailable", error.getMessage()));
                        });
                    })
                    .addOnFailureListener(error -> {
                        resetClassList(list, heading, searchLayout, filterRow);
                        addState(list, "Could not load classes", error.getMessage());
                    });
        }
        return view;
    }

    private ClassCard addClassCard(LinearLayout list, DocumentSnapshot doc) {
        String statusText = safe(doc.getString("status"));
        MaterialCardView surface = new MaterialCardView(requireContext());
        surface.setRadius(dp(21));
        surface.setCardElevation(dp(2));
        surface.setStrokeWidth(dp(1));
        surface.setStrokeColor(requireContext().getColor(R.color.secondary));
        surface.setCardBackgroundColor(requireContext().getColor(R.color.surface));
        surface.setClickable(true);
        surface.setFocusable(true);
        LinearLayout.LayoutParams surfaceParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        surfaceParams.setMargins(dp(1), dp(3), dp(1), dp(9));
        list.addView(surface, surfaceParams);

        LinearLayout row = new LinearLayout(requireContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(13), dp(13), dp(13), dp(13));
        surface.addView(row);

        LinearLayout iconBackground = new LinearLayout(requireContext());
        iconBackground.setGravity(Gravity.CENTER);
        GradientDrawable iconShape = new GradientDrawable();
        iconShape.setColor(requireContext().getColor(R.color.results_purple_light));
        iconShape.setCornerRadius(dp(14));
        iconBackground.setBackground(iconShape);
        String classImage = doc.getString("classImageBase64");
        ImageView icon = new ImageView(requireContext());
        iconBackground.setClipToOutline(true);
        if (TextUtils.isEmpty(classImage)) {
            icon.setImageResource(R.drawable.ic_classes);
            icon.setColorFilter(requireContext().getColor(R.color.results_purple));
            iconBackground.addView(icon, new LinearLayout.LayoutParams(dp(26), dp(26)));
        } else {
            icon.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iconBackground.addView(icon, new LinearLayout.LayoutParams(dp(50), dp(50)));
            ImageStorage.showImage(icon, classImage, R.drawable.ic_classes);
        }
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(50), dp(50));
        iconParams.setMarginEnd(dp(11));
        row.addView(iconBackground, iconParams);

        LinearLayout details = new LinearLayout(requireContext());
        details.setOrientation(LinearLayout.VERTICAL);
        row.addView(details, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout titleRow = new LinearLayout(requireContext());
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        details.addView(titleRow);
        TextView title = new TextView(requireContext());
        title.setText(safe(doc.getString("className")));
        title.setTextColor(requireContext().getColor(R.color.text_primary));
        title.setTextSize(16);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setMaxLines(2);
        titleRow.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView status = new TextView(requireContext());
        status.setTextSize(10);
        status.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        status.setPadding(dp(8), dp(4), dp(8), dp(4));
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        statusParams.setMarginStart(dp(5));
        titleRow.addView(status, statusParams);
        setClassStatus(status, statusText);

        StringBuilder description = new StringBuilder()
                .append("Subject: ").append(safe(doc.getString("subject")))
                .append("\nGrade: ").append(safe(doc.getString("grade")));
        String teacherName = safe(doc.getString("teacherName"));
        if (!teacherName.isEmpty()) description.append("\nTeacher: ").append(teacherName);
        String code = safe(doc.getString("classCode"));
        if (!code.isEmpty()) description.append("\nJoin Code: ").append(code);
        TextView body = new TextView(requireContext());
        body.setText(description.toString());
        body.setTextColor(requireContext().getColor(R.color.text_secondary));
        body.setTextSize(13);
        body.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams bodyParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bodyParams.topMargin = dp(3);
        details.addView(body, bodyParams);

        TextView arrow = new TextView(requireContext());
        arrow.setText(">");
        arrow.setTextColor(requireContext().getColor(R.color.results_purple));
        arrow.setTextSize(22);
        arrow.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        LinearLayout.LayoutParams arrowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        arrowParams.setMarginStart(dp(7));
        row.addView(arrow, arrowParams);
        surface.setTag("class:" + classSearchText(doc));
        return new ClassCard(surface, status);
    }

    private void setClassStatus(TextView chip, String status) {
        boolean active = "active".equalsIgnoreCase(status);
        GradientDrawable background = new GradientDrawable();
        background.setColor(requireContext().getColor(active
                ? R.color.card_green : R.color.card_amber));
        background.setCornerRadius(dp(18));
        chip.setBackground(background);
        chip.setText(active ? "Active" : "Archived");
        chip.setTextColor(requireContext().getColor(active
                ? R.color.success : R.color.warning));
    }

    private void updateFilterButtons(MaterialButton[] buttons, int selectedIndex) {
        for (int i = 0; i < buttons.length; i++) {
            MaterialButton button = buttons[i];
            boolean selected = i == selectedIndex;
            button.setBackgroundTintList(ColorStateList.valueOf(requireContext().getColor(
                    selected ? R.color.results_purple : R.color.surface)));
            button.setTextColor(requireContext().getColor(
                    selected ? R.color.surface : R.color.text_primary));
            button.setStrokeColor(ColorStateList.valueOf(requireContext().getColor(
                    selected ? R.color.results_purple : R.color.secondary)));
            button.setStrokeWidth(dp(1));
        }
    }

    private void resetClassList(LinearLayout list, TextView heading,
                                TextInputLayout searchLayout, LinearLayout filterRow) {
        if (filterEmptyCard != null && filterEmptyCard.getParent() instanceof ViewGroup) {
            ((ViewGroup) filterEmptyCard.getParent()).removeView(filterEmptyCard);
        }
        filterEmptyCard = null;
        list.removeAllViews();
        list.addView(heading);
        list.addView(searchLayout);
        list.addView(filterRow);
    }

    private void applyClassFilters(LinearLayout list, View searchLayout,
                                   View filterRow, TextInputEditText search,
                                   String statusFilter) {
        String query = search.getText() == null ? "" :
                search.getText().toString().trim().toLowerCase();
        int classCount = 0;
        int matchingCount = 0;
        for (int i = 0; i < list.getChildCount(); i++) {
            View child = list.getChildAt(i);
            if (child == searchLayout || child == filterRow) continue;
            Object tag = child.getTag();
            if (!(tag instanceof String) || !((String) tag).startsWith("class:")) continue;
            classCount++;
            String text = ((String) tag).substring("class:".length()).toLowerCase();
            boolean matchesText = text.contains(query);
            boolean matchesStatus = "all".equals(statusFilter)
                    || text.contains(statusFilter);
            boolean visible = matchesText && matchesStatus;
            child.setVisibility(visible ? View.VISIBLE : View.GONE);
            if (visible) matchingCount++;
        }
        if (filterEmptyCard != null && filterEmptyCard.getParent() instanceof ViewGroup) {
            ((ViewGroup) filterEmptyCard.getParent()).removeView(filterEmptyCard);
            filterEmptyCard = null;
        }
        if (classCount > 0 && matchingCount == 0) {
            TextView message = SchoolUi.addCard(list, "No matching classes",
                    "Try a different search or filter.");
            filterEmptyCard = (View) message.getParent();
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static final class ClassCard {
        private final MaterialCardView surface;
        private final TextView status;

        private ClassCard(MaterialCardView surface, TextView status) {
            this.surface = surface;
            this.status = status;
        }
    }

    public void showJoinDialog(View anchor) {
        TextInputEditText codeInput = new TextInputEditText(requireContext());
        codeInput.setSingleLine(true);
        codeInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        TextInputLayout inputLayout = new TextInputLayout(requireContext());
        inputLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        inputLayout.setHint("Class join code");
        inputLayout.addView(codeInput);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Join a class")
                .setMessage("Enter the code shared by your teacher.")
                .setView(inputLayout)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Join", (dialog, which) -> joinClass(codeInput.getText().toString().trim()))
                .show();
    }

    private void joinClass(String code) {
        if (TextUtils.isEmpty(code)) {
            Toast.makeText(requireContext(), "Enter a class join code", Toast.LENGTH_SHORT).show();
            return;
        }
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) {
            Toast.makeText(requireContext(), "Please sign in again", Toast.LENGTH_LONG).show();
            return;
        }
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection("class_codes").document(code.toUpperCase()).get()
                .addOnSuccessListener(classes -> {
                    if (!classes.exists()) {
                        Toast.makeText(requireContext(), "No active class found for this code",
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    String classId = classes.getString("classId");
                    if (classId == null) return;
                    if (!"active".equals(classes.getString("status"))) {
                        Toast.makeText(requireContext(), "This class is archived or unavailable", Toast.LENGTH_LONG).show();
                        return;
                    }
                    String membershipId = uid + "_" + classId;
                    db.collection("class_members").whereEqualTo("studentId", uid).get()
                            .addOnSuccessListener(existingMemberships -> {
                                for (DocumentSnapshot member : existingMemberships.getDocuments()) {
                                    if (classId.equals(member.getString("classId"))) {
                                        Toast.makeText(requireContext(), "You are already in this class",
                                                Toast.LENGTH_LONG).show();
                                        return;
                                    }
                                }
                                db.collection("users").document(uid).get().addOnSuccessListener(profile -> {
                                    Map<String, Object> membership = new HashMap<>();
                                    membership.put("membershipId", membershipId);
                                    membership.put("classId", classId);
                                    membership.put("studentId", uid);
                                    membership.put("studentName", profile.getString("fullName"));
                                    membership.put("studentProfileImageBase64",
                                            safe(profile.getString("profileImageUrl")));
                                    membership.put("rollNumber", "");
                                    membership.put("joinedAt", Timestamp.now());
                                    membership.put("membershipStatus", "active");
                                    membership.put("joinCode", code.toUpperCase());
                                    db.collection("class_members").document(membershipId).set(membership)
                                            .addOnSuccessListener(v -> {
                                                Toast.makeText(requireContext(), "Joined " +
                                                        classes.getString("className"), Toast.LENGTH_LONG).show();
                                                openClass(classId);
                                            })
                                            .addOnFailureListener(error -> Toast.makeText(requireContext(),
                                                    "Could not join: " + error.getMessage(), Toast.LENGTH_LONG).show());
                                }).addOnFailureListener(error -> Toast.makeText(requireContext(),
                                        "Could not load student profile: " + error.getMessage(),
                                        Toast.LENGTH_LONG).show());
                            }).addOnFailureListener(error -> Toast.makeText(requireContext(),
                                    "Could not check class membership: " + error.getMessage(),
                                    Toast.LENGTH_LONG).show());
                })
                .addOnFailureListener(error -> Toast.makeText(requireContext(),
                        "Could not verify code: " + error.getMessage(), Toast.LENGTH_LONG).show());
    }

    private void openClass(String classId) {
        android.content.Intent intent = new android.content.Intent(requireContext(), ClassWorkspaceActivity.class);
        intent.putExtra("classId", classId);
        intent.putExtra("role", role);
        startActivity(intent);
    }

    private static String classSearchText(DocumentSnapshot doc) {
        return classSearchText(doc, safe(doc.getString("status")));
    }

    private static String classSearchText(DocumentSnapshot doc, String status) {
        return (safe(doc.getString("className")) + " " + safe(doc.getString("subject")) + " " +
                safe(doc.getString("grade")) + " " + safe(doc.getString("section")) + " " +
                safe(doc.getString("teacherName")) + " " + safe(doc.getString("classCode")) + " " +
                safe(status)).toLowerCase();
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    private static TextView addCard(LinearLayout container, String title, String body) {
        TextView card = SchoolUi.addCard(container, title, body);
        card.setTag(title == null ? "" : title);
        return card;
    }

    private static void addState(LinearLayout container, String title, String body) {
        addCard(container, title, body);
    }
}
