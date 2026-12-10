package com.isle.companion.ui.screen.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.isle.companion.di.appContainer
import com.isle.companion.ui.theme.GlassCard
import com.isle.companion.ui.theme.IsleBlue
import com.isle.companion.ui.theme.IsleGold
import com.isle.companion.ui.theme.IslePurple
import com.isle.companion.ui.theme.RelationBestie
import com.isle.companion.ui.theme.isleBackground
import com.isle.companion.ui.theme.liquidGlass
import com.isle.companion.ui.theme.liquidGlassSource
import com.isle.companion.ui.theme.rememberLiquidGlassState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenProfileAccount: () -> Unit,
    onOpenModelConfig: () -> Unit,
    onOpenStyleConfig: () -> Unit,
    onOpenAbout: () -> Unit,
    isTab: Boolean = false
) {
    val context = LocalContext.current
    val container = context.appContainer
    val viewModel: SettingsViewModel = viewModel(
        factory = viewModelFactory { initializer { SettingsViewModel(container) } }
    )
    val settings by viewModel.settings.collectAsState()
    val account by container.localAuthRepository.account.collectAsState()
    var showDemoResetDialog by remember { mutableStateOf(false) }
    var showSafetyDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun dial(number: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")))
        }
    }

    val hazeState = rememberLiquidGlassState()

    Scaffold(
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                modifier = Modifier.liquidGlass(hazeState),
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { Text(if (isTab) "我的" else "设置") },
                navigationIcon = {
                    if (!isTab) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .isleBackground()
                .liquidGlassSource(hazeState)
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = padding.calculateTopPadding() + 8.dp,
                    bottom = 16.dp
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            if (isTab) {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = account?.nickname ?: "游客模式",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (account != null) {
                                "本地匿名账户 · 数据默认只在本机"
                            } else {
                                "点击「我的资料与账户」创建本地账户"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                HorizontalDivider()
            }

            // ===== 二级页面入口 =====
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                SettingsRow(
                    icon = Icons.Filled.Person,
                    tint = IslePurple,
                    title = "我的资料与账户",
                    subtitle = account?.let { "本地账户 · ${it.nickname}" } ?: "游客模式 · 点击创建本地账户",
                    onClick = onOpenProfileAccount
                )
            }

            GlassCard(modifier = Modifier.fillMaxWidth()) {
                SettingsRow(
                    icon = Icons.Filled.Shield,
                    tint = MaterialTheme.colorScheme.error,
                    title = "心理援助资源",
                    subtitle = "12356 · 120/110 · 学校心理中心",
                    onClick = { showSafetyDialog = true }
                )
            }

            GlassCard(modifier = Modifier.fillMaxWidth()) {
                SettingsRow(
                    icon = Icons.Filled.Restore,
                    tint = IsleBlue,
                    title = "重置演示数据",
                    subtitle = "恢复 3 个角色、6 条记忆与示例对话",
                    onClick = { showDemoResetDialog = true }
                )
            }

            GlassCard(modifier = Modifier.fillMaxWidth()) {
                SettingsRow(
                    icon = Icons.Filled.Memory,
                    tint = IsleBlue,
                    title = "模型服务",
                    subtitle = when {
                        settings.usingBuiltInKey -> "内置配置 · ${settings.effectiveModel}"
                        settings.isConfigured -> "已配置 · ${settings.effectiveModel}"
                        else -> "未配置，点击填写 API Key"
                    },
                    onClick = onOpenModelConfig
                )
            }

            GlassCard(modifier = Modifier.fillMaxWidth()) {
                SettingsRow(
                    icon = Icons.Filled.Tune,
                    tint = IsleGold,
                    title = "回复风格",
                    subtitle = "温度 %.1f".format(settings.temperature),
                    onClick = onOpenStyleConfig
                )
            }

            GlassCard(modifier = Modifier.fillMaxWidth()) {
                SettingsRow(
                    icon = Icons.Filled.Info,
                    tint = RelationBestie,
                    title = "关于心屿",
                    subtitle = "项目介绍、技术亮点与隐私安全",
                    onClick = onOpenAbout
                )
            }

            Spacer(Modifier.height(8.dp))
        }
    }

    if (showSafetyDialog) {
        AlertDialog(
            onDismissRequest = { showSafetyDialog = false },
            title = { Text("如果现在很难受") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "你不需要一个人扛着。可以联系：\n\n" +
                            "· 全国心理援助热线 12356（以当地开通情况为准）\n" +
                            "· 紧急情况 120 / 110\n" +
                            "· 学校心理中心 / 辅导员\n" +
                            "· 身边可信任的人\n\n" +
                            "心屿不是心理咨询或医疗诊断工具；危机时请优先联系真人。"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { dial("12356") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("拨打 12356")
                        }
                        OutlinedButton(
                            onClick = { dial("120") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("拨打 120")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSafetyDialog = false }) { Text("我知道了") }
            }
        )
    }

    if (showDemoResetDialog) {
        AlertDialog(
            onDismissRequest = { showDemoResetDialog = false },
            title = { Text("重置演示数据") },
            text = { Text("将清空当前的角色、聊天、记忆和图片，并恢复演示数据。此操作无法撤销。") },
            confirmButton = {
                TextButton(onClick = {
                    showDemoResetDialog = false
                    viewModel.resetDemoData {
                        scope.launch { snackbarHostState.showSnackbar("演示数据已重置") }
                    }
                }) { Text("重置") }
            },
            dismissButton = {
                TextButton(onClick = { showDemoResetDialog = false }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
