package com.example.wallpapercarousel

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke as StrokeStyle
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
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
import com.example.wallpapercarousel.ui.AppBackground
import com.example.wallpapercarousel.ui.AppTheme
import com.example.wallpapercarousel.ui.BrandColor
import com.example.wallpapercarousel.ui.GroupCard
import com.example.wallpapercarousel.ui.GroupEditDialog
import com.example.wallpapercarousel.ui.GroupSortPage
import com.example.wallpapercarousel.ui.SectionHeader
import com.example.wallpapercarousel.ui.StatusCard
import com.example.wallpapercarousel.ui.StatusDot
import com.example.wallpapercarousel.util.BitmapUtil
import com.example.wallpapercarousel.util.GalleryExport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppScreen(sharedUris: MutableStateFlow<List<Uri>>) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    // 画板功能已移除：清掉历史版本留下的副本目录（贴图 + doc.json），别白占着空间
    // 顺手把旧版本的"眼睛排除"迁移成权重 0，用户之前隐藏的图升级后不会突然回来
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            runCatching { java.io.File(ctx.filesDir, "drafts").deleteRecursively() }
            runCatching { Prefs.migrateLegacyExcludes(ctx) }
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
    // 正在调整裁剪的壁纸（null 表示未打开预览页）
    var cropTarget by remember { mutableStateOf<String?>(null) }
    // 排序页对应的壁纸集 id（null 表示未打开）
    var sortingGroupId by remember { mutableStateOf<String?>(null) }
    // 排序页里点缩略图 → 移动到其它壁纸集
    // 轮换间隔下拉 / 后台保障详情弹窗
    var showPermissionSheet by remember { mutableStateOf(false) }

    // 被暂时排除（权重 0 = 隐藏）的壁纸：不参与自动轮换
    // 非默认的轮换权重（默认 1，只有改过的才在这里）
    var weights by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    // 正在调权重的那张壁纸（null = 未打开）
    var weightTarget by remember { mutableStateOf<String?>(null) }
    // 壁纸 → 所属壁纸集 的索引，在 refresh / 排序落库时重建。
    // 以前是在渲染时对每个集遍历一次全部壁纸并逐张查 SharedPreferences，
    // 壁纸一多（几十张 × 几个集）每帧几百次查询，滑动就掉帧。
    var itemsByGroup by remember { mutableStateOf<Map<String, List<String>>>(emptyMap()) }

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
        itemsByGroup = wallpapers.groupBy { Prefs.wallpaperGroup(ctx, it) }
        groups = Prefs.groups(ctx)
        currentGroupId = Prefs.currentGroupId(ctx)
        nextAt = Prefs.getNextTriggerAt(ctx)
        lastApplied = Prefs.getLastApplied(ctx)
        lastNote = Prefs.getLastNote(ctx)
        currentName = Prefs.getLastName(ctx)
        weights = Prefs.weights(ctx)
        refreshPermissions()
    }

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
            Prefs.clearWeight(ctx, name)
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
        itemsByGroup = wallpapers.groupBy { Prefs.wallpaperGroup(ctx, it) }
    }

    /** 改轮换权重：0 = 隐藏（不参与轮换），1 = 默认，上限 99 */
    fun setWeight(name: String, w: Int) {
        Prefs.setWeight(ctx, name, w)
        weights = Prefs.weights(ctx)
        // 权重会改变轮换的候选池，重新排一次闹钟让倒计时与实际情况一致
        if (settings.enabled) RotationScheduler.scheduleNext(ctx)
    }

    /** 批量删除：文件、裁剪、归属、成品图缓存、上次应用记录一起清掉 */
    fun deleteWallpapers(names: List<String>) {
        if (names.isEmpty()) return
        names.forEach { name ->
            WallpaperStore.remove(ctx, name)
            Prefs.clearCrop(ctx, name)
            Prefs.clearWallpaperGroup(ctx, name)
            Prefs.clearWeight(ctx, name)
            WallpaperCache.remove(ctx, name)
            if (Prefs.getLastName(ctx) == name) Prefs.clearLastName(ctx)
            wallpapers.remove(name)
        }
        Prefs.setWallpaperNames(ctx, wallpapers.toList())
        refresh()
        if (settings.enabled) RotationScheduler.scheduleNext(ctx)
        Toast.makeText(ctx, "已删除 ${names.size} 张壁纸", Toast.LENGTH_SHORT).show()
    }

    /**
     * 把选中壁纸的**原文件**存到相册。
     *
     * 不做裁剪、不重新压缩：这一条的用途是"本地丢了还能找回来"，
     * 重新编码会掉画质、丢 EXIF，就不是原图了。
     */
    fun saveOriginals(names: List<String>) {
        if (names.isEmpty()) return
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                GalleryExport.saveOriginals(ctx, names.map { WallpaperStore.file(ctx, it) })
            }
            Toast.makeText(
                ctx,
                if (ok > 0) "已保存 $ok 张原图到相册" else "保存失败，请重试",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    /** 新加的壁纸进"当前应用的组" */
    fun assignToGroup(names: List<String>, groupId: String) {
        names.forEach { Prefs.setWallpaperGroup(ctx, it, groupId) }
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
                // 覆盖安装/被强停会清掉闹钟，这里把断掉的轮换链接回去
                RotationScheduler.ensureAlive(ctx)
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
            // 组里有图但权重都是 0（隐藏）时，和"组是空的"要给出不同提示
            val allHidden = !groupEmpty && wallpapers.none {
                Prefs.wallpaperGroup(ctx, it) == gid && Prefs.weight(ctx, it) > 0
            }
            val msg = when {
                ok -> "已更换壁纸"
                groupEmpty -> "当前壁纸集还没有壁纸"
                allHidden -> "当前壁纸集的壁纸权重都是 0（隐藏）"
                wallpapers.isEmpty() -> "没有可用壁纸"
                else -> "更换失败，请稍后重试"
            }
            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * 一键使用指定壁纸：直接写入桌面壁纸，不弹窗、不跳转，仅用 Toast 给一句反馈。
     * 同时把"上次播放位置"指向这张，顺序轮播下次从这里继续。
     *
     * 手动应用也算"换过一张"，所以成功后把倒计时重新排一遍（现在 + 间隔），
     * 不能沿用原来的闹钟：否则刚挑好的图可能几十秒后就被自动换掉；
     * 而且旧闹钟一旦被系统清掉（覆盖安装/强停），轮换链就再也接不上了。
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
                // 刷新冷却：从这一刻重新计时，interval 分钟后再换下一张
                if (Prefs.load(ctx).enabled) {
                    RotationScheduler.scheduleNext(ctx)
                    nextAt = Prefs.getNextTriggerAt(ctx)
                }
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

    // 当前应用中的壁纸集：状态卡要显示它的名字和张数
    val activeGroup = groups.firstOrNull { it.id == currentGroupId }
    val activeGroupCount = itemsByGroup[currentGroupId]?.size ?: 0
    val backgroundOk = (Build.VERSION.SDK_INT < 31 || canExact) && ignoringBattery
    val missingSetup = buildList {
        if (Build.VERSION.SDK_INT >= 31 && !canExact) add("精确闹钟")
        if (!ignoringBattery) add("电池白名单")
    }.joinToString(" · ")

    AppBackground {
        // 背景透明（由 AppBackground 负责渐变），但必须显式给内容色：
        // contentColorFor(Transparent) 是 Unspecified，会把 LocalContentColor 退回纯黑，
        // 深色模式下所有没自己写颜色的文字（比如「我的壁纸」）都会变成黑字压深底。
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(pageScroll)
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // ── 运行状态：用当前壁纸做背景的主视觉卡 ──
                StatusCard(
                    enabled = settings.enabled,
                    intervalMinutes = settings.intervalMinutes,
                    nextAt = nextAt,
                    lastNote = lastNote,
                    currentName = currentName,
                    groupName = activeGroup?.name,
                    itemCount = activeGroupCount,
                    onToggle = { on ->
                        if (on && wallpapers.isEmpty()) {
                            Toast.makeText(ctx, "请先添加壁纸", Toast.LENGTH_SHORT).show()
                        } else {
                            update(settings.copy(enabled = on))
                        }
                    },
                    onRotateNow = { rotateNow() },
                    onPickInterval = { update(settings.copy(intervalMinutes = it)) }
                )

                // ── 后台运行保障：一行状态，点开看细节 ──
                PermissionBanner(
                    ok = backgroundOk,
                    detail = if (backgroundOk) "重启后会自动恢复轮换" else "$missingSetup 未设置",
                    onClick = { showPermissionSheet = true }
                )

                // ── 我的壁纸：每个壁纸集一张卡片，缩略图自由横滑；长按卡片可拖动调整顺序 ──
                Spacer(Modifier.height(2.dp))
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    SectionHeader(
                        title = "我的壁纸",
                        count = wallpapers.size,
                        trailing = {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                                    .clickable { addGroup() }
                                    .padding(start = 9.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.Add,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    "新建壁纸集",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    )
                }

                if (wallpapers.isEmpty()) {
                    // 首次使用的引导：比起几张空卡片，直接告诉用户下一步做什么
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 22.dp, vertical = 26.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Filled.Add,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Text(
                                "还没有壁纸",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                "选几张图加进来，桌面就会按间隔自动轮换",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(2.dp))
                            Button(
                                onClick = {
                                    val g = groups.firstOrNull { it.id == currentGroupId }
                                        ?: groups.firstOrNull()
                                    if (g != null) addToGroup(g)
                                },
                                shape = RoundedCornerShape(50)
                            ) { Text("添加壁纸") }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { groupsColumnTop = it.positionInRoot().y }
                            .pointerInput(Unit) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { pos ->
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
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        displayGroups.forEach { g ->
                            key(g.id) {
                                val dragging = draggingGroupId == g.id
                                val items = itemsByGroup[g.id].orEmpty()
                                // 外面这层只负责测量槽位位置：里面那层做拖拽位移，测量结果不受影响
                                Box(
                                    modifier = Modifier
                                        .zIndex(if (dragging) 1f else 0f)
                                        .onGloballyPositioned {
                                            groupBounds[g.id] = it.boundsInParent()
                                        }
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
                                        weights = weights,
                                        onWeight = { weightTarget = it },
                                        onEdit = { cropTarget = it }
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                if (versionName.isNotEmpty()) {
                    Text(
                        "壁纸轮播 · v$versionName",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(Modifier.height(28.dp))
            }
        }
    }

    // ── 后台运行保障详情 ──
    if (showPermissionSheet) {
        AlertDialog(
            onDismissRequest = { showPermissionSheet = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text("后台运行保障") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    PermissionRow(
                        ok = Build.VERSION.SDK_INT < 31 || canExact,
                        title = "精确闹钟",
                        detail = when {
                            Build.VERSION.SDK_INT < 31 -> "系统无需额外授权"
                            canExact -> "已授权，间隔更准时"
                            else -> "未授权，换壁纸可能不准时"
                        },
                        actionLabel = if (Build.VERSION.SDK_INT >= 31 && !canExact) "去授权" else null,
                        onAction = { requestExactAlarm() }
                    )
                    PermissionRow(
                        ok = ignoringBattery,
                        title = "电池优化",
                        detail = if (ignoringBattery) "已加入白名单，后台不易被杀"
                        else "未加入，后台可能被系统清理",
                        actionLabel = if (!ignoringBattery) "去设置" else null,
                        onAction = { requestIgnoreBatteryOpt() }
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "另外建议手动确认：\n" +
                            "1. 系统设置 → 应用管理 → 壁纸轮播 → 允许自启动 / 后台活动\n" +
                            "2. 最近任务界面锁定本应用，避免被一键清理\n" +
                            "3. 不同品牌菜单名称不同，以系统实际显示为准",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showPermissionSheet = false }) { Text("知道了") }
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
        )
    }

    // ── 编辑权重（等价于原来的"眼睛"，但可控制随机轮换的概率） ──
    weightTarget?.let { name ->
        WeightDialog(
            name = name,
            initial = weights[name] ?: 1,
            onDismiss = { weightTarget = null },
            onConfirm = { w ->
                weightTarget = null
                setWeight(name, w)
            }
        )
    }

    // ── 整理页：排序 / 多选删除 / 移动到其它集 ──
    val organizingGroup = sortingGroupId?.let { id -> groups.firstOrNull { it.id == id } }
    if (organizingGroup != null) {
        GroupSortPage(
            group = organizingGroup,
            items = wallpapers.filter { Prefs.wallpaperGroup(ctx, it) == organizingGroup.id },
            currentName = currentName,
            onDismiss = { sortingGroupId = null },
            onCommit = { ordered -> applyGroupOrder(organizingGroup, ordered) },
            onDelete = { names -> deleteWallpapers(names) },
            onSaveOriginals = { names -> saveOriginals(names) }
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

/** 权重加减按钮：不用图标库里的图标，直接用「−」「+」字符，省一个依赖 */
@Composable
private fun WeightStep(label: String, enabled: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(if (enabled) scheme.primary.copy(alpha = 0.12f) else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            style = MaterialTheme.typography.titleLarge,
            color = if (enabled) scheme.primary else scheme.onSurface.copy(alpha = 0.25f)
        )
    }
}

/**
 * 权重编辑弹窗：0 = 隐藏（不参与轮换），1 = 默认，上限 99。
 *
 * 直接用数字键盘输入（不用一格一格点），底下再给几个常用的快捷值：
 * 顺手改成 0 就能“藏起来”，跟以前的眼睛一样快。
 */
@Composable
private fun WeightDialog(
    name: String,
    initial: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var text by remember(name) { mutableStateOf(initial.toString()) }
    val value = text.toIntOrNull()?.coerceIn(0, Prefs.WEIGHT_MAX) ?: initial

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = scheme.surfaceContainerHigh,
            contentColor = scheme.onSurface
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("轮换权重", style = MaterialTheme.typography.titleMedium)
                Text(
                    "0 = 隐藏，不参与轮换（顺序、随机都不播）；数字越大，随机轮换越容易抽到。上限 ${Prefs.WEIGHT_MAX}。",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    WeightStep(label = "−", enabled = value > 0) { text = (value - 1).toString() }
                    OutlinedTextField(
                        value = text,
                        onValueChange = { input ->
                            // 只收数字，最多两位；空串时保留（允许删除重输）
                            val digits = input.filter { it.isDigit() }.take(2)
                            text = digits
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.titleMedium.copy(textAlign = TextAlign.Center),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.width(92.dp)
                    )
                    WeightStep(label = "+", enabled = value < Prefs.WEIGHT_MAX) {
                        text = (value + 1).toString()
                    }
                }

                // 常用值快捷选：均分宽度，窄屏也不会挤出去
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0, 1, 2, 3, 5, 10).forEach { q ->
                        val on = value == q
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (on) scheme.primary else scheme.surfaceContainerHighest
                                )
                                .clickable { text = q.toString() },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                if (q == 0) "隐藏" else "×$q",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (on) scheme.onPrimary else scheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) { Text("取消") }
                    Spacer(Modifier.width(6.dp))
                    Button(
                        onClick = { onConfirm(value) },
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)
                    ) { Text("保存") }
                }
            }
        }
    }
}

/**
 * 后台保障提示条。
 *
 * 状态色（绿 / 琥珀）只用在图标底和描边上，正文仍然是主题色，
 * 这样既"能扫到"，又不会让整块区域看起来像个错误警告。
 */
@Composable
private fun PermissionBanner(ok: Boolean, detail: String, onClick: () -> Unit) {
    val accent = if (ok) BrandColor.Green else BrandColor.Amber
    val shape = RoundedCornerShape(18.dp)
    Surface(
        shape = shape,
        color = accent.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.26f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Info,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(15.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (ok) "后台运行已优化" else "后台运行还有待设置项",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                Icons.Filled.KeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier.size(17.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
    }
}

/** 权限详情里的一行：状态点 + 名称/说明 + 可选的跳转胶囊 */
@Composable
private fun PermissionRow(
    ok: Boolean,
    title: String,
    detail: String,
    actionLabel: String?,
    onAction: () -> Unit,
) {
    val accent = if (ok) BrandColor.Green else BrandColor.Amber
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.08f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusDot(accent, 8.dp)
            Spacer(Modifier.width(9.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelLarge)
                Text(
                    detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (actionLabel != null) {
                Text(
                    actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable(onClick = onAction)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

/**
 * 缩略图左上角的**权重**角标（取代原来的眼睛图标）。
 *
 * 点一下弹窗改权重：0 = 隐藏（不参与轮换），1 = 默认，上限 99。
 * 深色玻璃底 + 白字，压在任何封面上都看得清（浅色底用半透明白字会模糊）。
 */
@Composable
private fun WeightBadge(weight: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val hidden = weight <= 0
    Box(
        modifier = modifier
            .height(22.dp)
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.55f))
            .border(1.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (hidden) "隐藏" else "×$weight",
            style = MaterialTheme.typography.labelSmall,
            color = if (hidden) BrandColor.Amber else Color.White,
            maxLines = 1
        )
    }
}

/** 右上角小铅笔：进编辑页 */
@Composable
private fun EditBadge(modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .size(26.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.38f))
            .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Filled.Create,
            contentDescription = "编辑",
            tint = Color.White,
            modifier = Modifier.size(13.dp)
        )
    }
}

/**
 * 单张壁纸缩略图。
 *
 * 一格里塞了四件事，但都放在边上，互不遮挡画面主体：
 * 左上权重角标（点开改权重，0 = 隐藏）、右上铅笔（裁剪）、底部胶囊（立即使用）。
 * 当前正在用的那张描一圈品牌色，不用读文字也能认出来。
 */
@Composable
fun WallpaperItem(
    name: String,
    modifier: Modifier = Modifier,
    onUse: () -> Unit,
    isCurrent: Boolean,
    /** 右上角铅笔：进入裁剪页 */
    onEdit: () -> Unit = {},
    /** 轮换权重：0 = 隐藏（不参与轮换），1 = 默认，上限 99 */
    weight: Int = 1,
    /** 点左上角权重角标：改权重 */
    onWeight: () -> Unit = {},
) {
    val ctx = LocalContext.current
    // "当前使用"态需要一个无水波交互源，用来吞掉点击又不产生误导性反馈
    val noRipple = remember { MutableInteractionSource() }
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(scheme.surfaceContainerHighest)
            // 缩略图本身不响应点击：编辑只走右上角铅笔，避免滑动时误触进编辑页
    ) {
        val thumbFile = remember(name) { WallpaperStore.file(ctx, name) }
        // 命中缓存时首帧就有图，不会先闪一下占位色
        val bitmap by produceState<Bitmap?>(
            initialValue = BitmapUtil.peekThumb(thumbFile.absolutePath, 256),
            key1 = name
        ) {
            if (value == null) {
                value = withContext(BitmapUtil.thumbDispatcher) { BitmapUtil.thumb(thumbFile, 256) }
            }
        }
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = name,
                modifier = Modifier
                    .fillMaxSize()
                    // 权重 0（隐藏）的压暗，一眼能看出它不参与轮换
                    .graphicsLayer { alpha = if (weight <= 0) 0.35f else 1f },
                contentScale = ContentScale.Crop
            )
        }

        // 底部渐隐：底部胶囊按钮在浅色图上也能看清
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(54.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.50f))
                    )
                )
        )

        // 左上角：权重角标（点开改权重；0 = 隐藏）
        WeightBadge(
            weight = weight,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(4.dp),
            onClick = onWeight
        )

        // 右上角铅笔：进入裁剪页
        EditBadge(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp),
            onClick = onEdit
        )

        // 一键使用：玻璃胶囊，贴在缩略图底部居中；已是当前壁纸时显示"当前壁纸"
        // 未使用时也压深色玻璃底：白字落在浅色封面上才不会糊成一片
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp)
                .clip(RoundedCornerShape(50))
                .background(
                    if (isCurrent) scheme.primary
                    else Color.Black.copy(alpha = 0.45f)
                )
                .then(
                    if (isCurrent) {
                        // 已是当前壁纸：吞掉点击，既不重复应用，也不穿透到缩略图打开裁剪页
                        Modifier.clickable(interactionSource = noRipple, indication = null) { }
                    } else {
                        Modifier.clickable(onClick = onUse)
                    }
                )
                .padding(start = 8.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!isCurrent) {
                Icon(
                    Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(Modifier.width(2.dp))
            }
            Text(
                if (isCurrent) "当前壁纸" else "使用",
                style = MaterialTheme.typography.labelSmall,
                color = if (isCurrent) scheme.onPrimary else Color.White
            )
        }

        // 当前壁纸：在裁剪区内侧画一圈品牌色，圆角对齐，不会被 clip 切掉一半
        if (isCurrent) {
            Canvas(Modifier.fillMaxSize()) {
                val inset = 1.5.dp.toPx()
                drawRoundRect(
                    color = scheme.primary,
                    topLeft = Offset(inset, inset),
                    size = androidx.compose.ui.geometry.Size(
                        size.width - inset * 2,
                        size.height - inset * 2
                    ),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                        15.dp.toPx(),
                        15.dp.toPx()
                    ),
                    style = StrokeStyle(2.dp.toPx())
                )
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
    onConfirm: (RectF?) -> Unit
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
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column {
                    Text("编辑壁纸", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        "调整裁剪位置",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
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
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // 操作行：居中构图 / 取消 / 应用
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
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
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("取消") }
                    Spacer(Modifier.width(6.dp))
                    Button(
                        onClick = { onConfirm(if (cleared) null else currentCrop()) },
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 8.dp)
                    ) { Text("应用") }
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

// 主题（配色 / 字号 / 圆角）已移到 ui/Theme.kt，这里只保留页面本身。
