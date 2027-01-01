package com.singam.lionlibrary.presentation.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.singam.lionlibrary.R
import com.singam.lionlibrary.data.remote.GitHubAvatarCache
import com.singam.lionlibrary.domain.model.DataError
import com.singam.lionlibrary.domain.model.DoubleTapSeekDirection
import com.singam.lionlibrary.domain.model.DoubleTapSeekDuration
import com.singam.lionlibrary.domain.model.PlayerGesture
import com.singam.lionlibrary.domain.model.ScanOutcome
import com.singam.lionlibrary.presentation.components.ApiKeyField
import com.singam.lionlibrary.presentation.components.PageHeading
import com.singam.lionlibrary.presentation.components.SubtitleKeyForm
import com.singam.lionlibrary.presentation.components.repeatOnHold
import com.singam.lionlibrary.presentation.navigation.LocalFloatingNavigationInset
import com.singam.lionlibrary.presentation.navigation.bottomNavItems
import com.singam.lionlibrary.ui.theme.LionLayout
import com.singam.lionlibrary.ui.theme.LionLibraryTheme
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.withContext
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

@Composable
fun SettingsRoot(
    snackbarHostState: SnackbarHostState,
    onOpenLink: (String) -> Unit,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    var notices by remember { mutableStateOf<List<LicenseNotice>>(emptyList()) }
    LaunchedEffect(context, resources) {
        notices =
            withContext(Dispatchers.IO) {
                listOf(
                        R.string.license_notices to "THIRD_PARTY_NOTICES.md",
                        R.string.license_apache to "licenses/Apache-2.0.txt",
                        R.string.license_vlc to "licenses/LGPL-2.1.txt",
                        R.string.license_font to "licenses/Inter-OFL.txt",
                        R.string.license_anime_subtitle_font to "licenses/Arimo-OFL.txt",
                        R.string.license_roboto_subtitle_font to "licenses/Roboto-OFL.txt",
                    )
                    .map { (title, path) ->
                        LicenseNotice(
                            resources.getString(title),
                            context.assets.open(path).bufferedReader().use { it.readText() },
                        )
                    }
            }
    }
    fun pickFolder(uri: Uri?, selected: (String) -> SettingsAction) {
        if (uri == null) return
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        } catch (_: SecurityException) {
            viewModel.onAction(SettingsAction.PlatformFailure(DataError.PERMISSION))
            return
        }
        viewModel.onAction(selected(uri.toString()))
    }
    val movies =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            pickFolder(uri) { SettingsAction.OnMoviesFolderSelected(it) }
        }
    val shows =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            pickFolder(uri) { SettingsAction.OnShowsFolderSelected(it) }
        }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is SettingsEvent.ShowSnackbar ->
                    snackbarHostState.showSnackbar(event.message.resolve(context))
            }
        }
    }
    SettingsScreen(
        state = state,
        onAction = viewModel::onAction,
        onMovies = { movies.launch(null) },
        onShows = { shows.launch(null) },
        notices = notices,
        jayacharanAvatar = creatorAvatar(154444571L, R.drawable.github_jayacharanr),
        nisithAvatar = creatorAvatar(163893487L, R.drawable.github_nisomsom),
        onOpenLink = onOpenLink,
    )
}

@Composable
private fun creatorAvatar(userId: Long, @DrawableRes fallback: Int): Painter {
    val cache = koinInject<GitHubAvatarCache>()
    val avatar by
        remember(cache, userId) { cache.load(userId) }
            .collectAsStateWithLifecycle(
                initialValue = null,
                minActiveState = Lifecycle.State.RESUMED,
            )
    return avatar?.let { remember(it) { BitmapPainter(it.asImageBitmap()) } }
        ?: painterResource(fallback)
}

data class LicenseNotice(val title: String, val text: String)

