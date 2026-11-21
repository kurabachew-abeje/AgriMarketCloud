package com.example.agrimarket

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.agrimarket.data.AppContainer
import com.example.agrimarket.ui.navigation.AgriNavigation
import com.example.agrimarket.ui.theme.SmartAgriculturalMarketplaceTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppContainer.initialize(applicationContext)

        setContent {
            SmartAgriculturalMarketplaceTheme {
                LocalNetworkPermissionGate {
                    AgriNavigation()
                }
            }
        }
    }
}

@Composable
private fun LocalNetworkPermissionGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val permission = Manifest.permission.ACCESS_LOCAL_NETWORK
    val permissionGrantedOnStart = remember(context) {
        Build.VERSION.SDK_INT < 37 ||
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }
    var hasLocalNetworkPermission by rememberSaveable {
        mutableStateOf(permissionGrantedOnStart)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasLocalNetworkPermission = granted || Build.VERSION.SDK_INT < 37
    }

    if (hasLocalNetworkPermission) {
        content()
    } else {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.local_network_permission_title),
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(text = stringResource(R.string.local_network_permission_message))
                Button(onClick = { permissionLauncher.launch(permission) }) {
                    Text(text = stringResource(R.string.local_network_permission_button))
                }
                Text(
                    text = stringResource(R.string.local_network_permission_settings_hint),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}