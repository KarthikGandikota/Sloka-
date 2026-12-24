package com.example.sloka.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.sloka.ui.auth.LoginScreen
import com.example.sloka.ui.auth.OtpScreen
import com.example.sloka.ui.auth.RoleScreen
import com.example.sloka.ui.components.SlokaTopBar
import com.example.sloka.ui.home.HomeScreen
import com.example.sloka.ui.splash.SplashScreen
import com.example.sloka.ui.theme.Cream

@Composable
fun SlokaNavHost() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = SlokaDestinations.SPLASH,
        modifier = Modifier.fillMaxSize(),
    ) {
        composable(SlokaDestinations.SPLASH) {
            SplashScreen(
                onFinished = {
                    navController.navigate(SlokaDestinations.LOGIN) {
                        popUpTo(SlokaDestinations.SPLASH) { inclusive = true }
                    }
                },
            )
        }
        composable(SlokaDestinations.LOGIN) {
            BrandedScaffold {
                LoginScreen(onContinue = { navController.navigate(SlokaDestinations.OTP) })
            }
        }
        composable(SlokaDestinations.OTP) {
            BrandedScaffold {
                OtpScreen(onVerified = { navController.navigate(SlokaDestinations.ROLE) })
            }
        }
        composable(SlokaDestinations.ROLE) {
            BrandedScaffold {
                RoleScreen(
                    onContinue = {
                        navController.navigate(SlokaDestinations.HOME) {
                            popUpTo(SlokaDestinations.LOGIN) { inclusive = true }
                        }
                    },
                )
            }
        }
        composable(SlokaDestinations.HOME) {
            BrandedScaffold {
                HomeScreen()
            }
        }
    }
}

@Composable
private fun BrandedScaffold(
    content: @Composable () -> Unit,
) {
    Scaffold(
        containerColor = Cream,
        topBar = { SlokaTopBar() },
    ) { padding ->
        ScreenScaffold(padding, content)
    }
}

@Composable
private fun ScreenScaffold(
    padding: PaddingValues,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding),
    ) {
        content()
    }
}
