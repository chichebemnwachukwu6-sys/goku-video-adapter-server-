package com.example.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.MovieFilter
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.ui.screens.ComposeScreen
import com.example.ui.screens.JobsScreen
import com.example.ui.screens.ServerScreen
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
object RouteCompose

@Serializable
object RouteJobs

@Serializable
object RouteServer

private data class StudioNavItem(
    val route: Any,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun GokuStudioApp(
    viewModel: StudioViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val navItems = remember {
        listOf(
            StudioNavItem(
                route = RouteCompose,
                labelRes = R.string.nav_compose,
                selectedIcon = Icons.Rounded.MovieFilter,
                unselectedIcon = Icons.Outlined.MovieFilter,
                testTag = "nav_compose"
            ),
            StudioNavItem(
                route = RouteJobs,
                labelRes = R.string.nav_jobs,
                selectedIcon = Icons.Rounded.VideoLibrary,
                unselectedIcon = Icons.Outlined.VideoLibrary,
                testTag = "nav_jobs"
            ),
            StudioNavItem(
                route = RouteServer,
                labelRes = R.string.nav_server,
                selectedIcon = Icons.Rounded.Dns,
                unselectedIcon = Icons.Outlined.Dns,
                testTag = "nav_server"
            )
        )
    }

    fun navigateTo(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp
                    ) {
                        navItems.forEach { item ->
                            val selected = currentDestination?.hasRoute(item.route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                icon = {
                                    NavItemIcon(
                                        item = item,
                                        selected = selected,
                                        jobCount = uiState.jobs.size
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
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
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        navItems.forEach { item ->
                            val selected = currentDestination?.hasRoute(item.route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                icon = {
                                    NavItemIcon(
                                        item = item,
                                        selected = selected,
                                        jobCount = uiState.jobs.size
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = RouteCompose,
                    modifier = Modifier.weight(1f)
                ) {
                    composable<RouteCompose> {
                        ComposeScreen(
                            uiState = uiState,
                            onPromptChanged = viewModel::onPromptChanged,
                            onNegativePromptChanged = viewModel::onNegativePromptChanged,
                            onModelSelected = viewModel::onModelSelected,
                            onAspectRatioSelected = viewModel::onAspectRatioSelected,
                            onDurationSelected = viewModel::onDurationSelected,
                            onFpsSelected = viewModel::onFpsSelected,
                            onResolutionSelected = viewModel::onResolutionSelected,
                            onSeedChanged = viewModel::onSeedChanged,
                            onDispatchClick = {
                                viewModel.dispatchGenerationJob {
                                    navigateTo(RouteJobs)
                                }
                            },
                            onOpenServerSetup = { navigateTo(RouteServer) },
                            onCopiedPayload = {
                                scope.launch {
                                    snackbarHostState.showSnackbar("JSON payload copied")
                                }
                            }
                        )
                    }

                    composable<RouteJobs> {
                        JobsScreen(
                            uiState = uiState,
                            onPollJob = viewModel::pollJob,
                            onRemoveJob = viewModel::removeJob,
                            onClearAll = viewModel::clearAllJobs,
                            onCopiedText = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                            onGoToCompose = { navigateTo(RouteCompose) }
                        )
                    }

                    composable<RouteServer> {
                        ServerScreen(
                            uiState = uiState,
                            onServerUrlChanged = viewModel::onDraftServerUrlChanged,
                            onTokenChanged = viewModel::onDraftTokenChanged,
                            onHealthPathChanged = viewModel::onDraftHealthPathChanged,
                            onGeneratePathChanged = viewModel::onDraftGeneratePathChanged,
                            onStatusPathChanged = viewModel::onDraftStatusPathChanged,
                            onSaveConfig = viewModel::saveServerConfig,
                            onTestHealthCheck = viewModel::runHealthCheck
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NavItemIcon(
    item: StudioNavItem,
    selected: Boolean,
    jobCount: Int
) {
    val icon = if (selected) item.selectedIcon else item.unselectedIcon
    val contentDesc = stringResource(item.labelRes)
    if (item.route == RouteJobs && jobCount > 0) {
        BadgedBox(
            badge = {
                Badge {
                    Text(jobCount.toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = contentDesc)
        }
    } else {
        Icon(imageVector = icon, contentDescription = contentDesc)
    }
}
