package com.doubleangels.nextdnsmanagement.core.diagnostics

import java.io.PrintWriter
import java.io.StringWriter

/**
 * The app's uncaught exception handler. It keeps a scrubbed copy of the stack
 * trace for the diagnostics export, then always hands the exception on to [next],
 * so the process ends as Android expects. The old handler swallowed exceptions
 * whose names matched words like "cancel", which froze the app instead (C1).
 */
public class CrashRecorder(
    private val next: Thread.UncaughtExceptionHandler?,
    private val scrubber: () -> Scrubber,
    private val write: (String) -> Unit,
) : Thread.UncaughtExceptionHandler {

    override fun uncaughtException(thread: Thread, error: Throwable) {
        try {
            write(record(thread, error))
        } catch (_: Throwable) {
            // Recording is best effort. Delegating is not.
        } finally {
            next?.uncaughtException(thread, error)
        }
    }

    private fun record(thread: Thread, error: Throwable): String {
        val trace = StringWriter().also { error.printStackTrace(PrintWriter(it)) }.toString()
        val text = "Thread: ${if (thread.name == "main") "main" else "background"}\n$trace"
        return scrubber().scrub(text).take(MAX_CHARS)
    }

    public companion object {
        public const val MAX_CHARS: Int = 8 * 1024
    }
}
