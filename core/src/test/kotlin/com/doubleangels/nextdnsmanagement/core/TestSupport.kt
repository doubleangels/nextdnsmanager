package com.doubleangels.nextdnsmanagement.core

import com.doubleangels.nextdnsmanagement.core.validation.Validation
import com.doubleangels.nextdnsmanagement.core.validation.ValidationError
import org.junit.Assert.assertEquals
import org.junit.Assert.fail

/** Asserts a validation result. A null [expected] means "valid", with [value] checked when given. */
fun <T> assertResult(input: String, result: Validation<T>, expected: ValidationError?, value: ((T) -> Any?)? = null, valueExpected: Any? = null) {
    when (result) {
        is Validation.Valid -> {
            if (expected != null) fail("'$input' should be $expected but was valid: ${result.value}")
            if (value != null) assertEquals("value for '$input'", valueExpected, value(result.value))
        }
        is Validation.Invalid -> assertEquals("error for '$input'", expected, result.error)
    }
}
