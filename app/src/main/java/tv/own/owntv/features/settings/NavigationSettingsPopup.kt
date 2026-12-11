package tv.own.owntv.features.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.tv.material3.Text
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import tv.own.owntv.R
import tv.own.owntv.core.nav.MainSection
import tv.own.owntv.core.settings.SettingsRepository.NavHideAfter
import tv.own.owntv.core.settings.SettingsRepository.NavLength
import tv.own.owntv.core.settings.SettingsRepository.NavMenuMode
import tv.own.owntv.core.settings.SettingsRepository.NavSize
import tv.own.owntv.core.settings.SettingsRepository.NavStyle
import tv.own.owntv.ui.components.OwnTVIcon
import tv.own.owntv.ui.stage.StagePopup
import tv.own.owntv.ui.stage.StagePopupDivider
import tv.own.owntv.ui.stage.StagePopupOption
import tv.own.owntv.ui.stage.StagePopupRadio
import tv.own.owntv.ui.stage.StagePill
import tv.own.owntv.ui.theme.StageColors
import tv.own.owntv.ui.theme.mpx
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.animateColorAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/**
 * Settings › Layout › Navigation: Floating or Docked as radio rows, then Menu labels (see [MenuLabels]), the rail's
 * Size and Length (Docked + Compact adds Widen on focus), Menu items (Dynamic / Static; Static lists the sections as toggles) and, for Floating
 * only, the hide delay. OK on a value row steps to its next choice.
 */
