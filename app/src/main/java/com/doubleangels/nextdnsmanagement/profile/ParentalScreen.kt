package com.doubleangels.nextdnsmanagement.profile

import com.doubleangels.nextdnsmanagement.design.components.categoryIcon
import com.doubleangels.nextdnsmanagement.design.favicon.DomainIcon
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.automirrored.outlined.ManageSearch
import androidx.compose.material.icons.outlined.VpnKeyOff
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.doubleangels.nextdnsmanagement.design.components.SwitchThumb
import com.doubleangels.nextdnsmanagement.AppGraph
import com.doubleangels.nextdnsmanagement.R
import com.doubleangels.nextdnsmanagement.design.components.ListGroup
import com.doubleangels.nextdnsmanagement.core.analytics.Section
import com.doubleangels.nextdnsmanagement.core.api.CatalogItem
import com.doubleangels.nextdnsmanagement.core.api.ParentalControl
import com.doubleangels.nextdnsmanagement.core.api.ParentalItem
import com.doubleangels.nextdnsmanagement.core.api.ParentalKind
import com.doubleangels.nextdnsmanagement.core.api.items
import com.doubleangels.nextdnsmanagement.core.api.withDay
import com.doubleangels.nextdnsmanagement.core.api.withItems
import com.doubleangels.nextdnsmanagement.core.api.withRecreation
import com.doubleangels.nextdnsmanagement.core.edit.EditState
import com.doubleangels.nextdnsmanagement.core.model.AccountId
import com.doubleangels.nextdnsmanagement.core.model.CatalogNames
import com.doubleangels.nextdnsmanagement.core.model.ParentalToggle
import com.doubleangels.nextdnsmanagement.core.model.RecreationTime
import com.doubleangels.nextdnsmanagement.core.model.RecreationWindow
import com.doubleangels.nextdnsmanagement.core.model.Weekday
import com.doubleangels.nextdnsmanagement.core.session.ProfileSummary
import com.doubleangels.nextdnsmanagement.core.validation.valueOrNull
import com.doubleangels.nextdnsmanagement.shell.LocalCanEdit
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import androidx.compose.ui.platform.LocalConfiguration

data class ParentalCatalogs(
    val services: Section<List<CatalogItem>> = Section.Loading,
    val categories: Section<List<CatalogItem>> = Section.Loading,
)

interface ParentalActions {
    fun refresh() {}
    fun setToggle(toggle: ParentalToggle, on: Boolean) {}
    fun setItem(kind: ParentalKind, id: String, added: Boolean) {}
    fun updateItem(kind: ParentalKind, id: String, active: Boolean? = null, recreation: Boolean? = null) {}
    fun setDay(day: Weekday, window: RecreationWindow?) {}
    fun loadCatalogs() {}
    fun failureShown(id: Long) {}
}

@Composable
fun ParentalRoute(graph: AppGraph, account: AccountId, profile: ProfileSummary, modifier: Modifier = Modifier) {
    val model = viewModel(key = "parental") { ResourceViewModel(graph) { parentalControl(it) } }
    val state by model.state.collectAsStateWithLifecycle()
    LifecycleStartEffect(account, profile.id) {
        model.show(profile.id)
        onStopOrDispose { }
    }
    var catalogs by remember { mutableStateOf(ParentalCatalogs()) }
    var request by remember { mutableIntStateOf(0) }
    LaunchedEffect(request) {
        if (request == 0) return@LaunchedEffect
        catalogs = ParentalCatalogs()
        catalogs = ParentalCatalogs(graph.catalogs.services().toSection(), graph.catalogs.categories().toSection())
    }
    val actions = remember(model) {
        object : ParentalActions {
            override fun refresh() { model.refresh() }
            override fun setToggle(toggle: ParentalToggle, on: Boolean) = model.edit(
                apply = { it.copy(toggles = it.toggles + (toggle.wire to on)) },
                send = { setParental(it, toggle.wire, on) },
            )
            override fun setItem(kind: ParentalKind, id: String, added: Boolean) = model.edit(
                apply = { control ->
                    control.withItems(kind) { list ->
                        list.filterNot { it.id == id } + if (added) listOf(ParentalItem(id, active = true, recreation = false, website = null)) else emptyList()
                    }
                },
                send = { profile ->
                    when (kind) {
                        ParentalKind.Services -> if (added) addService(profile, id) else removeService(profile, id)
                        ParentalKind.Categories -> if (added) addCategory(profile, id) else removeCategory(profile, id)
                    }
                },
            )
            override fun updateItem(kind: ParentalKind, id: String, active: Boolean?, recreation: Boolean?) = model.edit(
                apply = { control ->
                    control.withItems(kind) { list ->
                        list.map { if (it.id == id) it.copy(active = active ?: it.active, recreation = recreation ?: it.recreation) else it }
                    }
                },
                send = { profile ->
                    when (kind) {
                        ParentalKind.Services -> updateService(profile, id, active, recreation)
                        ParentalKind.Categories -> updateCategory(profile, id, active, recreation)
                    }
                },
            )
            override fun setDay(day: Weekday, window: RecreationWindow?) {
                val current = model.state.value.shown.valueOrNull ?: return
                val schedule = current.recreation.withDay(day, window, fallbackTimezone = ZoneId.systemDefault().id)
                model.edit(apply = { it.withRecreation(schedule) }, send = { setRecreation(it, schedule) })
            }
            override fun loadCatalogs() {
                if (catalogs.services !is Section.Ready || catalogs.categories !is Section.Ready) request++
            }
            override fun failureShown(id: Long) { model.failureShown(id) }
        }
    }
    ParentalScreen(state, catalogs, actions, modifier)
}