@Composable
fun SettingsScreen(
    state: SettingsState,
    onAction: (SettingsAction) -> Unit,
    onMovies: () -> Unit,
    onShows: () -> Unit,
    modifier: Modifier = Modifier,
    notices: List<LicenseNotice> = emptyList(),
    onOpenLink: (String) -> Unit = {},
    jayacharanAvatar: Painter = painterResource(R.drawable.github_jayacharanr),
    nisithAvatar: Painter = painterResource(R.drawable.github_nisomsom),
) {
    var selectedNotice by remember { mutableStateOf<LicenseNotice?>(null) }
    var showCredits by remember { mutableStateOf(false) }
    var showScanNetworkHelp by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
            )
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = LocalFloatingNavigationInset.current + 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(
            Modifier.widthIn(max = 640.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PageHeading(stringResource(R.string.settings))
            SettingsSection(stringResource(R.string.library_folders)) {
                FolderSetting(
                    stringResource(R.string.movies_folder),
                    state.moviesFolderUri,
                    onMovies,
                )
                FolderSetting(stringResource(R.string.shows_folder), state.showsFolderUri, onShows)
            }
            SettingsSection(
                title = stringResource(R.string.scan_library),
                headerAction = {
                    IconButton(onClick = { showScanNetworkHelp = !showScanNetworkHelp }) {
                        Icon(
                            Icons.Outlined.Info,
                            contentDescription =
                                stringResource(
                                    if (showScanNetworkHelp) R.string.hide_scan_network_help
                                    else R.string.show_scan_network_help
                                ),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            ) {
                if (showScanNetworkHelp) {
                    Text(
                        stringResource(R.string.scan_network_help),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (state.isScanning) {
                    val progress = state.scanProgress
                    if (
                        progress != null &&
                            progress.total > 0 &&
                            progress.processed < progress.total
                    ) {
                        LinearProgressIndicator(
                            progress = { progress.processed.toFloat() / progress.total },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            progress.currentFile,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(
                            stringResource(R.string.recovering_artwork),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    OutlinedButton(onClick = { onAction(SettingsAction.OnCancelScan) }) {
                        Text(stringResource(R.string.cancel_scan))
                    }
                } else {
                    Button(
                        onClick = { onAction(SettingsAction.OnScanLibrary) },
                        modifier = Modifier.fillMaxWidth(),
                        enabled =
                            state.hasTmdbApiKey &&
                                (state.moviesFolderUri.isNotBlank() ||
                                    state.showsFolderUri.isNotBlank()),
                    ) {
                        Text(stringResource(R.string.scan_library))
                    }
                }
                if (
                    !state.isScanning &&
                        state.scanRun.summary.outcome == ScanOutcome.PERMISSION_REVOKED
                )
                    Text(
                        stringResource(R.string.scan_folder_unavailable),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                if (state.lastScanTime > 0)
                    Text(
                        stringResource(
                            R.string.last_scan,
                            DateFormat.getDateTimeInstance().format(Date(state.lastScanTime)),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
            }
            SettingsSection(stringResource(R.string.playback)) {
                PlaybackSetting(
                    stringResource(R.string.force_vlc),
                    state.forceLibVlc,
                    { onAction(SettingsAction.OnForceLibVlcToggle(it)) },
                    enabled = !state.forceExternalPlayer,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                PlaybackSetting(
                    stringResource(R.string.force_external),
                    state.forceExternalPlayer,
                    { onAction(SettingsAction.OnForceExternalPlayerToggle(it)) },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                PlaybackSetting(
                    stringResource(R.string.online_skip_times),
                    state.onlineSkipTimes,
                    { onAction(SettingsAction.OnOnlineSkipTimesToggle(it)) },
                    description = stringResource(R.string.online_skip_times_description),
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                PlaybackSetting(
                    stringResource(R.string.show_chapters),
                    state.showChapters,
                    { onAction(SettingsAction.OnShowChaptersToggle(it)) },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                PlaybackSetting(
                    stringResource(R.string.max_player_brightness),
                    state.maxPlayerBrightness,
                    { onAction(SettingsAction.OnMaxPlayerBrightnessToggle(it)) },
                )
            }
            SettingsSection(stringResource(R.string.player_gestures)) {
                PlaybackSetting(
                    stringResource(R.string.double_tap_to_seek_backward),
                    state.playerGestures.doubleTapSeekBackward,
                    {
                        onAction(
                            SettingsAction.OnPlayerGestureToggle(
                                PlayerGesture.DOUBLE_TAP_SEEK_BACKWARD,
                                it,
                            )
                        )
                    },
                )
                DoubleTapDurationSlider(
                    label = stringResource(R.string.double_tap_backward_duration),
                    duration = state.playerGestures.doubleTapBackwardDuration,
                    enabled = state.playerGestures.doubleTapSeekBackward,
                    onChange = {
                        onAction(
                            SettingsAction.OnDoubleTapSeekDurationChange(
                                DoubleTapSeekDirection.BACKWARD,
                                it,
                            )
                        )
                    },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                PlaybackSetting(
                    stringResource(R.string.double_tap_to_seek_forward),
                    state.playerGestures.doubleTapSeekForward,
                    {
                        onAction(
                            SettingsAction.OnPlayerGestureToggle(
                                PlayerGesture.DOUBLE_TAP_SEEK_FORWARD,
                                it,
                            )
                        )
                    },
                )
                DoubleTapDurationSlider(
                    label = stringResource(R.string.double_tap_forward_duration),
                    duration = state.playerGestures.doubleTapForwardDuration,
                    enabled = state.playerGestures.doubleTapSeekForward,
                    onChange = {
                        onAction(
                            SettingsAction.OnDoubleTapSeekDurationChange(
                                DoubleTapSeekDirection.FORWARD,
                                it,
                            )
                        )
                    },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                PlaybackSetting(
                    stringResource(R.string.hold_for_double_speed),
                    state.playerGestures.holdForDoubleSpeed,
                    {
                        onAction(
                            SettingsAction.OnPlayerGestureToggle(
                                PlayerGesture.HOLD_FOR_DOUBLE_SPEED,
                                it,
                            )
                        )
                    },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                PlaybackSetting(
                    stringResource(R.string.swipe_to_seek),
                    state.playerGestures.swipeSeek,
                    {
                        onAction(SettingsAction.OnPlayerGestureToggle(PlayerGesture.SWIPE_SEEK, it))
                    },
                    description = stringResource(R.string.swipe_seek_description),
                )
            }
            SettingsSection(stringResource(R.string.appearance)) {
                // Tablets never fly the poster (banner hero and crossfade in every orientation),
                // so the switch is greyed out there; the saved choice is kept for phones.
                val posterAnimationAvailable = !LionLayout.isTablet
                PlaybackSetting(
                    stringResource(R.string.poster_animation),
                    state.posterTransitions && posterAnimationAvailable,
                    { onAction(SettingsAction.OnPosterTransitionsToggle(it)) },
                    enabled = posterAnimationAvailable,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                PlaybackSetting(
                    stringResource(R.string.details_blur),
                    state.detailsBlur,
                    { onAction(SettingsAction.OnDetailsBlurToggle(it)) },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Surface(
                    onClick = { onAction(SettingsAction.OpenNavigation) },
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(R.string.navigation_items),
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                        )
                    }
                }
            }
            SettingsSection(stringResource(R.string.api_key)) {
                // Keep edits in memory. Loading, saving and removing a key can replace the field.
                val key =
                    remember(state.apiKeyLoaded, state.hasCustomTmdbApiKey, state.keyChecking) {
                        TextFieldState(state.apiKeyInput)
                    }
                val dispatch by rememberUpdatedState(onAction)
                LaunchedEffect(key) {
                    snapshotFlow { key.text.toString() }
                        .drop(1)
                        .collect {
                            dispatch(SettingsAction.OnApiKeyInputChange(it))
                        }
                }
                ApiKeyField(
                    key,
                    stringResource(R.string.custom_tmdb_api_key),
                    enabled = state.apiKeyLoaded && !state.keyChecking,
                )
                val keyStatus =
                    when {
                        state.isApiKeySaved ->
                            if (state.keyVerified) R.string.key_verified
                            else R.string.key_unverified
                        state.apiKeyLoaded &&
                            state.hasBundledTmdbApiKey &&
                            !state.hasCustomTmdbApiKey -> R.string.using_bundled_tmdb_key
                        else -> null
                    }
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (keyStatus != null)
                        Text(
                            stringResource(keyStatus),
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    Button(
                        onClick = { onAction(SettingsAction.OnSaveApiKey) },
                        enabled =
                            state.apiKeyLoaded &&
                                !state.keyChecking &&
                                state.apiKeyInput.isNotBlank(),
                    ) {
                        Text(stringResource(R.string.save_key))
                    }
                }
                if (state.hasCustomTmdbApiKey) {
                    TextButton(
                        onClick = {
                            onAction(SettingsAction.OnRemoveApiKey)
                        },
                        enabled = !state.keyChecking,
                    ) {
                        Text(stringResource(R.string.remove_custom_tmdb_key))
                    }
                }
                if (state.keyChecking) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            SettingsSection(stringResource(R.string.subtitle_key_settings)) {
                SubtitleKeyForm(
                    configured = state.subtitleKeyConfigured == true,
                    enabled = state.subtitleKeyConfigured != null && !state.savingSubtitleKey,
                    onSave = { onAction(SettingsAction.OnSaveSubtitleKey(it)) },
                )
                if (state.savingSubtitleKey) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            OutlinedButton(
                onClick = { onAction(SettingsAction.OnClearHistoryClick) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.clear_history))
            }
            TextButton(onClick = { showCredits = true }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.about))
            }
            SettingsSection(stringResource(R.string.creators)) {
                FilledTonalButton(
                    onClick = { onOpenLink("https://github.com/NISomSOM/LionLibrary") },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.StarOutline, null, Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text(stringResource(R.string.star_lionlibrary))
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CreatorButton(
                        name = "Jayacharan",
                        handle = "JayacharanR",
                        avatar = jayacharanAvatar,
                        onOpenLink = onOpenLink,
                        modifier = Modifier.weight(1f),
                    )
                    CreatorButton(
                        name = "Nisith",
                        handle = "NISomSOM",
                        avatar = nisithAvatar,
                        onOpenLink = onOpenLink,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
    state.navDraft?.let { hidden ->
        val dismiss = { onAction(SettingsAction.DismissNavigation) }
        AlertDialog(
            onDismissRequest = dismiss,
            title = { Text(stringResource(R.string.navigation_items)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(stringResource(R.string.navigation_help))
                    bottomNavItems.forEach { item ->
                        val key = item.key
                        val checked = key == null || key !in hidden
                        Row(
                            Modifier.fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .toggleable(
                                    value = checked,
                                    enabled = key != null,
                                    role = Role.Checkbox,
                                    onValueChange = {
                                        if (key != null)
                                            onAction(SettingsAction.ToggleNavigation(key))
                                    },
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked, onCheckedChange = null, enabled = key != null)
                            Spacer(Modifier.width(12.dp))
                            Text(stringResource(item.label))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { onAction(SettingsAction.SaveNavigation) }) {
                    Text(stringResource(R.string.navigation_save))
                }
            },
            dismissButton = {
                TextButton(onClick = dismiss) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
    if (state.showClearHistoryDialog)
        AlertDialog(
            onDismissRequest = { onAction(SettingsAction.OnDismissClearHistoryDialog) },
            title = { Text(stringResource(R.string.clear_history)) },
            text = { Text(stringResource(R.string.clear_history_help)) },
            confirmButton = {
                TextButton(onClick = { onAction(SettingsAction.OnConfirmClearHistory) }) {
                    Text(stringResource(R.string.clear_history))
                }
            },
            dismissButton = {
                TextButton(onClick = { onAction(SettingsAction.OnDismissClearHistoryDialog) }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    if (showCredits)
        AlertDialog(
            onDismissRequest = { showCredits = false },
            title = { Text(stringResource(R.string.about)) },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(stringResource(R.string.privacy_summary))
                    Image(
                        painter = painterResource(R.drawable.tmdb_logo),
                        contentDescription = stringResource(R.string.tmdb_logo_description),
                        modifier = Modifier.width(180.dp).height(24.dp),
                    )
                    Text(stringResource(R.string.tmdb_attribution))
                    Text(stringResource(R.string.skip_times_attribution))
                    Text(stringResource(R.string.third_party_credits))
                    notices.forEach { notice ->
                        TextButton(
                            onClick = {
                                selectedNotice = notice
                                showCredits = false
                            }
                        ) {
                            Text(notice.title)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCredits = false }) {
                    Text(stringResource(R.string.close))
                }
            },
        )
    selectedNotice?.let { notice ->
        AlertDialog(
            onDismissRequest = { selectedNotice = null },
            title = { Text(notice.title) },
            text = {
                Text(
                    notice.text,
                    modifier =
                        Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        selectedNotice = null
                        showCredits = true
                    }
                ) {
                    Text(stringResource(R.string.close))
                }
            },
        )
    }
}

@Composable
private fun CreatorButton(
    name: String,
    handle: String,
    avatar: Painter,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(onClick = { onOpenLink("https://github.com/$handle") }, modifier = modifier) {
        Image(
            painter = avatar,
            contentDescription = null,
            modifier = Modifier.size(40.dp).clip(CircleShape),
        )
        Spacer(Modifier.width(12.dp))
        Column {
            Text(stringResource(R.string.follow_creator, name))
            Text(
                "@$handle",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    modifier: Modifier = Modifier,
    headerAction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(.5.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = .8.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                headerAction?.invoke()
            }
            content()
        }
    }
}

@Composable
private fun FolderSetting(
    title: String,
    uri: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            Modifier.heightIn(min = 64.dp).padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Outlined.Folder,
                        null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    if (uri.isBlank()) stringResource(R.string.choose_folder)
                    else Uri.decode(uri.substringAfterLast('/')).substringAfter(':'),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DoubleTapDurationSlider(
    label: String,
    duration: DoubleTapSeekDuration,
    enabled: Boolean,
    onChange: (DoubleTapSeekDuration) -> Unit,
) {
    var ticks by remember(duration, enabled) { mutableIntStateOf(duration.ticks) }
    val value = stringResource(R.string.double_tap_duration_seconds, ticks / 100.0)
    fun save(n: Int) {
        ticks = n.coerceIn(1, 12000)
        onChange(DoubleTapSeekDuration(ticks))
    }
    val tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else .45f)
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                stringResource(R.string.double_tap_duration),
                style = MaterialTheme.typography.bodySmall,
                color = tint,
            )
            Text(value, style = MaterialTheme.typography.bodySmall, color = tint)
        }
        val slider = remember { SliderState(trackRange = 0.01f..120f) }
        slider.value = ticks / 100f
        Slider(
            state = slider,
            onValueChange = { ticks = (it * 100).roundToInt().coerceIn(1, 12000) },
            onValueChangeFinished = { save(ticks) },
            enabled = enabled,
            modifier =
                Modifier.semantics {
                    contentDescription = label
                    stateDescription = value
                },
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val decrease = { save(ticks - 1) }
            TextButton(
                onClick = decrease,
                enabled = enabled && ticks > 1,
                modifier = Modifier.repeatOnHold(enabled && ticks > 1, decrease),
            ) {
                Text("−0.01")
            }
            TextButton(onClick = { save(1000) }, enabled = enabled) {
                Text(stringResource(R.string.ui_reset))
            }
            val increase = { save(ticks + 1) }
            TextButton(
                onClick = increase,
                enabled = enabled && ticks < 12000,
                modifier = Modifier.repeatOnHold(enabled && ticks < 12000, increase),
            ) {
                Text("+0.01")
            }
        }
    }
}

@Composable
private fun PlaybackSetting(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    description: String? = null,
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else .45f),
            )
            description?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color =
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(
                            alpha = if (enabled) 1f else .45f
                        ),
                )
            }
        }
        Switch(
            checked,
            onCheckedChange,
            enabled = enabled,
            modifier = Modifier.semantics { contentDescription = title },
        )
    }
}

@Preview(name = "Settings")
@Preview(name = "Large text", fontScale = 2f)
@Preview(name = "Tablet: poster animation unavailable", widthDp = 840, heightDp = 1200)
@Composable
private fun SettingsPreview() {
    LionLibraryTheme { SettingsScreen(SettingsState(), {}, {}, {}) }
}

@Preview(name = "Built-in TMDB key", widthDp = 360)
@Preview(name = "Built-in TMDB key, large text", widthDp = 360, fontScale = 2f)
@Composable
private fun SettingsBundledKeyPreview() {
    LionLibraryTheme {
        SettingsScreen(SettingsState(hasBundledTmdbApiKey = true), {}, {}, {})
    }
}

@Preview(name = "Scanning", widthDp = 840)
@Composable
private fun ScanPreview() {
    LionLibraryTheme { SettingsScreen(SettingsState(isScanning = true), {}, {}, {}) }
}

@Preview(name = "Confirmation")
@Composable
private fun ConfirmPreview() {
    LionLibraryTheme { SettingsScreen(SettingsState(showClearHistoryDialog = true), {}, {}, {}) }
}

@Preview(name = "Folder selected and playback overrides", fontScale = 2f)
@Composable
private fun SettingsRowsPreview() {

    LionLibraryTheme {
        Column(Modifier.padding(16.dp)) {
            FolderSetting("Movies folder", "content://fixture/Movies", {})

            PlaybackSetting("Force libVLC", true, {})

            PlaybackSetting("Force libVLC", false, {}, enabled = false)

            PlaybackSetting("Force external player", false, {})
        }
    }
}
