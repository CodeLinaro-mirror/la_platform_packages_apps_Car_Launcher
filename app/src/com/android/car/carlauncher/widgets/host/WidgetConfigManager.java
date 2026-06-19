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

package com.android.car.carlauncher.widgets.host;

import android.appwidget.AppWidgetManager;
import android.content.Intent;

import androidx.annotation.MainThread;
import androidx.annotation.NonNull;

/**
 * Manager to handle widget configuration flows.
 */
@MainThread
public class WidgetConfigManager extends BaseWidgetManager {
    private static final String REQUEST_KEY = "com.android.car.carlauncher.WIDGET_CONFIGURE";

    public WidgetConfigManager(@NonNull Callback callback) {
        super(REQUEST_KEY, callback);
    }

    @NonNull
    @Override
    protected Intent createIntent(@NonNull PendingWidgetRequest request) {
        Intent intent = new Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE);
        intent.setComponent(request.mInfo.configure);
        intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, request.mWidgetId);
        return intent;
    }
}
