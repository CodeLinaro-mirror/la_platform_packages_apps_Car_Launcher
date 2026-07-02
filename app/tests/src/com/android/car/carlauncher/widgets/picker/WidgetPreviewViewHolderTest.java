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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.junit.Assert.assertNotNull;

import android.car.test.mocks.AbstractExtendedMockitoTestCase;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.android.car.carlauncher.R;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;

@RunWith(AndroidJUnit4.class)
public class WidgetPreviewViewHolderTest extends AbstractExtendedMockitoTestCase {
    @Mock
    private View mMockItemView;
    @Mock
    private View mMockCardView;
    @Mock
    private ImageView mMockPreviewImage;
    @Mock
    private FrameLayout mMockPreviewContainer;
    @Mock
    private TextView mMockWidgetLabel;
    @Mock
    private Context mMockContext;
    @Mock
    private Context mMockRemoteContext;
    @Mock
    private Resources mMockResources;
    @Mock
    private Drawable mMockDrawable;
    @Mock
    private LayoutInflater mMockLayoutInflater;
    @Mock
    private View mMockInflatedLayout;
    @Mock
    private View mMockClickOverlay;
    @Mock
    private WidgetPreviewAdapter.OnWidgetPreviewClickListener mMockListener;

    private WidgetPreviewViewHolder mViewHolder;

    @Before
    public void setUp() throws Exception {
        when(mMockItemView.findViewById(R.id.preview_item_root)).thenReturn(mMockCardView);
        when(mMockItemView.findViewById(R.id.widget_preview_image)).thenReturn(mMockPreviewImage);
        when(mMockItemView.findViewById(R.id.widget_preview_container))
                .thenReturn(mMockPreviewContainer);
        when(mMockItemView.findViewById(R.id.widget_label)).thenReturn(mMockWidgetLabel);
        when(mMockItemView.findViewById(R.id.widget_preview_click_overlay))
                .thenReturn(mMockClickOverlay);
        when(mMockItemView.getContext()).thenReturn(mMockContext);

        when(mMockContext.getSystemService(Context.LAYOUT_INFLATER_SERVICE))
                .thenReturn(mMockLayoutInflater);
        when(mMockRemoteContext.getSystemService(Context.LAYOUT_INFLATER_SERVICE))
                .thenReturn(mMockLayoutInflater);

        mViewHolder = new WidgetPreviewViewHolder(mMockItemView);
    }

    @Test
    public void testBind_fallbackToDefault_whenContextFails() throws Exception {
        when(mMockContext.createPackageContext(any(), anyInt()))
                .thenThrow(new PackageManager.NameNotFoundException());

        ComponentName componentName = new ComponentName("com.test", "cls");
        WidgetPreviewItem item = new WidgetPreviewItem("Test", 0, 0, componentName);
        mViewHolder.bind(item, mMockListener);

        verify(mMockPreviewImage).setImageResource(android.R.drawable.ic_menu_gallery);
        verify(mMockPreviewImage).setVisibility(View.VISIBLE);
    }

    @Test
    public void testBind_validLayoutId() throws Exception {
        when(mMockContext.createPackageContext(any(), anyInt()))
                .thenReturn(mMockRemoteContext);
        when(mMockLayoutInflater.inflate(anyInt(), any(ViewGroup.class), anyBoolean()))
                .thenReturn(mMockInflatedLayout);

        ComponentName componentName = new ComponentName("com.test", "cls");
        WidgetPreviewItem item = new WidgetPreviewItem("Test", 123, 0, componentName);
        mViewHolder.bind(item, mMockListener);

        verify(mMockPreviewContainer).removeAllViews();
        verify(mMockPreviewContainer).addView(mMockInflatedLayout);
        verify(mMockPreviewContainer).setVisibility(View.VISIBLE);
    }

    @Test
    public void testBind_validImageId() throws Exception {
        when(mMockContext.createPackageContext(any(), anyInt()))
                .thenReturn(mMockRemoteContext);
        when(mMockRemoteContext.getResources()).thenReturn(mMockResources);
        when(mMockResources.getDrawableForDensity(anyInt(), anyInt(), any()))
                .thenReturn(mMockDrawable);

        ComponentName componentName = new ComponentName("com.test", "cls");
        WidgetPreviewItem item = new WidgetPreviewItem("Test", 0, 456, componentName);
        mViewHolder.bind(item, mMockListener);

        verify(mMockPreviewImage).setImageDrawable(mMockDrawable);
        verify(mMockPreviewImage).setVisibility(View.VISIBLE);
    }

    @Test
    public void testBind_labelVisibility() throws Exception {
        when(mMockContext.createPackageContext(any(), anyInt()))
                .thenReturn(mMockRemoteContext);

        ComponentName componentName = new ComponentName("com.test", "cls");
        WidgetPreviewItem itemWithLabel = new WidgetPreviewItem("Label", 0, 0, componentName);
        mViewHolder.bind(itemWithLabel, mMockListener);
        verify(mMockWidgetLabel).setVisibility(View.VISIBLE);
        verify(mMockWidgetLabel).setText("Label");

        WidgetPreviewItem itemWithoutLabel = new WidgetPreviewItem(null, 0, 0, componentName);
        mViewHolder.bind(itemWithoutLabel, mMockListener);
        verify(mMockWidgetLabel, atLeastOnce()).setVisibility(View.GONE);
    }

    @Test
    public void testBind_setsOnClickListener_onCardAndOverlay() throws Exception {
        when(mMockContext.createPackageContext(any(), anyInt()))
                .thenReturn(mMockRemoteContext);

        ComponentName componentName = new ComponentName("com.test", "cls");
        WidgetPreviewItem item = new WidgetPreviewItem("Test", 0, 0, componentName);
        mViewHolder.bind(item, mMockListener);

        // Capture click listener on CardView
        ArgumentCaptor<View.OnClickListener> cardClickCaptor =
                ArgumentCaptor.forClass(View.OnClickListener.class);
        verify(mMockCardView).setOnClickListener(cardClickCaptor.capture());
        assertNotNull(cardClickCaptor.getValue());

        // Capture click listener on ClickOverlay
        ArgumentCaptor<View.OnClickListener> overlayClickCaptor =
                ArgumentCaptor.forClass(View.OnClickListener.class);
        verify(mMockClickOverlay).setOnClickListener(overlayClickCaptor.capture());
        assertNotNull(overlayClickCaptor.getValue());

        // Trigger click on CardView and verify listener is called
        cardClickCaptor.getValue().onClick(mMockCardView);
        verify(mMockListener).onWidgetPreviewClick(item);

        // Trigger click on ClickOverlay and verify listener is called
        overlayClickCaptor.getValue().onClick(mMockClickOverlay);
        verify(mMockListener, times(2)).onWidgetPreviewClick(item);
    }
}
