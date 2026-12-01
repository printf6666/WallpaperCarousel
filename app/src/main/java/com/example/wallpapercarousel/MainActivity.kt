package com.example.wallpapercarousel

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.wallpapercarousel.data.Prefs
import com.example.wallpapercarousel.data.WallpaperStore
import com.example.wallpapercarousel.logic.RotationScheduler
import com.example.wallpapercarousel.logic.WallpaperApplier
import com.example.wallpapercarousel.logic.WallpaperCache
import com.example.wallpapercarousel.ui.GroupCard
import com.example.wallpapercarousel.ui.GroupEditDialog
import com.example.wallpapercarousel.ui.GroupSortPage
import com.example.wallpapercarousel.ui.LegalDoc
import com.example.wallpapercarousel.ui.LegalDocPage
import com.example.wallpapercarousel.ui.ProfileScreen
import com.example.wallpapercarousel.util.BitmapUtil
import com.example.wallpapercarousel.util.GalleryExport
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {

    /**
     * 系统分享进来的图片（ACTION_SEND / ACTION_SEND_MULTIPLE）。
     * Compose 侧收集后消费并清空，冷启动与热启动（onNewIntent）都走这里。
     */
    private val incomingUris = MutableStateFlow<List<Uri>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        incomingUris.value = extractImageUris(intent)
        setContent { AppTheme { AppScreen(sharedUris = incomingUris) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val uris = extractImageUris(intent)
        if (uris.isNotEmpty()) incomingUris.value = uris
    }

    /** 取分享 Intent 里的图片：优先 EXTRA_STREAM，其次 ClipData（部分相册只填后者） */
    private fun extractImageUris(intent: Intent?): List<Uri> {
        if (intent == null) return emptyList()
        val fromExtra = when (intent.action) {
            Intent.ACTION_SEND -> listOfNotNull(singleStream(intent))
            Intent.ACTION_SEND_MULTIPLE -> multiStream(intent)
            else -> emptyList()
        }
        if (fromExtra.isNotEmpty()) return fromExtra
        val clip = intent.clipData ?: return emptyList()
        return (0 until clip.itemCount).mapNotNull { clip.getItemAt(it).uri }
    }

    private fun singleStream(intent: Intent): Uri? =
        if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }

    private fun multiStream(intent: Intent): List<Uri> {
        val list = if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)
        }
        return list ?: emptyList()
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppScreen(sharedUris: MutableStateFlow<List<Uri>>) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    // 画板功能已移除：清掉历史版本留下的副本目录（贴图 + doc.json），别白占着空间
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            runCatching { java.io.File(ctx.filesDir, "drafts").deleteRecursively() }
        }
    }

    var settings by remember { mutableStateOf(Prefs.load(ctx)) }
    // SnapshotStateList：拖拽排序时就地移动，避免 pointerInput 因列表重建而被重启
    val wallpapers = remember {
        mutableStateListOf<String>().apply { addAll(Prefs.getWallpaperNames(ctx)) }
    }
    var nextAt by remember { mutableStateOf(Prefs.getNextTriggerAt(ctx)) }
    var lastApplied by remember { mutableStateOf(Prefs.getLastApplied(ctx)) }
    // 上一次轮换的"异常说明"（空组跳过 / 替换失败）；正常换图后为空
    var lastNote by remember { mutableStateOf(Prefs.getLastNote(ctx)) }
    // 当前正在使用的壁纸文件名（按名字记，换序/删删除都不会失效）
    var currentName by remember {
        mutableStateOf(
            Prefs.getLastName(ctx) ?: wallpapers.getOrNull(Prefs.getLastIndex(ctx))
        )
    }
    var pendingDelete by remember { mutableStateOf<String?>(null) }
    // 正在调整裁剪的壁纸（null 表示未打开预览页）
    var cropTarget by remember { mutableStateOf<String?>(null) }
    // 排序页对应的壁纸集 id（null 表示未打开）
    var sortingGroupId by remember { mutableStateOf<String?>(null) }
    // 排序页里点缩略图 → 移动到其它壁纸集
    var movingWallpaper by remember { mutableStateOf<String?>(null) }
    var tipsExpanded by remember { mutableStateOf(false) }

    // ── 壁纸多选 ──
    var selectionMode by remember { mutableStateOf(false) }
    val selectedNames = remember { mutableStateListOf<String>() }
    var showMoveSheet by remember { mutableStateOf(false) }
    var pendingBatchDelete by remember { mutableStateOf(false) }
    // 长按缩略图时记一下时间：壁纸集的长按拖动要避开它，否则会一边多选一边把整组拖走
    var lastThumbPressAt by remember { mutableStateOf(0L) }

    // 0 = 壁纸，1 = 我的
    var tab by remember { mutableStateOf(0) }

    // 当前展示中的协议/隐私页（null 表示没打开）
    var legalDoc by remember { mutableStateOf<LegalDoc?>(null) }
    // 版本号只读一次：包信息不会在运行期变化
    val versionName = remember {
        runCatching {
            ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName
        }.getOrNull().orEmpty()
    }

    // 系统权限状态：必须是 State，否则从系统设置页返回后不会触发重组，界面一直停在旧状态
    var canExact by remember { mutableStateOf(RotationScheduler.canScheduleExact(ctx)) }
    var ignoringBattery by remember { mutableStateOf(isIgnoringBatteryOpt(ctx)) }
    // 每次回到前台 +1，驱动下面的一次性补查（部分系统的权限状态更新有延迟）
    var resumeTick by remember { mutableStateOf(0) }

    // ── 壁纸集 ──
    var groups by remember { mutableStateOf(Prefs.groups(ctx)) }
    var currentGroupId by remember { mutableStateOf(Prefs.currentGroupId(ctx)) }
    var editingGroup by remember { mutableStateOf<Prefs.Group?>(null) }
    var pendingDeleteGroup by remember { mutableStateOf<Prefs.Group?>(null) }
    // 打开相册前就定好"这批图进哪个组"，避免选图期间自动切组把目标换掉
    var pendingAddGroup by remember { mutableStateOf<String?>(null) }

    // 长按拖动排序壁纸集：拖拽期间用的临时顺序 + 每张卡片的纵向位置（相对这个 Column）
    val displayGroups = remember { mutableStateListOf<Prefs.Group>().apply { addAll(groups) } }
    val groupBounds = remember { mutableStateMapOf<String, Rect>() }
    var draggingGroupId by remember { mutableStateOf<String?>(null) }
    var groupDragOffset by remember { mutableStateOf(0f) }
    // 拖到屏幕上下边缘时自动滚动整页，否则壁纸集一多就拖不到看不见的位置
    val pageScroll = rememberScrollState()
    var groupsColumnTop by remember { mutableStateOf(0f) }
    var dragPointerY by remember { mutableStateOf(0f) }
    val density = LocalDensity.current
    val dragEdgePx = with(density) { 90.dp.toPx() }
    val screenHeightPx = with(density) {
        LocalConfiguration.current.screenHeightDp.dp.toPx()
    }

    // 分组结构变化（新建/删除/改名）时同步到临时列表；拖拽过程中不覆盖，否则会打断排序
    LaunchedEffect(groups) {
        if (draggingGroupId == null && displayGroups.toList() != groups) {
            displayGroups.clear()
            displayGroups.addAll(groups)
        }
    }

    // 拖动壁纸集时，手指贴近屏幕上下边缘就滚动整页（滚动会让槽位整体位移，需补偿拖拽偏移）
    LaunchedEffect(draggingGroupId) {
        if (draggingGroupId == null) return@LaunchedEffect
        while (isActive) {
            val dy = when {
                dragPointerY < dragEdgePx -> -14f
                dragPointerY > screenHeightPx - dragEdgePx -> 14f
                else -> 0f
            }
            if (dy != 0f) {
                val consumed = pageScroll.scrollBy(dy)
                if (consumed != 0f) groupDragOffset += consumed
            }
            delay(16)
        }
    }

    /**
     * 重新读取两项系统权限。
     *
     * [notify] = true 时，状态由"未授权"变成"已授权"会弹一句提示，并顺手把闹钟
     * 重排成精确闹钟（之前降级成 setAndAllowWhileIdle 的那次要换掉）。
     */
    fun refreshPermissions(notify: Boolean = false) {
        val exact = RotationScheduler.canScheduleExact(ctx)
        if (exact != canExact) {
            canExact = exact
            if (exact && notify) {
                Toast.makeText(ctx, "精确闹钟已授权", Toast.LENGTH_SHORT).show()
                if (Prefs.load(ctx).enabled) RotationScheduler.scheduleNext(ctx)
            }
        }
        val battery = isIgnoringBatteryOpt(ctx)
        if (battery != ignoringBattery) {
            ignoringBattery = battery
            if (battery && notify) {
                Toast.makeText(ctx, "已加入电池优化白名单", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun refresh() {
        settings = Prefs.load(ctx)
        val names = Prefs.getWallpaperNames(ctx)
        // 老数据没有 grp_ 记录，补写一次显式归属，避免壁纸集换位置时整组"漂移"
        Prefs.normalizeWallpaperGroups(ctx, names)
        if (names != wallpapers.toList()) {
            wallpapers.clear()
            wallpapers.addAll(names)
        }
        groups = Prefs.groups(ctx)
        currentGroupId = Prefs.currentGroupId(ctx)
        nextAt = Prefs.getNextTriggerAt(ctx)
        lastApplied = Prefs.getLastApplied(ctx)
        lastNote = Prefs.getLastNote(ctx)
        currentName = Prefs.getLastName(ctx)
        refreshPermissions()
    }

    // ── 多选操作 ──

    fun enterSelection(name: String) {
        lastThumbPressAt = SystemClock.uptimeMillis()
        selectionMode = true
        if (name !in selectedNames) selectedNames.add(name)
    }

    fun toggleSelect(name: String) {
        if (name in selectedNames) selectedNames.remove(name) else selectedNames.add(name)
        // 全部取消就等于退出多选，不用再点一次返回
        if (selectedNames.isEmpty()) selectionMode = false
    }

    fun exitSelection() {
        selectionMode = false
        selectedNames.clear()
    }

    fun deleteSelected() {
        val doomed = selectedNames.toList()
        if (doomed.isEmpty()) return
        doomed.forEach { name ->
            WallpaperStore.remove(ctx, name)
            Prefs.clearCrop(ctx, name)
            Prefs.clearWallpaperGroup(ctx, name)
            WallpaperCache.remove(ctx, name)
            if (Prefs.getLastName(ctx) == name) Prefs.clearLastName(ctx)
            wallpapers.remove(name)
        }
        Prefs.setWallpaperNames(ctx, wallpapers.toList())
        pendingBatchDelete = false
        exitSelection()
        refresh()
        if (settings.enabled) RotationScheduler.scheduleNext(ctx)
        Toast.makeText(ctx, "已删除 ${doomed.size} 张壁纸", Toast.LENGTH_SHORT).show()
    }

    fun moveSelectedTo(g: Prefs.Group) {
        val moved = selectedNames.toList()
        if (moved.isEmpty()) return
        moved.forEach { Prefs.setWallpaperGroup(ctx, it, g.id) }
        showMoveSheet = false
        exitSelection()
        refresh()
        Toast.makeText(ctx, "已移动 ${moved.size} 张到「${g.name}」", Toast.LENGTH_SHORT).show()
    }

    BackHandler(enabled = selectionMode) { exitSelection() }

    /** 保存分组结构并重排闹钟（规则/顺序变了都可能影响下一次触发） */
    fun persistGroups(list: List<Prefs.Group>) {
        Prefs.saveGroups(ctx, list)
        refresh()
        RotationScheduler.onSettingsChanged(ctx)
    }

    /**
     * 预生成成品图：把新加的壁纸先渲染成"正好等于屏幕分辨率"的 JPEG 缓存，
     * 第一次轮到它时就能直接 setStream，不必现场解大图。
     * 失败不影响正常使用（轮换时会自动重试），所以这里静默处理。
     */
    fun prewarm(names: List<String>) {
        if (names.isEmpty()) return
        scope.launch(Dispatchers.IO) {
            names.forEach { n ->
                runCatching {
                    WallpaperCache.ensure(ctx, WallpaperStore.file(ctx, n), Prefs.getCrop(ctx, n))
                }
            }
        }
    }

    // ── 壁纸集操作 ──

    /** 新建壁纸集：只追加到列表，不抢占"当前应用"的组，避免新组把原来的组顶掉 */
    fun addGroup() {
        val id = "g_" + System.currentTimeMillis().toString(36)
        val g = Prefs.Group(id = id, name = "壁纸集 ${groups.size + 1}")
        persistGroups(groups + g)
        Toast.makeText(ctx, "已新建「${g.name}」，点卡片上的「应用」才会生效", Toast.LENGTH_SHORT)
            .show()
    }

    fun updateGroup(g: Prefs.Group) {
        editingGroup = null
        persistGroups(groups.map { if (it.id == g.id) g else it })
    }

    /** 长按拖动排序壁纸集落库 */
    fun commitGroupOrder() {
        draggingGroupId = null
        groupDragOffset = 0f
        val ordered = displayGroups.toList()
        if (ordered.map { it.id } != groups.map { it.id }) {
            // 换位置之前先把每张壁纸的归属写死：归属只能由用户操作决定，
            // 绝不能因为"谁排在第一个"就跟着变
            Prefs.normalizeWallpaperGroups(ctx, Prefs.getWallpaperNames(ctx))
            persistGroups(ordered)
        }
    }

    /**
     * 删除壁纸集：**组里的壁纸一并删除**（文件、裁剪、缓存、归属全清），不再并入其它组。
     * 删掉之后想要这些图只能重新导入，所以调用前必须先让用户确认。
     */
    fun deleteGroup(g: Prefs.Group) {
        if (groups.size <= 1) {
            Toast.makeText(ctx, "至少保留一个壁纸集", Toast.LENGTH_SHORT).show()
            return
        }
        val doomed = Prefs.getWallpaperNames(ctx)
            .filter { Prefs.wallpaperGroup(ctx, it) == g.id }
        doomed.forEach { name ->
            WallpaperStore.remove(ctx, name)
            Prefs.clearCrop(ctx, name)
            Prefs.clearWallpaperGroup(ctx, name)
            WallpaperCache.remove(ctx, name)
        }
        if (doomed.isNotEmpty()) {
            Prefs.setWallpaperNames(
                ctx,
                Prefs.getWallpaperNames(ctx).filterNot { it in doomed }
            )
            if (Prefs.getLastName(ctx) in doomed) Prefs.clearLastName(ctx)
        }
        val rest = groups.filter { it.id != g.id }
        // 删的是正在应用的组：当前组回落到剩下的第一个（壁纸集顺序变了，这里也顺手校准）
        if (Prefs.currentGroupId(ctx) == g.id) Prefs.setCurrentGroupId(ctx, rest.first().id)
        if (sortingGroupId == g.id) sortingGroupId = null
        persistGroups(rest)
        refresh()
        if (settings.enabled) RotationScheduler.scheduleNext(ctx)
        Toast.makeText(
            ctx,
            if (doomed.isEmpty()) "已删除「${g.name}」" else "已删除「${g.name}」和 ${doomed.size} 张壁纸",
            Toast.LENGTH_SHORT
        ).show()
    }

    /**
     * 排序页落库：把本组在全局有序列表里占用的槽位，按新顺序重新填一遍。
     * 其它组的壁纸位置不动，组内顺序仍然只由这一份全局列表推导。
     */
    fun applyGroupOrder(g: Prefs.Group, ordered: List<String>) {
        if (ordered.isEmpty()) return
        val slots = wallpapers.indices.filter { Prefs.wallpaperGroup(ctx, wallpapers[it]) == g.id }
        if (slots.size != ordered.size) return
        // 只接受"同一批图重新排列"，防止并发改动把别的图覆盖掉
        if (slots.map { wallpapers[it] }.toSet() != ordered.toSet()) return
        slots.forEachIndexed { i, slot -> wallpapers[slot] = ordered[i] }
        Prefs.setWallpaperNames(ctx, wallpapers.toList())
    }

    /** 新加的壁纸进"当前应用的组" */
    fun assignToGroup(names: List<String>, groupId: String) {
        names.forEach { Prefs.setWallpaperGroup(ctx, it, groupId) }
    }

    /** 把壁纸导出到相册：优先用已经渲染好的成品图（含裁剪），保证和桌面看到的一致 */
    fun exportWallpaper(name: String) {
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                val src = WallpaperStore.file(ctx, name)
                val rendered = WallpaperCache.ensure(ctx, src, Prefs.getCrop(ctx, name)) ?: src
                val bmp = BitmapFactory.decodeFile(rendered.absolutePath)
                    ?: return@withContext false
                val r = GalleryExport.save(ctx, bmp)
                bmp.recycle()
                r
            }
            Toast.makeText(
                ctx,
                if (ok) "已导出到相册「Pictures/壁纸轮播」" else "导出失败，请重试",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    // 消费系统分享进来的图片：复制进壁纸库、刷新列表，然后清空信号避免重复处理
    val incomingShare by sharedUris.collectAsState()
    LaunchedEffect(incomingShare) {
        if (incomingShare.isEmpty()) return@LaunchedEffect
        val added = withContext(Dispatchers.IO) {
            incomingShare.mapNotNull { WallpaperStore.add(ctx, it) }
        }
        sharedUris.value = emptyList()
        if (added.isEmpty()) {
            Toast.makeText(ctx, "添加失败，请重试", Toast.LENGTH_SHORT).show()
        } else {
            Prefs.setWallpaperNames(ctx, Prefs.getWallpaperNames(ctx) + added)
            assignToGroup(added, Prefs.currentGroupId(ctx))
            refresh()
            Toast.makeText(ctx, "已从分享添加 ${added.size} 张壁纸", Toast.LENGTH_SHORT).show()
            if (Prefs.load(ctx).enabled) RotationScheduler.scheduleNext(ctx)
            prewarm(added)
        }
    }

    // 回到前台时刷新状态（下次更换时间、权限状态等）
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                // 先带提示地查一次：刚从权限页返回，能立刻把"未授权"改成"已授权"
                refreshPermissions(notify = true)
                refresh()
                resumeTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    // 从系统设置页返回后补查几次：部分系统的权限 app-op 有几百毫秒延迟，
    // 只查一次会出现"明明点了允许、界面还写着未授权"，必须再进一次才变
    LaunchedEffect(resumeTick) {
        if (resumeTick == 0) return@LaunchedEffect
        repeat(4) {
            delay(400)
            refreshPermissions(notify = true)
        }
    }

    // 启动时清理源头已不存在的成品图缓存（以及上次写入中断留下的临时文件）
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            runCatching { WallpaperCache.pruneOrphans(ctx) }
        }
    }

    fun update(s: Prefs.Settings) {
        Prefs.save(ctx, s)
        RotationScheduler.onSettingsChanged(ctx)
        refresh()
    }
    fun rotateNow() {
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                WallpaperApplier.applyNext(ctx, reschedule = false)
            }
            if (ok && settings.enabled) RotationScheduler.scheduleNext(ctx)
            // 无论成功与否都刷新一次：失败/空组时界面要能看到原因
            refresh()
            val gid = Prefs.currentGroupId(ctx)
            val groupEmpty = wallpapers.none { Prefs.wallpaperGroup(ctx, it) == gid }
            val msg = when {
                ok -> "已更换壁纸"
                groupEmpty -> "当前壁纸集还没有壁纸"
                wallpapers.isEmpty() -> "没有可用壁纸"
                else -> "更换失败，请稍后重试"
            }
            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * 一键使用指定壁纸：直接写入桌面壁纸，不弹窗、不跳转，仅用 Toast 给一句反馈。
     * 同时把"上次播放位置"指向这张，顺序轮播下次从这里继续。
     */
    fun applyWallpaper(name: String, okText: String) {
        scope.launch {
            val crop = Prefs.getCrop(ctx, name)
            val ok = withContext(Dispatchers.IO) {
                WallpaperApplier.apply(ctx, WallpaperStore.file(ctx, name), crop)
            }
            if (ok) {
                Prefs.setLastName(ctx, name)
                Prefs.setLastNote(ctx, "")
                currentName = name
                lastApplied = Prefs.getLastApplied(ctx)
                lastNote = ""
                Toast.makeText(ctx, okText, Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(ctx, "应用失败，请重试", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun useWallpaper(name: String) = applyWallpaper(name, "应用成功")

    /** 只把某个壁纸集设为"当前应用"（不立刻换壁纸），用于往空组里加图前的准备 */
    fun selectGroup(g: Prefs.Group) {
        Prefs.setCurrentGroupId(ctx, g.id)
        currentGroupId = g.id
    }

    /**
     * 「应用」某个壁纸集：设为当前播放的组，并立即用组里的一张图刷新桌面，
     * 让「应用中」有真实反馈。空组只切状态并提示，绝不退回别的组去播。
     */
    fun applyGroup(g: Prefs.Group) {
        selectGroup(g)
        val items = Prefs.getWallpaperNames(ctx)
            .filter { Prefs.wallpaperGroup(ctx, it) == g.id }
        if (items.isEmpty()) {
            Toast.makeText(ctx, "已切到「${g.name}」，该集还没有壁纸", Toast.LENGTH_SHORT).show()
            return
        }
        // 已经在用本组里的某张就沿用它，否则从组内第一张开始
        val pick = currentName?.takeIf { it in items } ?: items.first()
        applyWallpaper(pick, "已应用「${g.name}」")
    }

    val pickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(9)
    ) { uris ->
        if (uris.isEmpty()) {
            pendingAddGroup = null
            return@rememberLauncherForActivityResult
        }
        // 目标组在打开选择器前就定好了：卡片上的「＋」= 那一组，空态点击 = 那一组
        val target = pendingAddGroup ?: Prefs.currentGroupId(ctx)
        pendingAddGroup = null
        scope.launch {
            val added = withContext(Dispatchers.IO) { uris.mapNotNull { WallpaperStore.add(ctx, it) } }
            if (added.isEmpty()) {
                Toast.makeText(ctx, "添加失败，请重试", Toast.LENGTH_SHORT).show()
            } else {
                Prefs.setWallpaperNames(ctx, Prefs.getWallpaperNames(ctx) + added)
                assignToGroup(added, target)
                refresh()
                val targetName = Prefs.groups(ctx).firstOrNull { it.id == target }?.name
                Toast.makeText(
                    ctx,
                    if (targetName == null) "已添加 ${added.size} 张壁纸"
                    else "已添加 ${added.size} 张到「$targetName」",
                    Toast.LENGTH_SHORT
                ).show()
                if (Prefs.load(ctx).enabled) RotationScheduler.scheduleNext(ctx)
                prewarm(added)
            }
        }
    }

    /**
     * 往指定壁纸集加图。
     *
     * 只固定"这批图进哪个组"，**不**把该组切成正在应用的组 —— 加图和应用是两件事，
     * 否则往壁纸集 2 里补几张图会把正在轮播的壁纸集 1 顶掉。
     */
    fun addToGroup(g: Prefs.Group) {
        pendingAddGroup = g.id
        pickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    fun requestIgnoreBatteryOpt() {
        openSystemSettings(
            ctx,
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri(ctx))
        )
    }

    fun requestExactAlarm() {
        openSystemSettings(
            ctx,
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, packageUri(ctx))
        )
    }

    val fmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }

    val presets = remember {
        listOf(
            "1分钟" to 1, "5分钟" to 5, "15分钟" to 15, "30分钟" to 30,
            "1小时" to 60, "3小时" to 180, "6小时" to 360, "12小时" to 720, "1天" to 1440
        )
    }

    Scaffold(
        bottomBar = {
            if (selectionMode) {
                SelectionBar(
                    count = selectedNames.size,
                    onCancel = { exitSelection() },
                    onMove = { showMoveSheet = true },
                    onDelete = { pendingBatchDelete = true }
                )
            } else {
            // 自定义紧凑底栏：高度压到 52dp + 系统手势区，比 NavigationBar 的 80dp 矮不少
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .height(52.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BottomTab(
                        selected = tab == 0,
                        icon = Icons.Filled.Home,
                        label = "壁纸"
                    ) { tab = 0 }
                    BottomTab(
                        selected = tab == 1,
                        icon = Icons.Filled.Person,
                        label = "我的"
                    ) { tab = 1 }
                }
            }
            }
        },
    ) { padding ->
        if (tab == 0) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(pageScroll)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // ── 运行状态 + 基本设置 ──
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("自动轮换", style = MaterialTheme.typography.titleMedium)
                            val status = when {
                                !settings.enabled -> "已停用"
                                wallpapers.isEmpty() -> "已暂停 · 还没有壁纸"
                                nextAt > 0 -> "运行中 · 下次更换 ${fmt.format(Date(nextAt))}"
                                else -> "运行中"
                            }
                            Text(
                                status,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (lastApplied.isNotEmpty()) {
                                Text(
                                    "上次应用：$lastApplied",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            // 只在"上一轮没正常换成"时出现，成功换图后自动消失
                            if (lastNote.isNotEmpty()) {
                                Text(
                                    lastNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        Switch(
                            checked = settings.enabled,
                            onCheckedChange = { on ->
                                if (on && wallpapers.isEmpty()) {
                                    Toast.makeText(ctx, "请先添加壁纸", Toast.LENGTH_SHORT).show()
                                } else {
                                    update(settings.copy(enabled = on))
                                }
                            }
                        )
                    }

                    Text("轮换间隔", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        presets.forEach { (label, minutes) ->
                            FilterChip(
                                selected = settings.intervalMinutes == minutes,
                                onClick = { update(settings.copy(intervalMinutes = minutes)) },
                                label = { Text(label) }
                            )
                        }
                    }

                    // 切换方式（组内顺序 / 组内随机）只在壁纸集卡片的「设置」里改，
                    // 主界面不再提供入口，避免同一个设置有两个地方可改。

                    Button(
                        onClick = { rotateNow() },
                        enabled = wallpapers.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("立即换一张") }
                }
            }

            // ── 后台运行保障 ──
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("后台运行保障", style = MaterialTheme.typography.titleMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            when {
                                Build.VERSION.SDK_INT < 31 -> "精确闹钟：系统无需额外授权"
                                canExact -> "精确闹钟：已授权"
                                else -> "精确闹钟：未授权"
                            },
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (Build.VERSION.SDK_INT >= 31 && !canExact) {
                            TextButton(onClick = { requestExactAlarm() }) { Text("去授权") }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (ignoringBattery) "电池优化：已加入白名单" else "电池优化：未加入白名单",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!ignoringBattery) {
                            TextButton(onClick = { requestIgnoreBatteryOpt() }) { Text("去设置") }
                        }
                    }
                    TextButton(onClick = { tipsExpanded = !tipsExpanded }) {
                        Text(if (tipsExpanded) "收起设置指引" else "后台运行设置指引")
                    }
                    if (tipsExpanded) {
                        Text(
                            "1. 系统设置 → 应用管理 → 壁纸轮播 → 允许自启动 / 后台活动\n" +
                                "2. 系统设置 → 电池 → 本应用 → 关闭省电限制 / 允许后台运行\n" +
                                "3. 最近任务界面锁定本应用，避免被一键清理\n" +
                                "4. 不同品牌菜单名称不同，以系统实际显示为准",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // ── 我的壁纸：每个壁纸集一张卡片，缩略图自由横滑；长按卡片可拖动调整壁纸集顺序 ──
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "我的壁纸（${wallpapers.size}）",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { addGroup() }) { Text("新建壁纸集") }
            }
            // 一行放得下：用 labelSmall（11sp）比正文小一号，避免被系统字体缩放挤成两行
            // 只有一个壁纸集时没有"排序"可言，提示里就不带长按排序那一段
            Text(
                when {
                    selectionMode -> "多选：点缩略图选择 · 底部可删除或移动"
                    displayGroups.size > 1 ->
                        "长按壁纸集可排序 · 壁纸集可左右滑动 · 点击壁纸可编辑"
                    else -> "壁纸集可左右滑动 · 点击壁纸可编辑"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { groupsColumnTop = it.positionInRoot().y }
                    // 多选态下不接管长按拖动，否则选图时会误把整组拖走
                    .pointerInput(selectionMode) {
                        if (selectionMode) return@pointerInput
                        detectDragGesturesAfterLongPress(
                            onDragStart = { pos ->
                                // 长按落在缩略图上时，子组件已经进入多选，这里不再抢
                                if (SystemClock.uptimeMillis() - lastThumbPressAt < 600) {
                                    return@detectDragGesturesAfterLongPress
                                }
                                val hit = displayGroups.firstOrNull { g ->
                                    groupBounds[g.id]?.contains(pos) == true
                                }
                                if (hit != null) {
                                    draggingGroupId = hit.id
                                    groupDragOffset = 0f
                                    dragPointerY = groupsColumnTop + pos.y
                                }
                            },
                            onDrag = { change, delta ->
                                val id = draggingGroupId
                                    ?: return@detectDragGesturesAfterLongPress
                                change.consume()
                                groupDragOffset += delta.y
                                dragPointerY = groupsColumnTop + change.position.y

                                val fromRect = groupBounds[id]
                                    ?: return@detectDragGesturesAfterLongPress
                                // 被拖卡片当前的视觉中心落在哪张卡片上，就换到它的位置
                                val centerY = fromRect.center.y + groupDragOffset
                                val target = displayGroups.firstOrNull { g ->
                                    g.id != id && groupBounds[g.id]?.let { r ->
                                        centerY >= r.top && centerY <= r.bottom
                                    } == true
                                } ?: return@detectDragGesturesAfterLongPress

                                val from = displayGroups.indexOfFirst { it.id == id }
                                val to = displayGroups.indexOfFirst { it.id == target.id }
                                val toTop = groupBounds[target.id]?.top
                                if (from < 0 || to < 0 || from == to || toTop == null) {
                                    return@detectDragGesturesAfterLongPress
                                }
                                val moved = displayGroups[from]
                                displayGroups.removeAt(from)
                                displayGroups.add(to, moved)
                                // 槽位从 fromRect 换到 target 的位置，补偿差值让被拖卡片继续跟手
                                groupDragOffset += fromRect.top - toTop
                            },
                            onDragEnd = { commitGroupOrder() },
                            onDragCancel = { commitGroupOrder() }
                        )
                    },
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                displayGroups.forEach { g ->
                    key(g.id) {
                        val dragging = draggingGroupId == g.id
                        val items = wallpapers.filter { Prefs.wallpaperGroup(ctx, it) == g.id }
                        // 外面这层只负责测量槽位位置：里面那层做拖拽位移，测量结果不受影响
                        Box(
                            modifier = Modifier
                                .zIndex(if (dragging) 1f else 0f)
                                .onGloballyPositioned { groupBounds[g.id] = it.boundsInParent() }
                        ) {
                            GroupCard(
                                group = g,
                                items = items,
                                isActive = g.id == currentGroupId,
                                currentName = currentName,
                                modifier = Modifier.graphicsLayer {
                                    if (dragging) {
                                        translationY = groupDragOffset
                                        scaleX = 1.02f
                                        scaleY = 1.02f
                                    }
                                },
                                onApply = { applyGroup(g) },
                                onAdd = { addToGroup(g) },
                                onAddHere = { addToGroup(g) },
                                onSort = { sortingGroupId = g.id },
                                onSettings = { editingGroup = g },
                                onUse = { useWallpaper(it) },
                                onPreview = { cropTarget = it },
                                onDelete = { pendingDelete = it },
                                selectionMode = selectionMode,
                                selectedNames = selectedNames,
                                onToggleSelect = { toggleSelect(it) },
                                onLongPressItem = { enterSelection(it) }
                            )
                        }
                    }
                }
            }

            // 右下角不再有 FAB，底部只留一点呼吸空间
            Spacer(Modifier.height(24.dp))
        }
        } else {
            ProfileScreen(
                versionName = versionName,
                wallpaperCount = wallpapers.size,
                groupCount = groups.size,
                activeGroupName = groups.firstOrNull { it.id == currentGroupId }?.name.orEmpty(),
                onOpenDoc = { legalDoc = it },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            )
        }
    }

    // ── 用户协议 / 隐私政策 / 开源许可 ──
    legalDoc?.let { doc ->
        LegalDocPage(doc = doc, onClose = { legalDoc = null })
    }

    // ── 批量删除 ──
    if (pendingBatchDelete) {
        AlertDialog(
            onDismissRequest = { pendingBatchDelete = false },
            title = { Text("删除 ${selectedNames.size} 张壁纸") },
            text = { Text("这些壁纸会从壁纸库里彻底删除，无法恢复。") },
            confirmButton = {
                TextButton(onClick = { deleteSelected() }) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingBatchDelete = false }) { Text("取消") }
            }
        )
    }

    // ── 移动到其它壁纸集 ──
    if (showMoveSheet) {
        AlertDialog(
            onDismissRequest = { showMoveSheet = false },
            title = { Text("移动到壁纸集") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    groups.forEach { g ->
                        val count = wallpapers.count { Prefs.wallpaperGroup(ctx, it) == g.id }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { moveSelectedTo(g) }
                                .padding(horizontal = 8.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                g.name,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "$count 张",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMoveSheet = false }) { Text("取消") }
            }
        )
    }

    // ── 裁剪预览页 ──
    cropTarget?.let { name ->
        val size = remember { WallpaperApplier.targetSizePx(ctx) }
        CropDialog(
            name = name,
            aspect = size[0].toFloat() / size[1].toFloat(),
            initial = remember(name) { Prefs.getCrop(ctx, name) },
            onDismiss = { cropTarget = null },
            onConfirm = { crop ->
                cropTarget = null
                if (crop == null) Prefs.clearCrop(ctx, name) else Prefs.setCrop(ctx, name, crop)
                useWallpaper(name)
            },
            onExport = { exportWallpaper(name) },
            onDelete = {
                cropTarget = null
                pendingDelete = name
            }
        )
    }

    // ── 排序页（空白页，只放该壁纸集的全部缩略图）──
    val sortingGroup = sortingGroupId?.let { id -> groups.firstOrNull { it.id == id } }
    if (sortingGroup != null) {
        GroupSortPage(
            groupName = sortingGroup.name,
            items = wallpapers.filter { Prefs.wallpaperGroup(ctx, it) == sortingGroup.id },
            currentName = currentName,
            onDismiss = { sortingGroupId = null },
            onItemClick = { movingWallpaper = it },
            onCommit = { ordered -> applyGroupOrder(sortingGroup, ordered) }
        )
    }

    pendingDelete?.let { name ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除壁纸") },
            text = { Text("确定要删除这张壁纸吗？") },
            confirmButton = {
                TextButton(onClick = {
                    WallpaperStore.remove(ctx, name)
                    Prefs.clearCrop(ctx, name)
                    Prefs.clearWallpaperGroup(ctx, name)
                    WallpaperCache.remove(ctx, name)
                    if (Prefs.getLastName(ctx) == name) Prefs.clearLastName(ctx)
                    wallpapers.remove(name)
                    Prefs.setWallpaperNames(ctx, wallpapers.toList())
                    pendingDelete = null
                    refresh()
                    if (settings.enabled) RotationScheduler.scheduleNext(ctx)
                }) { Text("删除") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("取消") }
            }
        )
    }

    // ── 把某张壁纸移到其它壁纸集 ──
    movingWallpaper?.let { name ->
        val owner = Prefs.wallpaperGroup(ctx, name)
        AlertDialog(
            onDismissRequest = { movingWallpaper = null },
            title = { Text("移动到壁纸集") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    groups.forEach { g ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    Prefs.setWallpaperGroup(ctx, name, g.id)
                                    movingWallpaper = null
                                    refresh()
                                    Toast.makeText(ctx, "已移到「${g.name}」", Toast.LENGTH_SHORT).show()
                                }
                                .padding(vertical = 12.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(g.name, modifier = Modifier.weight(1f))
                            if (g.id == owner) {
                                Text(
                                    "当前",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { movingWallpaper = null }) { Text("取消") }
            }
        )
    }

    // ── 编辑壁纸集（卡片右上角设置按钮）──
    editingGroup?.let { g ->
        GroupEditDialog(
            group = g,
            canDelete = groups.size > 1,
            onDismiss = { editingGroup = null },
            onDelete = {
                editingGroup = null
                pendingDeleteGroup = g
            },
            onConfirm = { updated -> updateGroup(updated) }
        )
    }

    // 删除壁纸集确认：壁纸会一起删掉，必须说清楚不可恢复
    pendingDeleteGroup?.let { g ->
        val count = wallpapers.count { Prefs.wallpaperGroup(ctx, it) == g.id }
        AlertDialog(
            onDismissRequest = { pendingDeleteGroup = null },
            title = { Text("删除壁纸集") },
            text = {
                Text(
                    if (count == 0) {
                        "确定删除「${g.name}」？"
                    } else {
                        "「${g.name}」里的 $count 张壁纸会一起删除，无法恢复。\n\n" +
                            "删掉后想再用这些图，只能重新导入。"
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingDeleteGroup = null
                    deleteGroup(g)
                }) {
                    Text(
                        if (count == 0) "删除" else "删除壁纸集和 $count 张壁纸",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteGroup = null }) { Text("取消") }
            }
        )
    }
}

/** 紧凑底栏的一个 tab：图标 + 文字，选中时染主题色 */
@Composable
private fun BottomTab(
    selected: Boolean,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val tint = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.size(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = tint)
    }
}

/** 多选时替换底部导航的操作条 */
@Composable
private fun SelectionBar(
    count: Int,
    onCancel: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 3.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(52.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onCancel, modifier = Modifier.size(40.dp)) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "退出多选",
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                "已选 $count 张",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onMove, enabled = count > 0) { Text("移动") }
            TextButton(onClick = onDelete, enabled = count > 0) {
                Text(
                    "删除",
                    color = if (count > 0) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WallpaperItem(
    name: String,
    modifier: Modifier = Modifier,
    onUse: () -> Unit,
    onPreview: () -> Unit,
    isCurrent: Boolean,
    onDelete: () -> Unit,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onLongPress: () -> Unit = {},
) {
    val ctx = LocalContext.current
    // "当前使用"态需要一个无水波交互源，用来吞掉点击又不产生误导性反馈
    val noRipple = remember { MutableInteractionSource() }

    // 多选模式下缩略图轻微左右摆动：每张周期不同，看起来是各自在晃，不会整齐划一
    val jiggle = rememberInfiniteTransition(label = "jiggle")
    // 取模后再取绝对值：hashCode 可能是 Int.MIN_VALUE，直接 abs 会溢出成负数
    val jiggleDur = remember(name) { 210 + abs(name.hashCode() % 110) }
    val angle by jiggle.animateFloat(
        initialValue = -1.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(jiggleDur, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "jiggleAngle"
    )

    Box(
        modifier = modifier
            .aspectRatio(1f)
            // 只在多选时读 angle，平时不读就不会每帧触发重绘
            .graphicsLayer { rotationZ = if (selectionMode) angle else 0f }
            .clip(RoundedCornerShape(12.dp))
            .then(
                if (selected) {
                    Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                } else {
                    Modifier
                }
            )
            // 多选态下点一下就是勾选/取消；平时点开裁剪预览，长按进入多选
            .combinedClickable(
                onClick = { if (selectionMode) onToggleSelect() else onPreview() },
                onLongClick = { if (selectionMode) onToggleSelect() else onLongPress() }
            )
    ) {
        val bitmap by produceState<Bitmap?>(initialValue = null, key1 = name) {
            value = withContext(Dispatchers.IO) {
                BitmapUtil.decodeScaled(WallpaperStore.file(ctx, name).absolutePath, 256)
            }
        }
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = name,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
        }

        // 多选时右上角的删除叉和"使用"胶囊都收起来，避免和勾选打架
        if (!selectionMode) {
            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .size(24.dp)
                    .background(Color(0x66000000), CircleShape)
            ) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "删除",
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
            }

            // 一键使用：半透明胶囊按钮，固定贴在缩略图下方居中。
            // 已经是当前壁纸时显示"当前使用"，并禁用点击。
            Text(
                text = if (isCurrent) "当前使用" else "使用",
                color = if (isCurrent) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    Color.White
                },
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (isCurrent) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.92f)
                        } else {
                            Color(0x59000000)
                        }
                    )
                    .then(
                        if (isCurrent) {
                            // 已是当前壁纸：吞掉点击，既不重复应用，也不穿透到缩略图打开裁剪页
                            Modifier.clickable(interactionSource = noRipple, indication = null) { }
                        } else {
                            Modifier.clickable(onClick = onUse)
                        }
                    )
                    .padding(horizontal = 10.dp, vertical = 3.dp)
            )
        } else {
            // 左上角勾选标记
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary else Color(0x66000000)
                    )
                    .border(1.5.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = "已选中",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun CropDialog(
    name: String,
    aspect: Float,
    initial: RectF?,
    onDismiss: () -> Unit,
    onConfirm: (RectF?) -> Unit,
    onExport: () -> Unit = {},
    onDelete: () -> Unit = {}
) {
    val ctx = LocalContext.current
    val path = remember(name) { WallpaperStore.file(ctx, name).absolutePath }
    val bmp by produceState<Bitmap?>(null, name) {
        // 预览用降采样图即可（1600px），避免大图 OOM；归一化裁剪坐标与分辨率无关
        value = withContext(Dispatchers.IO) { BitmapUtil.decodeScaled(path, 1600) }
    }
    val imageBitmap = remember(bmp) { bmp?.asImageBitmap() }

    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var cleared by remember { mutableStateOf(false) }
    var inited by remember { mutableStateOf(false) }

    fun coverScale(img: Bitmap, vs: IntSize): Float =
        max(vs.width.toFloat() / img.width, vs.height.toFloat() / img.height)

    fun centerOffset(img: Bitmap, vs: IntSize): Offset {
        val cover = coverScale(img, vs)
        return Offset(
            (vs.width - img.width * cover) / 2f,
            (vs.height - img.height * cover) / 2f
        )
    }

    /**
     * 把某个轴上的偏移夹到"内容始终盖满视口"的范围内。
     *
     * 注意：不能直接写 `value.coerceIn(view - content, 0f)`。
     * `coverScale` 是两次除法再乘回来，浮点误差会让 content 比 view 小一点点
     * （例如 2345.9998 对 2346），此时 `view - content` 是 +0.0002，和上限 0f
     * 组成一个"空区间"，`coerceIn` 会抛 IllegalArgumentException —— 表现为
     * "某些尺寸的图在裁剪页一拖动就闪退"（捏合放大时 content 明显大于视口，所以不崩）。
     *
     * 这里显式处理两种边界：内容比视口小 → 居中（offset 为 0 或正数一半）；
     * 否则才夹取，且保证 min <= 0 <= max。
     */
    fun clampAxis(value: Float, view: Int, content: Float): Float {
        if (value.isNaN()) return 0f
        val v = view.toFloat()
        if (content <= v) return (v - content) / 2f   // 盖不满：摆中间，不允许拖动
        return value.coerceIn(v - content, 0f)
    }

    // 首次布局后：有历史裁剪就还原，否则居中铺满
    LaunchedEffect(bmp, viewSize) {
        val img = bmp ?: return@LaunchedEffect
        if (viewSize.width == 0 || viewSize.height == 0 || inited) return@LaunchedEffect
        val cover = coverScale(img, viewSize)
        val c = initial
        if (c != null && c.width() > 0f && c.height() > 0f) {
            val s = viewSize.width / (c.width() * img.width) // 源图像素 → 视图像素
            zoom = (s / cover).coerceIn(1f, 8f)
            offset = Offset(-c.left * img.width * s, -c.top * img.height * s)
        } else {
            zoom = 1f
            offset = centerOffset(img, viewSize)
        }
        inited = true
    }

    fun currentCrop(): RectF? {
        val img = bmp ?: return null
        if (viewSize.width == 0 || viewSize.height == 0) return null
        val s = coverScale(img, viewSize) * zoom
        val l = (-offset.x) / (img.width * s)
        val t = (-offset.y) / (img.height * s)
        val r = (viewSize.width - offset.x) / (img.width * s)
        val b = (viewSize.height - offset.y) / (img.height * s)
        return RectF(
            l.coerceIn(0f, 1f), t.coerceIn(0f, 1f),
            r.coerceIn(0f, 1f), b.coerceIn(0f, 1f)
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 标题行右侧的「更多」：导出到相册 / 删除这张
                var menu by remember { mutableStateOf(false) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "调整裁剪",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Box {
                        IconButton(
                            onClick = { menu = true },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.Filled.MoreVert,
                                contentDescription = "更多",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = menu,
                            onDismissRequest = { menu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("导出到相册") },
                                onClick = {
                                    menu = false
                                    onExport()
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text("删除这张", color = MaterialTheme.colorScheme.error)
                                },
                                onClick = {
                                    menu = false
                                    onDelete()
                                }
                            )
                        }
                    }
                }

                val screenH = LocalConfiguration.current.screenHeightDp.dp
                BoxWithConstraints(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                // 预览框取「可用宽度」与「屏幕高度 58%」的较小者：
                // 竖屏壁纸比例约 0.45，若宽度撑满，高度会超过屏幕，把按钮顶到屏幕外
                val previewW = minOf(maxWidth, screenH * 0.58f * aspect)
                Box(
                    modifier = Modifier
                        .width(previewW)
                        .height(previewW / aspect)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black)
                        .onSizeChanged { viewSize = it }
                        .pointerInput(bmp, viewSize) {
                            detectTransformGestures { centroid, pan, gestureZoom, _ ->
                                val img = bmp ?: return@detectTransformGestures
                                if (viewSize.width == 0 || viewSize.height == 0) {
                                    return@detectTransformGestures
                                }
                                val cover = coverScale(img, viewSize)
                                val oldScale = cover * zoom
                                val newZoom = (zoom * gestureZoom).coerceIn(1f, 8f)
                                val newScale = cover * newZoom
                                // 以捏合中心为锚点，缩放时手指下的内容不跑偏
                                val anchor = (centroid - offset) / oldScale
                                val w = img.width * newScale
                                val h = img.height * newScale
                                val nx = clampAxis(
                                    centroid.x - anchor.x * newScale + pan.x,
                                    viewSize.width, w
                                )
                                val ny = clampAxis(
                                    centroid.y - anchor.y * newScale + pan.y,
                                    viewSize.height, h
                                )
                                zoom = newZoom
                                offset = Offset(nx, ny)
                                cleared = false
                            }
                        }
                ) {
                    val ib = imageBitmap
                    val img = bmp
                    if (ib != null && img != null) {
                        Canvas(Modifier.fillMaxSize()) {
                            val s = coverScale(img, viewSize) * zoom
                            drawImage(
                                image = ib,
                                dstOffset = IntOffset(offset.x.roundToInt(), offset.y.roundToInt()),
                                dstSize = IntSize(
                                    (img.width * s).roundToInt(),
                                    (img.height * s).roundToInt()
                                )
                            )
                        }
                    } else {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("加载中…", color = Color.White)
                        }
                    }
                }
                }

                Text(
                    "双指捏合缩放，拖动调整位置；框内即最终效果",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // 操作行：居中构图 / 取消 / 应用
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = {
                        // 一键回正：缩放回到 1×、位置归中，并清除已保存的裁剪（确认时生效）
                        val img = bmp
                        if (img != null && viewSize.width > 0) {
                            zoom = 1f
                            offset = centerOffset(img, viewSize)
                        }
                        cleared = true
                    }) { Text("居中构图") }
                    TextButton(onClick = onDismiss) { Text("取消") }
                    TextButton(onClick = {
                        onConfirm(if (cleared) null else currentCrop())
                    }) { Text("应用") }
                }
            }
        }
    }
}