@Composable
fun NavigationSettingsPopup(
    style: NavStyle,
    onStyle: (NavStyle) -> Unit,
    size: NavSize,
    onSize: (NavSize) -> Unit,
    length: NavLength,
    onLength: (NavLength) -> Unit,
    widen: NavSize?,
    onWiden: (NavSize?) -> Unit,
    hideAfterMs: Int,
    onHideAfterMs: (Int) -> Unit,
    menuMode: NavMenuMode,
    onMenuMode: (NavMenuMode) -> Unit,
    hiddenSections: Set<MainSection>,
    navOrder: List<MainSection>,
    onMoveSection: (MainSection, Int) -> Unit,
    onSectionHidden: (MainSection, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val first = remember { FocusRequester() }
    val prefs = org.koin.compose.koinInject<tv.own.owntv.core.settings.SettingsRepository>()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val moreDelay by prefs.tvMoreHideSeconds.collectAsStateWithLifecycle(0)
    val liveDelay by prefs.tvLiveFullscreenSeconds.collectAsStateWithLifecycle(0)
    val overflow by prefs.tvNavLabelOverflow.collectAsStateWithLifecycle(tv.own.owntv.core.settings.SettingsRepository.TvNavLabelOverflow.ELLIPSIS)
    val delays = listOf(0, 3, 5, 10, 15, 30)
    var choice by remember { mutableStateOf<NavigationChoice?>(null) }
    var returnFocus by remember { mutableStateOf<FocusRequester?>(null) }
    val choiceFocus = remember { FocusRequester() }
    val rowFocus = remember { List(9) { FocusRequester() } }
    fun closeChoice() { choice = null }
    fun <T> choose(title: String, values: List<T>, labels: List<String>, current: T, row: Int, apply: (T) -> Unit) {
        returnFocus = rowFocus[row]
        choice = NavigationChoice(title, labels, values.indexOf(current).coerceAtLeast(0)) { index ->
            apply(values[index]); closeChoice()
        }
    }
    var recentlyMoved by remember { mutableStateOf<MainSection?>(null) }
    LaunchedEffect(recentlyMoved) {
        if (recentlyMoved != null) {
            kotlinx.coroutines.delay(850)
            recentlyMoved = null
        }
    }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
    BackHandler { if (choice != null) closeChoice() else onDismiss() }
    LaunchedEffect(choice) {
        androidx.compose.runtime.withFrameNanos { }
        androidx.compose.runtime.withFrameNanos { }
        if (choice != null) runCatching { choiceFocus.requestFocus() }
        else returnFocus?.let { runCatching { it.requestFocus() }; returnFocus = null }
    }
    val locale = LocalConfiguration.current.locales[0]
    val eyebrow = stringResource(
        R.string.settings_breadcrumb_eyebrow,
        stringResource(R.string.settings_title),
        stringResource(R.string.settings_group_layout),
    ).uppercase(locale)
    val styles = listOf(
        NavStyle.FLOATING to (R.string.settings_nav_floating to R.string.settings_nav_floating_desc),
        NavStyle.DOCKED to (R.string.settings_nav_docked to R.string.settings_nav_docked_desc),
    )

    val picker = choice
    StagePopup(onDismiss = { if (choice != null) closeChoice() else onDismiss() }, title = picker?.title ?: stringResource(R.string.settings_navigation), eyebrow = eyebrow) {
        if (picker != null) {
            picker.labels.forEachIndexed { index, label ->
                StagePopupOption(title = label, onClick = { picker.apply(index) },
                    modifier = if (index == picker.selected) Modifier.focusRequester(choiceFocus) else Modifier,
                    leading = { focused -> StagePopupRadio(on = index == picker.selected, focused = focused) })
            }
        } else {
        styles.forEachIndexed { i, (value, text) ->
            StagePopupOption(
                title = stringResource(text.first),
                subtitle = stringResource(text.second),
                onClick = { onStyle(value) },
                modifier = if (i == 0) Modifier.focusRequester(first) else Modifier,
                leading = { focused -> StagePopupRadio(on = value == style, focused = focused) },
            )
        }
        StagePopupDivider()
        val labelChoices = MenuLabels.choicesFor(style)
        val labelNames = labelChoices.map { stringResource(it.labelRes) }
        val currentLabels = MenuLabels.of(style, size, widen)
        val labelsTitle = stringResource(R.string.settings_nav_menu_labels)
        StagePopupOption(title = labelsTitle, subtitle = stringResource(R.string.settings_nav_menu_labels_desc),
            value = stringResource(currentLabels.labelRes), modifier = Modifier.focusRequester(rowFocus[0]),
            onClick = { choose(labelsTitle, labelChoices, labelNames, currentLabels, 0) { picked ->
                val rail = MenuLabels.apply(picked, style, size, widen)
                onSize(rail.size); onWiden(rail.widen)
            } })
        val sizes = NavSize.entries
        val sizeNames = sizes.map { stringResource(it.labelRes) }
        val sizeTitle = stringResource(R.string.settings_size)
        StagePopupOption(title = sizeTitle, subtitle = stringResource(R.string.settings_nav_size_desc),
            value = stringResource(size.labelRes), modifier = Modifier.focusRequester(rowFocus[1]),
            onClick = { choose(sizeTitle, sizes, sizeNames, size, 1, onSize) })
        val lengths = listOf(NavLength.FIT, NavLength.FULL)
        val lengthNames = listOf(stringResource(R.string.settings_nav_length_fit), stringResource(R.string.settings_nav_length_full))
        val lengthTitle = stringResource(R.string.settings_nav_length)
        StagePopupOption(title = lengthTitle, subtitle = stringResource(R.string.settings_nav_length_desc),
            value = lengthNames[lengths.indexOf(length)], modifier = Modifier.focusRequester(rowFocus[2]),
            onClick = { choose(lengthTitle, lengths, lengthNames, length, 2, onLength) })
        if (style == NavStyle.DOCKED && size == NavSize.COMPACT) {
            val widths = listOf(null, NavSize.NORMAL, NavSize.WIDE, NavSize.EXTRA_WIDE)
            val widthNames = widths.map { it?.let { value -> stringResource(value.labelRes) } ?: stringResource(R.string.common_off) }
            val widthTitle = stringResource(R.string.settings_nav_widen)
            StagePopupOption(title = widthTitle, subtitle = stringResource(R.string.settings_nav_widen_desc),
                value = widthNames[widths.indexOf(widen).coerceAtLeast(0)], modifier = Modifier.focusRequester(rowFocus[3]),
                onClick = { choose(widthTitle, widths, widthNames, widen, 3, onWiden) })
        }
        val overflowChoices = tv.own.owntv.core.settings.SettingsRepository.TvNavLabelOverflow.entries
        val overflowNames = listOf(stringResource(R.string.tv_nav_overflow_ellipsis), stringResource(R.string.tv_nav_overflow_shrink),
            stringResource(R.string.tv_nav_overflow_expand), stringResource(R.string.tv_nav_overflow_marquee))
        val overflowTitle = stringResource(R.string.tv_nav_label_overflow)
        StagePopupOption(title = overflowTitle, value = overflowNames[overflow.ordinal], modifier = Modifier.focusRequester(rowFocus[4]),
            onClick = { choose(overflowTitle, overflowChoices, overflowNames, overflow, 4) { scope.launch { prefs.setTvNavLabelOverflow(it) } } })
        val delayNames = delays.map { if (it == 0) stringResource(R.string.common_off) else pluralStringResource(R.plurals.settings_nav_hide_after_seconds, it, it) }
        val moreTitle = stringResource(R.string.tv_more_hide)
        StagePopupOption(title = moreTitle, subtitle = stringResource(R.string.tv_more_hide_desc),
            value = delayNames[delays.indexOf(moreDelay).coerceAtLeast(0)], modifier = Modifier.focusRequester(rowFocus[5]),
            onClick = { choose(moreTitle, delays, delayNames, moreDelay, 5) { scope.launch { prefs.setTvMoreHideSeconds(it) } } })
        val liveTitle = stringResource(R.string.tv_live_auto_fullscreen)
        StagePopupOption(title = liveTitle, subtitle = stringResource(R.string.tv_live_auto_fullscreen_desc),
            value = delayNames[delays.indexOf(liveDelay).coerceAtLeast(0)], modifier = Modifier.focusRequester(rowFocus[6]),
            onClick = { choose(liveTitle, delays, delayNames, liveDelay, 6) { scope.launch { prefs.setTvLiveFullscreenSeconds(it) } } })
        val static = menuMode == NavMenuMode.STATIC
        val menuTitle = stringResource(R.string.settings_nav_menu_items)
        val modes = listOf(NavMenuMode.DYNAMIC, NavMenuMode.STATIC)
        val modeNames = listOf(stringResource(R.string.settings_dynamic), stringResource(R.string.settings_static))
        StagePopupOption(title = menuTitle, subtitle = stringResource(R.string.settings_nav_menu_items_desc),
            value = modeNames[modes.indexOf(menuMode)], modifier = Modifier.focusRequester(rowFocus[7]),
            onClick = { choose(menuTitle, modes, modeNames, menuMode, 7, onMenuMode) })
        // A TV remote has no touch drag. The focused item lifts via StagePill;
        // after an arrow moves it, its card stays highlighted briefly.
        // Dynamic retains the developer's original content-based order.
        if (static) {
            Text(
                stringResource(R.string.dispatcharr_nav_reorder_title),
                modifier = Modifier.padding(start = 61.mpx, top = 8.mpx, bottom = 9.mpx),
            )
            Column(Modifier.padding(start = 61.mpx, end = 22.mpx, bottom = 14.mpx),
                verticalArrangement = Arrangement.spacedBy(8.mpx)) {
                navOrder.forEachIndexed { index, section ->
                    val visible = section !in hiddenSections
                    val toggleable = section != MainSection.HOME
                    val icon = MenuSections.firstOrNull { it.first == section }?.second ?: OwnTVIcon.GRID
                    val active = recentlyMoved == section
                    val tint by animateColorAsState(
                        targetValue = if (active) Color(0x3643B5A0) else Color.Transparent,
                        label = section.name,
                    )
                    Row(
                        modifier = Modifier
                            .background(tint, RoundedCornerShape(15.mpx))
                            .padding(4.mpx),
                        horizontalArrangement = Arrangement.spacedBy(9.mpx),
                    ) {
                        StagePill(
                            text = stringResource(section.labelRes),
                            onClick = { if (toggleable) onSectionHidden(section, visible) },
                            icon = icon,
                            trailingIcon = if (visible) OwnTVIcon.CHECK else OwnTVIcon.EYE_OFF,
                            enabled = toggleable,
                            dimmed = !visible,
                            highlighted = active,
                            modifier = Modifier.weight(1f),
                        )
                        StagePill(
                            text = stringResource(R.string.dispatcharr_nav_move_up),
                            onClick = { recentlyMoved = section; onMoveSection(section, -1) },
                            icon = OwnTVIcon.CHEVRON_UP,
                            enabled = index > 0,
                        )
                        StagePill(
                            text = stringResource(R.string.dispatcharr_nav_move_down),
                            onClick = { recentlyMoved = section; onMoveSection(section, 1) },
                            icon = OwnTVIcon.CHEVRON_DOWN,
                            enabled = index < navOrder.lastIndex,
                        )
                    }
                }
            }
        }
        if (style == NavStyle.FLOATING) {
            val choices = NavHideAfter.CHOICES_MS
            val names = choices.map { ms ->
                if (ms < 1000) stringResource(R.string.settings_nav_hide_after_half)
                else pluralStringResource(R.plurals.settings_nav_hide_after_seconds, ms / 1000, ms / 1000)
            }
            val title = stringResource(R.string.settings_nav_hide_after)
            StagePopupOption(title = title, subtitle = stringResource(R.string.settings_nav_hide_after_desc),
                value = names[choices.indexOf(hideAfterMs).coerceAtLeast(0)], modifier = Modifier.focusRequester(rowFocus[8]),
                onClick = { choose(title, choices, names, hideAfterMs, 8, onHideAfterMs) },
                leading = { OwnTVIcon(OwnTVIcon.CLOCK, StageColors.Text, Modifier.size(21.mpx)) },
            )
        }
        }
    }
}

private data class NavigationChoice(val title: String, val labels: List<String>, val selected: Int, val apply: (Int) -> Unit)

private val MenuSections = listOf(
    MainSection.HOME to OwnTVIcon.HOME,
    MainSection.LIVE_TV to OwnTVIcon.LIVE_TV,
    MainSection.SPORTS to OwnTVIcon.SPORTS,
    MainSection.EPG to OwnTVIcon.EPG,
    MainSection.MOVIES to OwnTVIcon.MOVIES,
    MainSection.SERIES to OwnTVIcon.SERIES,
    MainSection.DOWNLOADS to OwnTVIcon.DOWNLOADS,
    MainSection.RECORDINGS to OwnTVIcon.REC,
)

internal val NavSize.labelRes: Int
    get() = when (this) {
        NavSize.COMPACT -> R.string.settings_nav_size_compact
        NavSize.NORMAL -> R.string.settings_nav_size_normal
        NavSize.WIDE -> R.string.settings_nav_size_wide
        NavSize.EXTRA_WIDE -> R.string.settings_nav_size_extra_wide
    }
