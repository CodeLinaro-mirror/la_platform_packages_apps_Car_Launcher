/*
 * Copyright (C) 2026 The Android Open Source Project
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

package com.android.car.carlauncher.widgets;

import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.android.car.carlauncher.R;
import com.android.internal.annotations.VisibleForTesting;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * Repository that manages the list of active widget configurations.
 * Persists the configurations to Device-Protected SharedPreferences.
 */
public class WidgetRepository {
    private static final String TAG = "WidgetRepository";
    private static final boolean DEBUG = Log.isLoggable(TAG, Log.DEBUG);
    private static WidgetRepository sInstance;

    private static final String PREF_FILE_NAME = "widget_repository_prefs";
    private static final String KEY_WIDGETS = "persisted_widgets";
    private static final String KEY_HOME_CARD_INDEX = "home_card_index";
    private static final String WIDGET_DELIMITER = "\n";
    private static final String FIELD_DELIMITER = ";";
    private static final long DEBOUNCE_SAVE_DELAY_MS = 300;
    private static final int DEFAULT_HOME_CARD_INDEX = 0;

    private final Context mContext;
    private final SharedPreferences mPrefs;
    private final Map<String, WidgetConfiguration> mWidgetIdToConfigMap = new LinkedHashMap<>();
    private final MutableLiveData<List<WidgetConfiguration>> mWidgets =
            new MutableLiveData<>(new ArrayList<>());
    private final ScheduledExecutorService mSaveExecutor =
            Executors.newSingleThreadScheduledExecutor();
    private ScheduledFuture<?> mPendingSaveFuture;
    private ScheduledFuture<?> mPendingHomeCardSaveFuture;
    private int mHomeCardIndex;

    private WidgetRepository(@NonNull Context context) {
        mContext = context.getApplicationContext();
        Context deContext = mContext.createDeviceProtectedStorageContext();
        mPrefs = deContext.getSharedPreferences(PREF_FILE_NAME, Context.MODE_PRIVATE);
        loadWidgetsFromStorage();
        mHomeCardIndex = mPrefs.getInt(KEY_HOME_CARD_INDEX, DEFAULT_HOME_CARD_INDEX);
    }

    /**
     * Gets the singleton instance of WidgetRepository.
     */
    public static synchronized WidgetRepository getInstance(@NonNull Context context) {
        if (sInstance == null) {
            sInstance = new WidgetRepository(context);
        }
        return sInstance;
    }

    /**
     * Gets the list of active widget configurations.
     */
    @NonNull
    public synchronized List<WidgetConfiguration> getWidgets() {
        return new ArrayList<>(mWidgetIdToConfigMap.values());
    }

    /**
     * Gets the LiveData holding the list of active widget configurations.
     */
    @NonNull
    public LiveData<List<WidgetConfiguration>> getWidgetsLiveData() {
        return mWidgets;
    }

    /**
     * Gets the persisted index of the Home Card in the widget layout list.
     */
    public synchronized int getHomeCardIndex() {
        return mHomeCardIndex;
    }

    /**
     * Updates and persists the index of the Home Card.
     */
    public synchronized void setHomeCardIndex(int index) {
        if (mHomeCardIndex == index) {
            return;
        }
        mHomeCardIndex = index;
        scheduleSaveHomeCardIndex();
    }

    /**
     * Adds a newly pinned widget configuration.
     */
    public synchronized void addPinnedWidget(@NonNull ComponentName provider, int appWidgetId) {
        String id = UUID.randomUUID().toString();
        mWidgetIdToConfigMap.put(id, new WidgetConfiguration(
                id, provider, appWidgetId));
        setWidgetsValue(new ArrayList<>(mWidgetIdToConfigMap.values()));
        cancelPendingSaveAndSaveToStorage();
    }

    /**
     * Removes a widget configuration.
     */
    public synchronized void removeWidget(@NonNull String configId) {
        if (mWidgetIdToConfigMap.remove(configId) != null) {
            setWidgetsValue(new ArrayList<>(mWidgetIdToConfigMap.values()));
            cancelPendingSaveAndSaveToStorage();
        }
    }

    /**
     * Adds a new widget configuration.
     */
    public synchronized void addWidget(@NonNull ComponentName provider) {
        addWidget(provider, AppWidgetManager.INVALID_APPWIDGET_ID);
    }

    /**
     * Adds a new widget configuration with a specific appWidgetId.
     */
    public synchronized void addWidget(@NonNull ComponentName provider, int appWidgetId) {
        String id = UUID.randomUUID().toString();
        mWidgetIdToConfigMap.put(id, new WidgetConfiguration(
                id, provider, appWidgetId));
        setWidgetsValue(new ArrayList<>(mWidgetIdToConfigMap.values()));
        cancelPendingSaveAndSaveToStorage();
    }

    /**
     * Updates the appWidgetId for a given configuration.
     */
    public synchronized void updateWidgetId(@NonNull String configId, int appWidgetId) {
        WidgetConfiguration config = mWidgetIdToConfigMap.get(configId);
        if (config != null) {
            mWidgetIdToConfigMap.put(configId, new WidgetConfiguration(
                    config.id(), config.provider(), appWidgetId));
            setWidgetsValue(new ArrayList<>(mWidgetIdToConfigMap.values()));
            cancelPendingSaveAndSaveToStorage();
        }
    }

