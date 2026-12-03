package com.gynda.fridaystm.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.gynda.fridaystm.ui.screen.CameraCaptureScreen
import com.gynda.fridaystm.ui.screen.ExportReportScreen
import com.gynda.fridaystm.ui.screen.GalleryScreen
import com.gynda.fridaystm.ui.screen.HistoryScreen
import com.gynda.fridaystm.ui.screen.HomeScreen
import com.gynda.fridaystm.ui.screen.IzinApprovalScreen
import com.gynda.fridaystm.ui.screen.LarkamTrackingScreen
import com.gynda.fridaystm.ui.screen.LoginScreen
import com.gynda.fridaystm.ui.screen.PengajuanIzinScreen
import com.gynda.fridaystm.ui.screen.PresensiCameraScreen
import com.gynda.fridaystm.ui.screen.ProfileScreen
import com.gynda.fridaystm.ui.screen.SplashScreen
import com.gynda.fridaystm.ui.screen.TeacherDashboardScreen
import com.gynda.fridaystm.BuildConfig
import com.gynda.fridaystm.data.local.AppDatabase
import com.gynda.fridaystm.data.local.RoomPendingPresensiStore
import com.gynda.fridaystm.util.DebugTimeProvider
import com.gynda.fridaystm.util.FusedLocationProvider
import com.gynda.fridaystm.util.SystemTimeProvider
import com.gynda.fridaystm.util.WorkManagerPresensiSyncScheduler
import com.gynda.fridaystm.viewmodel.CameraViewModel
import com.gynda.fridaystm.viewmodel.HistoryViewModel
import com.gynda.fridaystm.viewmodel.HomeViewModel
import com.gynda.fridaystm.viewmodel.LarkamViewModel
import com.gynda.fridaystm.viewmodel.LoginViewModel
import com.gynda.fridaystm.viewmodel.MainViewModel
import com.gynda.fridaystm.viewmodel.MainNavTarget
import com.gynda.fridaystm.viewmodel.OfflineQueueViewModel
import com.gynda.fridaystm.viewmodel.ProfileViewModel
import com.gynda.fridaystm.viewmodel.SenamViewModel
import com.gynda.fridaystm.viewmodel.TalimViewModel
import com.gynda.fridaystm.viewmodel.TeacherDashboardViewModel

/**
 * The app's navigation graph. Each screen receives only the callbacks it needs;
 * the NavHost owns all `navController` interactions so screens stay navigation-agnostic.
 *
 * [HomeViewModel] is hoisted here (scoped to the NavHost owner) so the Home and
 * Camera routes share one instance — the selfie URL produced by the camera flow
 * flows back into the same ViewModel that owns the check-in state.
 */
