/*
 * KTLauncher, a Kotlin port of FLauncher
 * Copyright (C) 2021  Étienne Fesser
 * Copyright (C) 2026  KTLauncher contributors
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package app.matthieu.ktlauncher.ui.components

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.matthieu.ktlauncher.ui.home.VALIDATION_KEYS
import app.matthieu.ktlauncher.ui.theme.Swatch
import kotlinx.coroutines.launch

/** Background of a focused row or button in the panels. */
val FocusedBackground = Color.White.copy(alpha = 0.16f)

/** Requests the focus once the element is laid out, e.g. the first entry of a panel. */
@Composable
fun rememberInitialFocus(enabled: Boolean = true): FocusRequester {
    val requester = remember { FocusRequester() }
    LaunchedEffect(enabled) {
        if (enabled) {
            withFrameNanos { }
            runCatching { requester.requestFocus() }
        }
    }
    return requester
}

/**
 * Ignores the validation keys (OK, Enter) pressed before this window showed up. A remote repeats a
 * held key: when holding OK on an app opens its panel, the repeats and the release that follow
 * would otherwise click the entry focused in that panel ("Open"), launching the app.
 * Put it on the root of a dialog's content.
 */
@Composable
fun Modifier.ignoreKeysHeldBeforeShowing(): Modifier {
    val pressed = remember { HashSet<Int>() }
    return onPreviewKeyEvent { event ->
        val native = event.nativeKeyEvent
        if (native.keyCode !in VALIDATION_KEYS) return@onPreviewKeyEvent false
        when (native.action) {
            AndroidKeyEvent.ACTION_DOWN ->
                if (native.repeatCount == 0) {
                    pressed += native.keyCode
                    false
                } else {
                    native.keyCode !in pressed
                }

            AndroidKeyEvent.ACTION_UP -> !pressed.remove(native.keyCode)
            else -> false
        }
    }
}

/** Where the focus should go when the focused entry of a screen disappears (see [keepFocus]). */
interface FocusRestorer {
    /** The focused entry just went away: remember where it was, before anything else gets the focus. */
    fun onFocusLost()

    /** Moves the focus near the entry that went away; false if there is nothing better to focus. */
    fun restore(): Boolean
}

/**
 * Gives the focus back to this element's content when the focused entry disappears (an app hidden
 * or removed from its category...): with a remote, a screen without focus cannot be used any more.
 *
 * Moving around never takes the focus out of the content (it is a whole window), so losing it
 * means that the focused entry went away. [restorer] then moves the focus somewhere sensible, e.g.
 * to the neighbour of the removed entry, even if Compose already gave it to the first entry. If it
 * cannot and nothing has the focus, [fallback] gets it, by default the first entry of the content.
 */
@Composable
fun Modifier.keepFocus(restorer: FocusRestorer? = null, fallback: (() -> Unit)? = null): Modifier {
    val requester = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val currentRestorer by rememberUpdatedState(restorer)
    val currentFallback by rememberUpdatedState(fallback)
    val hasFocus = remember { booleanArrayOf(false) }
    return onFocusChanged { state ->
        val lost = hasFocus[0] && !state.hasFocus
        hasFocus[0] = state.hasFocus
        if (lost) {
            val lostRestorer = currentRestorer
            lostRestorer?.onFocusLost()
            scope.launch {
                // Let the content settle: the removed entry goes, the next page takes its focus...
                withFrameNanos { }
                withFrameNanos { }
                val restored = lostRestorer != null && runCatching { lostRestorer.restore() }.getOrDefault(false)
                if (!restored && !hasFocus[0]) {
                    runCatching { currentFallback?.invoke() ?: requester.requestFocus() }
                }
            }
        }
    }
        .focusRequester(requester)
        .focusGroup()
}

/**
 * Remembers which entry of some lists had the focus last, to give the focus to its neighbour when
 * that entry goes away. Entries are identified by a unique key, and lists by a group (several
 * lists can share one memory, like the categories of the home); [keysOf] gives the current keys
 * of the entries of a group, null if the group is gone.
 */
@Stable
class ListFocusMemory internal constructor(private val keysOf: State<(group: Any) -> List<Any>?>) : FocusRestorer {
    private val requesters = HashMap<Any, FocusRequester>()
    private var lastGroup: Any? = null
    private var lastIndex = -1
    private var lostGroup: Any? = null
    private var lostIndex = -1

    /** Put it on the element of the entry [key] that should get the focus back. */
    fun requester(key: Any): FocusRequester = requesters.getOrPut(key) { FocusRequester() }

    /** Tracks the focus of the entry at [index] of the list [group]. */
    fun track(group: Any, index: Int): Modifier = Modifier.onFocusChanged {
        if (it.hasFocus) {
            lastGroup = group
            lastIndex = index
        }
    }

    override fun onFocusLost() {
        lostGroup = lastGroup
        lostIndex = lastIndex
    }

    /** Focuses the entry now at the index of the one that went away (or the last of its list). */
    override fun restore(): Boolean {
        val group = lostGroup ?: return false
        lostGroup = null
        val keys = keysOf.value(group)?.takeIf { it.isNotEmpty() } ?: return false
        val key = keys[lostIndex.coerceIn(0, keys.lastIndex)]
        return runCatching { requester(key).requestFocus() }.getOrDefault(false)
    }
}