    /**
     * Reorders the persisted widget configurations based on the provided list of config IDs.
     * Updates in-memory map immediately, notifies LiveData observers, and debounces background
     * storage writes by 300ms.
     */
    public synchronized void reorderWidgets(@NonNull List<String> orderedConfigIds) {
        if (DEBUG) {
            Log.d(TAG, "reorderWidgets: input=" + orderedConfigIds);
            Log.d(TAG, "reorderWidgets: current map keys=" + mWidgetIdToConfigMap.keySet());
        }
        Map<String, WidgetConfiguration> newMap = new LinkedHashMap<>();
        for (String configId : orderedConfigIds) {
            WidgetConfiguration config = mWidgetIdToConfigMap.get(configId);
            if (config != null) {
                newMap.put(configId, config);
            } else if (DEBUG) {
                Log.w(TAG, "reorderWidgets: configId not found in map: " + configId);
            }
        }
        for (Map.Entry<String, WidgetConfiguration> entry : mWidgetIdToConfigMap.entrySet()) {
            if (!newMap.containsKey(entry.getKey())) {
                newMap.put(entry.getKey(), entry.getValue());
                if (DEBUG) {
                    Log.d(TAG, "reorderWidgets: keeping missing key: " + entry.getKey());
                }
            }
        }
        mWidgetIdToConfigMap.clear();
        mWidgetIdToConfigMap.putAll(newMap);
        if (DEBUG) {
            Log.d(TAG, "reorderWidgets: new map keys=" + mWidgetIdToConfigMap.keySet());
        }
        setWidgetsValue(new ArrayList<>(mWidgetIdToConfigMap.values()));

        cancelPendingSave();
        mPendingSaveFuture = mSaveExecutor.schedule(
                this::saveWidgetsToStorage, DEBOUNCE_SAVE_DELAY_MS, TimeUnit.MILLISECONDS);
    }


    private void loadInitialWidgets() {
        String[] initialWidgets = mContext.getResources()
                .getStringArray(R.array.config_initialAppWidgets);
        mWidgetIdToConfigMap.clear();
        for (String componentString : initialWidgets) {
            ComponentName componentName = ComponentName.unflattenFromString(componentString);
            if (componentName != null) {
                String id = UUID.randomUUID().toString();
                mWidgetIdToConfigMap.put(id, new WidgetConfiguration(
                        id, componentName, AppWidgetManager.INVALID_APPWIDGET_ID));
            }
        }
        setWidgetsValue(new ArrayList<>(mWidgetIdToConfigMap.values()));
        saveWidgetsToStorage();
    }

    private synchronized void loadWidgetsFromStorage() {
        String persisted = mPrefs.getString(KEY_WIDGETS, null);
        if (persisted == null) {
            loadInitialWidgets();
            return;
        }
        mWidgetIdToConfigMap.clear();
        Arrays.stream(persisted.split(WIDGET_DELIMITER))
                .filter(line -> !line.isEmpty())
                .map(this::deserialize)
                .filter(Objects::nonNull)
                .forEach(config -> mWidgetIdToConfigMap.put(config.id(), config));
        setWidgetsValue(new ArrayList<>(mWidgetIdToConfigMap.values()));
    }

    private synchronized void cancelPendingSaveAndSaveToStorage() {
        cancelPendingSave();
        saveWidgetsToStorage();
    }

    private synchronized void saveWidgetsToStorage() {
        String joined = mWidgetIdToConfigMap.values().stream()
                .map(this::serialize)
                .collect(Collectors.joining(WIDGET_DELIMITER));
        mPrefs.edit().putString(KEY_WIDGETS, joined).apply();
    }

    private String serialize(WidgetConfiguration config) {
        return config.id() + FIELD_DELIMITER + config.provider().flattenToString()
                + FIELD_DELIMITER + config.appWidgetId();
    }

    private WidgetConfiguration deserialize(String serialized) {
        String[] parts = serialized.split(FIELD_DELIMITER);
        if (parts.length != 3) {
            return null;
        }
        ComponentName provider = ComponentName.unflattenFromString(parts[1]);
        if (provider == null) {
            return null;
        }
        try {
            return new WidgetConfiguration(parts[0], provider, Integer.parseInt(parts[2]));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private synchronized void cancelPendingSave() {
        if (mPendingSaveFuture == null || mPendingSaveFuture.isDone()) {
            return;
        }
        mPendingSaveFuture.cancel(/* mayInterruptIfRunning= */ false);
        mPendingSaveFuture = null;
    }

    private synchronized void scheduleSaveHomeCardIndex() {
        cancelPendingHomeCardSave();
        mPendingHomeCardSaveFuture = mSaveExecutor.schedule(
                this::saveHomeCardIndexToStorage, DEBOUNCE_SAVE_DELAY_MS, TimeUnit.MILLISECONDS);
    }

    private synchronized void cancelPendingHomeCardSave() {
        if (mPendingHomeCardSaveFuture == null || mPendingHomeCardSaveFuture.isDone()) {
            return;
        }
        mPendingHomeCardSaveFuture.cancel(/* mayInterruptIfRunning= */ false);
        mPendingHomeCardSaveFuture = null;
    }

    private synchronized void saveHomeCardIndexToStorage() {
        mPrefs.edit().putInt(KEY_HOME_CARD_INDEX, mHomeCardIndex).apply();
    }

    /**
     * Resets the singleton instance. Used for testing.
     */
    @VisibleForTesting
    public static synchronized void resetInstance() {
        if (sInstance != null) {
            sInstance.cancelPendingSave();
            sInstance.cancelPendingHomeCardSave();
            sInstance.mSaveExecutor.shutdownNow();
            sInstance = null;
        }
    }

    private void setWidgetsValue(@NonNull List<WidgetConfiguration> value) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            mWidgets.setValue(value);
        } else {
            mWidgets.postValue(value);
        }
    }
}
