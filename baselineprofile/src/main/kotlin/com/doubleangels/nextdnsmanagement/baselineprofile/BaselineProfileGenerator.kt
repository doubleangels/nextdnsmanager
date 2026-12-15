package com.doubleangels.nextdnsmanagement.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Records the cold start path. Journeys through Overview and Logs are added in
 * M21, once those screens are rebuilt.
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
