package com.doubleangels.nextdnsmanagement

import android.app.Application
import android.content.Context
import androidx.test.runner.AndroidJUnitRunner
import com.doubleangels.nextdnsmanagement.core.error.AppError
import com.doubleangels.nextdnsmanagement.core.model.ApiKey
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.model.Role
import com.doubleangels.nextdnsmanagement.core.net.ApiClient
import com.doubleangels.nextdnsmanagement.core.net.ApiHosts
import com.doubleangels.nextdnsmanagement.core.net.ApiResult
import com.doubleangels.nextdnsmanagement.core.session.ProfileDirectory
import com.doubleangels.nextdnsmanagement.core.session.ProfileSummary
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl

/** Starts [TestApplication] instead of the real one. */
class TestRunner : AndroidJUnitRunner() {
    override fun newApplication(cl: ClassLoader?, className: String?, context: Context?): Application =
        super.newApplication(cl, TestApplication::class.java.name, context)
}

/**
 * The real app with [FakeDirectory] in place of the NextDNS API. The vault is the
 * real Keystore vault. Every other API call goes to a closed local port and fails
 * as offline, so fake keys never reach NextDNS.
 */
class TestApplication : NextDnsApplication() {
    override fun createGraph(): AppGraph = AppGraph(
        this,
        FakeDirectory,
        ApiClient(
            baseUrl = "http://127.0.0.1:9/".toHttpUrl(),
            hosts = ApiHosts(setOf("127.0.0.1"), requireHttps = false),
            maxRetries = 0,
        ),
        canAuthenticate = { TestAuth.screenLock },
    )
}

/** Managed devices have no screen lock. Tests that need app lock turn this on, and back off after. */
object TestAuth {
    @Volatile
    var screenLock: Boolean = false
}

/**
 * Answers `GET /profiles` by the key's prefix. Keys in [revoked] are refused,
 * which is how a test makes NextDNS reject a stored key.
 */
object FakeDirectory : ProfileDirectory {
    const val OWNER = "ownerkey0000000000000001"
    const val OWNER_ROTATED = "ownerkey0000000000000002"
    const val SECOND = "secondkey000000000000001"
    const val VIEWER = "viewerkey000000000000001"
    const val REJECTED = "rejectkey000000000000001"

    val revoked: MutableSet<String> = java.util.Collections.synchronizedSet(mutableSetOf())

    private fun pid(id: String): ProfileId = ProfileId.parse(id).valueOrNull()!!

    override suspend fun list(apiKey: ApiKey): ApiResult<List<ProfileSummary>> {
        val key = apiKey.reveal()
        if (key in revoked) return ApiResult.Failure(AppError.KeyRejected)
        return when {
            key.startsWith("ownerkey") -> ApiResult.Success(
                listOf(ProfileSummary(pid("home01"), "Home", Role.Owner), ProfileSummary(pid("kids01"), "Kids", Role.Editor)),
            )
            key.startsWith("secondkey") -> ApiResult.Success(listOf(ProfileSummary(pid("work01"), "Work", Role.Owner)))
            key.startsWith("viewerkey") -> ApiResult.Success(listOf(ProfileSummary(pid("school1"), "School", Role.Viewer)))
            else -> ApiResult.Failure(AppError.KeyRejected)
        }
    }
}
