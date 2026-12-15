package com.doubleangels.nextdnsmanagement.core.session

/** How long the app may stay in the background before app lock asks again. */
public enum class LockTimeout(public val millis: Long) {
    Immediately(0),
    After30Seconds(30_000),
    After1Minute(60_000),
    After5Minutes(300_000),
    After15Minutes(900_000),
}

/**
 * A clock that only moves forward while the device is on, such as
 * `SystemClock.elapsedRealtime`. Changing the wall clock or the time zone does
 * not move it, so neither can be used to skip app lock.
 */
public fun interface MonotonicClock {
    public fun elapsedMillis(): Long
}

/**
 * The app lock timer. It decides whether the app is locked and nothing else:
 * authentication itself is the platform's job.
 *
 * Not thread-safe. [Session] calls it under its own lock.
 */
public class AppLock(private val clock: MonotonicClock) {

    public var timeout: LockTimeout = LockTimeout.Immediately

    public var enabled: Boolean = false
        private set

    public var isLocked: Boolean = false
        private set

    private var backgroundedAt: Long? = null

    /** Sets the stored flag at process start. A cold start with app lock on is always locked. */
    public fun restore(enabled: Boolean) {
        this.enabled = enabled
        isLocked = enabled
        backgroundedAt = null
    }

    /** Turns app lock on. The caller has just authenticated, so the app stays unlocked. */
    public fun enable() {
        enabled = true
        isLocked = false
        backgroundedAt = null
    }

    public fun disable() {
        enabled = false
        isLocked = false
        backgroundedAt = null
    }

    /**
     * The app left the foreground. With [LockTimeout.Immediately] it locks now,
     * so the next frame after returning is already the lock screen.
     */
    public fun onBackground() {
        if (!enabled || isLocked) return
        if (timeout == LockTimeout.Immediately) {
            isLocked = true
        } else if (backgroundedAt == null) {
            backgroundedAt = clock.elapsedMillis()
        }
    }

    /**
     * The app returned to the foreground. Call this before the first frame is
     * drawn. A clock that went backwards means a reboot or a bug, and locks.
     */
    public fun onForeground() {
        val since = backgroundedAt ?: return
        backgroundedAt = null
        val away = clock.elapsedMillis() - since
        if (away < 0 || away >= timeout.millis) isLocked = true
    }

    /** The user authenticated. */
    public fun unlock() {
        if (!enabled) return
        isLocked = false
        backgroundedAt = null
    }

    public fun lockNow() {
        if (enabled) isLocked = true
    }
}
