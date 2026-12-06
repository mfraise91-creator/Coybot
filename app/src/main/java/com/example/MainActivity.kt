package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AppTab
import com.example.ui.QuantUiState
import com.example.ui.QuantViewModel
import com.example.ui.screens.PlaybookScreen
import com.example.ui.screens.TelemetryScreen
import com.example.ui.screens.TerminalScreen
import com.example.ui.theme.BtcQuantTheme
import com.example.ui.theme.LocalQuantPalette
import com.example.ui.theme.QuantTextStyles
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
  private val viewModel: QuantViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val state by viewModel.uiState.collectAsStateWithLifecycle()
      BtcQuantTheme(darkTheme = state.isDarkTheme) {
        BtcQuantApp(
          state = state,
          viewModel = viewModel,
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BtcQuantApp(
  state: QuantUiState,
  viewModel: QuantViewModel,
) {
  val palette = LocalQuantPalette.current
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  val copiedMsg = stringResource(R.string.report_copied)

  // BackHandler on secondary tabs returns to Terminal
  BackHandler(enabled = state.activeTab != AppTab.TERMINAL) {
    viewModel.selectTab(AppTab.TERMINAL)
  }

  LaunchedEffect(state.statusBanner) {
    val msg = state.statusBanner
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.dismissBanner()
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 700.dp

    Scaffold(
      modifier = Modifier.fillMaxSize(),
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      topBar = {
        TopAppBar(
          colors =
            TopAppBarDefaults.topAppBarColors(
              containerColor = MaterialTheme.colorScheme.background,
              titleContentColor = MaterialTheme.colorScheme.onBackground,
            ),
          title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Text(
                text = "BTC/USDT",
                style = MaterialTheme.typography.titleLarge,
              )
              Spacer(modifier = Modifier.width(8.dp))
              Box(
                modifier =
                  Modifier
                    .background(palette.surfaceElevated, RoundedCornerShape(8.dp))
                    .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
              ) {
                Text(
                  text = state.telemetry.roundTimeframe.label,
                  style = QuantTextStyles.MonoCompact,
                  color = palette.vwap,
                )
              }
            }
          },
          actions = {
            IconButton(
              onClick = { viewModel.fetchLiveMarketData() },
              enabled = !state.isFetchingLive,
              modifier = Modifier.testTag("topbar_fetch_live"),
            ) {
              if (state.isFetchingLive) {
                CircularProgressIndicator(
                  modifier = Modifier.size(20.dp),
                  strokeWidth = 2.dp,
                  color = palette.vwap,
                )
              } else {
                Icon(
                  imageVector = Icons.Filled.CloudDownload,
                  contentDescription = stringResource(R.string.fetch_live),
                  tint = palette.vwap,
                )
              }
            }
            IconButton(
              onClick = { viewModel.toggleTheme() },
              modifier = Modifier.testTag("topbar_toggle_theme"),
            ) {
              Icon(
                imageVector = Icons.Filled.Brightness4,
                contentDescription = "Toggle Dark/Light Terminal Theme",
              )
            }
          },
        )
      },
      bottomBar = {
        if (!useRail) {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
          ) {
            NavDestinationItem(
              selected = state.activeTab == AppTab.TERMINAL,
              onClick = { viewModel.selectTab(AppTab.TERMINAL) },
              label = stringResource(R.string.nav_terminal),
              selectedIcon = Icons.Filled.Analytics,
              unselectedIcon = Icons.Outlined.Analytics,
              tag = "nav_terminal",
            )
            NavDestinationItem(
              selected = state.activeTab == AppTab.TELEMETRY,
              onClick = { viewModel.selectTab(AppTab.TELEMETRY) },
              label = stringResource(R.string.nav_telemetry),
              selectedIcon = Icons.Filled.Tune,
              unselectedIcon = Icons.Outlined.Tune,
              tag = "nav_telemetry",
            )
            NavDestinationItem(
              selected = state.activeTab == AppTab.PLAYBOOK,
              onClick = { viewModel.selectTab(AppTab.PLAYBOOK) },
              label = stringResource(R.string.nav_playbook),
              selectedIcon = Icons.Filled.MenuBook,
              unselectedIcon = Icons.Outlined.MenuBook,
              tag = "nav_playbook",
            )
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier =
          Modifier
            .fillMaxSize()
            .padding(innerPadding),
      ) {
        AnimatedVisibility(visible = useRail) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
          ) {
            NavigationRailItem(
              selected = state.activeTab == AppTab.TERMINAL,
              onClick = { viewModel.selectTab(AppTab.TERMINAL) },
              icon = {
                Icon(
                  if (state.activeTab == AppTab.TERMINAL) Icons.Filled.Analytics else Icons.Outlined.Analytics,
                  contentDescription = stringResource(R.string.nav_terminal),
                )
              },
              label = { Text(stringResource(R.string.nav_terminal)) },
              modifier = Modifier.testTag("rail_terminal"),
            )
            NavigationRailItem(
              selected = state.activeTab == AppTab.TELEMETRY,
              onClick = { viewModel.selectTab(AppTab.TELEMETRY) },
              icon = {
                Icon(
                  if (state.activeTab == AppTab.TELEMETRY) Icons.Filled.Tune else Icons.Outlined.Tune,
                  contentDescription = stringResource(R.string.nav_telemetry),
                )
              },
              label = { Text(stringResource(R.string.nav_telemetry)) },
              modifier = Modifier.testTag("rail_telemetry"),
            )
            NavigationRailItem(
              selected = state.activeTab == AppTab.PLAYBOOK,
              onClick = { viewModel.selectTab(AppTab.PLAYBOOK) },
              icon = {
                Icon(
                  if (state.activeTab == AppTab.PLAYBOOK) Icons.Filled.MenuBook else Icons.Outlined.MenuBook,
                  contentDescription = stringResource(R.string.nav_playbook),
                )
              },
              label = { Text(stringResource(R.string.nav_playbook)) },
              modifier = Modifier.testTag("rail_playbook"),
            )
          }
        }

        Column(
          modifier = Modifier.fillMaxSize(),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Box(
            modifier =
              Modifier
                .fillMaxSize()
                .widthIn(max = 980.dp),
          ) {
            when (state.activeTab) {
              AppTab.TERMINAL ->
                TerminalScreen(
                  state = state,
                  onSelectMode = viewModel::setMode,
                  onSelectTimeframe = viewModel::setTimeframe,
                  onLockBaseline = viewModel::lockCurrentAsBaseline,
                  onSaveSnapshot = viewModel::saveCurrentSnapshot,
                  onReportCopied = {
                    scope.launch { snackbarHostState.showSnackbar(copiedMsg) }
                  },
                )
              AppTab.TELEMETRY ->
                TelemetryScreen(
                  state = state,
                  onApplyPreset = viewModel::applyPreset,
                  onFetchLive = viewModel::fetchLiveMarketData,
                  onRawTextChange = viewModel::updateRawTelemetryInput,
                  onParseRawText = viewModel::parseAndApplyRawTelemetry,
                  onUpdateTelemetry = viewModel::updateTelemetry,
                  onUpdateHigherTfBias = viewModel::updateHigherTfBias,
                  onUpdateMacdSlope = viewModel::updateMacdSlope,
                  onUpdateWickRejection = viewModel::updateWickRejection,
                )
              AppTab.PLAYBOOK ->
                PlaybookScreen(
                  state = state,
                  onLoadSnapshot = viewModel::loadSnapshot,
                )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.NavDestinationItem(
  selected: Boolean,
  onClick: () -> Unit,
  label: String,
  selectedIcon: androidx.compose.ui.graphics.vector.ImageVector,
  unselectedIcon: androidx.compose.ui.graphics.vector.ImageVector,
  tag: String,
) {
  NavigationBarItem(
    selected = selected,
    onClick = onClick,
    icon = {
      Icon(
        imageVector = if (selected) selectedIcon else unselectedIcon,
        contentDescription = label,
      )
    },
    label = { Text(label) },
    modifier = Modifier.testTag(tag),
  )
}
