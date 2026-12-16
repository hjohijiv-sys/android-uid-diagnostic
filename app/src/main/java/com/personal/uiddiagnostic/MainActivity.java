package com.personal.uiddiagnostic;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Process;
import android.os.UserHandle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class MainActivity extends Activity {
    private TextView output;
    private EditText userInput;
    private EditText packageInput;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        buildUi();
        showIdentity();
    }

    private void buildUi() {
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);

        TextView heading = new TextView(this);
        heading.setText("Android UID Diagnostic");
        heading.setTextSize(22);
        root.addView(heading);

        TextView help = new TextView(this);
        help.setText("Runs as a normal app process. No root or system changes. Grant INTERACT_ACROSS_USERS with ADB, then probe another user.");
        root.addView(help);

        Button identity = new Button(this);
        identity.setText("Refresh process identity");
        identity.setOnClickListener(v -> showIdentity());
        root.addView(identity);

        userInput = new EditText(this);
        userInput.setSingleLine(true);
        userInput.setInputType(2);
        userInput.setText("0");
        userInput.setHint("Target Android user ID");
        root.addView(userInput);

        packageInput = new EditText(this);
        packageInput.setSingleLine(true);
        packageInput.setHint("Optional package name to check");
        root.addView(packageInput);

        Button probe = new Button(this);
        probe.setText("Probe target user");
        probe.setOnClickListener(v -> probeTargetUser());
        root.addView(probe);

        Button copy = new Button(this);
        copy.setText("Copy report");
        copy.setOnClickListener(v -> {
            android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(android.content.ClipData.newPlainText("UID diagnostic report", output.getText()));
        });
        root.addView(copy);

        output = new TextView(this);
        output.setTextIsSelectable(true);
        output.setTextSize(13);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(output);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
    }

    private void showIdentity() {
        int uid = Process.myUid();
        int userId = uid / 100000;
        int appId = uid % 100000;
        StringBuilder b = new StringBuilder();
        b.append("PROCESS IDENTITY\n")
         .append("Package: ").append(getPackageName()).append('\n')
         .append("PID: ").append(Process.myPid()).append('\n')
         .append("UID: ").append(uid).append('\n')
         .append("User ID: ").append(userId).append('\n')
         .append("App ID: ").append(appId).append('\n')
         .append("INTERACT_ACROSS_USERS: ").append(checkSelfPermission("android.permission.INTERACT_ACROSS_USERS") == PackageManager.PERMISSION_GRANTED ? "GRANTED" : "NOT GRANTED").append('\n')
         .append("QUERY_ALL_PACKAGES: ").append(checkSelfPermission("android.permission.QUERY_ALL_PACKAGES") == PackageManager.PERMISSION_GRANTED ? "GRANTED" : "NOT GRANTED").append("\n\n")
         .append("Set target user ID (0 = Owner), optionally enter a package name, then run the probe.\n");
        output.setText(b.toString());
    }

    private void probeTargetUser() {
        StringBuilder b = new StringBuilder(output.getText());
        b.append("\n================ PROBE ================\n");
        try {
            int targetUser = Integer.parseInt(userInput.getText().toString().trim());
            int callerUid = Process.myUid();
            int callerUserId = callerUid / 100000;
            int callerAppId = callerUid % 100000;
            int targetUidForSameAppId = (targetUser * 100000) + callerAppId;
            b.append("Caller UID: ").append(callerUid).append('\n')
             .append("Caller userId/appId: ").append(callerUserId).append(" / ").append(callerAppId).append('\n')
             .append("Probe userId: ").append(targetUser).append('\n')
             .append("Same appId mapped to target user UID: ").append(targetUidForSameAppId).append("\n\n");

            Method createAsUser = Context.class.getMethod("createContextAsUser", UserHandle.class, int.class);
            Context targetContext = (Context) createAsUser.invoke(this, UserHandle.getUserHandleForUid(targetUser * 100000), 0);
            PackageManager targetPm = targetContext.getPackageManager();
            List<ApplicationInfo> apps = targetPm.getInstalledApplications(0);
            Collections.sort(apps, Comparator.comparing(a -> a.packageName));
            b.append("createContextAsUser + getInstalledApplications: SUCCESS\n")
             .append("Visible/returned package count: ").append(apps.size()).append('\n');

            String requested = packageInput.getText().toString().trim();
            if (!requested.isEmpty()) {
                boolean found = false;
                for (ApplicationInfo info : apps) {
                    if (requested.equals(info.packageName)) { found = true; break; }
                }
                b.append("Requested package: ").append(requested).append('\n')
                 .append("Present in target user's result: ").append(found).append('\n');
                if (found) {
                    ApplicationInfo targetApp = targetPm.getApplicationInfo(requested, 0);
                    int targetPackageUid = targetApp.uid;
                    b.append("Target package UID: ").append(targetPackageUid).append('\n')
                     .append("Target package userId: ").append(targetPackageUid / 100000).append('\n')
                     .append("Target package appId: ").append(targetPackageUid % 100000).append('\n');
                }
            }
            b.append("\n");
            for (int i = 0; i < Math.min(40, apps.size()); i++) {
                b.append(" • ").append(apps.get(i).packageName).append('\n');
            }
            b.append("\n");
        } catch (Throwable t) {
            Throwable cause = t;
            while (cause.getCause() != null && cause.getCause() != cause) cause = cause.getCause();
            b.append("PROBE FAILED\n")
             .append(cause.getClass().getName()).append(": ").append(cause.getMessage()).append('\n');
            for (StackTraceElement frame : cause.getStackTrace()) {
                b.append("  at ").append(frame).append('\n');
                if (b.length() > 14000) break;
            }
            b.append("\n");
        }
        output.setText(b.toString());
    }
}
