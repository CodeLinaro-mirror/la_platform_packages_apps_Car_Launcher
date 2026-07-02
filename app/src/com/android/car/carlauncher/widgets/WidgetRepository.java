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

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.android.car.carlauncher.R;
import com.android.internal.annotations.VisibleForTesting;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Repository that manages the list of active widget configurations.
 * Currently implements an in-memory store initialized with defaults from resources.
 */
public class WidgetRepository {
    private static WidgetRepository sInstance;

    private final Context mContext;
    private final Map<String, WidgetConfiguration> mWidgetIdToConfigMap = new LinkedHashMap<>();
    private final MutableLiveData<List<WidgetConfiguration>> mWidgets =
            new MutableLiveData<>(new ArrayList<>());

    private WidgetRepository(@NonNull Context context) {
        mContext = context.getApplicationContext();
        loadInitialWidgets();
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
     * Gets the LiveData holding the list of active widget configurations.
     */
    public LiveData<List<WidgetConfiguration>> getWidgets() {
        return mWidgets;
    }

    /**
     * Removes a widget configuration.
     */
    public synchronized void removeWidget(@NonNull String configId) {
        if (mWidgetIdToConfigMap.remove(configId) != null) {
            mWidgets.postValue(new ArrayList<>(mWidgetIdToConfigMap.values()));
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
        mWidgets.postValue(new ArrayList<>(mWidgetIdToConfigMap.values()));
    }

    /**
     * Updates the appWidgetId for a given configuration.
     */
    public synchronized void updateWidgetId(@NonNull String configId, int appWidgetId) {
        WidgetConfiguration config = mWidgetIdToConfigMap.get(configId);
        if (config != null) {
            mWidgetIdToConfigMap.put(configId, new WidgetConfiguration(
                    config.id(), config.provider(), appWidgetId));
            mWidgets.postValue(new ArrayList<>(mWidgetIdToConfigMap.values()));
        }
    }


    private void loadInitialWidgets() {
        // TODO: b/524347390 - remove loading initial widgets once user storage is initialised
        String[] initialWidgets = mContext.getResources()
                .getStringArray(R.array.config_initialAppWidgets);
        synchronized (this) {
            mWidgetIdToConfigMap.clear();
            for (String componentString : initialWidgets) {
                ComponentName componentName = ComponentName.unflattenFromString(componentString);
                if (componentName != null) {
                    String id = UUID.randomUUID().toString();
                    mWidgetIdToConfigMap.put(id, new WidgetConfiguration(
                            id, componentName, AppWidgetManager.INVALID_APPWIDGET_ID));
                }
            }
            mWidgets.postValue(new ArrayList<>(mWidgetIdToConfigMap.values()));
        }
    }

    /**
     * Resets the singleton instance. Used for testing.
     */
    @VisibleForTesting
    public static synchronized void resetInstance() {
        sInstance = null;
    }
}