@Composable
fun ParentalScreen(
    state: EditState<ParentalControl>,
    catalogs: ParentalCatalogs,
    actions: ParentalActions,
    modifier: Modifier = Modifier,
) {
    val canEdit = LocalCanEdit.current
    var picker by rememberSaveable { mutableStateOf<ParentalKind?>(null) }
    var editing by rememberSaveable { mutableStateOf<Weekday?>(null) }
    ResourceContent(state, actions::refresh, actions::failureShown, modifier) { control ->
        GroupHeading(stringResource(R.string.parental_options), icon = Icons.Outlined.Tune)
        ListGroup {
            ParentalToggle.entries.forEach { toggle ->
                ToggleRow(stringResource(toggle.title), stringResource(toggle.body), control.toggles[toggle.wire] == true, canEdit, toggle.icon) {
                    actions.setToggle(toggle, it)
                }
            }
        }
        ParentalKind.entries.forEach { kind ->
            GroupHeading(
                stringResource(if (kind == ParentalKind.Services) R.string.parental_services else R.string.parental_categories),
                icon = if (kind == ParentalKind.Services) Icons.Outlined.Apps else Icons.Outlined.Category,
            )
            Explanation(stringResource(if (kind == ParentalKind.Services) R.string.parental_services_body else R.string.parental_categories_body))
            val items = control.items(kind)
            if (items.isEmpty()) Explanation(stringResource(R.string.parental_none))
            if (items.isNotEmpty()) ListGroup { items.forEach { item -> ItemRow(kind, item, canEdit, actions) } }
            AddButton(stringResource(if (kind == ParentalKind.Services) R.string.parental_services_add else R.string.parental_categories_add), canEdit) {
                actions.loadCatalogs()
                picker = kind
            }
        }
        Schedule(control, canEdit) { editing = it }

        picker?.let { kind ->
            val catalog = if (kind == ParentalKind.Services) catalogs.services else catalogs.categories
            CatalogPicker(
                title = stringResource(if (kind == ParentalKind.Services) R.string.parental_services_add else R.string.parental_categories_add),
                searchLabel = stringResource(if (kind == ParentalKind.Services) R.string.parental_services_search else R.string.parental_categories_search),
                catalog = catalog.mapItems { PickerItem(it.id, itemName(kind, it.id), leading = { ParentalIcon(kind, it.id) }) },
                selected = control.items(kind).map { it.id }.toSet(),
                onToggle = { id, on -> actions.setItem(kind, id, on) },
                onRetry = actions::loadCatalogs,
                onDismiss = { picker = null },
            )
        }
        editing?.let { day ->
            DayDialog(
                day = day,
                current = control.recreation.days[day],
                isLast = control.recreation.days.keys == setOf(day),
                onSave = { actions.setDay(day, it) },
                onDismiss = { editing = null },
            )
        }
    }
}

