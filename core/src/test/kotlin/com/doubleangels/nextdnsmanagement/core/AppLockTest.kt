package com.doubleangels.nextdnsmanagement.core

import com.doubleangels.nextdnsmanagement.core.session.AppLock
import com.doubleangels.nextdnsmanagement.core.session.LockTimeout
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockTest {

    private var now = 0L
    private val lock = AppLock { now }

    @Test
    fun offByDefaultAndNeverLocksWhileOff() {
        assertFalse(lock.enabled)
        lock.onBackground()
        lock.lockNow()
        lock.onForeground()
        assertFalse(lock.isLocked)
        lock.unlock()
        assertFalse(lock.isLocked)
    }

    @Test
    fun restoreLocksAColdStart() {
        lock.restore(true)
        assertTrue(lock.isLocked)
        lock.unlock()
        assertFalse(lock.isLocked)
        lock.restore(false)
        assertFalse(lock.isLocked)
    }

    @Test
    fun theFirstBackgroundTimeCounts() {
        lock.enable()
        lock.timeout = LockTimeout.After30Seconds
        lock.onBackground()
        now = 20_000
        lock.onBackground() // a second stop event must not restart the timer
        now = 30_000
        lock.onForeground()
        assertTrue(lock.isLocked)
    }

    @Test
    fun foregroundWithoutBackgroundChangesNothing() {
        lock.enable()
        lock.timeout = LockTimeout.After5Minutes
        now = 10_000_000
        lock.onForeground()
        assertFalse(lock.isLocked)
    }

    @Test
    fun disableClearsAPendingTimer() {
        lock.enable()
        lock.timeout = LockTimeout.After1Minute
        lock.onBackground()
        lock.disable()
        lock.enable()
        now = 120_000
        lock.onForeground()
        assertFalse(lock.isLocked)
    }

    @Test
    fun backgroundWhileLockedKeepsItLocked() {
        lock.restore(true)
        lock.timeout = LockTimeout.After1Minute
        lock.onBackground()
        lock.onForeground()
        assertTrue(lock.isLocked)
    }
}
