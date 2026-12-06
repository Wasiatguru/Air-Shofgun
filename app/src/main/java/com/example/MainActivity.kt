package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.TacticalViewModel
import com.example.ui.scope.ScopeHudScreen
import com.example.ui.screens.BallisticsScreen
import com.example.ui.screens.HubScreen
import com.example.ui.screens.LoadoutsScreen
import com.example.ui.screens.ShotLogScreen
import com.example.ui.theme.AirsoftScopeTheme
import com.example.ui.theme.NvgGreen
import com.example.ui.theme.TacticalObsidian
import com.example.ui.theme.TacticalSurface
import com.example.ui.theme.TacticalSurfaceElevated
import com.example.ui.theme.TacticalTextSecondary

private const val ROUTE_HUB = "hub"
private const val ROUTE_LOADOUTS = "loadouts"
private const val ROUTE_BALLISTICS = "ballistics"
private const val ROUTE_SHOT_LOG = "shot_log"
private const val ROUTE_SCOPE = "scope"

private data class NavTab(val route: String, val label: String, val icon: ImageVector)

class MainActivity : ComponentActivity() {
  private val viewModel: TacticalViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      AirsoftScopeTheme {
        AirsoftScopeTrainerApp(viewModel = viewModel)
      }
    }
  }
}

@Composable
fun AirsoftScopeTrainerApp(viewModel: TacticalViewModel) {
  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route ?: ROUTE_HUB

  val loadouts by viewModel.loadouts.collectAsStateWithLifecycle()
  val activeLoadout by viewModel.activeLoadout.collectAsStateWithLifecycle()
  val prefs by viewModel.userPrefs.collectAsStateWithLifecycle()
  val solution by viewModel.ballisticSolution.collectAsStateWithLifecycle()
  val recentSessions by viewModel.recentSessions.collectAsStateWithLifecycle()

  val tabs =
    listOf(
      NavTab(ROUTE_HUB, "Command", Icons.Default.Home),
      NavTab(ROUTE_LOADOUTS, "Loadouts", Icons.Default.Tune),
      NavTab(ROUTE_BALLISTICS, "Ballistics", Icons.Default.Calculate),
      NavTab(ROUTE_SHOT_LOG, "Logs", Icons.Default.Timer),
    )

  val isScopeRoute = currentRoute == ROUTE_SCOPE
  val isWideScreen = LocalConfiguration.current.screenWidthDp >= 600

  fun navigateTab(route: String) {
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  Scaffold(
    containerColor = TacticalObsidian,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    bottomBar = {
      if (!isScopeRoute && !isWideScreen) {
        NavigationBar(
          containerColor = TacticalSurface,
          windowInsets = WindowInsets.navigationBars,
        ) {
          tabs.forEach { tab ->
            NavigationBarItem(
              selected = currentRoute == tab.route,
              onClick = { navigateTab(tab.route) },
              icon = { Icon(tab.icon, contentDescription = tab.label) },
              label = { Text(tab.label) },
              colors =
                NavigationBarItemDefaults.colors(
                  selectedIconColor = NvgGreen,
                  selectedTextColor = NvgGreen,
                  indicatorColor = TacticalSurfaceElevated,
                  unselectedIconColor = TacticalTextSecondary,
                  unselectedTextColor = TacticalTextSecondary,
                ),
            )
          }
        }
      }
    },
  ) { innerPadding ->
    Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      if (!isScopeRoute && isWideScreen) {
        NavigationRail(
          containerColor = TacticalSurface,
          modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
          tabs.forEach { tab ->
            NavigationRailItem(
              selected = currentRoute == tab.route,
              onClick = { navigateTab(tab.route) },
              icon = { Icon(tab.icon, contentDescription = tab.label) },
              label = { Text(tab.label) },
            )
          }
          NavigationRailItem(
            selected = false,
            onClick = { navController.navigate(ROUTE_SCOPE) },
            icon = { Icon(Icons.Default.GpsFixed, contentDescription = "Scope", tint = NvgGreen) },
            label = { Text("Scope", color = NvgGreen) },
          )
        }
      }

      val contentModifier =
        if (isScopeRoute) Modifier.fillMaxSize()
        else Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)

      Box(modifier = contentModifier) {
        NavHost(navController = navController, startDestination = ROUTE_HUB) {
          composable(ROUTE_HUB) {
            HubScreen(
              activeLoadout = activeLoadout,
              prefs = prefs,
              solution = solution,
              recentSessions = recentSessions,
              onLaunchScope = { mode ->
                viewModel.setScopeMode(mode)
                navController.navigate(ROUTE_SCOPE)
              },
              onNavigateLoadouts = { navigateTab(ROUTE_LOADOUTS) },
              onNavigateBallistics = { navigateTab(ROUTE_BALLISTICS) },
              onNavigateShotLog = { navigateTab(ROUTE_SHOT_LOG) },
            )
          }
          composable(ROUTE_LOADOUTS) {
            LoadoutsScreen(
              loadouts = loadouts,
              activeLoadoutId = activeLoadout.id,
              onSelectLoadout = viewModel::selectLoadout,
              onSaveLoadout = viewModel::saveLoadout,
              onDeleteLoadout = viewModel::deleteLoadout,
            )
          }
          composable(ROUTE_BALLISTICS) {
            BallisticsScreen(
              activeLoadout = activeLoadout,
              targetDistanceM = prefs.targetDistanceM,
              onTargetDistanceChange = viewModel::setTargetDistance,
            )
          }
          composable(ROUTE_SHOT_LOG) {
            ShotLogScreen(
              sessions = recentSessions,
              onDeleteSession = viewModel::deleteSession,
              onClearAll = viewModel::clearSessions,
            )
          }
          composable(ROUTE_SCOPE) {
            ScopeHudScreen(
              viewModel = viewModel,
              onExitScope = { navController.popBackStack() },
            )
          }
        }
      }
    }
  }
}
