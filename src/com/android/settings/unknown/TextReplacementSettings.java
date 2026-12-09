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
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.database.ContentObserver;
import android.database.Cursor;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.UserDictionary.Words;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;

import androidx.appcompat.app.AlertDialog;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceScreen;

import com.android.settings.R;
import com.android.settings.SettingsPreferenceFragment;
import com.android.settingslib.widget.TopIntroPreference;

import java.util.Locale;

/**
 * UnknownOS: Text replacement. A shortcut (for example "@@") that the keyboard replaces with
 * a phrase (for example an email address) when space or punctuation is typed after it.
 *
 * Entries live in the system user dictionary (UserDictionary.Words): the phrase in WORD and
 * the shortcut in SHORTCUT, for all languages (LOCALE is null). Only rows with a shortcut are
 * text replacements.
 */
public class TextReplacementSettings extends SettingsPreferenceFragment {

    /** Same as LatinIME's MAX_WORD_LENGTH, the longest shortcut the keyboard matches. */
    static final int MAX_SHORTCUT_LENGTH = 48;
    static final int MAX_PHRASE_LENGTH = 1000;

    private static final String KEY_INTRO = "text_replacement_intro";
    private static final String KEY_ADD = "text_replacement_add";
    private static final String KEY_LIST = "text_replacement_list";

    private static final String[] PROJECTION = { Words._ID, Words.WORD, Words.SHORTCUT };
    private static final String SELECTION =
            Words.SHORTCUT + " IS NOT NULL AND " + Words.SHORTCUT + " != ''";
    private static final String SORT_ORDER = Words.SHORTCUT + " COLLATE NOCASE ASC";
    private static final int DEFAULT_FREQUENCY = 250;

    private PreferenceCategory mList;
    private final ContentObserver mObserver = new ContentObserver(
            new Handler(Looper.getMainLooper())) {
        @Override
        public void onChange(boolean selfChange) {
            refreshList();
        }
    };

    @Override
    public int getMetricsCategory() {
        return SettingsEnums.USER_DICTIONARY_SETTINGS;
    }

    @Override
    public void onCreate(Bundle icicle) {
        super.onCreate(icicle);
        final Context context = getPrefContext();
        final PreferenceScreen screen =
                getPreferenceManager().createPreferenceScreen(context);
        screen.setTitle(R.string.text_replacement_title);

        final TopIntroPreference intro = new TopIntroPreference(context);
        intro.setKey(KEY_INTRO);
        intro.setTitle(R.string.text_replacement_intro);
        intro.setOrder(0);
        screen.addPreference(intro);

        final Preference add = new Preference(context);
        add.setKey(KEY_ADD);
        add.setTitle(R.string.text_replacement_add);
        add.setIcon(R.drawable.ic_add_24dp);
        add.setOrder(1);
        add.setOnPreferenceClickListener(p -> {
            showEditDialog(-1, null, null);
            return true;
        });
        screen.addPreference(add);

        mList = new PreferenceCategory(context);
        mList.setKey(KEY_LIST);
        mList.setOrder(2);
        screen.addPreference(mList);

        setPreferenceScreen(screen);
    }

    @Override
    public void onStart() {
        super.onStart();
        getContentResolver().registerContentObserver(Words.CONTENT_URI, true, mObserver);
        refreshList();
    }

    @Override
    public void onStop() {
        super.onStop();
        getContentResolver().unregisterContentObserver(mObserver);
    }

    private void refreshList() {
        if (mList == null || getActivity() == null) return;
        mList.removeAll();
        final Context context = getPrefContext();
        int count = 0;
        try (Cursor c = getContentResolver().query(
                Words.CONTENT_URI, PROJECTION, SELECTION, null, SORT_ORDER)) {
            if (c != null) {
                while (c.moveToNext()) {
                    final long id = c.getLong(0);
                    final String phrase = c.getString(1);
                    final String shortcut = c.getString(2);
                    final Preference pref = new Preference(context);
                    pref.setKey("text_replacement_" + id);
                    pref.setTitle(phrase);
                    pref.setSummary(shortcut);
                    pref.setPersistent(false);
                    pref.setOnPreferenceClickListener(p -> {
                        showEditDialog(id, phrase, shortcut);
                        return true;
                    });
                    mList.addPreference(pref);
                    count++;
                }
            }
        }
        mList.setTitle(count == 0 ? null : getString(R.string.text_replacement_list_title));
        mList.setVisible(count > 0);
    }

