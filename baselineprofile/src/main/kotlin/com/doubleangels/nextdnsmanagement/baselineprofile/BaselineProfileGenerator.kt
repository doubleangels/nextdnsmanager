package com.doubleangels.nextdnsmanagement.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Records the cold start path. A fresh install opens on onboarding, and the
 * benchmark device holds no API key, so screens behind sign-in are not recorded.
 */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(packageName = "com.doubleangels.nextdnsmanagement") {
        pressHome()
        startActivityAndWait()
    }
}
