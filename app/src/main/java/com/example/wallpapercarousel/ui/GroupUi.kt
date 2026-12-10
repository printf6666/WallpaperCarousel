package com.example.wallpapercarousel.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.wallpapercarousel.data.Prefs

/**
 * 编辑单个壁纸集：名称、组内切换方式，左下角可删除该壁纸集。
 *
 * 用自定义 Dialog 而不是 AlertDialog，是因为要把「删除壁纸集」固定在左下角，
 * 与右下角的「取消 / 保存」分开，避免误触。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupEditDialog(
    group: Prefs.Group,
    canDelete: Boolean,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onConfirm: (Prefs.Group) -> Unit,
) {
    var name by remember(group.id) { mutableStateOf(group.name) }
    var mode by remember(group.id) { mutableIntStateOf(group.mode) }
    val scheme = MaterialTheme.colorScheme

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .heightIn(max = 560.dp),
                shape = RoundedCornerShape(28.dp),
                color = scheme.surfaceContainerHigh,
                contentColor = scheme.onSurface
            ) {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
                    Text("壁纸集设置", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "名称只影响显示；切换方式决定自动轮换时怎么挑下一张",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(16.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("名称") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(16.dp))
                    Text("组内切换方式", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(7.dp))
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = mode == Prefs.MODE_SEQUENTIAL,
                            onClick = { mode = Prefs.MODE_SEQUENTIAL },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                        ) { Text("顺序") }
                        SegmentedButton(
                            selected = mode == Prefs.MODE_RANDOM,
                            onClick = { mode = Prefs.MODE_RANDOM },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                        ) { Text("随机") }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (mode == Prefs.MODE_RANDOM) {
                            "随机抽取，权重高的更容易被抽到；权重 0 不参与"
                        } else {
                            "按整理页里的顺序一张张往下走；权重 0 不参与"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(20.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // 左下角：删除壁纸集（红色描边）。点了会再弹一次确认：
                        // 组里的壁纸会一起删除，不可恢复（不再并入其它壁纸集）
                        OutlinedButton(
                            onClick = onDelete,
                            enabled = canDelete,
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                            border = BorderStroke(
                                1.dp,
                                if (canDelete) scheme.error.copy(alpha = 0.7f)
                                else scheme.onSurface.copy(alpha = 0.12f)
                            )
                        ) {
                            Text(
                                "删除壁纸集",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (canDelete) scheme.error
                                else scheme.onSurface.copy(alpha = 0.38f)
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = onDismiss) { Text("取消") }
                        Spacer(Modifier.size(4.dp))
                        Button(
                            onClick = {
                                onConfirm(
                                    group.copy(
                                        name = name.trim().ifBlank { group.name },
                                        mode = mode,
                                    )
                                )
                            },
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)
                        ) { Text("保存") }
                    }
                }
            }
        }
    }
}
