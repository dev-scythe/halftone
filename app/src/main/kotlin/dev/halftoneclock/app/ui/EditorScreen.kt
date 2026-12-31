package dev.halftoneclock.app.ui

import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.snapshotFlow
import android.provider.Settings
import kotlinx.coroutines.flow.first
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.foundation.shape.CircleShape
import dev.halftoneclock.app.HintPrefs
import dev.halftoneclock.renderer.HintWording
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import dev.halftoneclock.settings.Clock
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.halftoneclock.app.Look
import dev.halftoneclock.app.LookStore
import dev.halftoneclock.app.RenderEnvFactory
import dev.halftoneclock.renderer.ClockRenderer
import dev.halftoneclock.renderer.ColorRoleInfo
import dev.halftoneclock.renderer.FaceInfo
import dev.halftoneclock.renderer.FaceRegistry
import dev.halftoneclock.settings.ColorSpec
import dev.halftoneclock.settings.Container
import dev.halftoneclock.settings.Outline
import dev.halftoneclock.settings.Theme
import dev.halftoneclock.settings.ThemeCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val ThemeSaver: Saver<Theme, String> = Saver(
    save = { ThemeCodec.encode(it) },
    restore = { ThemeCodec.decode(it) },
)

private val SHAPE_LABELS = listOf("Widget size", "Square", "Wide", "Tall")
private val BACKDROP_LABELS = listOf("Dark", "Light", "Wallpaper")
private val TAB_TITLES = listOf("Faces", "Style", "Elements", "Backdrop", "Behavior")
private val TAB_ICONS = listOf(Icons.Filled.Star, Icons.Filled.Create, Icons.Filled.Add, Icons.Filled.Home, Icons.Filled.Settings)

/**
 * The settings screen for one widget: a live preview that stays in view, five tabs
 * (face gallery, style, extras, container, behavior) and a save bar.
 *
 * @param widgetDp the size of the widget being edited, in dp, as the launcher reports it
 */
