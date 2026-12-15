package com.doubleangels.nextdnsmanagement.core.model

import com.doubleangels.nextdnsmanagement.core.validation.Validation
import com.doubleangels.nextdnsmanagement.core.validation.ValidationError
import com.doubleangels.nextdnsmanagement.core.text.SafeText

/** A NextDNS profile ID, such as `abc123`. Safe to put in a URL path and a DNS label. */
@JvmInline
public value class ProfileId private constructor(public val value: String) {
    override fun toString(): String = value

    public companion object {
        private val PATTERN = Regex("[a-z0-9]{1,32}")

        public fun parse(input: String): Validation<ProfileId> {
            val text = input.trim()
            return when {
                text.isEmpty() -> Validation.Invalid(ValidationError.Empty)
                text == "." || text == ".." -> Validation.Invalid(ValidationError.PathTraversal)
                text.length > 32 -> Validation.Invalid(ValidationError.TooLong)
                !PATTERN.matches(text) -> Validation.Invalid(ValidationError.InvalidCharacters)
                else -> Validation.Valid(ProfileId(text))
            }
        }
    }
}

/** The app's own ID for a stored account. Generated on device, never shown to users. */
@JvmInline
public value class AccountId private constructor(public val value: String) {
    override fun toString(): String = value

    public companion object {
        private val PATTERN = Regex("[A-Za-z0-9_-]{8,64}")

        public fun parse(input: String): Validation<AccountId> = when {
            input.isEmpty() -> Validation.Invalid(ValidationError.Empty)
            input.length > 64 -> Validation.Invalid(ValidationError.TooLong)
            !PATTERN.matches(input) -> Validation.Invalid(ValidationError.InvalidCharacters)
            else -> Validation.Valid(AccountId(input))
        }

        /** A new random ID: 128 bits as 32 lowercase hex characters. */
        public fun generate(random: java.security.SecureRandom = java.security.SecureRandom()): AccountId {
            val bytes = ByteArray(16).also(random::nextBytes)
            return AccountId(bytes.joinToString("") { "%02x".format(it) })
        }
    }
}

/**
 * A NextDNS API key. [toString] never reveals it, so it cannot leak through
 * logs, crash reports or string templates by accident.
 */
public class ApiKey private constructor(private val secret: String) {

    /** The key for the `X-Api-Key` header. Call only where the header is built. */
    public fun reveal(): String = secret

    /** The last four characters, to tell keys apart in the account list. */
    public val suffix: String get() = secret.takeLast(4)

    override fun toString(): String = "ApiKey(…$suffix)"
    override fun equals(other: Any?): Boolean = other is ApiKey && other.secret == secret
    override fun hashCode(): Int = secret.hashCode()

    public companion object {
        private val PATTERN = Regex("[A-Za-z0-9_-]{16,128}")

        /** Accepts a pasted key. Surrounding whitespace and invisible characters are removed. */
        public fun parse(input: String): Validation<ApiKey> {
            val text = SafeText.strip(input).trim()
            return when {
                text.isEmpty() -> Validation.Invalid(ValidationError.Empty)
                text.length < 16 -> Validation.Invalid(ValidationError.TooShort)
                text.length > 128 -> Validation.Invalid(ValidationError.TooLong)
                !PATTERN.matches(text) -> Validation.Invalid(ValidationError.InvalidCharacters)
                else -> Validation.Valid(ApiKey(text))
            }
        }
    }
}
