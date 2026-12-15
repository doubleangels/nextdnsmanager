package com.doubleangels.nextdnsmanagement.core.validation

/**
 * The result of validating untrusted input: user text, shared text, deep links
 * or values that go into a URL.
 */
public sealed interface Validation<out T> {
    public data class Valid<out T>(val value: T) : Validation<T>
    public data class Invalid(val error: ValidationError) : Validation<Nothing>
}

/** Why input was rejected. The UI maps each case to a localized message. */
public enum class ValidationError {
    Empty,
    TooLong,
    TooShort,
    InvalidCharacters,
    InvalidFormat,
    LabelTooLong,
    NameTooLong,
    NotADomain,
    IpAddressNotAllowed,
    UnknownTld,
    NotAllowedValue,
    EndBeforeStart,
    PathTraversal,
}

public fun <T> Validation<T>.valueOrNull(): T? = (this as? Validation.Valid<T>)?.value

public fun <T> Validation<T>.errorOrNull(): ValidationError? = (this as? Validation.Invalid)?.error

internal fun <T> valid(value: T): Validation<T> = Validation.Valid(value)

internal fun invalid(error: ValidationError): Validation<Nothing> = Validation.Invalid(error)