@Composable
fun EditorScreen(initial: Theme, widgetDp: Pair<Int, Int>, widgetId: Int = 0, onSave: (Theme) -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var theme by rememberSaveable(stateSaver = ThemeSaver) { mutableStateOf(initial) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var shapeIndex by rememberSaveable { mutableIntStateOf(0) }
    var backdrop by rememberSaveable { mutableIntStateOf(2) }
    var imageNonce by rememberSaveable { mutableIntStateOf(0) }
    var imageShift by rememberSaveable { mutableFloatStateOf(0.5f) }

    // What each face looked like when this widget was last saved, and when it was entered in this session.
    val baselines = remember { HashMap<String, Clock>().apply { putAll(initial.faces); put(initial.clock.face, initial.clock) } }
    val entry = remember { HashMap<String, Clock>().apply { putAll(baselines) } }
    var pendingFace by remember { mutableStateOf<Pair<FaceInfo, String>?>(null) }
    var showSaveLook by remember { mutableStateOf(false) }
    var appliedLookId by rememberSaveable { mutableStateOf("") }
    var looksRevision by remember { mutableStateOf(0) }
    val snackbar = remember { SnackbarHostState() }
    var fixResult by remember { mutableStateOf<Theme?>(null) }
    var dismissedIds by remember { mutableStateOf(HintPrefs.dismissed(context, widgetId)) }
    // The preview has two sizes, chosen with the button on its corner; the choice is kept for next time.
    val editorPrefs = remember { context.getSharedPreferences("editor_prefs", android.content.Context.MODE_PRIVATE) }
    var compactPreview by remember { mutableStateOf(editorPrefs.getBoolean("compact_preview", false)) }
    val setCompact: (Boolean) -> Unit = { value ->
        compactPreview = value
        editorPrefs.edit().putBoolean("compact_preview", value).apply()
    }
    var sliderDragging by remember { mutableStateOf(false) }
    var openHintId by remember { mutableStateOf<String?>(null) }
    var floating by remember { mutableStateOf<Hint?>(null) }
    var showLooks by remember { mutableStateOf(false) }
    var looksVersion by remember { mutableStateOf(0) }
    var managingLook by remember { mutableStateOf<Look?>(null) }
    val looks = remember(looksVersion, looksRevision) { LookStore.all(context) }
    // With animations turned off in the phone's settings, nothing in the editor slides or fades.
    val reduceMotion = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    // Every tab remembers how far it was scrolled.
    val scrollStates = listOf(rememberScrollState(), rememberScrollState(), rememberScrollState(), rememberScrollState(), rememberScrollState())
    val jumpTargets = remember { List(TAB_TITLES.size) { JumpTargets() } }

    // Undo stays on offer only while nothing else has been changed since the fix.
    LaunchedEffect(theme) {
        val after = fixResult
        if (after != null && theme != after) {
            snackbar.currentSnackbarData?.dismiss()
            fixResult = null
        }
    }

    // Bottom sheets open below the preview, so the whole widget stays visible.
    val density = LocalDensity.current
    val statusBar = with(density) { WindowInsets.statusBars.getTop(this).toDp() }
    val shapeDp = previewDp(shapeIndex, widgetDp)
    val sheetMax = (LocalConfiguration.current.screenHeightDp.dp - statusBar - previewHeightDp(shapeDp.second).dp - 24.dp)
        .coerceAtLeast(240.dp)

    fun enter(face: FaceInfo, variant: String, base: Theme) {
        val remembered = base.faces[face.id]
        val next = if (remembered != null) {
            base.copy(clock = remembered.copy(face = face.id, variant = variant), faces = base.faces - face.id)
        } else {
            ThemeEdits.withFace(base, face, variant)
        }
        entry[face.id] = next.clock
        theme = next
    }

    /** The theme with the current face stored: as it is now ([keep]) or as it was last saved. */
    fun leave(keep: Boolean): Theme {
        val cur = theme.clock
        val stored: Clock? = if (keep) cur else baselines[cur.face]
        return theme.copy(faces = if (stored != null) theme.faces + (cur.face to stored) else theme.faces - cur.face)
    }

    fun pickFace(face: FaceInfo, variant: String) {
        if (theme.clock.face == face.id) {
            theme = ThemeEdits.withFace(theme, face, variant)
            return
        }
        val dirty = entry[theme.clock.face]?.let { it != theme.clock } ?: false
        when {
            !dirty || theme.behavior.faceSwitch == "keep" -> enter(face, variant, leave(true))
            theme.behavior.faceSwitch == "discard" -> enter(face, variant, leave(false))
            else -> pendingFace = face to variant
        }
    }

    val image = remember(imageNonce) { PreviewBackdrop.load(context)?.let { trimSystemBars(it) } }
    val wallpaperLight = remember(image) {
        if (image != null) PreviewBackdrop.isLight(image) else RenderEnvFactory.detectLightWallpaper(context)
    }
    val light = when (backdrop) {
        0 -> false
        1 -> true
        else -> wallpaperLight
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) { PreviewBackdrop.saveFrom(context, uri) }
                if (ok) {
                    imageNonce++
                    backdrop = 2
                }
            }
        }
    }
    val pickImage = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    CompositionLocalProvider(LocalSheetHeight provides sheetMax) {
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancel") }
                    Button(onClick = { onSave(theme) }, modifier = Modifier.weight(1f)) { Text("Save") }
                }
            }
        },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            val reporter0 = remember { ClockRenderer() }
            val (rw0, rh0) = previewDp(shapeIndex, widgetDp)
            val report0 = remember(theme, rw0, rh0, light) {
                reporter0.report(theme, rw0 * 2, rh0 * 2, RenderEnvFactory.create(context, light, 2f))
            }
            // How much a theme costs the clock at this size: lower is better. Used to check that a fix helps.
            val measure = remember(rw0, rh0, light) {
                val env = RenderEnvFactory.create(context, light, 2f)
                val score: (Theme) -> Float = { t ->
                    val r = reporter0.report(t, rw0 * 2, rh0 * 2, env, findCostliest = false)
                    r.hiddenElements.size + (if (r.ampmHidden) 1f else 0f) + r.shrink
                }
                score
            }

            // ---- hints
            val shrinkNote = remember(report0, theme, measure) { shrinkHint(report0, theme, measure) }
            val baseHints = remember(report0, theme, widgetDp, shrinkNote) {
                previewHints(report0, theme, widgetDp) +
                    listOfNotNull(shrinkNote?.takeIf { report0.shrink >= HintWording.NOTICEABLE_SHRINK })
            }
            val listed = if (tab == TAB_ELEMENTS && shrinkNote != null && report0.shrink < HintWording.NOTICEABLE_SHRINK) {
                baseHints + shrinkNote
            } else {
                baseHints
            }
            val activeList = activeHints(listed, dismissedIds)
            val applyFix: (HintFix) -> Unit = { fix ->
                val before = theme
                val after = fix.change(before)
                theme = after
                fixResult = after
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    val result = snackbar.showSnackbar(fix.message, actionLabel = "Undo", duration = SnackbarDuration.Long)
                    if (result == SnackbarResult.ActionPerformed) theme = before
                }
            }

            for (i in jumpTargets.indices) {
                jumpTargets[i].onJump = { y -> scope.launch { scrollStates[i].animateScrollTo(y.roundToInt()) } }
            }

            // ---- a new hint floats over the list for a few seconds when the list is scrolled away from the cards
            val activeKeys = activeList.joinToString("|") { it.id + it.level.name }
            val seen = remember { HashSet<String>() }
            LaunchedEffect(activeKeys, tab) {
                val fresh = activeList.firstOrNull { (it.id + it.level.name) !in seen }
                activeList.forEach { seen.add(it.id + it.level.name) }
                val scrolledAway = scrollStates[tab].value > with(density) { 48.dp.toPx() }
                if (fresh != null && scrolledAway) {
                    try {
                        snapshotFlow { sliderDragging }.first { !it }
                        delay(900)
                        floating = fresh
                        delay(5000)
                    } finally {
                        if (floating?.id == fresh.id) floating = null
                    }
                }
            }

            PreviewPane(
                theme = theme,
                shapeIndex = shapeIndex,
                backdrop = backdrop,
                light = light,
                widgetDp = widgetDp,
                image = image,
                imageShift = imageShift,
                onShiftChange = { imageShift = it },
                onShape = { shapeIndex = it },
                onBackdrop = { backdrop = it },
                onPickImage = pickImage,
                compact = compactPreview,
                reduceMotion = reduceMotion,
                onToggleSize = { setCompact(!compactPreview) },
                badgeCount = activeList.size,
                badgeWarning = activeList.any { it.level == HintLevel.Warning },
                onBadge = { openHintId = activeList.firstOrNull()?.id },
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TAB_TITLES.forEachIndexed { index, title ->
                    val pointing = baseHints.filter { it.tab == index && (it.level == HintLevel.Warning || it.id !in dismissedIds) }
                    val on = tab == index
                    val bg by animateColorAsState(
                        if (on) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        label = "tabBackground",
                    )
                    val fg = if (on) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(bg)
                            .clickable { tab = index },
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box {
                            Icon(TAB_ICONS[index], contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
                            if (pointing.isNotEmpty()) {
                                val warn = pointing.any { it.level == HintLevel.Warning }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (warn) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary),
                                )
                            }
                        }
                        Text(
                            title,
                            maxLines = 1,
                            softWrap = false,
                            fontSize = 12.sp,
                            color = fg,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }

            val report = report0
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollStates[tab])
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 16.dp),
                ) {
                    CompositionLocalProvider(
                        LocalJumpTargets provides jumpTargets[tab],
                        LocalDragReporter provides { sliderDragging = it },
                    ) {
                        if (tab == 0) {
                            FacesBar(
                                lookCount = looks.size,
                                onLooks = { showLooks = true },
                                onSave = { showSaveLook = true },
                                onReset = {
                                    val face = FaceRegistry.faces.firstOrNull { it.id == theme.clock.face }
                                    if (face != null) {
                                        val c = theme.clock
                                        val fresh = face.onSelect(Clock(face = face.id, variant = c.variant))
                                        theme = theme.copy(
                                            clock = fresh.copy(
                                                dotColor = c.dotColor, markerColor = c.markerColor,
                                                textColor = c.textColor, font = c.font,
                                            ),
                                        )
                                    }
                                },
                            )
                        }
                        HintStack(
                            hints = listed,
                            dismissed = dismissedIds,
                            onFix = applyFix,
                            onDismiss = { h ->
                                HintPrefs.dismiss(context, widgetId, h.id)
                                dismissedIds = dismissedIds + h.id
                            },
                            onRestore = {
                                HintPrefs.restoreAll(context, widgetId)
                                dismissedIds = emptySet()
                            },
                            openId = openHintId,
                            onOpenId = { openHintId = it },
                            // Warnings show everywhere; a quiet note shows on the tab it is about (Faces when none).
                            visibleFor = { h -> h.level == HintLevel.Warning || (h.tab ?: 0) == tab },
                        )
                        when (tab) {
                            0 -> FacesTab(theme, light, onPick = { f, v -> pickFace(f, v) })
                            1 -> StyleTab(theme) { theme = it }
                            2 -> ExtrasTab(theme, report.hiddenElements, measure) { theme = it }
                            3 -> ContainerTab(theme) { theme = it }
                            else -> BehaviorTab(
                                theme = theme,
                                hasImage = image != null,
                                onPickImage = pickImage,
                                onClearImage = {
                                    PreviewBackdrop.clear(context)
                                    imageNonce++
                                },
                            ) { theme = it }
                        }
                    }
                }
                FloatingHintHost(
                    hint = floating,
                    reduceMotion = reduceMotion,
                    modifier = Modifier.align(Alignment.TopCenter).padding(horizontal = 16.dp, vertical = 8.dp),
                ) { card ->
                    openHintId = card.id
                    floating = null
                }
            }
        }
    }
    }

    if (showLooks) {
        LooksSheet(
            looks = looks,
            onApply = { look ->
                theme = look.theme.copy(faces = theme.faces)
                appliedLookId = look.id
                showLooks = false
            },
            onManage = { managingLook = it },
            onDismiss = { showLooks = false },
        )
    }
    managingLook?.let { look ->
        LookManageSheet(look, onChanged = { looksVersion++ }, onDismiss = { managingLook = null })
    }

    if (showSaveLook) {
        SaveLookSheet(
            theme = theme,
            appliedId = appliedLookId.ifEmpty { null },
            suggestedName = FaceRegistry.faces.firstOrNull { it.id == theme.clock.face }?.label ?: "My look",
            onSaved = {
                looksRevision++
                showSaveLook = false
            },
            onDismiss = { showSaveLook = false },
        )
    }

    pendingFace?.let { (face, variant) ->
        val name = FaceRegistry.faces.firstOrNull { it.id == theme.clock.face }?.label ?: "this face"
        FaceSwitchSheet(
            faceName = name,
            onKeep = { enter(face, variant, leave(true)); pendingFace = null },
            onDiscard = { enter(face, variant, leave(false)); pendingFace = null },
            onStay = { pendingFace = null },
        )
    }
}

