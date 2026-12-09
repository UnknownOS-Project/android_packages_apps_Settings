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

import static android.net.NetworkPolicyManager.POLICY_REJECT_ALL;
import static android.net.NetworkPolicyManager.POLICY_UNKNOWN_NETWORK_PROMPT;

import android.Manifest;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.net.NetworkPolicyManager;
import android.os.UserHandle;

/**
 * UnknownOS: Network access. Per-app network on/off, on top of the LineageOS network policy
 * (POLICY_REJECT_ALL blocks Wi-Fi, mobile data and VPN for the app's UID).
 */
public final class NetworkAccessUtils {

    /** Secure setting, per user, default on: ask before a new app may use the network. */
    public static final String KEY_ASK_NEW_APPS = "unknown_network_ask_new_apps";

    private NetworkAccessUtils() {}

    /** User apps that can use the network: the ones this feature manages. */
    public static boolean isEligible(Context context, ApplicationInfo info) {
        return info != null && !info.isSystemApp() && UserHandle.isApp(info.uid)
                && context.getPackageManager().checkPermission(Manifest.permission.INTERNET,
                        info.packageName) == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean isAllowed(Context context, int uid) {
        return (NetworkPolicyManager.from(context).getUidPolicy(uid) & POLICY_REJECT_ALL) == 0;
    }

    /** True if the app is blocked and the user has not been asked yet. */
    public static boolean isPromptPending(Context context, int uid) {
        final int prompt = POLICY_REJECT_ALL | POLICY_UNKNOWN_NETWORK_PROMPT;
        return (NetworkPolicyManager.from(context).getUidPolicy(uid) & prompt) == prompt;
    }

    /** Allows or blocks the network for this UID. Either way, the user has now decided. */
    public static void setAllowed(Context context, int uid, boolean allowed) {
        final NetworkPolicyManager npm = NetworkPolicyManager.from(context);
        if (allowed) {
            npm.removeUidPolicy(uid, POLICY_REJECT_ALL | POLICY_UNKNOWN_NETWORK_PROMPT);
        } else {
            npm.addUidPolicy(uid, POLICY_REJECT_ALL);
            npm.removeUidPolicy(uid, POLICY_UNKNOWN_NETWORK_PROMPT);
        }
    }
}
