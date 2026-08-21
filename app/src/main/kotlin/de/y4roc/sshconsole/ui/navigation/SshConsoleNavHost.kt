package de.y4roc.sshconsole.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import de.y4roc.sshconsole.ui.hosts.HostEditorScreen
import de.y4roc.sshconsole.ui.hosts.HostListScreen
import de.y4roc.sshconsole.ui.keys.KeyDetailScreen
import de.y4roc.sshconsole.ui.keys.KeyListScreen
import de.y4roc.sshconsole.ui.settings.SettingsScreen
import de.y4roc.sshconsole.ui.terminal.TerminalScreen

@Composable
fun SshConsoleNavHost() {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = Routes.HOSTS) {
        composable(Routes.HOSTS) {
            HostListScreen(
                onOpenSession = { sessionId ->
                    navController.navigate(Routes.terminal(sessionId))
                },
                onEditHost = { hostId -> navController.navigate(Routes.hostEditor(hostId)) },
                onOpenKeys = { navController.navigate(Routes.KEYS) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
            )
        }

        composable(
            route = Routes.HOST_EDITOR,
            arguments = listOf(navArgument(Routes.ARG_HOST_ID) { type = NavType.LongType }),
        ) {
            HostEditorScreen(onDone = { navController.popBackStack() })
        }

        composable(Routes.KEYS) {
            KeyListScreen(
                onOpenKey = { keyId -> navController.navigate(Routes.keyDetail(keyId)) },
                onBack = { navController.popBackStack() },
            )
        }

        composable(
            route = Routes.KEY_DETAIL,
            arguments = listOf(navArgument(Routes.ARG_KEY_ID) { type = NavType.LongType }),
        ) {
            KeyDetailScreen(onBack = { navController.popBackStack() })
        }

        composable(
            route = Routes.TERMINAL,
            arguments = listOf(navArgument(Routes.ARG_SESSION_ID) { type = NavType.StringType }),
        ) {
            TerminalScreen(onBack = { navController.popBackStack() })
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(onBack = { navController.popBackStack() })
        }
    }
}