/** Asks what to do with unsaved changes to a face before another face is chosen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FaceSwitchSheet(faceName: String, onKeep: () -> Unit, onDiscard: () -> Unit, onStay: () -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onStay, sheetState = state, scrimColor = Color.Transparent) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
        ) {
            Text("Keep your changes to $faceName?", style = MaterialTheme.typography.titleMedium)
            Text(
                "Kept changes are stored when you press Save. If you discard them, $faceName goes back to how it was when you last saved.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
            Button(onClick = onKeep, modifier = Modifier.padding(top = 16.dp).fillMaxWidth()) { Text("Keep changes") }
            OutlinedButton(onClick = onDiscard, modifier = Modifier.padding(top = 8.dp).fillMaxWidth()) { Text("Discard changes") }
            TextButton(onClick = onStay, modifier = Modifier.padding(top = 4.dp).fillMaxWidth()) { Text("Stay here") }
        }
    }
}

// ---------------------------------------------------------------- preview

/** The height of the small preview: room for two stacked buttons on its right edge. */
private const val COMPACT_PREVIEW_DP = 104

/** The height of the large preview card in dp for a widget of height [dh]. */
private fun previewHeightDp(dh: Int): Int = (dh + 40).coerceIn(176, 330)

/** The size in dp the preview is drawn at for the chosen shape. */
private fun previewDp(shapeIndex: Int, widgetDp: Pair<Int, Int>): Pair<Int, Int> = when (shapeIndex) {
    1 -> 160 to 160
    2 -> 320 to 160
    3 -> 160 to 320
    else -> widgetDp.first.coerceAtLeast(40) to widgetDp.second.coerceAtLeast(40)
}

/** Faces that are much wider than tall; they leave empty bands in a tall widget. */
internal fun isWideFace(theme: Theme): Boolean = theme.clock.face in WIDE_FACES

private val WIDE_FACES = setOf("segment", "dot-matrix", "halftone-digital", "flip")

/** Cuts the status bar and the dock off a phone-shaped screenshot so only the wallpaper area is left. */
private fun trimSystemBars(src: Bitmap): Bitmap {
    if (src.height < src.width * 1.5f) return src
    val top = (src.height * 0.05f).toInt()
    val bottom = (src.height * 0.14f).toInt()
    val h = src.height - top - bottom
    return if (h > 0) Bitmap.createBitmap(src, 0, top, src.width, h) else src
}

@Composable
private fun PreviewPane(
    theme: Theme,
    shapeIndex: Int,
    backdrop: Int,
    light: Boolean,
    widgetDp: Pair<Int, Int>,
    image: Bitmap?,
    imageShift: Float,
    onShiftChange: (Float) -> Unit,
    onShape: (Int) -> Unit,
    onBackdrop: (Int) -> Unit,
    onPickImage: () -> Unit,
    compact: Boolean = false,
    reduceMotion: Boolean = false,
    onToggleSize: () -> Unit = {},
    badgeCount: Int = 0,
    badgeWarning: Boolean = false,
    onBadge: () -> Unit = {},
) {
    val context = LocalContext.current
    val renderer = remember { ClockRenderer() }
    val wallpaperColors = remember { PreviewBackdrop.wallpaperColors(context) }

    // Redraws every 15 seconds so the preview time keeps moving.
    var tick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000)
            tick++
        }
    }

    // The preview is drawn at the real size in dp, so dot counts match what the widget will show.
    val (dw, dh) = previewDp(shapeIndex, widgetDp)
    val scale = min(2f, 1400f / max(dw, dh))
    val bitmap = remember(theme, dw, dh, light, tick) {
        renderer.render(
            theme,
            (dw * scale).roundToInt().coerceAtLeast(1),
            (dh * scale).roundToInt().coerceAtLeast(1),
            RenderEnvFactory.create(context, light, scale),
        )
    }

    val backdropModifier = when {
        backdrop == 0 -> Modifier.background(Color(0xFF262626))
        backdrop == 1 -> Modifier.background(Color(0xFFE8E4DA))
        image == null && wallpaperColors != null ->
            Modifier.background(Brush.verticalGradient(listOf(Color(wallpaperColors.first), Color(wallpaperColors.second))))
        image == null -> Modifier.background(Color(0xFF262626))
        else -> Modifier
    }

    // Tall for big widgets, so the clock can be shown at its real size, or a thin strip.
    val previewHeight = previewHeightDp(dh)
    val animatedHeight by animateDpAsState(
        targetValue = (if (compact) COMPACT_PREVIEW_DP else previewHeight).dp,
        animationSpec = if (reduceMotion) snap<Dp>() else tween<Dp>(220),
        label = "previewHeight",
    )
    // 1 at full height, 0 as a strip.
    val progress = ((animatedHeight.value - COMPACT_PREVIEW_DP) / (previewHeight - COMPACT_PREVIEW_DP).coerceAtLeast(1)).coerceIn(0f, 1f)
    val showPicture = backdrop == 2 && image != null

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .height(animatedHeight)
            .clip(RoundedCornerShape(24.dp))
            .then(backdropModifier),
        contentAlignment = Alignment.Center,
    ) {
        if (showPicture && image != null) {
            // The picture is shown at one dp per dp, like the real home screen, and can be dragged up and down
            // to put the clock over a different part of the wallpaper.
            val imageBitmap = remember(image) { image.asImageBitmap() }
            val currentShift by rememberUpdatedState(imageShift)
            val currentOnShift by rememberUpdatedState(onShiftChange)
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(image) {
                        detectVerticalDragGestures { _, dy ->
                            val k = image.width / size.width.toFloat()
                            val srcH = (size.height * k).toInt().coerceAtMost(image.height)
                            val travel = (image.height - srcH).toFloat()
                            if (travel > 0f) currentOnShift((currentShift - dy * k / travel).coerceIn(0f, 1f))
                        }
                    },
            ) {
                val k = image.width / size.width
                val srcH = (size.height * k).toInt().coerceAtMost(image.height).coerceAtLeast(1)
                val srcY = ((image.height - srcH) * imageShift).toInt().coerceAtLeast(0)
                drawImage(
                    imageBitmap,
                    srcOffset = IntOffset(0, srcY),
                    srcSize = IntSize(image.width, srcH),
                    dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                )
            }
        }

        // The clock at its real size, only shrunk when it would not fit.
        val availW = maxWidth - 24.dp
        val availH = (animatedHeight.value - 16f).dp
        val fit = min(1f, min(availW.value / dw, availH.value / dh))
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "Clock preview",
            contentScale = ContentScale.FillBounds,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = ((8f + 4f * progress) + ((availH.value - dh * fit) / 2f).coerceAtLeast(0f)).dp)
                .size((dw * fit).dp, (dh * fit).dp),
        )
        var hintVisible by remember { mutableStateOf(true) }
        LaunchedEffect(showPicture) {
            if (showPicture) {
                hintVisible = true
                delay(2500)
                hintVisible = false
            }
        }
        AnimatedVisibility(
            visible = showPicture && hintVisible && progress > 0.9f,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp),
        ) {
            Text(
                "Drag the picture to move it behind the clock",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f),
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
        // The controls sit on the edges so the middle is left to the clock: the hint count on the top left,
        // the menu and the size switch stacked on the right.
        var menuOpen by remember { mutableStateOf(false) }
        if (compact && badgeCount > 0) {
            HintBadge(count = badgeCount, warning = badgeWarning, modifier = Modifier.align(Alignment.TopStart).padding(6.dp), onClick = onBadge)
        }
        Column(
            modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box {
                PreviewControl("\u22EE", "Preview options") { menuOpen = true }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    Text("Widget size", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                    SHAPE_LABELS.forEachIndexed { i, label ->
                        DropdownMenuItem(
                            text = { Text(if (i == 0) "Same as the widget" else label) },
                            leadingIcon = { if (i == shapeIndex) Icon(Icons.Default.Check, contentDescription = "Selected") else Spacer(Modifier.size(24.dp)) },
                            onClick = { onShape(i); menuOpen = false },
                        )
                    }
                    Text("Behind the clock", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                    BACKDROP_LABELS.forEachIndexed { i, label ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            leadingIcon = { if (i == backdrop) Icon(Icons.Default.Check, contentDescription = "Selected") else Spacer(Modifier.size(24.dp)) },
                            onClick = { onBackdrop(i); menuOpen = false },
                        )
                    }
                    if (backdrop == 2 && image == null) {
                        DropdownMenuItem(text = { Text("Use a screenshot") }, onClick = { onPickImage(); menuOpen = false })
                    }
                }
            }
            PreviewControl(if (compact) "\u25BE" else "\u25B4", if (compact) "Show a larger preview" else "Show a smaller preview", onToggleSize)
        }
    }
}

