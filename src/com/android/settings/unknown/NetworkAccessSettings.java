/*
 * Copyright (C) 2026 The UnknownOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.settings.unknown;

import android.app.settings.SettingsEnums;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.provider.Settings;

import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;
import androidx.preference.SwitchPreferenceCompat;

import com.android.settings.R;
import com.android.settings.SettingsPreferenceFragment;
import com.android.settingslib.utils.ThreadUtils;
import com.android.settingslib.widget.TopIntroPreference;

import java.text.Collator;
import java.util.ArrayList;
import java.util.List;

/**
 * UnknownOS: Network access. One switch per user app: on = it may use the network (Wi-Fi,
 * mobile data, VPN), off = blocked. Plus the option to ask before new apps get the network.
 */
public class NetworkAccessSettings extends SettingsPreferenceFragment {

    private static final String KEY_INTRO = "network_access_intro";
    private static final String KEY_ASK = "network_access_ask_new_apps";
    private static final String KEY_APPS = "network_access_apps";

    private PreferenceCategory mApps;
    private SwitchPreferenceCompat mAsk;
    private int mLoadGeneration;

    private static final class AppRow {
        String packageName;
        int uid;
        CharSequence label;
        Drawable icon;
        boolean allowed;
        boolean pending;
    }

    @Override
    public int getMetricsCategory() {
        return SettingsEnums.PAGE_UNKNOWN;
    }

    @Override
    public void onCreate(Bundle icicle) {
        super.onCreate(icicle);
        final Context context = getPrefContext();
        final PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(context);
        screen.setTitle(R.string.network_access_title);

        final TopIntroPreference intro = new TopIntroPreference(context);
        intro.setKey(KEY_INTRO);
        intro.setTitle(R.string.network_access_intro);
        intro.setOrder(0);
        screen.addPreference(intro);

        mAsk = new SwitchPreferenceCompat(context);
        mAsk.setKey(KEY_ASK);
        mAsk.setPersistent(false);
        mAsk.setTitle(R.string.network_access_ask_title);
        mAsk.setSummary(R.string.network_access_ask_summary);
        mAsk.setOrder(1);
        mAsk.setOnPreferenceChangeListener((p, value) -> {
            Settings.Secure.putInt(getContentResolver(), NetworkAccessUtils.KEY_ASK_NEW_APPS,
                    (Boolean) value ? 1 : 0);
            return true;
        });
        screen.addPreference(mAsk);

        mApps = new PreferenceCategory(context);
        mApps.setKey(KEY_APPS);
        mApps.setTitle(R.string.network_access_apps_category);
        mApps.setOrder(2);
        screen.addPreference(mApps);

        setPreferenceScreen(screen);
    }

    @Override
    public void onResume() {
        super.onResume();
        mAsk.setChecked(Settings.Secure.getInt(getContentResolver(),
                NetworkAccessUtils.KEY_ASK_NEW_APPS, 1) != 0);
        loadApps();
    }

    private void loadApps() {
        final Context appContext = getContext().getApplicationContext();
        final int generation = ++mLoadGeneration;
        ThreadUtils.postOnBackgroundThread(() -> {
            final PackageManager pm = appContext.getPackageManager();
            final List<AppRow> rows = new ArrayList<>();
            for (ApplicationInfo info : pm.getInstalledApplications(0)) {
                if (!NetworkAccessUtils.isEligible(appContext, info)) continue;
                final AppRow row = new AppRow();
                row.packageName = info.packageName;
                row.uid = info.uid;
                row.label = pm.getApplicationLabel(info);
                row.icon = pm.getApplicationIcon(info);
                row.allowed = NetworkAccessUtils.isAllowed(appContext, info.uid);
                row.pending = NetworkAccessUtils.isPromptPending(appContext, info.uid);
                rows.add(row);
            }
            final Collator collator = Collator.getInstance();
            rows.sort((a, b) -> collator.compare(a.label.toString(), b.label.toString()));
            ThreadUtils.postOnMainThread(() -> showApps(rows, generation));
        });
    }

    private void showApps(List<AppRow> rows, int generation) {
        if (generation != mLoadGeneration || getActivity() == null || mApps == null) return;
        final Context context = getPrefContext();
        mApps.removeAll();
        if (rows.isEmpty()) {
            final androidx.preference.Preference empty =
                    new androidx.preference.Preference(context);
            empty.setKey("network_access_empty");
            empty.setTitle(R.string.network_access_no_apps);
            empty.setSelectable(false);
            mApps.addPreference(empty);
            return;
        }
        for (AppRow row : rows) {
            final SwitchPreferenceCompat pref = new SwitchPreferenceCompat(context);
            pref.setKey("network_access_" + row.packageName);
            pref.setPersistent(false);
            pref.setIcon(row.icon);
            pref.setTitle(row.label);
            pref.setChecked(row.allowed);
            pref.setSummary(summaryFor(row.allowed, row.pending));
            pref.setOnPreferenceChangeListener((p, value) -> {
                final boolean allowed = (Boolean) value;
                NetworkAccessUtils.setAllowed(getContext(), row.uid, allowed);
                p.setSummary(summaryFor(allowed, false));
                return true;
            });
            mApps.addPreference(pref);
        }
    }

    private int summaryFor(boolean allowed, boolean pending) {
        if (pending) return R.string.network_access_pending;
        return allowed ? R.string.network_access_allowed : R.string.network_access_blocked;
    }
}
