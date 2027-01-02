package com.doubleangels.nextdnsmanagement.profile

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Button
import androidx.annotation.StringRes
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.Role as SemanticsRole
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.RadioButton
import com.doubleangels.nextdnsmanagement.core.session.Profiles
import com.doubleangels.nextdnsmanagement.core.session.SessionState
import com.doubleangels.nextdnsmanagement.core.api.CopySection
import androidx.compose.material.icons.outlined.ContentPasteGo
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material.icons.outlined.Token
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Web
import androidx.compose.material.icons.outlined.DomainDisabled
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.AltRoute
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.ui.graphics.vector.ImageVector
import android.content.ContentResolver
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PostAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.doubleangels.nextdnsmanagement.AppGraph
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.design.components.ListGroup
import com.doubleangels.nextdnsmanagement.core.api.Member
import com.doubleangels.nextdnsmanagement.core.api.NextDnsApi
import com.doubleangels.nextdnsmanagement.core.api.Rewrite
import com.doubleangels.nextdnsmanagement.core.api.Settings
import com.doubleangels.nextdnsmanagement.core.backup.ProfileBackup
import com.doubleangels.nextdnsmanagement.core.edit.EditState
import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.model.InviteEmail
import com.doubleangels.nextdnsmanagement.core.model.LogLocation
import com.doubleangels.nextdnsmanagement.core.model.LogRetention
import com.doubleangels.nextdnsmanagement.core.model.ProfileId
import com.doubleangels.nextdnsmanagement.core.model.ProfileName
import com.doubleangels.nextdnsmanagement.core.model.RewriteAnswer
import com.doubleangels.nextdnsmanagement.core.model.Role
import com.doubleangels.nextdnsmanagement.core.net.ApiResult
import com.doubleangels.nextdnsmanagement.core.session.ProfileSummary
import com.doubleangels.nextdnsmanagement.core.validation.DomainName
import com.doubleangels.nextdnsmanagement.core.validation.Validation
import com.doubleangels.nextdnsmanagement.design.components.errorMessage
import com.doubleangels.nextdnsmanagement.design.components.validationMessage
import com.doubleangels.nextdnsmanagement.platform.cert.BlockPageCertificate
import com.doubleangels.nextdnsmanagement.platform.cert.CertificateStatus
import com.doubleangels.nextdnsmanagement.shell.LocalCanEdit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException

/** Everything the Settings section shows. [members] is null unless the user owns the profile. */
data class ProfileSettings(val settings: Settings, val rewrites: List<Rewrite>, val members: List<Member>?)

/** Fetches the three parts in turn. Only owners ask for members, so others never see a refusal for it. */
internal suspend fun NextDnsApi.profileSettings(profile: ProfileId, owner: Boolean): ApiResult<ProfileSettings> {
    val settings = when (val r = settings(profile)) {
        is ApiResult.Success -> r.value
        is ApiResult.Failure -> return r
    }
    val rewrites = when (val r = rewrites(profile)) {
        is ApiResult.Success -> r.value
        is ApiResult.Failure -> return r
    }
    val members = if (!owner) {
        null
    } else {
        when (val r = members(profile)) {
            is ApiResult.Success -> r.value
            is ApiResult.Failure -> return r
        }
    }
    return ApiResult.Success(ProfileSettings(settings, rewrites, members))
}

interface SettingsActions {
    fun refresh() {}
    fun failureShown(id: Long) {}
    fun setLogsEnabled(on: Boolean) {}
    fun setRetention(retention: LogRetention) {}
    fun setLocation(location: LogLocation) {}
    fun setDropIp(on: Boolean) {}
    fun setDropDomain(on: Boolean) {}
    fun setBlockPage(on: Boolean) {}
    fun setEcs(on: Boolean) {}
    fun setCacheBoost(on: Boolean) {}
    fun setCnameFlattening(on: Boolean) {}
    fun setToggle(name: String, on: Boolean) {}
    fun addRewrite(name: DomainName, answer: RewriteAnswer) {}
    fun removeRewrite(rewrite: Rewrite) {}
    fun invite(email: InviteEmail, role: Role) {}
    fun setMemberRole(member: Member, role: Role) {}
    fun removeMember(member: Member) {}
    fun rename(name: ProfileName) {}
    fun duplicate(name: ProfileName) {}
    fun create(name: ProfileName) {}
    fun delete() {}
    fun clearData() {}
    fun copyTo(target: ProfileSummary, sections: Set<CopySection>) {}
    fun backUp() {}
    fun pickBackup() {}
    fun restore(name: ProfileName) {}
    fun cancelRestore() {}
    fun outcomeShown(id: Long) {}
}

