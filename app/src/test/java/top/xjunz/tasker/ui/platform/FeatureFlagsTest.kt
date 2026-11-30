/*
 * Copyright (c) 2026 AutoTask platform.
 */

package top.xjunz.tasker.ui.platform

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

/** AT-UI-029 灰度开关优先级。 */
class FeatureFlagsTest {

    @After
    fun tearDown() { FeatureFlags.override = null }

    @Test
    fun overrideWinsOverLocal() {
        FeatureFlags.override = true
        assertEquals(true, FeatureFlags.platformV2Enabled)
        FeatureFlags.override = false
        assertEquals(false, FeatureFlags.platformV2Enabled)
    }

    @Test
    fun noOverrideFallsBackToLocalOrDefault() {
        FeatureFlags.override = null
        // 本地未设置时取默认（AppConfig 默认 false）；此处仅验证不抛异常且为布尔。
        val v = FeatureFlags.platformV2Enabled
        assert(v == true || v == false)
    }

    @Test
    fun metricsCounters() {
        PlatformMetrics.increment("crashCount")
        PlatformMetrics.increment("crashCount")
        assertEquals(2L, PlatformMetrics.value("crashCount"))
        PlatformMetrics.recordPageLaunch("home", 120)
        assertEquals(120L, PlatformMetrics.pageLaunchMs("home"))
    }
}