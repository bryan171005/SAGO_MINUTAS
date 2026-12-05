package com.sago.minutas.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.sago.minutas.auth.ui.LoginScreen
import com.sago.minutas.auth.ui.SessionUiState
import com.sago.minutas.auth.ui.SessionViewModel
import com.sago.minutas.core.session.Rol
import com.sago.minutas.minutas.ui.detail.MinutaDetailScreen
import com.sago.minutas.minutas.ui.form.MinutaFormScreen
import com.sago.minutas.minutas.ui.gerente.MinutaBandejaGerenteScreen
import com.sago.minutas.minutas.ui.list.MinutaListScreen

@Composable
fun SagoNavHost(
    navController: NavHostController = rememberNavController(),
) {
    val sessionViewModel: SessionViewModel = hiltViewModel()
    val sessionState = sessionViewModel.state.collectAsStateWithLifecycle().value

    if (sessionState is SessionUiState.Loading) {
        PantallaCargando()
        return
    }

    val nombreSesion = (sessionState as? SessionUiState.Authenticated)?.nombre

    val startDestination = when (sessionState) {
        is SessionUiState.Authenticated -> if (sessionState.rol == Rol.GERENTE) {
            Route.MINUTA_BANDEJA_GERENTE
        } else {
            Route.MINUTA_LISTA
        }
        else -> Route.LOGIN
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
    ) {
        composable(Route.LOGIN) {
            LoginScreen(
                onLoginSuccess = { usuario ->
                    navController.navigate(
                        if (usuario.rol == Rol.GERENTE) {
                            Route.MINUTA_BANDEJA_GERENTE
                        } else {
                            Route.MINUTA_LISTA
                        }
                    ) {
                        popUpTo(Route.LOGIN) { inclusive = true }
                    }
                },
            )
        }

        composable(Route.MINUTA_LISTA) {
            MinutaListScreen(
                onNuevaMinuta = {
                    navController.navigate(Route.MINUTA_FORMULARIO)
                },
                onMinutaClick = { minutaId ->
                    navController.navigate(Route.detalle(minutaId))
                },
                onLogout = {
                    sessionViewModel.onLogout()
                    navController.navigate(Route.LOGIN) {
                        popUpTo(Route.MINUTA_LISTA) { inclusive = true }
                    }
                },
                sessionUiState = sessionState,
                viewModel = hiltViewModel(),
            )
        }

        composable(Route.MINUTA_FORMULARIO) {
            MinutaFormScreen(
                onMinutaCreada = {
                    navController.popBackStack()
                },
                onVolver = {
                    navController.popBackStack()
                },
                vendedorSugerido = nombreSesion,
                viewModel = hiltViewModel(),
                clienteViewModel = hiltViewModel(),
            )
        }

        composable(
            route = "${Route.MINUTA_DETALLE}/{minutaId}",
            arguments = listOf(navArgument("minutaId") { type = NavType.StringType }),
        ) { backStackEntry ->
            val minutaId = backStackEntry.arguments?.getString("minutaId").orEmpty()
            MinutaDetailScreen(
                minutaId = minutaId,
                onVolver = {
                    navController.popBackStack()
                },
                viewModel = hiltViewModel(),
            )
        }

        composable(Route.MINUTA_BANDEJA_GERENTE) {
            MinutaBandejaGerenteScreen(
                onMinutaClick = { minutaId ->
                    navController.navigate(Route.detalle(minutaId))
                },
                onNuevaMinuta = {
                    navController.navigate(Route.MINUTA_FORMULARIO)
                },
                onLogout = {
                    sessionViewModel.onLogout()
                    navController.navigate(Route.LOGIN) {
                        popUpTo(Route.MINUTA_BANDEJA_GERENTE) { inclusive = true }
                    }
                },
                viewModel = hiltViewModel(),
            )
        }
    }
}