/** A small round button drawn over the preview. */
@Composable
private fun PreviewControl(label: String, description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable(onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = Color.White, fontSize = 20.sp)
    }
}

// ---------------------------------------------------------------- faces

/**
 * The floating hint with its slide and fade. It is a function of its own so that the plain
 * AnimatedVisibility is used; inside the editor's Column the compiler would pick the Column version.
 */
@Composable
private fun FloatingHintHost(hint: Hint?, reduceMotion: Boolean, modifier: Modifier, onOpen: (Hint) -> Unit) {
    AnimatedVisibility(
        visible = hint != null,
        modifier = modifier,
        enter = if (reduceMotion) EnterTransition.None else slideInVertically { -it } + fadeIn(),
        exit = if (reduceMotion) ExitTransition.None else slideOutVertically { -it } + fadeOut(),
    ) {
        if (hint != null) FloatingHint(hint) { onOpen(hint) }
    }
}

/** A row of chips that scrolls the list to a card; shown once the tab has a few cards. */
@Composable
private fun JumpBar() {
    val targets = LocalJumpTargets.current ?: return
    val density = LocalDensity.current
    val names = targets.offsets.entries.sortedBy { it.value }.map { it.key }
    if (names.size < 4) return
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (name in names) {
            AssistChip(
                onClick = { targets.onJump((targets.offsets[name] ?: 0f) - with(density) { 8.dp.toPx() }) },
                label = { Text(name) },
            )
        }
    }
}

/** The row of tools at the top of the Faces list; it scrolls with the list. */
@Composable
private fun FacesBar(lookCount: Int, onLooks: () -> Unit, onSave: () -> Unit, onReset: () -> Unit) {
    val pad = PaddingValues(horizontal = 8.dp)
    Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(onClick = onLooks, contentPadding = pad, modifier = Modifier.weight(1.2f).heightIn(min = 48.dp)) {
            Text(if (lookCount > 0) "My Looks ($lookCount) \u25BE" else "My Looks \u25BE", maxLines = 1, softWrap = false)
        }
        OutlinedButton(onClick = onSave, contentPadding = pad, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
            Text("Save as look", maxLines = 1, softWrap = false)
        }
        OutlinedButton(onClick = onReset, contentPadding = pad, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
            Text("Reset face", maxLines = 1, softWrap = false)
        }
    }
}