@Composable
fun rememberListFocusMemory(keysOf: (group: Any) -> List<Any>?): ListFocusMemory {
    val currentKeysOf = rememberUpdatedState(keysOf)
    return remember { ListFocusMemory(currentKeysOf) }
}

/** The restorers registered by the pages of a panel, the latest (the current page) first. */
class FocusRestorers : FocusRestorer {
    private val restorers = mutableListOf<FocusRestorer>()

    fun add(restorer: FocusRestorer) = restorers.add(restorer)
    fun remove(restorer: FocusRestorer) = restorers.remove(restorer)

    override fun onFocusLost() = restorers.forEach { it.onFocusLost() }
    override fun restore(): Boolean = restorers.asReversed().any { it.restore() }
}

val LocalFocusRestorers = compositionLocalOf<FocusRestorers?> { null }

/** Gives the enclosing panel a better place for the focus than its first entry, see [keepFocus]. */
@Composable
fun RestoreFocusWith(restorer: FocusRestorer) {
    val restorers = LocalFocusRestorers.current ?: return
    DisposableEffect(restorers, restorer) {
        restorers.add(restorer)
        onDispose { restorers.remove(restorer) }
    }
}

/**
 * A panel docked on the right of the screen, over the launcher, like FLauncher's
 * RightPanelDialog. Back and a tap outside dismiss it.
 */
@Composable
fun RightPanelDialog(
    onDismissRequest: () -> Unit,
    width: Dp = 250.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val restorers = remember { FocusRestorers() }
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .ignoreKeysHeldBeforeShowing()
                // A tap outside dismisses the panel; this area is not a focus stop for the remote.
                .focusProperties { canFocus = false }
                .clickable(interactionSource = null, indication = null, onClick = onDismissRequest),
            contentAlignment = Alignment.CenterEnd,
        ) {
            CompositionLocalProvider(LocalContentColor provides Color.White, LocalFocusRestorers provides restorers) {
                Column(
                    Modifier
                        .width(width)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.background)
                        // Swallow the taps inside the panel so that they do not dismiss it.
                        .focusProperties { canFocus = false }
                        .clickable(interactionSource = null, indication = null, onClick = {})
                        .padding(16.dp)
                        .keepFocus(restorers),
                    content = content,
                )
            }
        }
    }
}

@Composable
fun PanelTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleLarge,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth(),
    )
    PanelDivider()
}

@Composable
fun PanelDivider() {
    HorizontalDivider(Modifier.padding(vertical = 8.dp), color = Color.White.copy(alpha = 0.12f))
}

/** A focusable area that lights up when focused, the building block of the panel entries. */
@Composable
fun FocusableSurface(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(4.dp),
    focusedBorder: Boolean = false,
    color: Color = Color.Transparent,
    role: Role = Role.Button,
    content: @Composable BoxScope.(focused: Boolean) -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    Box(
        modifier
            .background(if (focused && !focusedBorder) FocusedBackground else color, shape)
            .then(if (focused && focusedBorder) Modifier.border(2.dp, Color.White, shape) else Modifier)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = role,
                onClick = onClick,
            ),
    ) {
        content(focused)
    }
}

/** Icon and label, the main entry of the panels (FLauncher's TextButton with a Row). */
@Composable
fun PanelButton(
    icon: ImageVector,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Color.White,
) {
    FocusableSurface(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = color)
            Spacer(Modifier.width(8.dp))
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = color,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Round icon button that shows its focus, for the trailing actions of a list entry. */
@Composable
fun PanelIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    // A disabled button stays focusable: disabling the focused one (the "move up" of a category
    // that reached the top) would otherwise leave the panel without focus.
    FocusableSurface(
        onClick = { if (enabled) onClick() },
        shape = RoundedCornerShape(50),
        modifier = modifier.semantics { if (!enabled) disabled() },
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            tint = if (enabled) Color.White else Color.White.copy(alpha = 0.3f),
            modifier = Modifier
                .padding(6.dp)
                .size(20.dp),
        )
    }
}

@Composable
fun SwitchRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit, subtitle: String? = null) {
    FocusableSurface(
        onClick = { onCheckedChange(!checked) },
        role = Role.Switch,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium)
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.7f))
                }
            }
            Spacer(Modifier.width(8.dp))
            // The whole row is the focusable control: the switch only shows the state.
            Switch(checked = checked, onCheckedChange = null)
        }
    }
}

/** A setting picked among a few values, through a drop-down menu (FLauncher's DropdownButton). */
@Composable
fun <T> ChoiceRow(
    title: String,
    value: T,
    options: List<T>,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        FocusableSurface(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                Text(title, style = MaterialTheme.typography.bodyMedium)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        label(value),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.weight(1f),
                    )
                    Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                }
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = Swatch.S300,
        ) {
            options.forEach { option ->
                val selected = option == value
                DropdownMenuItem(
                    text = { Text(label(option), style = MaterialTheme.typography.bodyMedium) },
                    trailingIcon = if (selected) {
                        { Icon(Icons.Default.Check, contentDescription = null) }
                    } else {
                        null
                    },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                    modifier = if (selected) Modifier.focusRequester(rememberInitialFocus()) else Modifier,
                )
            }
        }
    }
}

/** Vertical space between the entries of a panel. */
val PanelSpacing = Arrangement.spacedBy(2.dp)