/** 当前应用的设置页 package: URI */
private fun packageUri(context: Context): Uri = Uri.parse("package:${context.packageName}")

/**
 * 打开系统设置页。
 *
 * 各系统对设置 ACTION 的支持程度不同：个别系统没有实现某个 ACTION 时会抛异常。
 * 这里先尝试目标页，失败则退回到"应用详情"页，让用户仍能手动找到自启动 /
 * 电池 / 闹钟权限，而不是只弹一句"打不开"。
 */
private fun openSystemSettings(context: Context, intent: Intent) {
    try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return
    } catch (ignored: Exception) {
        // 该系统的设置页没有实现这个 ACTION，走下面的兜底
    }
    try {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri(context))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (ignored: Exception) {
        Toast.makeText(context, "无法打开设置页面，请手动前往系统设置", Toast.LENGTH_SHORT).show()
    }
}

/** 是否已在系统电池优化白名单里（拿不到 PowerManager 时按"未加入"处理） */
private fun isIgnoringBatteryOpt(context: Context): Boolean = try {
    val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    pm?.isIgnoringBatteryOptimizations(context.packageName) ?: false
} catch (t: Throwable) {
    false
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val ctx = LocalContext.current
    val scheme = when {
        Build.VERSION.SDK_INT >= 31 ->
            if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
