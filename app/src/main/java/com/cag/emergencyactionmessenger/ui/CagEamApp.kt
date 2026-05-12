package com.cag.emergencyactionmessenger.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.cag.emergencyactionmessenger.BuildConfig
import androidx.compose.ui.unit.dp
import com.cag.emergencyactionmessenger.ui.screens.DashboardScreen
import com.cag.emergencyactionmessenger.ui.screens.GroupsScreen
import com.cag.emergencyactionmessenger.ui.screens.ReceivedScreen
import com.cag.emergencyactionmessenger.ui.screens.SendEamScreen
import com.cag.emergencyactionmessenger.ui.screens.SentScreen
import com.cag.emergencyactionmessenger.ui.screens.MapScreen
import com.cag.emergencyactionmessenger.ui.screens.SettingsScreen
import com.cag.emergencyactionmessenger.util.RequiredPermissions

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CagEamApp(viewModel: AppViewModel) {
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
        onResult = { }
    )

    LaunchedEffect(Unit) {
        permissionLauncher.launch(RequiredPermissions)
    }

    val tabs = listOf("Dashboard", "Send", "Groups", "Inbox", "Sent", "Settings")
    var selectedTab by remember { mutableIntStateOf(0) }
    val showMap by viewModel.showMap.collectAsState()

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(title = { Text("CAG-EAM v${BuildConfig.VERSION_NAME}") })
        },
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { index, title ->
                    if (index > 0) {
                        VerticalDivider(
                            modifier = Modifier
                                .height(32.dp)
                                .align(Alignment.CenterVertically),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Text(title.take(1)) },
                        label = {
                            Text(
                                title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 10.sp
                            )
                        }
                    )
                }
            }
        }
    ) { padding ->
        when (selectedTab) {
            0 -> DashboardScreen(viewModel = viewModel, modifier = Modifier.padding(padding))
            1 -> SendEamScreen(viewModel = viewModel, modifier = Modifier.padding(padding))
            2 -> GroupsScreen(viewModel = viewModel, modifier = Modifier.padding(padding))
            3 -> ReceivedScreen(viewModel = viewModel, modifier = Modifier.padding(padding))
            4 -> SentScreen(viewModel = viewModel, modifier = Modifier.padding(padding))
            5 -> SettingsScreen(viewModel = viewModel, modifier = Modifier.padding(padding))
        }
    }
    // Full-screen map overlay — sits above the Scaffold when open
    if (showMap) {
        MapScreen(viewModel = viewModel)
    }
    } // end Box
}
