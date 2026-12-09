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

import static android.view.WindowManager.LayoutParams.SYSTEM_FLAG_HIDE_NON_SYSTEM_OVERLAY_WINDOWS;

import android.app.ActivityOptions;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentSender;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.text.BidiFormatter;
import android.util.Log;

import com.android.internal.app.AlertActivity;
import com.android.internal.app.AlertController;
import com.android.settings.R;

/**
 * UnknownOS: Network access. Shown by the system (ActivityStartInterceptor) on the first launch
 * of a newly installed app, which has no network until the user answers. Not exported: only
 * the system can start it. After an answer the original launch continues.
 */
public class NetworkAccessPromptActivity extends AlertActivity
        implements DialogInterface.OnClickListener {

    private static final String TAG = "NetworkAccessPrompt";

    private int mUid;
    private IntentSender mTarget;
    private boolean mAnswered;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addSystemFlags(SYSTEM_FLAG_HIDE_NON_SYSTEM_OVERLAY_WINDOWS);

        final Intent intent = getIntent();
        final String packageName = intent.getStringExtra(Intent.EXTRA_PACKAGE_NAME);
        mUid = intent.getIntExtra(Intent.EXTRA_UID, -1);
        mTarget = intent.getParcelableExtra(Intent.EXTRA_INTENT, IntentSender.class);

        final PackageManager pm = getPackageManager();
        final ApplicationInfo info;
        try {
            info = pm.getApplicationInfo(packageName, 0);
        } catch (PackageManager.NameNotFoundException | NullPointerException e) {
            finish();
            return;
        }
        if (info.uid != mUid || !NetworkAccessUtils.isPromptPending(this, mUid)) {
            // Already answered (or a wrong request): just continue the launch.
            launchTarget();
            finish();
            return;
        }

        final String label = BidiFormatter.getInstance().unicodeWrap(
                pm.getApplicationLabel(info).toString());
        final AlertController.AlertParams p = mAlertParams;
        p.mIcon = pm.getApplicationIcon(info);
        p.mTitle = getString(R.string.network_access_prompt_title, label);
        p.mMessage = getString(R.string.network_access_prompt_message);
        p.mPositiveButtonText = getString(R.string.network_access_prompt_allow);
        p.mPositiveButtonListener = this;
        p.mNegativeButtonText = getString(R.string.network_access_prompt_deny);
        p.mNegativeButtonListener = this;
        setupAlert();
    }

    @Override
    public void onClick(DialogInterface dialog, int which) {
        if (mAnswered) return;
        mAnswered = true;
        NetworkAccessUtils.setAllowed(this, mUid, which == DialogInterface.BUTTON_POSITIVE);
        launchTarget();
        finish();
    }

    private void launchTarget() {
        if (mTarget == null) return;
        final Bundle options = ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                .toBundle();
        try {
            mTarget.sendIntent(this, 0, null, null, options, null, null);
        } catch (IntentSender.SendIntentException e) {
            Log.e(TAG, "Could not continue the launch", e);
        }
        mTarget = null;
    }
}
