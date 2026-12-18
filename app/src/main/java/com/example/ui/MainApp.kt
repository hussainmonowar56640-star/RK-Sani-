package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.screens.AiSupportScreen
import com.example.ui.screens.CartOrdersScreen
import com.example.ui.screens.RkShopHomeScreen
import com.example.ui.screens.SupportOwnerScreen

private data class RkNavItem(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val RK_NAV_ITEMS = listOf(
    RkNavItem("দোকান", Icons.Filled.Storefront, Icons.Outlined.Storefront, "nav_shop"),
    RkNavItem("ব্যাগ", Icons.Filled.ShoppingBag, Icons.Outlined.ShoppingBag, "nav_cart"),
    RkNavItem("AI সাহায্য", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_ai"),
    RkNavItem("সাপোর্ট", Icons.Filled.SupportAgent, Icons.Outlined.SupportAgent, "nav_support")
)

@Composable
fun RkShopsApp(
    viewModel: RkShopsViewModel = viewModel()
) {
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val cartLines by viewModel.cartLines.collectAsStateWithLifecycle()
    val cartCount by viewModel.cartCount.collectAsStateWithLifecycle()
    val orders by viewModel.orders.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val aiMessages by viewModel.aiMessages.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val pendingOwnerAddDialog by viewModel.pendingOwnerAddDialog.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.toastEvent.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (selectedTab != 0) {
        BackHandler { viewModel.selectTab(0) }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 640.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        RK_NAV_ITEMS.forEachIndexed { index, item ->
                            NavigationBarItem(
                                selected = selectedTab == index,
                                onClick = { viewModel.selectTab(index) },
                                icon = {
                                    RkNavIcon(
                                        item = item,
                                        selected = selectedTab == index,
                                        badgeCount = if (index == 1) cartCount else 0
                                    )
                                },
                                label = { Text(item.label, maxLines = 1) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        RK_NAV_ITEMS.forEachIndexed { index, item ->
                            NavigationRailItem(
                                selected = selectedTab == index,
                                onClick = { viewModel.selectTab(index) },
                                icon = {
                                    RkNavIcon(
                                        item = item,
                                        selected = selectedTab == index,
                                        badgeCount = if (index == 1) cartCount else 0
                                    )
                                },
                                label = { Text(item.label, maxLines = 1) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                when (selectedTab) {
                    0 -> RkShopHomeScreen(
                        products = products,
                        cartCount = cartCount,
                        isOwnerUnlocked = profile.isOwnerUnlocked,
                        pendingOwnerAddDialog = pendingOwnerAddDialog,
                        viewModel = viewModel,
                        onOpenCart = { viewModel.selectTab(1) },
                        onOpenAiSupport = { viewModel.selectTab(2) },
                        onOpenOwnerPortal = { viewModel.selectTab(3) }
                    )
                    1 -> CartOrdersScreen(
                        cartLines = cartLines,
                        orders = orders,
                        profile = profile,
                        viewModel = viewModel,
                        onGoToShop = { viewModel.selectTab(0) }
                    )
                    2 -> AiSupportScreen(
                        messages = aiMessages,
                        aiState = aiState,
                        viewModel = viewModel
                    )
                    3 -> SupportOwnerScreen(
                        profile = profile,
                        totalProducts = products.size,
                        inStockProducts = products.count { it.inStock },
                        totalOrders = orders.size,
                        viewModel = viewModel
                    )
                }
            }
        }
    }
}

@Composable
private fun RkNavIcon(item: RkNavItem, selected: Boolean, badgeCount: Int) {
    val icon = if (selected) item.selectedIcon else item.unselectedIcon
    if (badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge(containerColor = MaterialTheme.colorScheme.primary) {
                    Text(badgeCount.toString(), color = MaterialTheme.colorScheme.onPrimary)
                }
            }
        ) {
            Icon(icon, contentDescription = item.label)
        }
    } else {
        Icon(icon, contentDescription = item.label)
    }
}
