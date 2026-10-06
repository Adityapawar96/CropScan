package com.example.cropscan.utils;

import android.app.Activity;
import android.content.Intent;

import com.example.cropscan.R;
import com.example.cropscan.activities.EncyclopediaActivity;
import com.example.cropscan.activities.HistoryActivity;
import com.example.cropscan.activities.HomeActivity;
import com.example.cropscan.activities.ProfileActivity;
import com.example.cropscan.activities.ScanActivity;
import com.google.android.material.bottomnavigation.BottomNavigationView;

public class BottomNavHelper {

    private static int navIndex(int menuId) {
        if (menuId == R.id.nav_home) return 0;
        if (menuId == R.id.nav_scan) return 1;
        if (menuId == R.id.nav_history) return 2;
        if (menuId == R.id.nav_profile) return 3;
        return 0;
    }

    public static void setup(Activity activity, BottomNavigationView bottomNav, int selectedId) {
        bottomNav.getMenu().findItem(selectedId).setChecked(true);
        bottomNav.setSelectedItemId(selectedId);
        bottomNav.setOnItemReselectedListener(item -> {
            // no-op
        });
        bottomNav.setOnItemSelectedListener(item -> {
            Class<?> target = null;
            int id = item.getItemId();
            if (id == R.id.nav_home && !(activity instanceof HomeActivity)) {
                target = HomeActivity.class;
            } else if (id == R.id.nav_scan && !(activity instanceof ScanActivity)) {
                target = ScanActivity.class;
            } else if (id == R.id.nav_history && !(activity instanceof HistoryActivity)) {
                target = HistoryActivity.class;
            } else if (id == R.id.nav_profile && !(activity instanceof ProfileActivity)) {
                target = ProfileActivity.class;
            }
            if (target != null) {
                Intent intent = new Intent(activity, target);
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                activity.startActivity(intent);
                activity.overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
                activity.finish();
            }
            return true;
        });
    }
}