@Composable
fun SettingsRoute(
    graph: AppGraph,
    account: AccountId,
    profile: ProfileSummary,
    reauthenticate: (Int, () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
) {
    val owner = profile.role == Role.Owner
    // Keyed on ownership, because the fetch differs.
    val model = viewModel(key = "settings:$owner") { ResourceViewModel(graph) { profileSettings(it, owner) } }
    val ops = viewModel(key = "profile-ops") { ProfileOpsViewModel(graph) }
    val state by model.state.collectAsStateWithLifecycle()
    val opsState by ops.state.collectAsStateWithLifecycle()
    var certificate by remember { mutableStateOf(CertificateStatus.Unknown) }
    LifecycleStartEffect(account, profile.id) {
        model.show(profile.id)
        onStopOrDispose { }
    }
    // Read again on each start, since the user may have just installed it.
    LifecycleStartEffect(Unit) {
        certificate = CertificateStatus.Unknown
        onStopOrDispose { }
    }
    LaunchedEffect(certificate) {
        if (certificate == CertificateStatus.Unknown) certificate = withContext(Dispatchers.IO) { BlockPageCertificate.status() }
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val createFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ProfileBackup.MIME)) { uri ->
        if (uri != null) {
            ops.backup(profile.id) { text ->
                val stream = context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("No stream")
                stream.use { it.write(text.encodeToByteArray()) }
            }
        }
    }
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                ops.readBackup(withContext(Dispatchers.IO) { readBounded(context.contentResolver, uri) })
            }
        }
    }
    val fileName = stringResource(R.string.settings_backup_file, profile.name)
    val actions = remember(model, ops, profile) {
        object : SettingsActions {
            fun settings(change: (Settings) -> Settings, send: suspend NextDnsApi.(ProfileId) -> ApiResult<*>) =
                model.edit(apply = { it.copy(settings = change(it.settings)) }, send = send)

            fun logs(change: (com.doubleangels.nextdnsmanagement.core.api.LogSettings) -> com.doubleangels.nextdnsmanagement.core.api.LogSettings) =
                { s: Settings -> s.copy(logs = change(s.logs)) }

            override fun refresh() { model.refresh() }
            override fun failureShown(id: Long) { model.failureShown(id) }
            override fun setLogsEnabled(on: Boolean) = settings(logs { it.copy(enabled = on) }) { setLogs(it, enabled = on) }
            override fun setRetention(retention: LogRetention) =
                settings(logs { it.copy(retentionSeconds = retention.seconds) }) { setLogs(it, retention = retention) }
            // Moving logs to another region deletes the ones already stored, so it asks like other destructive actions.
            override fun setLocation(location: LogLocation) = reauthenticate(R.string.profile_logs_location) {
                settings(logs { it.copy(location = location.wire) }) { setLogs(it, location = location) }
            }
            override fun setDropIp(on: Boolean) = settings(logs { it.copy(dropIp = on) }) { setLogs(it, dropIp = on) }
            override fun setDropDomain(on: Boolean) = settings(logs { it.copy(dropDomain = on) }) { setLogs(it, dropDomain = on) }
            override fun setBlockPage(on: Boolean) = settings({ it.copy(blockPage = on) }) { setBlockPage(it, on) }
            override fun setEcs(on: Boolean) =
                settings({ it.copy(performance = it.performance.copy(ecs = on)) }) { setPerformance(it, ecs = on) }
            override fun setCacheBoost(on: Boolean) =
                settings({ it.copy(performance = it.performance.copy(cacheBoost = on)) }) { setPerformance(it, cacheBoost = on) }
            override fun setCnameFlattening(on: Boolean) =
                settings({ it.copy(performance = it.performance.copy(cnameFlattening = on)) }) { setPerformance(it, cnameFlattening = on) }
            override fun setToggle(name: String, on: Boolean) =
                settings({ it.copy(toggles = it.toggles + (name to on)) }) { setSetting(it, name, on) }

            override fun addRewrite(name: DomainName, answer: RewriteAnswer) {
                val type = when (answer) {
                    is RewriteAnswer.Ipv4 -> "A"
                    is RewriteAnswer.Ipv6 -> "AAAA"
                    is RewriteAnswer.Hostname -> "CNAME"
                }
                model.edit(
                    apply = { it.copy(rewrites = it.rewrites + Rewrite("", name.ascii, type, answer.wire)) },
                    send = { addRewrite(it, name, answer) },
                )
                // The server picks the ID, so fetch it before the new row can be removed.
                model.refresh()
            }
            override fun removeRewrite(rewrite: Rewrite) = model.edit(
                apply = { s -> s.copy(rewrites = s.rewrites.filterNot { it.id == rewrite.id }) },
                send = { removeRewrite(it, rewrite.id) },
            )

            override fun invite(email: InviteEmail, role: Role) {
                model.edit(
                    apply = { s -> s.copy(members = s.members.orEmpty().filterNot { it.email == email.value } + Member(email.value, role.wire, pending = true)) },
                    send = { invite(it, email, role) },
                )
                model.refresh()
            }
            override fun setMemberRole(member: Member, role: Role) = model.edit(
                apply = { s -> s.copy(members = s.members?.map { if (it.email == member.email) it.copy(role = role.wire) else it }) },
                send = { setMemberRole(it, member.email, role) },
            )
            override fun removeMember(member: Member) = model.edit(
                apply = { s -> s.copy(members = s.members?.filterNot { it.email == member.email }) },
                send = { removeMember(it, member.email) },
            )

            override fun rename(name: ProfileName) = ops.rename(profile.id, name)
            override fun duplicate(name: ProfileName) = ops.duplicate(profile.id, name)
            override fun create(name: ProfileName) = ops.create(name)
            override fun delete() = reauthenticate(R.string.settings_delete_title) { ops.delete(profile.id, profile.name) }
            override fun clearData() = reauthenticate(R.string.settings_clear_data) { ops.clearData(profile.id) }
            override fun copyTo(target: ProfileSummary, sections: Set<CopySection>) =
                reauthenticate(R.string.settings_copy_to) { ops.copySections(profile.id, target, sections) }
            override fun backUp() = createFile.launch(fileName)
            override fun pickBackup() = openFile.launch(arrayOf(ProfileBackup.MIME, "application/octet-stream", "text/plain"))
            override fun restore(name: ProfileName) = ops.restore(name)
            override fun cancelRestore() = ops.cancelRestore()
            override fun outcomeShown(id: Long) = ops.outcomeShown(id)
        }
    }
    // Profiles this one can be copied onto: the user must be able to edit them.
    val session by graph.session.state.collectAsStateWithLifecycle()
    val targets = remember(session, profile.id) {
        ((session as? SessionState.Active)?.profiles as? Profiles.Ready)?.list.orEmpty()
            .filter { it.id != profile.id && (it.role == Role.Owner || it.role == Role.Editor) }
    }
    SettingsScreen(state, profile, certificate, opsState, actions, modifier, targets)
}

