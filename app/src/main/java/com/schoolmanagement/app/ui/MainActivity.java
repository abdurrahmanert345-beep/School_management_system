package com.schoolmanagement.app.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.Window;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import com.schoolmanagement.app.R;
import com.schoolmanagement.app.ui.auth.AuthActivity;
import com.schoolmanagement.app.ui.classes.ClassesFragment;
import com.schoolmanagement.app.ui.dashboard.DashboardFragment;
import com.schoolmanagement.app.ui.profile.ProfileFragment;

/**
 * MainActivity:
 * Bottom Navigation Host screen jisme Dashboard, Classes aur Profile Fragments load hote hain.
 * Role ("teacher" ya "student") ke mutabiq UI aur navigation items dynamically switch hote hain.
 */
public class MainActivity extends AppCompatActivity {
    private String role; // Current user role ("teacher" ya "student")

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        // Activity ka main layout load karna
        setContentView(R.layout.activity_main);

        // Intent se user ka role retrieve karna (default: "student")
        role = getIntent().getStringExtra("role");
        if (role == null) role = "student";
        
        // Top Toolbar setup
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle(role.equals("teacher") ? "Teacher" : "Student");
        
        // Toolbar Logout button click handler
        toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_logout) {
                // Firebase Auth se sign out karna aur AuthActivity launch karna
                FirebaseAuth.getInstance().signOut();
                startActivity(new Intent(this, AuthActivity.class));
                finish();
                return true;
            }
            return false;
        });
        toolbar.inflateMenu(R.menu.profile_menu);

        // Bottom Navigation view setup
        BottomNavigationView navigation = findViewById(R.id.bottomNavigation);
        navigation.getMenu().clear();
        
        // Role ke basis par alag navigation menu inflate karna (Teacher vs Student)
        navigation.inflateMenu(role.equals("teacher")
                ? R.menu.teacher_navigation
                : R.menu.student_navigation);
                
        // Navigation items click listener
        navigation.setOnItemSelectedListener(item -> {
            Fragment fragment;
            int id = item.getItemId();
            
            // Selected tab ke mutabiq Fragment select karna
            if (id == R.id.nav_classes) {
                fragment = new ClassesFragment(role);
            } else if (id == R.id.nav_profile) {
                fragment = new ProfileFragment(role);
            } else {
                fragment = new DashboardFragment(role);
            }
            
            // Fragment ko container frame me replace karna
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.contentFrame, fragment)
                    .commit();

            // Home dashboard par top toolbar hide/show aur Status Bar styling customize karna
            boolean dashboardHome = id == R.id.nav_home;
            toolbar.setVisibility(dashboardHome ? View.GONE : View.VISIBLE);
            if (!dashboardHome) toolbar.setTitle(item.getTitle());
            Window window = getWindow();
            window.setStatusBarColor(getColor(
                    dashboardHome ? R.color.background : R.color.primary_dark));
            WindowInsetsControllerCompat insetsController =
                    WindowCompat.getInsetsController(window, window.getDecorView());
            insetsController.setAppearanceLightStatusBars(dashboardHome);
            return true;
        });

        // Default tab (Home/Dashboard) select karna
        navigation.setSelectedItemId(R.id.nav_home);
    }
}

