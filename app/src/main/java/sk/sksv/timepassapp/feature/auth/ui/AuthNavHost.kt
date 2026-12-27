package sk.sksv.timepassapp.feature.auth.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

private object AuthRoutes {
    const val LOGIN = "auth_login"
    const val SIGN_UP = "auth_signup"
}

/** Navigation host for unauthenticated login and sign-up flows. */
@Composable
fun AuthNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    NavHost(
        navController = navController,
        startDestination = AuthRoutes.LOGIN,
        modifier = modifier,
    ) {
        composable(AuthRoutes.LOGIN) {
            LoginRoute(
                onNavigateToSignUp = {
                    navController.navigate(AuthRoutes.SIGN_UP) {
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(AuthRoutes.SIGN_UP) {
            SignUpRoute(
                onNavigateToLogin = {
                    navController.popBackStack()
                },
            )
        }
    }
}
