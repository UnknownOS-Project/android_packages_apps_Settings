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

package com.android.settings.applications.appinfo;

import android.content.Context;
import android.content.pm.ApplicationInfo;

import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;
import androidx.preference.TwoStatePreference;

import com.android.settings.R;
import com.android.settings.unknown.NetworkAccessUtils;

/** UnknownOS: Network access switch in App info. */
public class AppNetworkAccessPreferenceController extends AppInfoPreferenceControllerBase
        implements Preference.OnPreferenceChangeListener {

    public AppNetworkAccessPreferenceController(Context context, String key) {
        super(context, key);
    }

    private ApplicationInfo getAppInfo() {
        if (mParent == null || mParent.getAppEntry() == null) return null;
        return mParent.getAppEntry().info;
    }

    @Override
    public int getAvailabilityStatus() {
        return NetworkAccessUtils.isEligible(mContext, getAppInfo())
                ? AVAILABLE : CONDITIONALLY_UNAVAILABLE;
    }

    @Override
    public void displayPreference(PreferenceScreen screen) {
        super.displayPreference(screen);
        if (mPreference != null) {
            mPreference.setOnPreferenceChangeListener(this);
        }
    }

    @Override
    public void updateState(Preference preference) {
        final ApplicationInfo info = getAppInfo();
        if (info == null || !(preference instanceof TwoStatePreference)) return;
        final boolean allowed = NetworkAccessUtils.isAllowed(mContext, info.uid);
        ((TwoStatePreference) preference).setChecked(allowed);
        preference.setSummary(NetworkAccessUtils.isPromptPending(mContext, info.uid)
                ? R.string.network_access_pending
                : allowed ? R.string.network_access_allowed : R.string.network_access_blocked);
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        final ApplicationInfo info = getAppInfo();
        if (info == null) return false;
        final boolean allowed = (Boolean) newValue;
        NetworkAccessUtils.setAllowed(mContext, info.uid, allowed);
        preference.setSummary(allowed
                ? R.string.network_access_allowed : R.string.network_access_blocked);
        return true;
    }
}