    /** Shows the add (id < 0) or edit dialog. */
    private void showEditDialog(long id, String phrase, String shortcut) {
        final Context context = getActivity();
        if (context == null) return;
        final boolean editing = id >= 0;
        final View view = LayoutInflater.from(context)
                .inflate(R.layout.text_replacement_dialog, null);
        final EditText phraseView = view.findViewById(R.id.text_replacement_phrase);
        final EditText shortcutView = view.findViewById(R.id.text_replacement_shortcut);
        if (editing) {
            phraseView.setText(phrase);
            shortcutView.setText(shortcut);
        }

        final AlertDialog.Builder builder = new AlertDialog.Builder(context)
                .setTitle(editing ? R.string.text_replacement_edit
                        : R.string.text_replacement_add)
                .setView(view)
                .setPositiveButton(R.string.text_replacement_save, null)
                .setNegativeButton(android.R.string.cancel, null);
        if (editing) {
            builder.setNeutralButton(R.string.text_replacement_delete, (d, which) -> {
                getContentResolver().delete(Words.CONTENT_URI, Words._ID + "=?",
                        new String[] { Long.toString(id) });
            });
        }
        final AlertDialog dialog = builder.create();
        dialog.setOnShowListener(d -> {
            final Button save = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            save.setOnClickListener(v -> {
                if (trySave(id, phraseView, shortcutView)) {
                    dialog.dismiss();
                }
            });
            phraseView.requestFocus();
        });
        dialog.show();
    }

    /** Validates and stores the entry. Returns false (and shows an error) if it is not valid. */
    private boolean trySave(long id, EditText phraseView, EditText shortcutView) {
        final String phrase = phraseView.getText().toString();
        final String shortcut = shortcutView.getText().toString().trim();

        if (TextUtils.isEmpty(phrase.trim())) {
            phraseView.setError(getString(R.string.text_replacement_error_phrase_empty));
            return false;
        }
        if (TextUtils.isEmpty(shortcut)) {
            shortcutView.setError(getString(R.string.text_replacement_error_shortcut_empty));
            return false;
        }
        for (int i = 0; i < shortcut.length(); i++) {
            if (Character.isWhitespace(shortcut.charAt(i))) {
                shortcutView.setError(getString(R.string.text_replacement_error_shortcut_space));
                return false;
            }
        }
        if (shortcut.length() > MAX_SHORTCUT_LENGTH) {
            shortcutView.setError(getString(R.string.text_replacement_error_shortcut_long,
                    MAX_SHORTCUT_LENGTH));
            return false;
        }
        if (phrase.length() > MAX_PHRASE_LENGTH) {
            phraseView.setError(getString(R.string.text_replacement_error_phrase_long,
                    MAX_PHRASE_LENGTH));
            return false;
        }
        if (shortcutExists(shortcut, id)) {
            shortcutView.setError(getString(R.string.text_replacement_error_shortcut_exists));
            return false;
        }

        final ContentValues values = new ContentValues();
        values.put(Words.WORD, phrase);
        values.put(Words.SHORTCUT, shortcut);
        final ContentResolver resolver = getContentResolver();
        if (id >= 0) {
            resolver.update(Words.CONTENT_URI, values, Words._ID + "=?",
                    new String[] { Long.toString(id) });
        } else {
            values.put(Words.FREQUENCY, DEFAULT_FREQUENCY);
            values.putNull(Words.LOCALE);
            resolver.insert(Words.CONTENT_URI, values);
        }
        return true;
    }

    /** Shortcuts are matched without case, so "OMW" and "omw" are the same shortcut. */
    private boolean shortcutExists(String shortcut, long exceptId) {
        try (Cursor c = getContentResolver().query(Words.CONTENT_URI,
                new String[] { Words._ID }, "lower(" + Words.SHORTCUT + ")=? AND "
                        + Words._ID + "!=?",
                new String[] { shortcut.toLowerCase(Locale.ROOT), Long.toString(exceptId) },
                null)) {
            return c != null && c.getCount() > 0;
        }
    }
}