/** A service's own favicon, or a category's glyph, so rows read at a glance. */
@Composable
private fun ParentalIcon(kind: ParentalKind, id: String) {
    if (kind == ParentalKind.Services) DomainIcon(CatalogNames.serviceDomain(id), size = 28.dp)
    else Icon(categoryIcon(id), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ItemRow(kind: ParentalKind, item: ParentalItem, canEdit: Boolean, actions: ParentalActions) {
    val name = itemName(kind, item.id)
    val undo = LocalUndo.current
    val removed = stringResource(R.string.removed_item, name)
    val recreationLabel = stringResource(R.string.parental_recreation_flag)
    ListItem(
        leadingContent = { ParentalIcon(kind, item.id) },
        supportingContent = {
            FilterChip(
                selected = item.recreation,
                onClick = { actions.updateItem(kind, item.id, recreation = !item.recreation) },
                enabled = canEdit,
                // The short label fits beside the switch; TalkBack hears the full one.
                label = { Text(stringResource(R.string.parental_recreation), maxLines = 1) },
                leadingIcon = { Icon(if (item.recreation) Icons.Filled.Check else Icons.Outlined.Schedule, contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) },
                modifier = Modifier.semantics { contentDescription = recreationLabel },
            )
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val blocked = stringResource(R.string.parental_blocked, name)
                if (!canEdit) {
                    StateText(item.active)
                } else {
                    Switch(
                        checked = item.active,
                        onCheckedChange = { actions.updateItem(kind, item.id, active = it) },
                        thumbContent = { SwitchThumb(item.active) },
                        modifier = Modifier.semantics { contentDescription = blocked },
                    )
                    IconButton(onClick = {
                        actions.setItem(kind, item.id, added = false)
                        undo(removed) {
                            // Adding back starts blocked and outside recreation time, so restore both.
                            actions.setItem(kind, item.id, added = true)
                            if (!item.active || item.recreation) actions.updateItem(kind, item.id, active = item.active, recreation = item.recreation)
                        }
                    }) {
                        Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.privacy_remove, name))
                    }
                }
            }
        },
    ) { Text(name) }
}

