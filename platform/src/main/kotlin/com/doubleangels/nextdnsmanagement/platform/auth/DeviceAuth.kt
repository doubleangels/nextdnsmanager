package com.doubleangels.nextdnsmanagement.platform.auth

import android.app.Activity
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG
import android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal

public sealed interface AuthResult {
    public data object Success : AuthResult

    /** The user dismissed the prompt or it was cancelled. Nothing to report. */
    public data object Cancelled : AuthResult

    /** Too many attempts, or no credential set up. [message] comes from the system and is localised. */
    public data class Error(val message: String) : AuthResult
}

/**
 * The platform `BiometricPrompt` with a strong biometric or the device PIN, pattern
 * or password. No AndroidX biometric library is needed on API 33.
 */
public class DeviceAuth(context: Context) {
    private val manager = context.getSystemService(BiometricManager::class.java)

    /** False when the device has no screen lock, in which case a prompt could never succeed. */
    public fun canAuthenticate(): Boolean =
        manager.canAuthenticate(AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS

    /** Shows the prompt. [onResult] runs on the main thread. Returns a handle that cancels the prompt. */
    public fun authenticate(
        activity: Activity,
        title: String,
        subtitle: String?,
        onResult: (AuthResult) -> Unit,
    ): CancellationSignal {
        val signal = CancellationSignal()
        val prompt = BiometricPrompt.Builder(activity)
            .setTitle(title)
            .apply { if (subtitle != null) setSubtitle(subtitle) }
            .setAllowedAuthenticators(AUTHENTICATORS)
            .setConfirmationRequired(false)
            .build()
        prompt.authenticate(
            signal,
            activity.mainExecutor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onResult(AuthResult.Success)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    val cancelled = errorCode == BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED ||
                        errorCode == BiometricPrompt.BIOMETRIC_ERROR_CANCELED
                    onResult(if (cancelled) AuthResult.Cancelled else AuthResult.Error(errString.toString()))
                }
            },
        )
        return signal
    }

    private companion object {
        const val AUTHENTICATORS = BIOMETRIC_STRONG or DEVICE_CREDENTIAL
    }
}
