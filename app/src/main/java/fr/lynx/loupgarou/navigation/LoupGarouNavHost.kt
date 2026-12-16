package fr.lynx.loupgarou.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import fr.lynx.loupgarou.R
import fr.lynx.loupgarou.domain.model.GameEvent
import fr.lynx.loupgarou.ui.accueil.AccueilRoute
import fr.lynx.loupgarou.ui.common.resolve
import fr.lynx.loupgarou.ui.common.text
import fr.lynx.loupgarou.ui.common.toMessage
import fr.lynx.loupgarou.ui.fin.FinRoute
import fr.lynx.loupgarou.ui.game.GameNavigationViewModel
import fr.lynx.loupgarou.ui.historique.HistoriqueRoute
import fr.lynx.loupgarou.ui.jour.JourRoute
import fr.lynx.loupgarou.ui.lobby.LobbyRoute
import fr.lynx.loupgarou.ui.nuit.NuitRoute
import fr.lynx.loupgarou.ui.rooms.RoomsRoute
import kotlinx.coroutines.launch

@Composable
fun LoupGarouNavHost(
    navController: NavHostController = rememberNavController(),
    gameNavigation: GameNavigationViewModel = hiltViewModel(),
) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    val screen by gameNavigation.screen.collectAsStateWithLifecycle()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val backToRooms: () -> Unit = {
        navController.navigate(Destinations.ROOMS) {
            popUpTo(Destinations.ACCUEIL)
            launchSingleTop = true
        }
    }

    // Le maître du jeu change de phase -> on suit (lobby, nuit, jour, fin).
    LaunchedEffect(screen, currentRoute) {
        val target = screen?.route ?: return@LaunchedEffect
        if (currentRoute in Destinations.GAME_ROUTES && currentRoute != target) {
            navController.navigate(target) {
                popUpTo(Destinations.ROOMS)
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(gameNavigation) {
        gameNavigation.events.collect { event ->
            val message = when (event) {
                GameEvent.Kicked -> text(R.string.event_kicked)
                GameEvent.RoomClosed -> text(R.string.event_room_closed)
                is GameEvent.ActionRejected -> event.error.toMessage()
            }
            scope.launch { snackbar.showSnackbar(message.resolve(resources)) }
            if (event !is GameEvent.ActionRejected && navController.currentDestination?.route in Destinations.GAME_ROUTES) {
                backToRooms()
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        NavHost(navController = navController, startDestination = Destinations.ACCUEIL) {
            composable(Destinations.ACCUEIL) {
                AccueilRoute(
                    onOpenRooms = { navController.navigate(Destinations.ROOMS) { launchSingleTop = true } },
                    onOpenHistorique = { navController.navigate(Destinations.HISTORIQUE) { launchSingleTop = true } },
                )
            }
            composable(Destinations.ROOMS) {
                RoomsRoute(
                    onEnterRoom = {
                        navController.navigate(Destinations.LOBBY) {
                            popUpTo(Destinations.ROOMS)
                            launchSingleTop = true
                        }
                    },
                    onBack = { navController.popBackStack() },
                )
            }
            composable(Destinations.LOBBY) { LobbyRoute(onLeft = backToRooms) }
            composable(Destinations.NUIT) { NuitRoute(onLeft = backToRooms) }
            composable(Destinations.JOUR) { JourRoute(onLeft = backToRooms) }
            composable(Destinations.FIN) {
                FinRoute(
                    onBackHome = {
                        navController.navigate(Destinations.ACCUEIL) {
                            popUpTo(Destinations.ACCUEIL) { inclusive = true }
                        }
                    },
                )
            }
            composable(Destinations.HISTORIQUE) { HistoriqueRoute(onBack = { navController.popBackStack() }) }
        }
        SnackbarHost(snackbar, modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }
}
