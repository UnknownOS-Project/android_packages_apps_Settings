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

import android.content.Context;
import android.os.Build;
import android.os.SystemProperties;

import com.android.settings.core.BasePreferenceController;

/** UnknownOS: shows the build version and the Android security patch. */
public class UnknownVersionPreferenceController extends BasePreferenceController {

    public UnknownVersionPreferenceController(Context context, String key) {
        super(context, key);
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE_UNSEARCHABLE;
    }

    @Override
    public CharSequence getSummary() {
        final String version = SystemProperties.get("ro.lineage.version", "");
        final String patch = Build.VERSION.SECURITY_PATCH;
        return patch.isEmpty() ? version : version + "\n" + patch;
    }
}
