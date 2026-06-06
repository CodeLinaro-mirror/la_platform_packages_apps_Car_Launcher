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

package com.android.car.carlauncher.widgets.picker;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Represents a widget preview item to be displayed in the widget picker.
 */
public class WidgetPreviewItem {
    private final String mLabel;
    private final int mPreviewLayoutId;
    private final int mPreviewImageId;
    private final String mPackageName;

    /**
     * @param label           The label for the widget preview.
     * @param previewLayoutId The layout id for the preview.
     * @param previewImage    The image id for the preview.
     * @param packageName     The package name of the widget.
     */
    public WidgetPreviewItem(@Nullable String label, int previewLayoutId, int previewImage,
            @NonNull String packageName) {
        mLabel = label;
        mPreviewLayoutId = previewLayoutId;
        mPreviewImageId = previewImage;
        mPackageName = packageName;
    }

    /**
     * Returns the label for the widget preview.
     */
    @Nullable
    public String getLabel() {
        return mLabel;
    }

    /**
     * Returns the layout id for the widget preview.
     */
    public int getPreviewLayoutId() {
        return mPreviewLayoutId;
    }

    /**
     * Returns the image id for the widget preview.
     */
    public int getPreviewImageId() {
        return mPreviewImageId;
    }

    /**
     * Returns the package name of the widget.
     */
    @NonNull
    public String getPackageName() {
        return mPackageName;
    }
}
