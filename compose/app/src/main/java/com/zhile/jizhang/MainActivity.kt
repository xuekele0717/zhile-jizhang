package com.zhile.jizhang

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zhile.jizhang.data.LedgerStore
import com.zhile.jizhang.data.UpdateCenter
import com.zhile.jizhang.ui.screens.HomeScreen
import com.zhile.jizhang.ui.screens.OrderDetailScreen
import com.zhile.jizhang.ui.screens.OrderEditScreen
import com.zhile.jizhang.ui.screens.OrdersScreen
import com.zhile.jizhang.ui.screens.ProjectDetailScreen
import com.zhile.jizhang.ui.screens.ProjectEditScreen
import com.zhile.jizhang.ui.screens.ProjectsScreen
import com.zhile.jizhang.ui.screens.SettingsScreen
import com.zhile.jizhang.ui.theme.Bg
import com.zhile.jizhang.ui.theme.ZhileBottomBar
import com.zhile.jizhang.ui.theme.ZhileTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        LedgerStore.init(applicationContext)
        UpdateCenter.silentCheck(applicationContext)
        setContent {
            ZhileTheme {
                ZhileApp()
            }
        }
    }
}

/** 二级页面导航目标（底部 4 个 Tab 之外） */
private sealed interface Dest {
    data class ProjectDetail(val id: String) : Dest
    data class ProjectEdit(val id: String?) : Dest
    data class OrderDetail(val id: String) : Dest
    data class OrderEdit(val id: String?, val projectId: String) : Dest
}

@Composable
private fun ZhileApp() {
    // 0 首页 / 1 项目 / 2 订单 / 3 设置
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val stack = remember { mutableStateListOf<Dest>() }

    fun push(d: Dest) {
        stack.add(d)
    }

    fun pop() {
        if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex)
    }

    // 二级 / 三级页面：返回键逐层出栈
    BackHandler(enabled = stack.isNotEmpty()) { pop() }
    // 根页面：不在首页时返回键先回首页
    BackHandler(enabled = stack.isEmpty() && tab != 0) { tab = 0 }

    Box(
        Modifier
            .fillMaxSize()
            .background(Bg)
            .statusBarsPadding()
    ) {
        val top = stack.lastOrNull()
        if (top == null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(bottom = 59.dp)
            ) {
                when (tab) {
                    0 -> HomeScreen(
                        onOpenOrder = { push(Dest.OrderDetail(it)) },
                        onGoTab = { tab = it },
                    )

                    1 -> ProjectsScreen(
                        onOpenProject = { push(Dest.ProjectDetail(it)) },
                        onAddProject = { push(Dest.ProjectEdit(null)) },
                    )

                    2 -> OrdersScreen(
                        onOpenOrder = { push(Dest.OrderDetail(it)) },
                        onAddOrder = {
                            val firstProject = LedgerStore.activeProjects().firstOrNull()
                            if (firstProject == null) {
                                tab = 1
                            } else {
                                push(Dest.OrderEdit(null, firstProject.id))
                            }
                        },
                        onGoProjects = { tab = 1 },
                    )

                    else -> SettingsScreen()
                }
            }
            Box(Modifier.align(Alignment.BottomCenter)) {
                ZhileBottomBar(
                    current = tab,
                    onSelect = { tab = it },
                    badgeOnSettings = UpdateCenter.available != null,
                )
            }
        } else {
            when (top) {
                is Dest.ProjectDetail -> ProjectDetailScreen(
                    projectId = top.id,
                    onBack = { pop() },
                    onEditProject = { push(Dest.ProjectEdit(top.id)) },
                    onOpenOrder = { push(Dest.OrderDetail(it)) },
                    onAddOrder = { push(Dest.OrderEdit(null, top.id)) },
                    onDeleted = {
                        stack.clear()
                        tab = 1
                    },
                )

                is Dest.ProjectEdit -> ProjectEditScreen(
                    projectId = top.id,
                    onClose = { pop() },
                    onDeleted = {
                        stack.clear()
                        tab = 1
                    },
                )

                is Dest.OrderDetail -> OrderDetailScreen(
                    orderId = top.id,
                    onBack = { pop() },
                    onEdit = {
                        val order = LedgerStore.orderById(top.id)
                        if (order != null) push(Dest.OrderEdit(order.id, order.projectId))
                    },
                    onDeleted = {
                        removeOrderPages(stack)
                    },
                )

                is Dest.OrderEdit -> {
                    val close = { pop() }
                    OrderEditScreen(
                        orderId = top.id,
                        initialProjectId = top.projectId,
                        onClose = close,
                        onSaved = { savedId ->
                            if (top.id != null) {
                                // 编辑保存：回到订单详情
                                pop()
                            } else {
                                // 新建保存：把新建页换成新订单的详情
                                pop()
                                push(Dest.OrderDetail(savedId))
                            }
                        },
                        onDeleted = {
                            removeOrderPages(stack)
                        },
                    )
                }
            }
        }
    }
}

/** 删除订单后：退出订单详情 / 编辑页，回到进入订单之前的页面（项目详情或 Tab 页） */
private fun removeOrderPages(stack: MutableList<Dest>) {
    while (stack.isNotEmpty() && (stack.last() is Dest.OrderEdit || stack.last() is Dest.OrderDetail)) {
        stack.removeAt(stack.lastIndex)
    }
}