@Composable
fun AppNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    // LocationProvider is shared across the graph.
    val locationProvider = remember(context) { FusedLocationProvider(context) }
    // Debug time controller — only in DEBUG builds, reuses the same instance across recompositions.
    val debugTimeProvider: DebugTimeProvider? = remember {
        if (BuildConfig.DEBUG) DebugTimeProvider() else null
    }
    val timeProvider = debugTimeProvider ?: SystemTimeProvider()

    NavHost(
        navController = navController,
        startDestination = Routes.Splash.route,
        modifier = modifier,
    ) {
        composable(Routes.Splash.route) {
            val mainViewModel: MainViewModel = viewModel(factory = MainViewModel.factory())
            SplashScreen(
                viewModel = mainViewModel,
                onNavigateToLogin = {
                    navController.navigate(Routes.Login.route) {
                        popUpTo(Routes.Splash.route) { inclusive = true }
                    }
                },
                onNavigateToStudentHome = {
                    navController.navigate(Routes.Home.route) {
                        popUpTo(Routes.Splash.route) { inclusive = true }
                    }
                },
                onNavigateToTeacherDashboard = {
                    navController.navigate(Routes.TeacherDashboard.route) {
                        popUpTo(Routes.Splash.route) { inclusive = true }
                    }
                },
            )
        }

        composable(Routes.Login.route) {
            val mainViewModel: MainViewModel = viewModel(factory = MainViewModel.factory())
            LoginScreen(
                viewModel = viewModel(factory = LoginViewModel.factory()),
                mainViewModel = mainViewModel,
                onLoginSuccessStudent = {
                    navController.navigate(Routes.Home.route) {
                        popUpTo(Routes.Login.route) { inclusive = true }
                    }
                },
                onLoginSuccessTeacher = {
                    navController.navigate(Routes.TeacherDashboard.route) {
                        popUpTo(Routes.Login.route) { inclusive = true }
                    }
                },
            )
        }

        composable(Routes.Home.route) {
            // HomeViewModel is scoped locally to the Home destination, so it does
            // not initialize while Splash is showing.
            val homeViewModel: HomeViewModel = viewModel(
                factory = remember(locationProvider, timeProvider) {
                    HomeViewModel.factory(locationProvider, timeProvider)
                }
            )
            val senamViewModel: SenamViewModel = viewModel(factory = SenamViewModel.factory())
            val talimViewModel: TalimViewModel = viewModel(factory = TalimViewModel.factory())
            // Offline-queue banner source: Room count observed per signed-in user.
            val offlineQueueViewModel: OfflineQueueViewModel = viewModel(
                factory = remember(context) {
                    val app = context.applicationContext
                    OfflineQueueViewModel.factory(
                        queue = RoomPendingPresensiStore(AppDatabase.get(app).pendingPresensiDao()),
                        syncScheduler = WorkManagerPresensiSyncScheduler(app),
                    )
                }
            )
            HomeScreen(
                viewModel = homeViewModel,
                senamViewModel = senamViewModel,
                talimViewModel = talimViewModel,
                offlineQueueViewModel = offlineQueueViewModel,
                onNavigateToCheckIn = {
                    if (homeViewModel.currentCheckInContext() != null) {
                        navController.navigate(Routes.Camera.route) { launchSingleTop = true }
                    }
                },
                onNavigateToPresensiCamera = {
                    navController.navigate(Routes.PresensiCamera.route) { launchSingleTop = true }
                },
                onOpenGallery = {
                    navController.navigate(Routes.Gallery.route) { launchSingleTop = true }
                },
                onOpenLarkam = {
                    navController.navigate(Routes.Larkam.route) { launchSingleTop = true }
                },
                onOpenPengajuanIzin = {
                    navController.navigate(Routes.PengajuanIzin.route) { launchSingleTop = true }
                },
                onNavigateToLogin = {
                    navController.navigate(Routes.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                },
            )
        }

        composable(Routes.PresensiCamera.route) {
            PresensiCameraScreen(
                timeProvider = timeProvider,
                onSuccessNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Routes.Gallery.route) {
            GalleryScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.PengajuanIzin.route) {
            PengajuanIzinScreen(
                onBack = { navController.popBackStack() },
                // Kembali ke Dashboard setelah submit berhasil (SUCCESS state).
                onSubmitSuccess = {
                    navController.popBackStack(Routes.Home.route, inclusive = false)
                },
            )
        }

        composable(Routes.Camera.route) { backStackEntry ->
            // Retrieve the SAME HomeViewModel instance from the Home backstack entry.
            // This is safe because Camera is navigated to from Home (M4.2); the
            // runCatching guards abnormal restores where Home is missing, in
            // which case we leave instead of crashing (mirrors LarkamCamera).
            val homeEntry = remember(backStackEntry) {
                runCatching { navController.getBackStackEntry(Routes.Home.route) }.getOrNull()
            }
            if (homeEntry == null) {
                LaunchedEffect(Unit) { navController.popBackStack() }
                return@composable
            }
            val homeViewModel: HomeViewModel = viewModel(homeEntry)

            val ctx = homeViewModel.currentCheckInContext()
            if (ctx == null) {
                LaunchedEffect(Unit) { navController.popBackStack(Routes.Home.route, inclusive = false) }
            } else {
                CameraCaptureScreen(
                    uid = ctx.uid,
                    date = ctx.date,
                    phase = ctx.phase,
                    viewModel = viewModel(factory = CameraViewModel.factory()),
                    onSelfieReady = { secureUrl ->
                        homeViewModel.onSelfieReady(secureUrl)
                        navController.popBackStack(Routes.Home.route, inclusive = false)
                    },
                )
            }
        }

        composable(Routes.Larkam.route) {
            val larkamViewModel: com.gynda.fridaystm.viewmodel.LarkamViewModel = viewModel(
                factory = remember(locationProvider, timeProvider) { LarkamViewModel.factory(locationProvider, timeProvider) },
            )
            LarkamTrackingScreen(
                viewModel = larkamViewModel,
                onDone = { navController.popBackStack(Routes.Home.route, inclusive = false) },
                onFinishSelfie = {
                    larkamViewModel.captureIntent()?.let { intent ->
                        navController.navigate(Routes.LarkamCamera.forCapture(intent.captureId)) { launchSingleTop = true }
                    }
                }
            )
        }

        composable(Routes.LarkamCamera.route) { entry ->
            val trackerEntry = remember(entry) {
                runCatching { navController.getBackStackEntry(Routes.Larkam.route) }.getOrNull()
            }
            val tracker = trackerEntry?.let { owner ->
                viewModel<LarkamViewModel>(owner, factory = LarkamViewModel.factory(locationProvider, timeProvider))
            }
            val intent = remember(entry) { tracker?.captureIntent()?.takeIf { it.captureId == entry.arguments?.getString("captureId") } }
            androidx.activity.compose.BackHandler {
                // Cancelling the selfie keeps the finished run: back to the tracker
                // where "Selfie Sekarang" / "Simpan Tanpa Selfie" stay available.
                navController.popBackStack()
            }
            PresensiCameraScreen(
                requiresLarkamIntent = true,
                larkamIntent = intent,
                timeProvider = timeProvider,
                onSuccessNavigateBack = {
                    tracker?.onCancelCapture()
                    navController.popBackStack(Routes.Home.route, inclusive = false)
                },
                onDismissNavigateBack = { navController.popBackStack() },
            )
        }

        composable(Routes.History.route) {
            HistoryScreen(viewModel = viewModel(factory = HistoryViewModel.factory()))
        }

        composable(Routes.Profile.route) {
            ProfileScreen(
                viewModel = viewModel(factory = ProfileViewModel.factory()),
                onLogout = {
                    // Clear the whole back stack and return to Login.
                    navController.navigate(Routes.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                },
            )
        }

        composable(Routes.TeacherDashboard.route) {
            TeacherDashboardScreen(
                viewModel = viewModel(factory = TeacherDashboardViewModel.factory()),
                onOpenIzinApproval = { navController.navigate(Routes.IzinApproval.route) },
                onOpenExportReport = { navController.navigate(Routes.ExportReport.route) },
                onLogout = {
                    navController.navigate(Routes.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                },
            )
        }

        composable(Routes.IzinApproval.route) {
            IzinApprovalScreen(
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.ExportReport.route) {
            ExportReportScreen(
                onBack = { navController.popBackStack() },
            )
        }
    }
}
