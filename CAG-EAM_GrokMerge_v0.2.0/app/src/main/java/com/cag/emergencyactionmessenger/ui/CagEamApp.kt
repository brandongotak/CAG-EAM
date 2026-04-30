package com.cag.emergencyactionmessenger.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.cag.emergencyactionmessenger.ui.screens.GroupsScreen
import com.cag.emergencyactionmessenger.ui.screens.ReceivedScreen
import com.cag.emergencyactionmessenger.ui.screens.SendEamScreen
import com.cag.emergencyactionmessenger.ui.screens.SentScreen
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

    val tabs = listOf("Send EAM", "Groups", "Received", "Sent")
    var selectedTab by remember { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("CAG-EAM v0.2.0") }
            )
        },
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { index, title ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Text(title.take(1)) },
                        label = { Text(title) }
                    )
                }
            }
        }
    ) { padding ->
        when (selectedTab) {
            0 -> SendEamScreen(viewModel = viewModel, modifier = Modifier.padding(padding))
            1 -> GroupsScreen(viewModel = viewModel, modifier = Modifier.padding(padding))
            2 -> ReceivedScreen(viewModel = viewModel, modifier = Modifier.padding(padding))
            3 -> SentScreen(viewModel = viewModel, modifier = Modifier.padding(padding))
        }
    }
}
