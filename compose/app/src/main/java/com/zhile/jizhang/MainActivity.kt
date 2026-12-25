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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.zhile.jizhang.data.LedgerStore
import com.zhile.jizhang.data.UpdateCenter
import com.zhile.jizhang.ui.screens.AccountDetailScreen
import com.zhile.jizhang.ui.screens.AccountEditScreen
import com.zhile.jizhang.ui.screens.AccountsScreen
import com.zhile.jizhang.ui.screens.CashFlowScreen
import com.zhile.jizhang.ui.screens.HomeScreen
import com.zhile.jizhang.ui.screens.OpCostEditScreen
import com.zhile.jizhang.ui.screens.OrderDetailScreen
import com.zhile.jizhang.ui.screens.OrderEditScreen
import com.zhile.jizhang.ui.screens.OrdersScreen
import com.zhile.jizhang.ui.screens.ProjectDetailScreen
import com.zhile.jizhang.ui.screens.ProjectEditScreen
import com.zhile.jizhang.ui.screens.ProjectsScreen
import com.zhile.jizhang.ui.screens.SettingsScreen
import com.zhile.jizhang.ui.theme.Bg
import com.zhile.jizhang.ui.theme.BgTop
import com.zhile.jizhang.ui.theme.ZhileBottomBar
import com.zhile.jizhang.ui.theme.ZhileTheme
import com.zhile.jizhang.ui.theme.ZhileThemeStore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        LedgerStore.init(applicationContext)
        ZhileThemeStore.init(applicationContext)
        UpdateCenter.silentCheck(applicationContext)
        setContent {
            ZhileTheme {
                ZhileApp()
            }
        }
    }
}

/** 二级 / 三级页面导航目标（底部 5 个 Tab 之外） */
private sealed interface Dest {
    data class ProjectDetail(val id: String) : Dest
    data class ProjectEdit(val id: String?, val accountId: String? = null) : Dest
    data class OrderDetail(val id: String) : Dest
    data class OrderEdit(val id: String?, val projectId: String) : Dest
    data class AccountDetail(val id: String) : Dest
    data class AccountEdit(val id: String?) : Dest
    data class OpCostEdit(val accountId: String, val costId: String?) : Dest
    data object CashFlow : Dest
}

