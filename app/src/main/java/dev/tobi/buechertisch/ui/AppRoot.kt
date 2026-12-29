package dev.tobi.buechertisch.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.flow.collectLatest

private val tabs = listOf(
    Triple("stock", "Bestand", Icons.AutoMirrored.Outlined.LibraryBooks),
    Triple("sales", "Verkäufe", Icons.Outlined.Payments),
    Triple("settings", "Sicherung", Icons.Outlined.Save),
)

@Composable
fun AppRoot(vm: AppViewModel = viewModel()) {
    val nav = rememberNavController()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    val sales by vm.sales.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        vm.messages.collectLatest { m ->
            val r = snackbar.showSnackbar(m.text, m.undo?.let { "Rückgängig" }, duration = if (m.undo != null) SnackbarDuration.Long else SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) vm.undo(m)
        }
    }
    // Fetch details for books scanned offline as soon as the app is opened again
    LifecycleResumeEffect(Unit) {
        vm.completePending()
        onPauseOrDispose { }
    }

    fun openItem(id: Long) = nav.navigate("item/$id") { launchSingleTop = true }
    fun takePhoto(id: Long) = nav.navigate("photo/$id") { launchSingleTop = true }
    fun back() { if (nav.previousBackStackEntry != null) nav.popBackStack() }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        // While scanning, the message goes on top so it doesn't cover the buttons
        snackbarHost = { if (route != "scan") SnackbarHost(snackbar) },
        bottomBar = {
            if (tabs.any { it.first == route }) NavigationBar {
                val open = sales.orEmpty().count { !it.movement.paid }
                tabs.forEach { (target, label, icon) ->
                    NavigationBarItem(
                        selected = route == target,
                        onClick = {
                            nav.navigate(target) {
                                popUpTo("stock") { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            BadgedBox({ if (target == "sales" && open > 0) Badge { Text("$open") } }) { Icon(icon, null) }
                        },
                        label = { Text(label) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            NavHost(nav, startDestination = "stock") {
                composable("stock") {
                    StockScreen(vm, ::openItem, onScan = { nav.navigate("scan") { launchSingleTop = true } }, onAdd = { nav.navigate("edit/0") { launchSingleTop = true } })
                }
                composable("sales") { SalesScreen(vm, ::openItem) }
                composable("settings") { SettingsScreen(vm) }
                composable("scan") {
                    ScanScreen(vm, onBack = ::back, onOpen = ::openItem, onEdit = { nav.navigate("edit/$it") { launchSingleTop = true } }, onTakePhoto = ::takePhoto)
                }
                composable("item/{id}", listOf(navArgument("id") { type = NavType.LongType })) {
                    val id = it.arguments!!.getLong("id")
                    ItemScreen(vm, id, onBack = ::back, onEdit = { nav.navigate("edit/$id") { launchSingleTop = true } }, onTakePhoto = { takePhoto(id) })
                }
                composable("edit/{id}", listOf(navArgument("id") { type = NavType.LongType })) {
                    val photo by it.savedStateHandle.getStateFlow<String?>("photo", null).collectAsStateWithLifecycle()
                    EditScreen(
                        vm, it.arguments!!.getLong("id"), photo, onTakePhoto = { takePhoto(0) },
                        onPhoto = { p -> it.savedStateHandle["photo"] = p }, onBack = ::back,
                    )
                }
                // id 0: the picture is for a new book that is still being entered
                composable("photo/{id}", listOf(navArgument("id") { type = NavType.LongType })) {
                    val id = it.arguments!!.getLong("id")
                    PhotoScreen(vm, onBack = ::back) { photo ->
                        if (id != 0L) vm.setCover(id, photo) else nav.previousBackStackEntry?.savedStateHandle?.set("photo", photo)
                        back()
                    }
                }
            }
            if (route == "scan") SnackbarHost(snackbar, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 60.dp))
        }
    }
}