/** The saved looks in a bottom sheet: tap to use one, press and hold to rename or delete it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LooksSheet(looks: List<Look>, onApply: (Look) -> Unit, onManage: (Look) -> Unit, onDismiss: () -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, scrimColor = Color.Transparent) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
        ) {
            Text("My Looks", style = MaterialTheme.typography.titleMedium)
            if (looks.isEmpty()) {
                Text(
                    "Nothing is saved yet. Use Save as look to keep how this widget looks now.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 8.dp),
                )
            } else {
                Text(
                    "Tap one to use it on this widget. Press and hold one to rename or delete it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Column(modifier = Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (row in looks.chunked(3)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (look in row) ThemeCard(look.theme, look.name, onLongClick = { onManage(look) }) { onApply(look) }
                        }
                    }
                }
            }
            TextButton(onClick = onDismiss, modifier = Modifier.padding(top = 8.dp).fillMaxWidth().heightIn(min = 48.dp)) { Text("Close") }
        }
    }
}

@Composable
private fun FacesTab(
    theme: Theme,
    light: Boolean,
    onPick: (FaceInfo, String) -> Unit,
) {
    val context = LocalContext.current
    val renderer = remember { ClockRenderer() }
    val env = remember(light) { RenderEnvFactory.create(context, light, 2f) }

    for (face in FaceRegistry.faces) {
        val customized = face.id in theme.faces || (theme.clock.face == face.id && run {
            val c = theme.clock
            val plain = face.onSelect(Clock(face = face.id, variant = c.variant)).copy(
                dotColor = c.dotColor, markerColor = c.markerColor, textColor = c.textColor, font = c.font,
            )
            plain != c
        })
        val kind = if (face.kind == "analog") "Analog" else "Digital"
        SettingsCard(face.label, subtitle = if (customized) "$kind  \u2022  Customized" else kind) {
            for (pair in face.variants.chunked(2)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    for (variant in pair) {
                        val selected = theme.clock.face == face.id && theme.clock.variant == variant.id
                        // Each thumbnail shows the variant's own look; only your colors and font carry over.
                        val own = ThemeEdits.fresh(face, variant.id)
                        val sample = own.copy(
                            container = null,
                            elements = emptyList(),
                            clock = own.clock.copy(
                                dotColor = theme.clock.dotColor,
                                markerColor = theme.clock.markerColor,
                                textColor = theme.clock.textColor,
                                font = theme.clock.font,
                            ),
                        )
                        val bitmap = remember(sample.clock, light) { renderer.render(sample, 320, 320, env) }
                        Box(modifier = Modifier.weight(1f)) {
                            FaceThumb(label = variant.label, selected = selected, image = bitmap, light = light) {
                                onPick(face, variant.id)
                            }
                        }
                    }
                    if (pair.size == 1) Box(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun FaceThumb(label: String, selected: Boolean, image: Bitmap, light: Boolean, onClick: () -> Unit) {
    val borderColor by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        label = "thumbBorder",
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(16.dp))
                .background(if (light) Color(0xFFE8E4DA) else Color(0xFF262626))
                .border(if (selected) 3.dp else 1.dp, borderColor, RoundedCornerShape(16.dp))
                .clickable(onClick = onClick)
                .padding(6.dp),
        ) {
            Image(
                bitmap = image.asImageBitmap(),
                contentDescription = label,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

// ---------------------------------------------------------------- style

private val LINKABLE_ROLES = setOf("dots", "markers", "hands", "text")
private val ALPHA_ROLES = setOf("dots", "markers", "card")

private fun roleColor(theme: Theme, role: String): ColorSpec {
    val c = theme.clock
    return when (role) {
        "dots" -> c.dotColor
        "markers" -> c.markerColor
        "hands" -> c.hands.minute.color
        "accent" -> c.accent
        "text" -> c.textColor
        else -> c.cardColor
    }
}

private fun withRole(theme: Theme, role: String, color: ColorSpec, linked: Boolean): Theme {
    if (linked && role in LINKABLE_ROLES) {
        var t = ThemeEdits.withInk(theme, ColorSpec(color.hex, theme.clock.dotColor.alpha))
        // Opacity belongs to one role only, even when the hue is shared.
        if (role == "dots") t = t.copy(clock = t.clock.copy(dotColor = t.clock.dotColor.copy(alpha = color.alpha)))
        if (role == "markers") t = t.copy(clock = t.clock.copy(markerColor = t.clock.markerColor.copy(alpha = color.alpha)))
        return t
    }
    val clock = theme.clock
    return theme.copy(
        clock = when (role) {
            "dots" -> clock.copy(dotColor = color)
            "markers" -> clock.copy(markerColor = color)
            "hands" -> {
                val solid = color.copy(alpha = 1f)
                val halo = if (ThemeEdits.isLight(color.hex)) "#000000" else "#FFFFFF"
                clock.copy(
                    hands = clock.hands.copy(
                        hour = clock.hands.hour.copy(color = solid),
                        minute = clock.hands.minute.copy(color = solid),
                        halo = clock.hands.halo.copy(hex = halo),
                    ),
                )
            }
            "accent" -> clock.copy(accent = color)
            "text" -> clock.copy(textColor = color)
            else -> clock.copy(cardColor = color)
        },
    )
}

private fun initiallyLinked(theme: Theme): Boolean {
    val c = theme.clock
    return c.dotColor.hex.equals(c.markerColor.hex, ignoreCase = true) &&
        c.dotColor.hex.equals(c.hands.minute.color.hex, ignoreCase = true) &&
        c.dotColor.hex.equals(c.textColor.hex, ignoreCase = true)
}

private fun resolutionOptions(face: FaceInfo): List<Pair<String, String>> {
    val base = listOf("auto" to "Auto", "low" to "Coarse", "medium" to "Medium", "high" to "Fine", "ultra" to "Ultra")
    return if (face.id == "dot-matrix") listOf("auto" to "Auto", "classic" to "Classic") + base.drop(1) else base
}

@Composable
private fun StyleTab(theme: Theme, onChange: (Theme) -> Unit) {
    val clock = theme.clock
    val face: FaceInfo = FaceRegistry.info(clock.face)
    val caps = face.capabilities
    var linked by rememberSaveable { mutableStateOf(initiallyLinked(theme)) }
    val systemColors = clock.useSystemColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val isFlip = "cards" in caps

    JumpBar()

    // With no container, Material You colors replace the ones set here. Say so, and offer a way out.
    val overridden = systemColors && theme.container == null && !isFlip

    val shown = buildSet {
        if ("markers" in caps) add("Hour markers")
        if ("hands" in caps) add("Hands")
        if ("segments" in caps) add("Segments")
        if ("ringWidth" in caps) add("Rings")
        if ("outline" in caps || "dialFill" in caps) add("Dial")
        if (caps.any { it.startsWith("dot") || it == "clarity" || it == "resolution" }) add("Dots")
    }
    // The card a color belongs to. A color whose card is not on this face stays in Colors.
    fun homeOf(role: ColorRoleInfo): String {
        val wanted = when {
            role.role == "hands" || role.label == "Center dot" -> "Hands"
            role.label == "Unlit segments" || role.label == "Lit segments" -> "Segments"
            role.label == "Minute ring" || role.label == "Hour ring" || role.label == "Time text" -> "Rings"
            role.label == "Outer ring" -> "Dial"
            role.role == "markers" -> "Hour markers"
            role.role == "dots" || role.label == "Colon" -> "Dots"
            else -> "Colors"
        }
        return if (wanted in shown) wanted else "Colors"
    }
    @Composable
    fun RoleRows(card: String, dim: Boolean = true) {
        val mine = face.colorRoles.filter { homeOf(it) == card }
        if (mine.isEmpty()) return
        Column(modifier = Modifier.alpha(if (overridden && dim) 0.45f else 1f)) {
            if (overridden && dim) {
                Text(
                    "Not used while Material You colors are on. See Colors.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            for (role in mine) {
                ColorRowSheet(
                    label = role.label,
                    hint = role.hint,
                    color = roleColor(theme, role.role),
                    showAlpha = role.role in ALPHA_ROLES,
                    onChange = { onChange(withRole(theme, role.role, it, linked)) },
                )
            }
        }
    }

    SettingsCard("Variant", collapsible = true) {
        ChipRow(
            options = face.variants.map { it.id to it.label },
            selected = clock.variant,
            onSelect = { onChange(ThemeEdits.withFace(theme, face, it)) },
        )
    }

    SettingsCard("Colors", collapsible = true, subtitle = "Pick a ready-made scheme. Each part's own color is in its card.") {
        if (overridden) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        "The clock is using your wallpaper colors (Material You), so your own colors are not used right now. " +
                            "With a container behind the clock your own colors always apply.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                    )
                    TextButton(
                        onClick = { onChange(theme.copy(clock = clock.copy(useSystemColors = false))) },
                    ) { Text("Use my own colors") }
                }
            }
        }
        Column(modifier = Modifier.alpha(if (overridden) 0.45f else 1f)) {
            val inkHex = if (isFlip) clock.textColor.hex else clock.dotColor.hex
            SchemeRow(
                schemes = if (isFlip) FlipSchemes else InkSchemes,
                isSelected = { s ->
                    inkHex.equals(s.ink, ignoreCase = true) &&
                        clock.accent.hex.equals(s.accent, ignoreCase = true) &&
                        (s.card == null || clock.cardColor.hex.equals(s.card, ignoreCase = true))
                },
                onPick = { s ->
                    var t = ThemeEdits.withInk(theme, ColorSpec(s.ink, clock.dotColor.alpha))
                    t = t.copy(clock = t.clock.copy(accent = ColorSpec(s.accent, clock.accent.alpha)))
                    if (s.card != null) t = t.copy(clock = t.clock.copy(cardColor = t.clock.cardColor.copy(hex = s.card)))
                    onChange(t)
                },
            )
            if (face.colorRoles.count { it.role in LINKABLE_ROLES } > 1) {
                SwitchRow(
                    title = "One color for everything",
                    subtitle = "Changing one of the colors below changes them all, except the center dot.",
                    checked = linked,
                    onChecked = { linked = it },
                )
            }
            RoleRows("Colors", dim = false)
        }
    }

    // Segment display settings.
    if ("segments" in caps) {
        SettingsCard("Segments", collapsible = true) {
            LabeledSlider("Thickness", clock.options.segThickness, 0.08f..0.3f, "%.0f%%".format(clock.options.segThickness * 100f), default = 0.16f) {
                onChange(theme.copy(clock = clock.copy(options = clock.options.copy(segThickness = it))))
            }
            LabeledSlider("Slant", clock.options.segSlant, 0f..0.4f, "%.0f%%".format(clock.options.segSlant * 250f), default = 0f) {
                onChange(theme.copy(clock = clock.copy(options = clock.options.copy(segSlant = it))))
            }
            if (clock.variant == "lcd") {
                LabeledSlider("Unlit segment strength", clock.options.ghost, 0f..1f, "%.0f%%".format(clock.options.ghost * 100f), default = 0.15f) {
                    onChange(theme.copy(clock = clock.copy(options = clock.options.copy(ghost = it))))
                }
            }
            RoleRows("Segments")
        }
    }

    if ("digitSize" in caps) {
        SettingsCard("Digit sizes", collapsible = true, subtitle = "Hours and minutes can have different sizes. They share a bottom line.") {
            val scale = clock.options.minuteScale
            val mode = when {
                scale in 0.95f..1.05f -> "equal"
                scale < 0.95f -> "bigHours"
                else -> "bigMinutes"
            }
            SegmentedRow(
                options = listOf("equal" to "Equal", "bigHours" to "Big hours", "bigMinutes" to "Big minutes"),
                selected = mode,
                onSelect = {
                    val v = when (it) { "bigHours" -> 0.6f; "bigMinutes" -> 1.4f; else -> 1f }
                    onChange(theme.copy(clock = clock.copy(options = clock.options.copy(minuteScale = v))))
                },
            )
            LabeledSlider("Minutes compared to hours", scale, 0.4f..1.6f, "%.0f%%".format(scale * 100f), default = 1f) {
                onChange(theme.copy(clock = clock.copy(options = clock.options.copy(minuteScale = it))))
            }
            Text("Colon between the numbers", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
            SegmentedRow(
                options = listOf("auto" to "Automatic", "always" to "Always", "never" to "Never"),
                selected = clock.options.colonMode,
                onSelect = { onChange(theme.copy(clock = clock.copy(options = clock.options.copy(colonMode = it)))) },
            )
            Text(
                "Automatic hides the colon when hours and minutes have different sizes, because the size already tells them apart.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }

    if ("rowGap" in caps && clock.variant != "inline") {
        SettingsCard("Row spacing", collapsible = true, subtitle = "The gap between the hours and the minutes when they are stacked.") {
            LabeledSlider(
                "Gap", clock.options.rowGap, 0.02f..0.16f,
                "%.0f%%".format(clock.options.rowGap * 100f), default = 0.06f,
            ) {
                onChange(theme.copy(clock = clock.copy(options = clock.options.copy(rowGap = it))))
            }
            Text(
                "Tight is 2%, Normal 6%, Airy 12% or more.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (face.id in MINUTE_COLOR_FACES) {
        SettingsCard("Minute color", collapsible = true, subtitle = "Give the minutes their own color.") {
            val own = clock.minuteColor
            SwitchRow(
                title = "Same color as the hours",
                checked = own == null,
                onChecked = {
                    val base = if (face.id == "flip") clock.textColor else clock.dotColor
                    onChange(theme.copy(clock = clock.copy(minuteColor = if (it) null else base.copy(hex = clock.accent.hex))))
                },
            )
            if (own != null) {
                ColorRowSheet(
                    label = "Minute color",
                    hint = "The color of the minute digits",
                    color = own,
                    showAlpha = true,
                    onChange = { onChange(theme.copy(clock = clock.copy(minuteColor = it))) },
                )
            }
        }
    }

    if ("outline" in caps || "dialFill" in caps) {
        SettingsCard("Dial", collapsible = true, subtitle = "The circle and the background behind the hands.") {
            if ("outline" in caps) {
                SwitchRow(
                    title = "Outline circle",
                    checked = clock.options.outline,
                    onChecked = { onChange(theme.copy(clock = clock.copy(options = clock.options.copy(outline = it)))) },
                )
            }
            if ("dialFill" in caps) {
                val fill = clock.dialFill
                SwitchRow(
                    title = "Solid background",
                    subtitle = "A filled disc behind the hands.",
                    checked = fill != null,
                    onChecked = {
                        onChange(theme.copy(clock = clock.copy(dialFill = if (it) ColorSpec("#1E1E1E", 0.85f) else null)))
                    },
                )
                if (fill != null) {
                    ColorRowSheet(
                        label = "Background color",
                        hint = "Fills the circle of the dial",
                        color = fill,
                        showAlpha = true,
                        onChange = { onChange(theme.copy(clock = clock.copy(dialFill = it))) },
                    )
                }
            }
            RoleRows("Dial")
        }
    }

    if ("markers" in caps) {
        SettingsCard("Hour markers", collapsible = true) {
            SegmentedRow(
                options = listOf("dots" to "Dots", "bars" to "Bars", "numerals" to "Numbers", "none" to "None"),
                selected = clock.markerStyle,
                onSelect = { onChange(theme.copy(clock = clock.copy(markerStyle = it))) },
            )
            if (clock.markerStyle != "none") {
                LabeledSlider("Opacity", clock.markerColor.alpha, 0.1f..1f, "%.0f%%".format(clock.markerColor.alpha * 100f), default = 1f) {
                    onChange(theme.copy(clock = clock.copy(markerColor = clock.markerColor.copy(alpha = it))))
                }
            }
            if ("markerOffset" in caps && clock.markerStyle != "none") {
                LabeledSlider(
                    "Distance from the edge", clock.options.markerOffset, -0.15f..0.05f,
                    "%+.0f%%".format(clock.options.markerOffset * 100f), default = 0f,
                ) {
                    onChange(theme.copy(clock = clock.copy(options = clock.options.copy(markerOffset = it))))
                }
                Text(
                    "Positive moves the markers outward, negative moves them toward the center.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            RoleRows("Hour markers")
        }
    }

    if ("hands" in caps) {
        SettingsCard("Hands", collapsible = true) {
            ChipRow(
                options = listOf("rounded" to "Rounded", "tapered" to "Tapered", "needle" to "Needle", "bar" to "Bar"),
                selected = clock.hands.style,
                onSelect = { onChange(theme.copy(clock = clock.copy(hands = clock.hands.copy(style = it)))) },
            )
            val thickness = ThemeEdits.handThickness(theme)
            LabeledSlider("Thickness", thickness, 0.5f..2.5f, "%.1f×".format(thickness), default = 1f) {
                onChange(ThemeEdits.withHandThickness(theme, it))
            }
            val outlineDefault = if (clock.face == "line-art") 0f else 0.55f
            LabeledSlider(
                "Outline strength",
                clock.hands.halo.alpha,
                0f..1f,
                "%.0f%%".format(clock.hands.halo.alpha * 100f),
                default = outlineDefault,
            ) {
                onChange(theme.copy(clock = clock.copy(hands = clock.hands.copy(halo = clock.hands.halo.copy(alpha = it)))))
            }
            Text(
                "The thin outline around hands and markers that keeps them readable on busy wallpapers.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            RoleRows("Hands")
        }
    }

    if ("ringWidth" in caps) {
        SettingsCard("Rings", collapsible = true) {
            LabeledSlider("Ring thickness", clock.options.ringWidth, 0.02f..0.12f, "%.1f%%".format(clock.options.ringWidth * 100f), default = 0.05f) {
                onChange(theme.copy(clock = clock.copy(options = clock.options.copy(ringWidth = it))))
            }
            RoleRows("Rings")
        }
    }

    if (caps.any { it.startsWith("dot") || it == "clarity" || it == "resolution" }) {
        SettingsCard("Dots", collapsible = true) {
            if ("dotShape" in caps) {
                ChipRow(
                    options = listOf("circle" to "Circle", "square" to "Square", "diamond" to "Diamond", "ring" to "Ring"),
                    selected = clock.options.dotShape,
                    onSelect = { onChange(theme.copy(clock = clock.copy(options = clock.options.copy(dotShape = it)))) },
                )
            }
            if ("resolution" in caps) {
                Text("Dot density", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
                ChipRow(
                    options = resolutionOptions(face),
                    selected = clock.options.resolution,
                    onSelect = { onChange(theme.copy(clock = clock.copy(options = clock.options.copy(resolution = it)))) },
                )
                Text(
                    "More dots keep the digits sharp on a big widget. Auto picks for you.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if ("dotSize" in caps) {
                LabeledSlider("Dot size", clock.options.dotSize, 0.5f..2f, "%.1f×".format(clock.options.dotSize), default = 1f) {
                    onChange(theme.copy(clock = clock.copy(options = clock.options.copy(dotSize = it))))
                }
            }
            if ("dotSpacing" in caps) {
                LabeledSlider("Dot spacing", clock.options.dotSpacing, 0.03f..0.1f, "%.0f%%".format(clock.options.dotSpacing * 100f), default = 0.045f) {
                    onChange(theme.copy(clock = clock.copy(options = clock.options.copy(dotSpacing = it))))
                }
            }
            if ("clarity" in caps) {
                LabeledSlider("Clarity (halftone to plain)", clock.options.clarity, 0f..1f, "%.0f%%".format(clock.options.clarity * 100f), default = 0.6f) {
                    onChange(theme.copy(clock = clock.copy(options = clock.options.copy(clarity = it))))
                }
            }
            if ("pattern" in caps && clock.options.pattern == "halftone") {
                LabeledSlider("Gradient strength", clock.options.gradient, 0f..1f, "%.0f%%".format(clock.options.gradient * 100f), default = 0.6f) {
                    onChange(theme.copy(clock = clock.copy(options = clock.options.copy(gradient = it))))
                }
                Text(
                    "How fast the dots shrink from the center to the edge. Higher is more dramatic.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val squareDots = if (face.id == "dot-matrix") clock.variant == "square" else clock.options.dotShape == "square"
            if ("cornerRounding" in caps && squareDots) {
                LabeledSlider("Round the corners", clock.options.cornerRounding, 0f..1f, "%.0f%%".format(clock.options.cornerRounding * 100f), default = 0f) {
                    onChange(theme.copy(clock = clock.copy(options = clock.options.copy(cornerRounding = it))))
                }
                Text(
                    "Rounds the outer corners of each digit, so the square dots look softer.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if ("pattern" in caps) {
                Text("Dot pattern", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
                PatternTiles(
                    options = listOf("halftone" to "Halftone", "sunflower" to "Sunflower", "grid" to "Square", "hex" to "Hex"),
                    selected = clock.options.pattern,
                    onSelect = { onChange(theme.copy(clock = clock.copy(options = clock.options.copy(pattern = it)))) },
                )
                Text(
                    "The dial is always a true circle. Halftone and Sunflower fit it exactly; Square and Hex fill the rim with Edge detail.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if ("edgeDetail" in caps && clock.options.pattern in setOf("grid", "hex")) {
                Text("Edge detail", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
                SegmentedRow(
                    options = listOf("0" to "Off", "1" to "Fine", "2" to "Finest"),
                    selected = clock.options.edgeDetail.toString(),
                    onSelect = { onChange(theme.copy(clock = clock.copy(options = clock.options.copy(edgeDetail = it.toInt())))) },
                )
                Text(
                    "Fills the stepped rim with smaller dots, keeping the grid.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if ("bgDots" in caps) {
                Text("Background dots", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
                ChipRow(
                    options = listOf("all" to "Everywhere", "fade" to "Fade out", "text" to "Near digits", "off" to "Off"),
                    selected = clock.options.bgDots,
                    onSelect = { onChange(theme.copy(clock = clock.copy(options = clock.options.copy(bgDots = it)))) },
                )
                Text(
                    "The faint dots behind the digits. They only show when Clarity is below 95%.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            RoleRows("Dots")
        }
    }

    if ("fade" in caps) {
        SettingsCard("Fade out", collapsible = true, subtitle = "Makes the dots fade away. The hour markers stay solid.") {
            LabeledSlider("Amount", clock.options.fadeOut, 0f..1f, "%.0f%%".format(clock.options.fadeOut * 100f), default = 0f) {
                onChange(theme.copy(clock = clock.copy(options = clock.options.copy(fadeOut = it))))
            }
            if (clock.options.fadeOut > 0.01f) {
                SegmentedRow(
                    options = listOf("edge" to "Edge", "direction" to "Side", "spot" to "Spot"),
                    selected = clock.options.fadeStyle,
                    onSelect = { onChange(theme.copy(clock = clock.copy(options = clock.options.copy(fadeStyle = it)))) },
                )
                if (clock.options.fadeStyle != "edge") {
                    LabeledSlider("Direction", clock.options.fadeAngle, 0f..360f, "%.0f°".format(clock.options.fadeAngle), default = 0f) {
                        onChange(theme.copy(clock = clock.copy(options = clock.options.copy(fadeAngle = it))))
                    }
                }
            }
        }
    }

    if ("font" in caps) {
        FontCard(clock, face) { onChange(theme.copy(clock = clock.copy(font = it))) }
    }

    if ("leadingZero" in caps || "date" in caps) {
        SettingsCard("Time", collapsible = true) {
            if ("leadingZero" in caps) {
                SwitchRow(
                    title = "Leading zero",
                    subtitle = "Show 09:05 instead of 9:05 in 12 hour mode.",
                    checked = clock.leadingZero,
                    onChecked = { onChange(theme.copy(clock = clock.copy(leadingZero = it))) },
                )
            }
            if ("date" in caps) {
                SwitchRow(
                    title = "Show the date",
                    subtitle = if ("ringLines" in caps) "Two small lines inside the rings." else "Weekday and date under the time.",
                    checked = clock.showDate,
                    onChecked = { onChange(theme.copy(clock = clock.copy(showDate = it))) },
                )
                if ("ringLines" in caps && clock.showDate) {
                    val lineOptions = listOf("none" to "Nothing", "weekday" to "Weekday", "date" to "Date")
                    Text("Line above the time", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp, bottom = 6.dp))
                    ChipRow(
                        options = lineOptions,
                        selected = clock.lineAbove,
                        onSelect = { onChange(theme.copy(clock = clock.copy(lineAbove = it))) },
                    )
                    Text("Line under the time", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp, bottom = 6.dp))
                    ChipRow(
                        options = lineOptions,
                        selected = clock.lineBelow,
                        onSelect = { onChange(theme.copy(clock = clock.copy(lineBelow = it))) },
                    )
                }
            }
        }
    }

    if ("ampm" in caps) {
        SettingsCard("AM / PM", collapsible = true, subtitle = if ("ringLines" in caps) "A small AM or PM inside the rings, with the lines below." else "A small AM or PM next to the digits.") {
            val ampm = clock.ampm
            fun edit(a: dev.halftoneclock.settings.AmPm) = onChange(theme.copy(clock = clock.copy(ampm = a)))
            SwitchRow(title = "Show AM / PM", checked = ampm.enabled, onChecked = { edit(ampm.copy(enabled = it)) })
            if (ampm.enabled) {
                if ("ringLines" !in caps) Text("Position", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 6.dp, bottom = 6.dp))
                if ("ringLines" !in caps) ChipRow(
                    options = listOf(
                        "top-left" to "Top left", "top-right" to "Top right",
                        "bottom-left" to "Bottom left", "bottom-right" to "Bottom right",
                        "beside" to "Beside the time",
                    ),
                    selected = ampm.position,
                    onSelect = { edit(ampm.copy(position = it)) },
                )
                if ("ringLines" !in caps) Text(
                    "It sits in the free space around the digits, so the time keeps its size. If there is no room it shrinks a little, or is left out.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
                if ("ringLines" !in caps) {
                LabeledSlider("Size", ampm.size, 0.03f..0.2f, "%.0f%%".format(ampm.size * 100f), default = 0.08f) {
                    edit(ampm.copy(size = it))
                }
                Text(
                    "AM / PM uses the same font as the clock.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                SwitchRow(
                    title = "Same color as the clock text",
                    checked = ampm.color == null,
                    onChecked = { edit(ampm.copy(color = if (it) null else clock.textColor)) },
                )
                val own = ampm.color
                if (own != null) {
                    ColorRowSheet(
                        label = "Color",
                        hint = "The color of AM / PM",
                        color = own,
                        showAlpha = true,
                        onChange = { edit(ampm.copy(color = it)) },
                    )
                }
                }
                SwitchRow(
                    title = "Only in 12 hour mode",
                    subtitle = "Turn off to show it in 24 hour mode as well.",
                    checked = ampm.onlyIn12Hour,
                    onChecked = { edit(ampm.copy(onlyIn12Hour = it)) },
                )
            }
        }
    }

    if ("shadow" in caps) {
        SettingsCard("Readability", collapsible = true) {
            LabeledSlider("Soft shadow", clock.options.shadow, 0f..1f, "%.0f%%".format(clock.options.shadow * 100f), default = 0f) {
                onChange(theme.copy(clock = clock.copy(options = clock.options.copy(shadow = it))))
            }
            Text(
                "A soft shadow under the dots keeps them readable where the wallpaper is bright in one part and dark in another.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

}

// ---------------------------------------------------------------- container

@Composable
private fun ContainerTab(theme: Theme, onChange: (Theme) -> Unit) {
    val container = theme.container
    SettingsCard("Container") {
        SwitchRow(
            title = "Show a container behind the clock",
            subtitle = "Off keeps the widget fully transparent.",
            checked = container != null,
            onChecked = { on -> onChange(theme.copy(container = if (on) Container() else null)) },
        )
    }
    if (container == null) return

    fun edit(change: (Container) -> Container) = onChange(theme.copy(container = change(container)))

    SettingsCard("Shape") {
        ChipRow(
            options = listOf("roundedRect" to "Rounded", "circle" to "Circle", "pill" to "Pill"),
            selected = container.shape.type,
            onSelect = { type -> edit { it.copy(shape = it.shape.copy(type = type)) } },
        )
        if (container.shape.type == "roundedRect") {
            LabeledSlider("Corner radius", container.shape.radius, 0f..0.5f, "%.0f%%".format(container.shape.radius * 100f), default = 0.12f) { value ->
                edit { it.copy(shape = it.shape.copy(radius = value)) }
            }
        }
        LabeledSlider("Space around the clock", container.padding, 0f..0.2f, "%.0f%%".format(container.padding * 100f), default = 0.04f) { value ->
            edit { it.copy(padding = value) }
        }
    }

    SettingsCard("Fill") {
        ChipRow(
            options = listOf("solid" to "Solid", "linear" to "Gradient"),
            selected = container.fill.type,
            onSelect = { type ->
                edit {
                    val fill = it.fill
                    val colors = if (type == "linear" && fill.colors.size < 2) {
                        listOf(fill.color, fill.color.copy(hex = "#3A2A5C"))
                    } else {
                        fill.colors
                    }
                    it.copy(fill = fill.copy(type = type, colors = colors))
                }
            },
        )
        if (container.fill.type == "linear" && container.fill.colors.size >= 2) {
            ColorRowSheet("Start color", "Where the gradient begins", container.fill.colors[0], showAlpha = true, onChange = { c ->
                edit { it.copy(fill = it.fill.copy(colors = listOf(c) + it.fill.colors.drop(1))) }
            })
            ColorRowSheet("End color", "Where the gradient ends", container.fill.colors[1], showAlpha = true, onChange = { c ->
                edit { it.copy(fill = it.fill.copy(colors = listOf(it.fill.colors[0], c) + it.fill.colors.drop(2))) }
            })
            LabeledSlider("Angle", container.fill.angle, 0f..360f, "%.0f°".format(container.fill.angle), default = 45f) { value ->
                edit { it.copy(fill = it.fill.copy(angle = value)) }
            }
        } else {
            ColorRowSheet("Color", "The container's background", container.fill.color, showAlpha = true, onChange = { c ->
                edit { it.copy(fill = it.fill.copy(color = c)) }
            })
        }
        LabeledSlider("Overall opacity", container.opacity, 0f..1f, "%.0f%%".format(container.opacity * 100f), default = 1f) { value ->
            edit { it.copy(opacity = value) }
        }
    }

    SettingsCard("Outline") {
        SwitchRow(
            title = "Outline",
            checked = container.outline != null,
            onChecked = { on -> edit { it.copy(outline = if (on) Outline() else null) } },
        )
        val outline = container.outline
        if (outline != null) {
            LabeledSlider("Width", outline.width, 0.002f..0.03f, "%.1f%%".format(outline.width * 100f), default = 0.006f) { value ->
                edit { it.copy(outline = outline.copy(width = value)) }
            }
            ColorRowSheet("Outline color", "The line around the container", outline.color, showAlpha = true, onChange = { c ->
                edit { it.copy(outline = outline.copy(color = c)) }
            })
        }
    }

    Text(
        "Shadows, background photos and textures arrive in the next update.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 16.dp),
    )
}

// ---------------------------------------------------------------- behavior

@Composable
private fun BehaviorTab(
    theme: Theme,
    hasImage: Boolean,
    onPickImage: () -> Unit,
    onClearImage: () -> Unit,
    onChange: (Theme) -> Unit,
) {
    val clock = theme.clock
    val behavior = theme.behavior

    SettingsCard("When you tap the widget") {
        ChipRow(
            options = listOf("open-settings" to "Open settings", "none" to "Do nothing"),
            selected = behavior.tapAction,
            onSelect = { onChange(theme.copy(behavior = behavior.copy(tapAction = it))) },
        )
    }

    SettingsCard("When you switch faces", subtitle = "What happens to unsaved changes to the face you are leaving.") {
        ChipRow(
            options = listOf("ask" to "Ask me", "keep" to "Always keep", "discard" to "Always discard"),
            selected = behavior.faceSwitch,
            onSelect = { onChange(theme.copy(behavior = behavior.copy(faceSwitch = it))) },
        )
    }

    SettingsCard("Elements and the clock") {
        SwitchRow(
            title = "Keep the clock centered",
            subtitle = "Elements on the left or right make room on both sides, so the clock never moves sideways. Turn off to let it shift.",
            checked = behavior.keepCentered,
            onChecked = { onChange(theme.copy(behavior = behavior.copy(keepCentered = it))) },
        )
    }

    SettingsCard(
        "Pixel shift",
        subtitle = "Moves the whole clock by a tiny step every ten minutes, so the same pixels are not lit all day on an OLED screen. You will not notice it.",
    ) {
        ChipRow(
            options = listOf("off" to "Off", "subtle" to "Subtle", "normal" to "Normal"),
            selected = behavior.pixelShift,
            onSelect = { onChange(theme.copy(behavior = behavior.copy(pixelShift = it))) },
        )
    }

    SettingsCard("Time format") {
        ChipRow(
            options = listOf("system" to "Follow phone", "12h" to "12 hour", "24h" to "24 hour"),
            selected = clock.timeFormat,
            onSelect = { onChange(theme.copy(clock = clock.copy(timeFormat = it))) },
        )
    }

    SettingsCard("Colors and wallpaper") {
        SwitchRow(
            title = "Adapt to the wallpaper",
            subtitle = "Switches light ink to dark ink on a light wallpaper. Not used with a container or the flip clock.",
            checked = clock.autoContrast,
            onChecked = { onChange(theme.copy(clock = clock.copy(autoContrast = it))) },
        )
        val canUseSystem = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        SwitchRow(
            title = "Material You colors",
            subtitle = if (canUseSystem) "Ink and accent follow your wallpaper colors." else "Needs Android 12 or later.",
            checked = clock.useSystemColors && canUseSystem,
            enabled = canUseSystem,
            onChecked = { onChange(theme.copy(clock = clock.copy(useSystemColors = it))) },
        )
        Text(
            "The widget checks your wallpaper once a minute, so it follows a wallpaper change within a minute.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }

    SettingsCard(
        "Preview picture",
        subtitle = "Choose a screenshot of your home screen to see the clock on your real wallpaper. " +
            "It stays on this phone and is only used for this preview.",
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = onPickImage) { Text(if (hasImage) "Change picture" else "Choose picture") }
            if (hasImage) OutlinedButton(onClick = onClearImage) { Text("Remove") }
        }
    }
}

/** Faces whose minute digits can have a color of their own. */
private val MINUTE_COLOR_FACES = setOf("segment", "dot-matrix", "halftone-digital", "flip")
