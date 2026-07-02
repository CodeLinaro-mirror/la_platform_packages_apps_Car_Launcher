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

import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.android.car.carlauncher.R;

/**
 * View holder for a widget preview item.
 */
public class WidgetPreviewViewHolder extends RecyclerView.ViewHolder {
    private static final String TAG = "Widgets.WPViewHolder";
    private final View mCardView;
    private final ImageView mPreviewImage;
    private final FrameLayout mPreviewContainer;
    private final TextView mWidgetLabel;
    private final View mClickOverlay;

    public WidgetPreviewViewHolder(@NonNull View view) {
        super(view);
        mCardView = view.findViewById(R.id.preview_item_root);
        mPreviewImage = view.findViewById(R.id.widget_preview_image);
        mPreviewContainer = view.findViewById(R.id.widget_preview_container);
        mWidgetLabel = view.findViewById(R.id.widget_label);
        mClickOverlay = view.findViewById(R.id.widget_preview_click_overlay);
    }

    /**
     * Binds the provided widget preview item to this view holder.
     *
     * @param widgetPreviewItem The item to bind.
     * @param listener The listener to trigger when the item is clicked.
     */
    public void bind(WidgetPreviewItem widgetPreviewItem,
            WidgetPreviewAdapter.OnWidgetPreviewClickListener listener) {
        mWidgetLabel.setVisibility(View.GONE);
        mPreviewImage.setVisibility(View.GONE);
        mPreviewContainer.setVisibility(View.GONE);
        mPreviewContainer.removeAllViews();

        if (widgetPreviewItem.getLabel() != null) {
            mWidgetLabel.setText(widgetPreviewItem.getLabel());
            mWidgetLabel.setVisibility(View.VISIBLE);
        }

        View.OnClickListener clickListener = v -> {
            if (listener != null) {
                listener.onWidgetPreviewClick(widgetPreviewItem);
            }
        };

        mCardView.setOnClickListener(clickListener);
        if (mClickOverlay != null) {
            mClickOverlay.setOnClickListener(clickListener);
        }

        Context remoteContext = null;
        try {
            remoteContext = itemView.getContext().createPackageContext(
                    widgetPreviewItem.getPackageName(), 0);
        } catch (PackageManager.NameNotFoundException e) {
            Log.e(TAG, "Package not found for context: " + widgetPreviewItem.getPackageName());
        }

        if (remoteContext == null) {
            // Fallback to default preview
            setupDefaultPreview();
            return;
        }

        if (setupPreviewLayout(remoteContext, widgetPreviewItem)) {
            // successfully setup preview layout
            return;
        }

        if (setupPreviewImage(remoteContext, widgetPreviewItem)) {
            // successfully setup preview image
            return;
        }

        // Fallback to default preview
        setupDefaultPreview();
    }

    private boolean setupPreviewLayout(Context remoteContext, WidgetPreviewItem widgetPreviewItem) {
        if (widgetPreviewItem.getPreviewLayoutId() == 0) {
            return false;
        }
        View previewLayoutView = null;

        try {
            // TODO: b/514463818 - load preview layout on background thread
            previewLayoutView = LayoutInflater.from(remoteContext).inflate(
                    widgetPreviewItem.getPreviewLayoutId(), mPreviewContainer, false);

        } catch (Exception e) {
            Log.w(TAG, "Error inflating layout " + widgetPreviewItem.getPreviewLayoutId() + " for "
                    + widgetPreviewItem.getLabel(), e);
        }
        if (previewLayoutView == null) {
            return false;

        }
        mPreviewContainer.addView(previewLayoutView);
        mPreviewContainer.setVisibility(View.VISIBLE);
        return true;
    }

    private boolean setupPreviewImage(Context remoteContext, WidgetPreviewItem widgetPreviewItem) {
        if (widgetPreviewItem.getPreviewImageId() == 0) {
            return false;
        }
        Drawable previewImageDrawable = null;
        try {
            // TODO: b/514463818 - load preview image on background thread
            previewImageDrawable = remoteContext.getResources().getDrawableForDensity(
                    widgetPreviewItem.getPreviewImageId(), /* density= */ 0, /* theme= */ null);
        } catch (Exception e) {
            Log.e(TAG, "Error loading previewImage for " + widgetPreviewItem.getLabel(), e);
        }
        if (previewImageDrawable == null) {
            return false;
        }
        mPreviewImage.setImageDrawable(previewImageDrawable);
        mPreviewImage.setVisibility(View.VISIBLE);
        return true;
    }


    private void setupDefaultPreview() {
        mPreviewImage.setImageResource(android.R.drawable.ic_menu_gallery);
        mPreviewImage.setVisibility(View.VISIBLE);
    }
}
