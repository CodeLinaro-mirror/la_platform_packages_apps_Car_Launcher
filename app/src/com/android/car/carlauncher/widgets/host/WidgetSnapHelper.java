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

import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearSnapHelper;
import androidx.recyclerview.widget.OrientationHelper;
import androidx.recyclerview.widget.RecyclerView;

/**
 * {@link LinearSnapHelper} extension that snaps RecyclerView widgets to the top/start edge,
 * and only snaps to the last item (Add Button) if scrolled all the way to the end.
 */
public class WidgetSnapHelper extends LinearSnapHelper {
    @Nullable
    private OrientationHelper mVerticalHelper;
    @Nullable
    private OrientationHelper mHorizontalHelper;

    @Override
    public int[] calculateDistanceToFinalSnap(@NonNull RecyclerView.LayoutManager layoutManager,
            @NonNull View targetView) {
        int[] out = new int[2];
        if (layoutManager.canScrollHorizontally()) {
            out[0] = distanceToSnap(layoutManager, targetView, getHorizontalHelper(layoutManager));
        } else {
            out[0] = 0;
        }

        if (layoutManager.canScrollVertically()) {
            out[1] = distanceToSnap(layoutManager, targetView, getVerticalHelper(layoutManager));
        } else {
            out[1] = 0;
        }
        return out;
    }

    private int distanceToSnap(@NonNull RecyclerView.LayoutManager layoutManager,
            @NonNull View targetView, @NonNull OrientationHelper helper) {
        int targetPosition = layoutManager.getPosition(targetView);
        int itemCount = layoutManager.getItemCount();
        boolean isRtl = layoutManager.canScrollHorizontally()
                && layoutManager.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;

        // If target view is the last item in the list and scrolled all the way to the bottom/end,
        // snap the end (bottom/right) of the last item to the end padding.
        if (targetPosition == itemCount - 1) {
            int endDistance = isRtl
                    ? helper.getStartAfterPadding() - helper.getDecoratedStart(targetView)
                    : helper.getDecoratedEnd(targetView) - helper.getEndAfterPadding();
            if (endDistance <= 0) {
                return endDistance;
            }
        }

        return isRtl
                ? helper.getEndAfterPadding() - helper.getDecoratedEnd(targetView)
                : helper.getDecoratedStart(targetView) - helper.getStartAfterPadding();
    }

    @Override
    public View findSnapView(RecyclerView.LayoutManager layoutManager) {
        if (layoutManager.canScrollVertically()) {
            return findSnapViewForOrientation(layoutManager, getVerticalHelper(layoutManager));
        } else if (layoutManager.canScrollHorizontally()) {
            return findSnapViewForOrientation(layoutManager, getHorizontalHelper(layoutManager));
        }
        return super.findSnapView(layoutManager);
    }

    @Nullable
    private View findSnapViewForOrientation(RecyclerView.LayoutManager layoutManager,
            OrientationHelper helper) {
        int childCount = layoutManager.getChildCount();
        if (childCount == 0) {
            return null;
        }

        boolean isRtl = layoutManager.canScrollHorizontally()
                && layoutManager.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;

        int itemCount = layoutManager.getItemCount();
        View lastChild = layoutManager.getChildAt(childCount - 1);
        if (lastChild != null && layoutManager.getPosition(lastChild) == itemCount - 1) {
            if (isRtl) {
                int lastChildStart = helper.getDecoratedStart(lastChild);
                int startPadding = helper.getStartAfterPadding();
                // In RTL, the last item is on the left;
                // check if scrolled all the way to the end.
                if (lastChildStart >= startPadding) {
                    return lastChild;
                }
            } else {
                int lastChildEnd = helper.getDecoratedEnd(lastChild);
                int endPadding = helper.getEndAfterPadding();
                // Only snap to the last item if the user has
                // scrolled all the way to the bottom/end.
                if (lastChildEnd <= endPadding) {
                    return lastChild;
                }
            }
        }

        View closestChild = null;
        int minDistance = Integer.MAX_VALUE;
        int start = isRtl ? helper.getEndAfterPadding() : helper.getStartAfterPadding();

        for (int i = 0; i < childCount; i++) {
            final View child = layoutManager.getChildAt(i);
            if (child == null) {
                continue;
            }
            int childStart = isRtl
                    ? helper.getDecoratedEnd(child)
                    : helper.getDecoratedStart(child);
            int absDistance = Math.abs(childStart - start);

            if (absDistance < minDistance) {
                minDistance = absDistance;
                closestChild = child;
            }
        }
        return closestChild;
    }

    @NonNull
    private OrientationHelper getVerticalHelper(@NonNull RecyclerView.LayoutManager layoutManager) {
        if (mVerticalHelper == null || mVerticalHelper.getLayoutManager() != layoutManager) {
            mVerticalHelper = OrientationHelper.createVerticalHelper(layoutManager);
        }
        return mVerticalHelper;
    }

    @NonNull
    private OrientationHelper getHorizontalHelper(
            @NonNull RecyclerView.LayoutManager layoutManager) {
        if (mHorizontalHelper == null || mHorizontalHelper.getLayoutManager() != layoutManager) {
            mHorizontalHelper = OrientationHelper.createHorizontalHelper(layoutManager);
        }
        return mHorizontalHelper;
    }
}