@Composable
private fun ZhileApp() {
    // 0 首页 / 1 项目 / 2 订单 / 3 账号 / 4 设置
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val stack = remember { mutableStateListOf<Dest>() }

    fun push(d: Dest) {
        stack.add(d)
    }

    fun pop() {
        if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex)
    }

    fun goTab(index: Int) {
        stack.clear()
        tab = index
    }

    // 二级 / 三级页面：返回键逐层出栈
    BackHandler(enabled = stack.isNotEmpty()) { pop() }
    // 根页面：不在首页时返回键先回首页
    BackHandler(enabled = stack.isEmpty() && tab != 0) { tab = 0 }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(BgTop, Bg, Bg)))
            .statusBarsPadding(),
    ) {
        val top = stack.lastOrNull()
        if (top == null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(bottom = 86.dp),
            ) {
                when (tab) {
                    0 -> HomeScreen(
                        onOpenOrder = { push(Dest.OrderDetail(it)) },
                        onOpenCashFlow = { push(Dest.CashFlow) },
                        onGoTab = { goTab(it) },
                    )

                    1 -> ProjectsScreen(
                        onOpenProject = { push(Dest.ProjectDetail(it)) },
                        onAddProject = {
                            if (LedgerStore.activeAccounts().isEmpty()) {
                                push(Dest.AccountEdit(null))
                            } else {
                                push(Dest.ProjectEdit(null))
                            }
                        },
                    )

                    2 -> OrdersScreen(
                        onOpenOrder = { push(Dest.OrderDetail(it)) },
                        onAddOrder = {
                            val firstProject = LedgerStore.activeProjects().firstOrNull()
                            if (firstProject == null) {
                                goTab(1)
                            } else {
                                push(Dest.OrderEdit(null, firstProject.id))
                            }
                        },
                        onGoProjects = { goTab(1) },
                    )

                    3 -> AccountsScreen(
                        onOpenAccount = { push(Dest.AccountDetail(it)) },
                        onAddAccount = { push(Dest.AccountEdit(null)) },
                    )

                    else -> SettingsScreen()
                }
            }
            Box(Modifier.align(Alignment.BottomCenter)) {
                ZhileBottomBar(
                    current = tab,
                    onSelect = { goTab(it) },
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
                    onDeleted = { pop() },
                )

                is Dest.ProjectEdit -> {
                    var savedId by remember(top.id, top.accountId) { mutableStateOf<String?>(null) }
                    ProjectEditScreen(
                        projectId = top.id,
                        accountId = top.accountId,
                        onClose = {
                            val sid = savedId
                            if (sid != null) {
                                stack[stack.lastIndex] = Dest.ProjectDetail(sid)
                            } else {
                                pop()
                            }
                        },
                        onSaved = { if (top.id == null) savedId = it },
                        onDeleted = { removeProjectPages(stack) },
                    )
                }

                is Dest.OrderDetail -> OrderDetailScreen(
                    orderId = top.id,
                    onBack = { pop() },
                    onEdit = {
                        val order = LedgerStore.orderById(top.id)
                        if (order != null) push(Dest.OrderEdit(order.id, order.projectId))
                    },
                    onDeleted = { removeOrderPages(stack) },
                )

                is Dest.OrderEdit -> {
                    var savedId by remember(top.id, top.projectId) { mutableStateOf<String?>(null) }
                    OrderEditScreen(
                        orderId = top.id,
                        initialProjectId = top.projectId,
                        onClose = {
                            val sid = savedId
                            if (sid != null && top.id == null) {
                                // 新建保存：把新建页换成新订单详情
                                stack[stack.lastIndex] = Dest.OrderDetail(sid)
                            } else {
                                pop()
                            }
                        },
                        onSaved = { if (top.id == null) savedId = it },
                        onDeleted = { removeOrderPages(stack) },
                    )
                }

                is Dest.AccountDetail -> AccountDetailScreen(
                    accountId = top.id,
                    onBack = { pop() },
                    onEditAccount = { push(Dest.AccountEdit(top.id)) },
                    onOpenProject = { push(Dest.ProjectDetail(it)) },
                    onAddProject = { push(Dest.ProjectEdit(null, accountId = top.id)) },
                    onAddCost = { costId -> push(Dest.OpCostEdit(top.id, costId)) },
                    onOpenOrder = { push(Dest.OrderDetail(it)) },
                )

                is Dest.AccountEdit -> {
                    var savedId by remember(top.id) { mutableStateOf<String?>(null) }
                    AccountEditScreen(
                        accountId = top.id,
                        onClose = {
                            val sid = savedId
                            if (sid != null && top.id == null) {
                                stack[stack.lastIndex] = Dest.AccountDetail(sid)
                            } else {
                                pop()
                            }
                        },
                        onSaved = { if (top.id == null) savedId = it },
                    )
                }

                is Dest.OpCostEdit -> OpCostEditScreen(
                    accountId = top.accountId,
                    costId = top.costId,
                    onClose = { pop() },
                )

                Dest.CashFlow -> CashFlowScreen(onBack = { pop() })
            }
        }
    }
}

/** 删除订单后：退出订单详情 / 编辑页，回到进入订单之前的页面（项目详情、账号详情或 Tab 页） */
private fun removeOrderPages(stack: MutableList<Dest>) {
    while (stack.isNotEmpty() && (stack.last() is Dest.OrderEdit || stack.last() is Dest.OrderDetail)) {
        stack.removeAt(stack.lastIndex)
    }
}

/** 删除项目后：连续退出项目编辑 / 项目详情页 */
private fun removeProjectPages(stack: MutableList<Dest>) {
    while (stack.isNotEmpty() && (stack.last() is Dest.ProjectEdit || stack.last() is Dest.ProjectDetail)) {
        stack.removeAt(stack.lastIndex)
    }
}
