package de.y4roc.sshconsole.biometric

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import dagger.hilt.android.qualifiers.ApplicationContext
import de.y4roc.sshconsole.R
import de.y4roc.sshconsole.core.data.crypto.BiometricAuthenticationException
import de.y4roc.sshconsole.core.data.crypto.BiometricGate
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.lang.ref.WeakReference
import javax.crypto.Cipher
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Shows the system biometric prompt for a Keystore cipher.
 *
 * `BiometricPrompt` needs a `FragmentActivity`, which a singleton cannot hold onto without leaking
 * it, so the current activity is registered while it is alive and kept in a [WeakReference].
 * If no activity is available the request fails rather than silently proceeding — a key marked as
 * biometric-protected must never be opened without a prompt.
 */
@Singleton
class AndroidBiometricGate
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
    ) : BiometricGate {
        private var activityRef: WeakReference<FragmentActivity> = WeakReference(null)

        fun bind(activity: FragmentActivity) {
            activityRef = WeakReference(activity)
        }

        fun unbind(activity: FragmentActivity) {
            if (activityRef.get() === activity) activityRef = WeakReference(null)
        }

        override fun canAuthenticate(): Boolean =
            BiometricManager.from(context).canAuthenticate(AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS

        override suspend fun authorize(
            cipher: Cipher,
            reason: String,
        ): Cipher =
            withContext(Dispatchers.Main) {
                val activity = activityRef.get() ?: throw BiometricAuthenticationException(NO_ACTIVITY)

                suspendCancellableCoroutine { continuation ->
                    val prompt =
                        BiometricPrompt(
                            activity,
                            ContextCompat.getMainExecutor(activity),
                            CipherCallback(continuation),
                        )

                    val info =
                        BiometricPrompt.PromptInfo
                            .Builder()
                            .setTitle(activity.getString(R.string.biometric_prompt_title))
                            .setSubtitle(reason)
                            .setAllowedAuthenticators(AUTHENTICATORS)
                            .build()

                    prompt.authenticate(info, BiometricPrompt.CryptoObject(cipher))
                    continuation.invokeOnCancellation { prompt.cancelAuthentication() }
                }
            }

        /** Resumes the caller with the cipher the prompt authorised, or with the reason it did not. */
        private class CipherCallback(
            private val continuation: CancellableContinuation<Cipher>,
        ) : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                val authorized = result.cryptoObject?.cipher
                if (authorized == null) {
                    continuation.resumeWithException(BiometricAuthenticationException(NO_CIPHER))
                } else {
                    continuation.resume(authorized)
                }
            }

            override fun onAuthenticationError(
                errorCode: Int,
                errString: CharSequence,
            ) {
                continuation.resumeWithException(BiometricAuthenticationException(errString.toString()))
            }

            /** Not terminal: a rejected finger leaves the prompt up so the user can try again. */
            override fun onAuthenticationFailed() = Unit
        }

        private companion object {
            const val AUTHENTICATORS =
                BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL

            const val NO_ACTIVITY = "The app must be in the foreground to unlock this key"
            const val NO_CIPHER = "The biometric prompt returned no cipher"
        }
    }
