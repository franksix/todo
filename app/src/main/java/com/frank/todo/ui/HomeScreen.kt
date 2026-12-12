package com.frank.todo.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures // 新增
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput // 新增
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.frank.todo.data.Project
import com.frank.todo.viewmodel.HomeViewModel
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(onOpenProject: (Long) -> Unit, onOpenSettings: () -> Unit) {
    val context = LocalContext.current
    val vm: HomeViewModel = viewModel()
    val projects by vm.projects.collectAsState()

    var showCreateDialog by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }

    // 多选模式状态
    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedProjectIds by remember { mutableStateOf(setOf<Long>()) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    // 退出多选模式时清空选中项
    LaunchedEffect(isSelectionMode) {
        if (!isSelectionMode) selectedProjectIds = emptySet()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            // 只有不在多选模式时，才显示 FAB
            if (!isSelectionMode) {
                FloatingActionButton(
                    onClick = { showCreateDialog = true }, // 原生点击事件
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                    // 使用 pointerInput 专门拦截长按事件，这样不会影响原生的点击
                    modifier = Modifier.pointerInput(Unit) {
                        detectTapGestures(
                            onLongPress = { isSelectionMode = true }
                        )
                    }
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "新建项目")
                }
            }
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            // 顶部标题栏
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isSelectionMode) {
                    // 多选模式标题栏
                    TextButton(onClick = { isSelectionMode = false }) {
                        Text("取消", color = MaterialTheme.colorScheme.onBackground)
                    }
                    Text(
                        "已选 ${selectedProjectIds.size} 项",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center
                    )
                    IconButton(onClick = {
                        if (selectedProjectIds.size == projects.size) {
                            selectedProjectIds = emptySet()
                        } else {
                            selectedProjectIds = projects.map { it.id }.toSet()
                        }
                    }) {
                        Icon(
                            if (selectedProjectIds.size == projects.size) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = "全选",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    IconButton(onClick = { if (selectedProjectIds.isNotEmpty()) showDeleteDialog = true }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "删除", tint = Color.Red)
                    }
                } else {
                    // 正常模式标题栏
                    Text(
                        "项目",
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "设置",
                            tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                        )
                    }
                }
            }

            // 列表内容
            if (projects.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("点右下角 + 新建一个项目", color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f))
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(projects, key = { it.id }) { project ->
                        ProjectCard(
                            project = project,
                            isSelectionMode = isSelectionMode,
                            isSelected = selectedProjectIds.contains(project.id),
                            onClick = {
                                if (isSelectionMode) {
                                    // 多选模式下点击：切换选中
                                    selectedProjectIds = if (selectedProjectIds.contains(project.id)) {
                                        selectedProjectIds - project.id
                                    } else {
                                        selectedProjectIds + project.id
                                    }
                                } else {
                                    // 正常模式点击：进入详情
                                    onOpenProject(project.id)
                                }
                            },
                            onLongClick = {
                                // 长按项目卡片也进入多选
                                if (!isSelectionMode) {
                                    isSelectionMode = true
                                    selectedProjectIds = setOf(project.id)
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    // 新建项目弹窗
    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("新建项目") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    placeholder = { Text("项目名称") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.createProject(name)
                    name = ""
                    showCreateDialog = false
                }) { Text("创建") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false; name = "" }) { Text("取消") }
            }
        )
    }

    // 确认删除弹窗
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("确认删除") },
            text = { Text("确定要删除选中的 ${selectedProjectIds.size} 个项目吗？项目内的所有图片将被永久删除。") },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteProjects(context, selectedProjectIds.toList())
                    isSelectionMode = false
                    showDeleteDialog = false
                }) { Text("删除", color = Color.Red) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("取消") }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProjectCard(
    project: Project,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val context = LocalContext.current
    var cover by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(project.id) {
        val dao = com.frank.todo.data.AppDatabase.getInstance(context).projectDao()
        cover = dao.getFirstImage(project.id)?.filePath
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center
            ) {
                if (cover != null) {
                    AsyncImage(
                        model = File(cover!!),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text("📷", fontSize = 24.sp)
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(project.name, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(2.dp))
                Text("项目", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f))
            }

            // 多选模式下的勾选状态图标
            if (isSelectionMode) {
                Icon(
                    imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)
                )
            }
        }

        // 多选模式下的半透明遮罩
        if (isSelectionMode) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = if (isSelected) 0.15f else 0f))
            )
        }
    }
}