@Composable
private fun Schedule(control: ParentalControl, canEdit: Boolean, onEdit: (Weekday) -> Unit) {
    val schedule = control.recreation
    GroupHeading(stringResource(R.string.parental_recreation), icon = Icons.Outlined.Schedule)
    Explanation(stringResource(R.string.parental_recreation_body))
    if (schedule.unreadable.isNotEmpty()) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
        ) {
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Outlined.Info, contentDescription = null)
                Text(stringResource(R.string.parental_recreation_unreadable), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    val locale = LocalConfiguration.current.locales[0]
    // A pill per day shows the week at a glance. Filled days have a window. Tap one to set it.
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Weekday.entries.forEach { day ->
            val on = schedule.days[day] != null
            val name = day.dayOfWeek.getDisplayName(TextStyle.FULL, locale)
            val state = stringResource(if (on) R.string.parental_day_on else R.string.parental_day_off)
            Surface(
                shape = CircleShape,
                color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = { onEdit(day) },
                enabled = canEdit,
                modifier = Modifier.size(44.dp).semantics { contentDescription = "$name, $state" },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(day.dayOfWeek.getDisplayName(TextStyle.NARROW, locale), style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
    // Days with a window list their hours below, so the times stay readable.
    val set = Weekday.entries.filter { schedule.days[it] != null || it in schedule.unreadable }
    if (set.isNotEmpty()) {
        ListGroup {
            set.forEach { day ->
                val window = schedule.days[day]
                val text = when {
                    window != null -> stringResource(R.string.parental_recreation_window, timeText(window.start, false), timeText(window.end, true))
                    else -> stringResource(R.string.parental_recreation_elsewhere)
                }
                ListItem(
                    leadingContent = { Icon(Icons.Outlined.Event, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                    supportingContent = { Text(text) },
                    modifier = if (canEdit) Modifier.clickable(role = Role.Button) { onEdit(day) } else Modifier,
                ) { Text(day.dayOfWeek.getDisplayName(TextStyle.FULL, locale)) }
            }
        }
    } else {
        Explanation(stringResource(R.string.parental_recreation_empty))
    }
    schedule.timezone?.let { Explanation(stringResource(R.string.parental_recreation_zone, it)) }
}

/** Picks a day's window from the 30-minute steps the API keeps (section 9.3). */
@Composable
private fun DayDialog(day: Weekday, current: RecreationWindow?, isLast: Boolean, onSave: (RecreationWindow?) -> Unit, onDismiss: () -> Unit) {
    var start by rememberSaveable { mutableIntStateOf(current?.start?.minuteOfDay ?: (18 * 60)) }
    var end by rememberSaveable { mutableIntStateOf(current?.end?.minuteOfDay ?: (20 * 60)) }
    var confirmLast by rememberSaveable { mutableStateOf(false) }
    val startTime = RecreationTime.choices.first { it.minuteOfDay == start }
    val endTime = RecreationTime.choices.first { it.minuteOfDay == end }
    val window = RecreationWindow.of(startTime, endTime).valueOrNull()
    if (confirmLast) {
        AlertDialog(
            onDismissRequest = { confirmLast = false },
            title = { Text(stringResource(R.string.parental_last_day_title)) },
            text = { Text(stringResource(R.string.parental_last_day_body)) },
            confirmButton = {
                TextButton(onClick = {
                    onSave(null)
                    onDismiss()
                }) { Text(stringResource(R.string.parental_remove_day)) }
            },
            dismissButton = { TextButton(onClick = { confirmLast = false }) { Text(stringResource(R.string.cancel)) } },
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(day.dayOfWeek.getDisplayName(TextStyle.FULL, LocalConfiguration.current.locales[0])) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TimeMenu(stringResource(R.string.parental_start), startTime, RecreationTime.choices, endOfDay = false) { start = it.minuteOfDay }
                TimeMenu(stringResource(R.string.parental_end), endTime, RecreationTime.choices.drop(1) + RecreationTime.MIDNIGHT, endOfDay = true) { end = it.minuteOfDay }
                if (window == null) {
                    Text(stringResource(R.string.parental_end_before_start), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(window)
                onDismiss()
            }, enabled = window != null) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            Row {
                if (current != null) {
                    TextButton(onClick = {
                        if (isLast) {
                            confirmLast = true
                        } else {
                            onSave(null)
                            onDismiss()
                        }
                    }) { Text(stringResource(R.string.parental_remove_day)) }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        },
    )
}

@Composable
private fun TimeMenu(label: String, value: RecreationTime, choices: List<RecreationTime>, endOfDay: Boolean, onPick: (RecreationTime) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val text = timeText(value, endOfDay)
    Box {
        OutlinedTextField(
            value = text,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
            modifier = Modifier.fillMaxWidth(),
        )
        // The read-only field takes no taps of its own, so a transparent layer opens the menu.
        Box(
            Modifier
                .matchParentSize()
                .clickable(role = Role.DropdownList, onClickLabel = label) { open = true }
                .semantics { contentDescription = "$label, $text" },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.heightIn(max = 320.dp)) {
            choices.forEach { time ->
                DropdownMenuItem(text = { Text(timeText(time, endOfDay)) }, onClick = {
                    onPick(time)
                    open = false
                })
            }
        }
    }
}

/** A time in the device's format. Midnight as an end reads "End of day". */
@Composable
private fun timeText(time: RecreationTime, endOfDay: Boolean): String {
    if (endOfDay && time == RecreationTime.MIDNIGHT) return stringResource(R.string.parental_end_of_day)
    val formatter = remember { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT) }
    return formatter.format(LocalTime.of(time.minuteOfDay / 60, time.minuteOfDay % 60))
}

private val Weekday.dayOfWeek: DayOfWeek get() = DayOfWeek.valueOf(name.uppercase())

@Composable
private fun itemName(kind: ParentalKind, id: String): String = when (kind) {
    ParentalKind.Services -> CatalogNames.service(id)
    ParentalKind.Categories -> categoryName(id)?.let { stringResource(it) } ?: CatalogNames.readable(id)
}

@StringRes
private fun categoryName(id: String): Int? = when (id) {
    "porn" -> R.string.cat_porn
    "gambling" -> R.string.cat_gambling
    "dating" -> R.string.cat_dating
    "piracy" -> R.string.cat_piracy
    "mixed-content-platforms" -> R.string.cat_mixed_content_platforms
    "gaming" -> R.string.cat_gaming
    "social-networks" -> R.string.cat_social_networks
    "remote-access-tools" -> R.string.cat_remote_access_tools
    "video-streaming" -> R.string.cat_video_streaming
    "messaging" -> R.string.cat_messaging
    "ai-assistants" -> R.string.cat_ai_assistants
    else -> null
}

private val ParentalToggle.title: Int
    get() = when (this) {
        ParentalToggle.SafeSearch -> R.string.parental_safeSearch
        ParentalToggle.YoutubeRestrictedMode -> R.string.parental_youtubeRestrictedMode
        ParentalToggle.BlockBypass -> R.string.parental_blockBypass
    }

private val ParentalToggle.body: Int
    get() = when (this) {
        ParentalToggle.SafeSearch -> R.string.parental_safeSearch_body
        ParentalToggle.YoutubeRestrictedMode -> R.string.parental_youtubeRestrictedMode_body
        ParentalToggle.BlockBypass -> R.string.parental_blockBypass_body
    }

private val ParentalToggle.icon: ImageVector
    get() = when (this) {
        ParentalToggle.SafeSearch -> Icons.AutoMirrored.Outlined.ManageSearch
        ParentalToggle.YoutubeRestrictedMode -> Icons.Outlined.SmartDisplay
        ParentalToggle.BlockBypass -> Icons.Outlined.VpnKeyOff
    }