@Composable
fun SettingsScreen(
    state: EditState<ProfileSettings>,
    profile: ProfileSummary,
    certificate: CertificateStatus,
    ops: OpsState,
    actions: SettingsActions,
    modifier: Modifier = Modifier,
    targets: List<ProfileSummary> = emptyList(),
) {
    val canEdit = LocalCanEdit.current
    val snackbar = remember { SnackbarHostState() }
    val outcome = ops.outcome
    val message = outcome?.let { outcomeMessage(it) }
    LaunchedEffect(outcome?.id) {
        if (outcome != null && message != null) {
            snackbar.showSnackbar(message)
            actions.outcomeShown(outcome.id)
        }
    }
    Box(modifier.fillMaxSize()) {
        ResourceContent(state, actions::refresh, actions::failureShown) { data ->
            val settings = data.settings
            LogsGroup(settings, canEdit, actions)
            BlockPageGroup(settings.blockPage, certificate, canEdit, actions)

            GroupHeading(stringResource(R.string.profile_performance), icon = Icons.Outlined.Speed)
            ListGroup {
                ToggleRow(stringResource(R.string.settings_ecs), stringResource(R.string.settings_ecs_body), settings.performance.ecs, canEdit, Icons.Outlined.MyLocation, actions::setEcs)
                ToggleRow(
                    stringResource(R.string.settings_cache_boost),
                    stringResource(R.string.settings_cache_boost_body),
                    settings.performance.cacheBoost,
                    canEdit,
                    Icons.Outlined.Bolt,
                    actions::setCacheBoost,
                )
                ToggleRow(
                    stringResource(R.string.settings_cname),
                    stringResource(R.string.settings_cname_body),
                    settings.performance.cnameFlattening,
                    canEdit,
                    Icons.Outlined.Compress,
                    actions::setCnameFlattening,
                )
            }

            GroupHeading(stringResource(R.string.settings_more), icon = Icons.Outlined.MoreHoriz)
            ListGroup {
                ToggleRow(
                    stringResource(R.string.settings_bav),
                    stringResource(R.string.settings_bav_body),
                    settings.toggles["bav"] == true,
                    canEdit,
                    Icons.Outlined.VerifiedUser,
                ) { actions.setToggle("bav", it) }
                ToggleRow(
                    stringResource(R.string.settings_web3),
                    stringResource(R.string.settings_web3_body),
                    settings.toggles["web3"] == true,
                    canEdit,
                    Icons.Outlined.Token,
                ) { actions.setToggle("web3", it) }
            }

            RewritesGroup(data.rewrites, canEdit, actions)
            data.members?.let { MembersGroup(it, actions) }
            ProfileGroup(profile, canEdit, ops, actions, targets)
            if (canEdit) DangerZone(profile, ops.busy, actions)
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun outcomeMessage(outcome: OpsOutcome): String = when (outcome) {
    is OpsOutcome.Created -> stringResource(R.string.settings_created, outcome.name)
    is OpsOutcome.Copied -> if (outcome.failed == 0) {
        stringResource(R.string.settings_copied, outcome.target)
    } else {
        pluralStringResource(R.plurals.settings_copied_failed, outcome.failed, outcome.target, outcome.failed)
    }
    is OpsOutcome.Duplicated -> if (outcome.rewritesMissing == 0) {
        stringResource(R.string.settings_duplicated, outcome.name)
    } else {
        pluralStringResource(R.plurals.settings_duplicated_missing, outcome.rewritesMissing, outcome.name, outcome.rewritesMissing)
    }
    is OpsOutcome.Renamed -> stringResource(R.string.settings_renamed)
    is OpsOutcome.Deleted -> stringResource(R.string.settings_deleted, outcome.name)
    is OpsOutcome.DataCleared -> stringResource(R.string.settings_data_cleared)
    is OpsOutcome.Failed -> errorMessage(outcome.error)
    is OpsOutcome.BackedUp -> stringResource(R.string.settings_backed_up)
    is OpsOutcome.Restored -> if (outcome.rewritesMissing == 0) {
        stringResource(R.string.settings_duplicated, outcome.name)
    } else {
        pluralStringResource(R.plurals.settings_duplicated_missing, outcome.rewritesMissing, outcome.name, outcome.rewritesMissing)
    }
    is OpsOutcome.BadBackup -> stringResource(
        when (outcome.problem) {
            null -> R.string.backup_unreadable
            ProfileBackup.Problem.TooLarge -> R.string.backup_too_large
            ProfileBackup.Problem.NotJson, ProfileBackup.Problem.NotABackup -> R.string.backup_not_backup
            is ProfileBackup.Problem.NewerVersion -> R.string.backup_newer
        },
    )
}

/** Reads at most one byte past the backup limit, so a huge file is refused without loading it. */
private fun readBounded(resolver: ContentResolver, uri: Uri): ByteArray? = try {
    resolver.openInputStream(uri)?.use { input ->
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (total <= ProfileBackup.MAX_BYTES) {
            val read = input.read(buffer)
            if (read < 0) break
            out.write(buffer, 0, read)
            total += read
        }
        out.toByteArray()
    }
} catch (_: IOException) {
    null
} catch (_: SecurityException) {
    null
}

@Composable
private fun LogsGroup(settings: Settings, canEdit: Boolean, actions: SettingsActions) {
    val logs = settings.logs
    GroupHeading(stringResource(R.string.profile_logs), icon = Icons.AutoMirrored.Outlined.ReceiptLong)
    ListGroup {
        ToggleRow(stringResource(R.string.profile_logs_enabled), stringResource(R.string.settings_logs_body), logs.enabled, canEdit, Icons.Outlined.History, actions::setLogsEnabled)
        if (logs.enabled) LogsOptions(logs, canEdit, actions)
    }
}

@Composable
private fun LogsOptions(logs: com.doubleangels.nextdnsmanagement.core.api.LogSettings, canEdit: Boolean, actions: SettingsActions) {
    val retention = logs.retentionSeconds?.let(LogRetention::fromSeconds)
    ChoiceRow(
        title = stringResource(R.string.profile_logs_retention),
        value = retention?.let { stringResource(it.label) } ?: stringResource(R.string.settings_unknown),
        choices = LogRetention.entries.map { it to stringResource(it.label) },
        selected = retention,
        canEdit = canEdit,
        onPick = actions::setRetention,
        icon = Icons.Outlined.HourglassEmpty,
    )
    val location = LogLocation.fromWire(logs.location)
    ChoiceRow(
        title = stringResource(R.string.profile_logs_location),
        value = location?.let { stringResource(it.label) } ?: logs.location ?: stringResource(R.string.settings_unknown),
        choices = LogLocation.entries.map { it to stringResource(it.label) },
        selected = location,
        canEdit = canEdit,
        onPick = actions::setLocation,
        note = stringResource(R.string.profile_logs_location_note),
        icon = Icons.Outlined.LocationOn,
    )
    ToggleRow(stringResource(R.string.profile_logs_drop_ip), stringResource(R.string.profile_logs_drop_ip_body), logs.dropIp, canEdit, Icons.Outlined.VisibilityOff, actions::setDropIp)
    ToggleRow(stringResource(R.string.profile_logs_drop_domain), stringResource(R.string.profile_logs_drop_domain_body), logs.dropDomain, canEdit, Icons.Outlined.DomainDisabled, actions::setDropDomain)
}

@Composable
private fun BlockPageGroup(enabled: Boolean, certificate: CertificateStatus, canEdit: Boolean, actions: SettingsActions) {
    val uri = LocalUriHandler.current
    GroupHeading(stringResource(R.string.settings_block_page), icon = Icons.Outlined.Block)
    ListGroup {
        ToggleRow(stringResource(R.string.settings_block_page), stringResource(R.string.settings_block_page_body), enabled, canEdit, Icons.Outlined.Web, actions::setBlockPage)
        if (enabled) {
            ListItem(
                leadingContent = { Icon(Icons.Outlined.WorkspacePremium, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                supportingContent = {
                    Text(
                        stringResource(
                            when (certificate) {
                                CertificateStatus.Installed -> R.string.settings_certificate_installed
                                CertificateStatus.NotInstalled -> R.string.settings_certificate_missing
                                CertificateStatus.Unknown -> R.string.settings_certificate_unknown
                            },
                        ),
                    )
                },
            ) { Text(stringResource(R.string.settings_certificate)) }
        }
    }
    if (!enabled) return
    if (certificate != CertificateStatus.Installed) {
        OutlinedButton(
            onClick = { uri.openUri(CERTIFICATE_URL) },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).sizeIn(minHeight = 48.dp),
        ) {
            Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null)
            Text(stringResource(R.string.settings_certificate_get), Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun RewritesGroup(rewrites: List<Rewrite>, canEdit: Boolean, actions: SettingsActions) {
    var adding by rememberSaveable { mutableStateOf(false) }
    GroupHeading(stringResource(R.string.profile_rewrites), icon = Icons.Outlined.AltRoute)
    Explanation(stringResource(if (rewrites.isEmpty()) R.string.settings_rewrites_none else R.string.profile_rewrites_help))
    if (rewrites.isNotEmpty()) ListGroup {
        rewrites.forEach { rewrite ->
            val name = (DomainName.parse(rewrite.name, minLabels = 1) as? Validation.Valid)?.value?.unicode ?: rewrite.name
            RemovableRow(
                title = name,
                supporting = "${rewrite.type} ${rewrite.content}",
                removeLabel = stringResource(R.string.settings_rewrite_remove, name),
                // A row still waiting for its ID cannot be removed yet.
                canEdit = canEdit && rewrite.id.isNotEmpty(),
                icon = Icons.Outlined.AltRoute,
            ) { actions.removeRewrite(rewrite) }
        }
    }
    AddButton(stringResource(R.string.profile_add_rewrite), canEdit) { adding = true }
    if (adding) RewriteDialog(onAdd = actions::addRewrite, onDismiss = { adding = false })
}

@Composable
private fun RewriteDialog(onAdd: (DomainName, RewriteAnswer) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var answer by rememberSaveable { mutableStateOf("") }
    var tried by rememberSaveable { mutableStateOf(false) }
    val parsedName = DomainName.parse(name, minLabels = 1)
    val parsedAnswer = RewriteAnswer.parse(answer)
    val save = {
        tried = true
        if (parsedName is Validation.Valid && parsedAnswer is Validation.Valid) {
            onAdd(parsedName.value, parsedAnswer.value)
            onDismiss()
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.profile_add_rewrite)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ValidatedField(name, { name = it }, stringResource(R.string.settings_rewrite_domain), parsedName, tried, KeyboardType.Uri, ImeAction.Next) { }
                ValidatedField(answer, { answer = it }, stringResource(R.string.profile_rewrite_answer), parsedAnswer, tried, KeyboardType.Uri, ImeAction.Done) { save() }
            }
        },
        confirmButton = { TextButton(onClick = save) { Text(stringResource(R.string.add)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun MembersGroup(members: List<Member>, actions: SettingsActions) {
    var inviting by rememberSaveable { mutableStateOf(false) }
    GroupHeading(stringResource(R.string.settings_sharing), icon = Icons.Outlined.Group)
    Explanation(stringResource(if (members.isEmpty()) R.string.settings_sharing_none else R.string.settings_sharing_body))
    if (members.isNotEmpty()) ListGroup {
        members.forEach { member ->
            val role = Role.fromWire(member.role)
            ListItem(
                leadingContent = { Icon(Icons.Outlined.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                supportingContent = {
                    Text(
                        listOfNotNull(
                            stringResource(role.label),
                            if (member.pending) stringResource(R.string.settings_member_pending) else null,
                        ).joinToString(" · "),
                    )
                },
                trailingContent = {
                    Row {
                        RoleMenu(member, role, actions)
                        IconButton(onClick = { actions.removeMember(member) }) {
                            Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.settings_member_remove, member.email))
                        }
                    }
                },
            ) { Text(member.email) }
        }
    }
    AddButton(stringResource(R.string.settings_invite), canEdit = true) { inviting = true }
    if (inviting) InviteDialog(onInvite = actions::invite, onDismiss = { inviting = false })
}

@Composable
private fun RoleMenu(member: Member, role: Role, actions: SettingsActions) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.settings_member_role, member.email))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Role.invitable.forEach { choice ->
                DropdownMenuItem(
                    text = { Text(stringResource(choice.label)) },
                    onClick = {
                        open = false
                        if (choice != role) actions.setMemberRole(member, choice)
                    },
                )
            }
        }
    }
}

@Composable
private fun InviteDialog(onInvite: (InviteEmail, Role) -> Unit, onDismiss: () -> Unit) {
    var email by rememberSaveable { mutableStateOf("") }
    var editor by rememberSaveable { mutableStateOf(false) }
    var tried by rememberSaveable { mutableStateOf(false) }
    val parsed = InviteEmail.parse(email)
    val send = {
        tried = true
        if (parsed is Validation.Valid) {
            onInvite(parsed.value, if (editor) Role.Editor else Role.Viewer)
            onDismiss()
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_invite)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ValidatedField(email, { email = it }, stringResource(R.string.settings_invite_email), parsed, tried, KeyboardType.Email, ImeAction.Done) { send() }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !editor, onClick = { editor = false }, label = { Text(stringResource(R.string.role_viewer)) })
                    FilterChip(selected = editor, onClick = { editor = true }, label = { Text(stringResource(R.string.role_editor)) })
                }
                Text(
                    stringResource(if (editor) R.string.settings_role_editor_body else R.string.settings_role_viewer_body),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = { TextButton(onClick = send) { Text(stringResource(R.string.settings_invite_send)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

private enum class NameDialog { Rename, Duplicate, Create }

@Composable
private fun ProfileGroup(profile: ProfileSummary, canEdit: Boolean, ops: OpsState, actions: SettingsActions, targets: List<ProfileSummary>) {
    val busy = ops.busy
    val uri = LocalUriHandler.current
    var dialog by rememberSaveable { mutableStateOf<NameDialog?>(null) }
    var copying by rememberSaveable { mutableStateOf(false) }
    val owner = profile.role == Role.Owner
    GroupHeading(stringResource(R.string.settings_profile), icon = Icons.Outlined.Badge)
    ListGroup {
        ListItem(
            leadingContent = { Icon(Icons.Outlined.AccountCircle, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
            supportingContent = { Text(stringResource(profile.role.label)) },
            trailingContent = if (canEdit) {
                {
                    IconButton(onClick = { dialog = NameDialog.Rename }, enabled = !busy) {
                        Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.profile_rename))
                    }
                }
            } else {
                null
            },
        ) { Text(profile.name) }
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        OutlinedButton(onClick = { dialog = NameDialog.Duplicate }, enabled = !busy, modifier = Modifier.sizeIn(minHeight = 48.dp)) {
            Icon(Icons.Outlined.ContentCopy, contentDescription = null)
            Text(stringResource(R.string.settings_duplicate), Modifier.padding(start = 8.dp))
        }
        if (targets.isNotEmpty()) {
            OutlinedButton(onClick = { copying = true }, enabled = !busy, modifier = Modifier.sizeIn(minHeight = 48.dp)) {
                Icon(Icons.Outlined.ContentPasteGo, contentDescription = null)
                Text(stringResource(R.string.settings_copy_to), Modifier.padding(start = 8.dp))
            }
        }
        OutlinedButton(onClick = { dialog = NameDialog.Create }, enabled = !busy, modifier = Modifier.sizeIn(minHeight = 48.dp)) {
            Icon(Icons.Outlined.PostAdd, contentDescription = null)
            Text(stringResource(R.string.settings_create), Modifier.padding(start = 8.dp))
        }
        OutlinedButton(onClick = actions::backUp, enabled = !busy, modifier = Modifier.sizeIn(minHeight = 48.dp)) {
            Icon(Icons.Outlined.Download, contentDescription = null)
            Text(stringResource(R.string.settings_backup), Modifier.padding(start = 8.dp))
        }
        OutlinedButton(onClick = actions::pickBackup, enabled = !busy, modifier = Modifier.sizeIn(minHeight = 48.dp)) {
            Icon(Icons.Outlined.Upload, contentDescription = null)
            Text(stringResource(R.string.settings_restore), Modifier.padding(start = 8.dp))
        }
        if (!owner) {
            // Leaving needs a second account to verify (API_VERIFICATION.md), so it stays on the website.
            OutlinedButton(onClick = { uri.openUri("https://my.nextdns.io/${profile.id.value}/settings") }, modifier = Modifier.sizeIn(minHeight = 48.dp)) {
                Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null)
                Text(stringResource(R.string.settings_leave), Modifier.padding(start = 8.dp))
            }
        }
    }
    Explanation(stringResource(R.string.settings_profile_body))
    Explanation(stringResource(R.string.settings_backup_body))

    if (copying) {
        CopyDialog(targets, onDismiss = { copying = false }) { target, sections -> copying = false; actions.copyTo(target, sections) }
    }
    when (dialog) {
        NameDialog.Rename -> NameEntryDialog(R.string.profile_rename, profile.name, R.string.save, actions::rename) { dialog = null }
        NameDialog.Duplicate ->
            NameEntryDialog(R.string.settings_duplicate, stringResource(R.string.settings_copy_of, profile.name), R.string.settings_duplicate, actions::duplicate) {
                dialog = null
            }
        NameDialog.Create -> NameEntryDialog(R.string.settings_create, "", R.string.settings_create_confirm, actions::create, R.string.settings_create_body) {
            dialog = null
        }
        null -> Unit
    }
    ops.restore?.let { draft ->
        NameEntryDialog(
            R.string.settings_restore_title,
            draft.suggestedName,
            R.string.settings_create_confirm,
            actions::restore,
            R.string.settings_restore_body,
            onDismiss = actions::cancelRestore,
        )
    }
}

/**
 * Actions that cannot be undone sit apart, in their own error-tinted card at the end, each
 * behind a dialog whose button names exactly what it does.
 */
@Composable
private fun DangerZone(profile: ProfileSummary, busy: Boolean, actions: SettingsActions) {
    var confirm by rememberSaveable { mutableStateOf<Danger?>(null) }
    val owner = profile.role == Role.Owner
    GroupHeading(stringResource(R.string.settings_danger_zone), icon = Icons.Outlined.WarningAmber, color = MaterialTheme.colorScheme.error)
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Column(Modifier.padding(vertical = 8.dp)) {
            DangerRow(Icons.Outlined.DeleteSweep, stringResource(R.string.settings_clear_data), stringResource(R.string.settings_clear_data_body), stringResource(R.string.settings_clear_logs_action), busy) {
                confirm = Danger.ClearLogs
            }
            if (owner) {
                HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.12f))
                DangerRow(Icons.Outlined.Delete, stringResource(R.string.settings_delete_profile), stringResource(R.string.settings_delete_profile_body), stringResource(R.string.settings_delete_profile), busy) {
                    confirm = Danger.DeleteProfile
                }
            }
        }
    }
    when (confirm) {
        Danger.ClearLogs -> DangerDialog(
            icon = Icons.Outlined.DeleteSweep,
            title = stringResource(R.string.settings_clear_data),
            body = stringResource(R.string.logs_clear_confirm),
            action = stringResource(R.string.settings_clear_logs_action),
            onConfirm = { confirm = null; actions.clearData() },
            onDismiss = { confirm = null },
        )
        Danger.DeleteProfile -> DangerDialog(
            icon = Icons.Outlined.Delete,
            title = stringResource(R.string.settings_delete_title),
            body = stringResource(R.string.settings_delete_body, profile.name),
            action = stringResource(R.string.settings_delete_profile),
            onConfirm = { confirm = null; actions.delete() },
            onDismiss = { confirm = null },
        )
        null -> Unit
    }
}

private enum class Danger { ClearLogs, DeleteProfile }

@Composable
private fun DangerRow(icon: ImageVector, title: String, body: String, action: String, busy: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Icon(icon, contentDescription = null)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(body, style = MaterialTheme.typography.bodySmall)
        }
        Button(
            onClick = onClick,
            enabled = !busy,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
        ) { Text(action) }
    }
}

@Composable
private fun DangerDialog(icon: ImageVector, title: String, body: String, action: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
            ) { Text(action) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun NameEntryDialog(
    title: Int,
    initial: String,
    confirm: Int,
    onSave: (ProfileName) -> Unit,
    body: Int? = null,
    onDismiss: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(initial) }
    var tried by rememberSaveable { mutableStateOf(false) }
    val parsed = ProfileName.parse(text)
    val save = {
        tried = true
        if (parsed is Validation.Valid) {
            onSave(parsed.value)
            onDismiss()
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                body?.let { Text(stringResource(it)) }
                ValidatedField(text, { text = it }, stringResource(R.string.settings_profile_name), parsed, tried, KeyboardType.Text, ImeAction.Done) { save() }
            }
        },
        confirmButton = { TextButton(onClick = save) { Text(stringResource(confirm)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun <T> ValidatedField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    parsed: Validation<T>,
    tried: Boolean,
    keyboard: KeyboardType,
    ime: ImeAction,
    onIme: () -> Unit,
) {
    val error = (parsed as? Validation.Invalid)?.takeIf { tried || value.isNotEmpty() }?.let { validationMessage(it.error) }
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.take(300)) },
        label = { Text(label) },
        supportingText = error?.let { { Text(it) } },
        isError = error != null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = ime),
        keyboardActions = KeyboardActions(onAny = { onIme() }),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun <T> ChoiceRow(
    title: String,
    value: String,
    choices: List<Pair<T, String>>,
    selected: T?,
    canEdit: Boolean,
    onPick: (T) -> Unit,
    note: String? = null,
    icon: ImageVector? = null,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        ListItem(
            leadingContent = icon?.let { { Icon(it, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) } },
            supportingContent = {
                Column {
                    Text(value)
                    if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            },
            // The arrow says the row opens a choice, as Open On does in App Settings.
            trailingContent = if (canEdit) ({ Icon(Icons.Filled.ArrowDropDown, contentDescription = null) }) else null,
            modifier = if (canEdit) Modifier.clickable(role = SemanticsRole.DropdownList) { open = true } else Modifier,
        ) { Text(title) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            choices.forEach { (choice, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    leadingIcon = { if (choice == selected) Icon(Icons.Filled.Check, contentDescription = null) else Spacer(Modifier.size(24.dp)) },
                    onClick = {
                        open = false
                        if (choice != selected) onPick(choice)
                    },
                )
            }
        }
    }
}

private const val CERTIFICATE_URL = "https://nextdns.io/ca"

private val LogRetention.label: Int
    get() = when (this) {
        LogRetention.OneHour -> R.string.retention_1h
        LogRetention.SixHours -> R.string.retention_6h
        LogRetention.OneDay -> R.string.retention_1d
        LogRetention.OneWeek -> R.string.retention_1w
        LogRetention.OneMonth -> R.string.retention_1m
        LogRetention.ThreeMonths -> R.string.retention_3m
        LogRetention.SixMonths -> R.string.retention_6m
        LogRetention.OneYear -> R.string.retention_1y
        LogRetention.TwoYears -> R.string.retention_2y
    }

private val LogLocation.label: Int
    get() = when (this) {
        LogLocation.UnitedStates -> R.string.location_us
        LogLocation.EuropeanUnion -> R.string.location_eu
        LogLocation.Switzerland -> R.string.location_ch
    }

internal val Role.label: Int
    get() = when (this) {
        Role.Owner -> R.string.role_owner
        Role.Editor -> R.string.role_editor
        Role.Viewer -> R.string.role_viewer
        is Role.Unknown -> R.string.role_unknown
    }

@StringRes
private fun CopySection.label(): Int = when (this) {
    CopySection.Security -> R.string.section_security
    CopySection.Privacy -> R.string.section_privacy
    CopySection.ParentalControl -> R.string.section_parental
    CopySection.Denylist -> R.string.lists_denylist
    CopySection.Allowlist -> R.string.lists_allowlist
    CopySection.Rewrites -> R.string.profile_rewrites
    CopySection.Settings -> R.string.section_settings
}

/** Pick the profile to copy onto and the parts to copy. What the target had there is replaced. */
@Composable
private fun CopyDialog(targets: List<ProfileSummary>, onDismiss: () -> Unit, onCopy: (ProfileSummary, Set<CopySection>) -> Unit) {
    var target by rememberSaveable { mutableStateOf(targets.first().id.value) }
    var picked by rememberSaveable { mutableStateOf(CopySection.entries.filter { it != CopySection.Settings }.map { it.name }.toSet()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_copy_to)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.settings_copy_body), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.settings_copy_target), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
                targets.forEach { candidate ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .selectable(selected = target == candidate.id.value, role = SemanticsRole.RadioButton) { target = candidate.id.value },
                    ) {
                        RadioButton(selected = target == candidate.id.value, onClick = null)
                        Text(candidate.name, Modifier.padding(start = 12.dp))
                    }
                }
                Text(stringResource(R.string.settings_copy_parts), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 16.dp, bottom = 4.dp))
                CopySection.entries.forEach { section ->
                    val on = section.name in picked
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .toggleable(value = on, role = SemanticsRole.Checkbox) { picked = if (it) picked + section.name else picked - section.name },
                    ) {
                        Checkbox(checked = on, onCheckedChange = null)
                        Text(stringResource(section.label()), Modifier.padding(start = 12.dp))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = picked.isNotEmpty(),
                onClick = {
                    val chosen = targets.first { it.id.value == target }
                    onCopy(chosen, CopySection.entries.filter { it.name in picked }.toSet())
                },
            ) { Text(stringResource(R.string.settings_copy_action)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
