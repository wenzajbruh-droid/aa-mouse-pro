package aa.projek.mp.max.horizon

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class HorizonActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                HorizonApp()
            }
        }
    }
}

private enum class Tab(val label: String) {
    PLAY("Main"), PROFILES("Profil"), MODS("Mod"), SETTINGS("Pengaturan")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HorizonApp() {
    var tab by remember { mutableStateOf(Tab.PLAY) }
    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Text(t.label.take(1)) },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            when (tab) {
                Tab.PLAY -> PlayScreen()
                Tab.PROFILES -> ProfilesScreen()
                Tab.MODS -> ModsScreen()
                Tab.SETTINGS -> SettingsScreen()
            }
        }
    }
}

@Composable
private fun PlayScreen() {
    val v = HorizonRepository.version
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Horizon", style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(8.dp))
        Text("Minecraft ${v.id}", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(24.dp))
        Button(onClick = { /* TODO: panggil engine Horizon */ }, modifier = Modifier.width(220.dp)) {
            Text("Main")
        }
    }
}

@Composable
private fun ProfilesScreen() {
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(HorizonRepository.profiles) { p ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(p.name, style = MaterialTheme.typography.titleMedium)
                    Text("Versi ${p.version} · ${p.lastPlayed}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun ModsScreen() {
    val mods = remember { HorizonRepository.mods }
    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(mods) { m ->
            var on by remember { mutableStateOf(m.enabled) }
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(m.name, style = MaterialTheme.typography.titleMedium)
                        Text(m.description, style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = on, onCheckedChange = { on = it; m.enabled = it })
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen() {
    var vsync by remember { mutableStateOf(true) }
    var style by remember { mutableStateOf(TouchStyle.JOYSTICK) }
    var fps by remember { mutableIntStateOf(144) }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("VSync", Modifier.weight(1f))
            Switch(checked = vsync, onCheckedChange = { vsync = it })
        }
        Text("Batas FPS: $fps")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(60, 120, 144, 260).forEach { f ->
                FilterChip(selected = fps == f, onClick = { fps = f }, label = { Text("$f") })
            }
        }
        Text("Kontrol sentuh")
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TouchStyle.entries.forEach { s ->
                FilterChip(selected = style == s, onClick = { style = s }, label = { Text(s.label) })
            }
        }
    }
}
