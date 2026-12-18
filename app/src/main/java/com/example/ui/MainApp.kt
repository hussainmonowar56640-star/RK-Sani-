package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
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
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.ShopScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.VaultScreen
import kotlinx.coroutines.flow.collectLatest

private data class NavDestination(
    val tab: StudioTab,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val destinations = listOf(
    NavDestination(StudioTab.STUDIO, Icons.Rounded.AutoFixHigh, Icons.Outlined.AutoFixHigh),
    NavDestination(StudioTab.SHOP, Icons.Rounded.Storefront, Icons.Outlined.Storefront),
    NavDestination(StudioTab.VAULT, Icons.Rounded.FolderCopy, Icons.Outlined.FolderCopy),
    NavDestination(StudioTab.CHAT, Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline)
)

@Composable
fun MainApp(
    viewModel: StudioViewModel,
    onSignOut: () -> Unit
) {
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.toastMessage.collectLatest { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Back from secondary tabs returns to Studio tab
    BackHandler(enabled = activeTab != StudioTab.STUDIO) {
        viewModel.selectTab(StudioTab.STUDIO)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 700.dp

        if (isExpanded) {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        destinations.forEach { dest ->
                            val selected = activeTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.tab.label
                                    )
                                },
                                label = { Text(dest.tab.label) },
                                modifier = Modifier.testTag("nav_${dest.tab.name.lowercase()}")
                            )
                        }
                    }

                    TabContent(
                        activeTab = activeTab,
                        viewModel = viewModel,
                        contentPadding = PaddingValues(0.dp),
                        onSignOut = onSignOut,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        tonalElevation = 3.dp,
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        destinations.forEach { dest ->
                            val selected = activeTab == dest.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.tab.label
                                    )
                                },
                                label = { Text(dest.tab.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag("nav_${dest.tab.name.lowercase()}")
                            )
                        }
                    }
                }
            ) { innerPadding ->
                TabContent(
                    activeTab = activeTab,
                    viewModel = viewModel,
                    contentPadding = innerPadding,
                    onSignOut = onSignOut,
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                )
            }
        }
    }
}

@Composable
private fun TabContent(
    activeTab: StudioTab,
    viewModel: StudioViewModel,
    contentPadding: PaddingValues,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    Crossfade(
        targetState = activeTab,
        animationSpec = tween(durationMillis = 200),
        label = "tab_content",
        modifier = modifier
    ) { tab ->
        when (tab) {
            StudioTab.STUDIO -> StudioScreen(
                viewModel = viewModel,
                contentPadding = contentPadding,
                onSignOut = onSignOut
            )
            StudioTab.SHOP -> ShopScreen(viewModel = viewModel, contentPadding = contentPadding)
            StudioTab.VAULT -> VaultScreen(viewModel = viewModel, contentPadding = contentPadding)
            StudioTab.CHAT -> ChatScreen(viewModel = viewModel, contentPadding = contentPadding)
        }
    }
}
