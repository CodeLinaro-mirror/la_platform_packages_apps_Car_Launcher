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

package com.android.car.carlauncher.datasources

import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.content.pm.ServiceInfo
import android.provider.ContactsContract
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.ArgumentMatchers.eq
import org.mockito.kotlin.argThat
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AppCategoryDataSourceImplTest {

    private val scope = TestScope()
    private val bgDispatcher = StandardTestDispatcher(scope.testScheduler)

    private fun createResolveInfo(pkg: String, isService: Boolean): ResolveInfo {
        return ResolveInfo().apply {
            if (isService) {
                serviceInfo = ServiceInfo().apply {
                    packageName = pkg
                }
            } else {
                activityInfo = ActivityInfo().apply {
                    packageName = pkg
                }
            }
        }
    }

    private fun createApplicationInfo(pkg: String, categoryVal: Int): ApplicationInfo {
        return ApplicationInfo().apply {
            packageName = pkg
            category = categoryVal
        }
    }

    @Test
    fun testAvailableCategories_returnsCorrectCategories() = scope.runTest {
        val pm: PackageManager = mock()
        val dataSource = AppCategoryDataSourceImpl(pm, bgDispatcher)
        val categories = dataSource.getAvailableCategories()

        assertEquals(5, categories.size)
        assertEquals(Category.All, categories[0])
        assertEquals(Category.Media, categories[1])
        assertEquals(Category.Navigation, categories[2])
        assertEquals(Category.Communication, categories[3])
        assertEquals(Category.Games, categories[4])
    }

    @Test
    fun testGetAppCategoryMapping_mediaApps_mapsToMedia() = scope.runTest {
        val pm: PackageManager = mock {
            on { getInstalledApplications(anyInt()) } doReturn listOf(
                createApplicationInfo("com.example.music", ApplicationInfo.CATEGORY_UNDEFINED)
            )
        }
        val dataSource = AppCategoryDataSourceImpl(pm, bgDispatcher)
        val mapping = dataSource.getAppCategoryMapping(listOf("com.example.music"))

        assertEquals(Category.Media, mapping["com.example.music"])
    }

    @Test
    fun testGetAppCategoryMapping_navServiceAndActivity_mapsToNavigation() = scope.runTest {
        val pm: PackageManager = mock {
            on { getInstalledApplications(anyInt()) } doReturn listOf(
                createApplicationInfo(
                    "com.example.nav.service",
                    ApplicationInfo.CATEGORY_UNDEFINED
                ),
                createApplicationInfo(
                    "com.example.nav.activity",
                    ApplicationInfo.CATEGORY_UNDEFINED
                )
            )
            // Match the queryIntentServices for NAV service
            on {
                queryIntentServices(
                    argThat {
                        action == "androidx.car.app.CarAppService" &&
                            hasCategory("androidx.car.app.category.NAVIGATION")
                    },
                    eq(0)
                )
            } doReturn listOf(createResolveInfo("com.example.nav.service", true))
            // Match the queryIntentActivities for NAV activity
            on {
                queryIntentActivities(
                    argThat {
                        action == Intent.ACTION_MAIN &&
                            hasCategory("androidx.car.app.category.NAVIGATION")
                    },
                    eq(0)
                )
            } doReturn listOf(createResolveInfo("com.example.nav.activity", false))
        }
        val dataSource = AppCategoryDataSourceImpl(pm, bgDispatcher)
        val mapping = dataSource.getAppCategoryMapping(emptyList())

        assertEquals(Category.Navigation, mapping["com.example.nav.service"])
        assertEquals(Category.Navigation, mapping["com.example.nav.activity"])
    }

    @Test
    fun testGetAppCategoryMapping_dialerAndContacts_mapsToCommunication() = scope.runTest {
        val pm: PackageManager = mock {
            on { getInstalledApplications(anyInt()) } doReturn listOf(
                createApplicationInfo("com.example.dialer", ApplicationInfo.CATEGORY_UNDEFINED),
                createApplicationInfo("com.example.contacts", ApplicationInfo.CATEGORY_UNDEFINED)
            )
            on {
                queryIntentActivities(
                    argThat {
                        action == Intent.ACTION_DIAL ||
                        type == ContactsContract.Contacts.CONTENT_TYPE
                    },
                    eq(0)
                )
            } doReturn listOf(
                createResolveInfo("com.example.dialer", false),
                createResolveInfo("com.example.contacts", false)
            )
        }
        val dataSource = AppCategoryDataSourceImpl(pm, bgDispatcher)
        val mapping = dataSource.getAppCategoryMapping(emptyList())

        assertEquals(Category.Communication, mapping["com.example.dialer"])
        assertEquals(Category.Communication, mapping["com.example.contacts"])
    }

    @Test
    fun testGetAppCategoryMapping_applicationInfoCategory_mapsToCorrectCategories() =
        scope.runTest {
        val pm: PackageManager = mock {
            on { getInstalledApplications(anyInt()) } doReturn listOf(
                createApplicationInfo("com.maps", ApplicationInfo.CATEGORY_MAPS),
                createApplicationInfo("com.audio", ApplicationInfo.CATEGORY_AUDIO),
                createApplicationInfo("com.game", ApplicationInfo.CATEGORY_GAME),
                createApplicationInfo("com.social", ApplicationInfo.CATEGORY_SOCIAL)
            )
        }
        val dataSource = AppCategoryDataSourceImpl(pm, bgDispatcher)
        val mapping = dataSource.getAppCategoryMapping(emptyList())

        assertEquals(Category.Navigation, mapping["com.maps"])
        assertEquals(Category.Media, mapping["com.audio"])
        assertEquals(Category.Games, mapping["com.game"])
        assertEquals(Category.Communication, mapping["com.social"])
    }
}
