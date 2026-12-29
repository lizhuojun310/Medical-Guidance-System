package com.example.ui.navigation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MedicalInformation
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MedicalInformation
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.components.HospitalFloorGuideDialog
import com.example.ui.screens.AiTriageScreen
import com.example.ui.screens.BookingScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.viewmodel.AiTriageViewModel
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.launch

private data class GuestTabItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val guestTabs = listOf(
    GuestTabItem(ClinicRoutes.HOME, R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_tab_home"),
    GuestTabItem(ClinicRoutes.APPOINTMENTS, R.string.nav_appointments, Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_tab_appointments"),
    GuestTabItem(ClinicRoutes.RECORDS, R.string.nav_records, Icons.Rounded.MedicalInformation, Icons.Outlined.MedicalInformation, "nav_tab_records"),
    GuestTabItem(ClinicRoutes.BILLING, R.string.nav_billing, Icons.Rounded.Payments, Icons.Outlined.Payments, "nav_tab_billing"),
)

@Composable
fun GuestClinicApp(
    onAuthSuccess: () -> Unit,
) {
    val aiTriageViewModel: AiTriageViewModel = viewModel(key = "guest_ai_triage")
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    var showFloorGuideDialog by remember { mutableStateOf(false) }
    var bindDialogReason by remember { mutableStateOf<String?>(null) }
    var isSigningIn by remember { mutableStateOf(false) }

    fun triggerBindSignIn() {
        if (isSigningIn) return
        isSigningIn = true
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isSigningIn = false
                bindDialogReason = null
                onAuthSuccess()
            },
            onAuthError = { msg ->
                isSigningIn = false
                scope.launch { snackbarHostState.showSnackbar(msg) }
            },
            scope = scope,
            onAuthCancelled = {
                isSigningIn = false
            },
        )
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showTopLevelChrome = currentRoute in guestTabs.map { it.route }

    fun switchTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (showTopLevelChrome && useRail) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    windowInsets = WindowInsets.safeDrawing,
                ) {
                    guestTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = { switchTab(tab.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = stringResource(tab.labelRes),
                                )
                            },
                            label = { Text(stringResource(tab.labelRes)) },
                            modifier = Modifier.testTag(tab.testTag),
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = {
                    SnackbarHost(hostState = snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = MaterialTheme.colorScheme.inverseSurface,
                            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                        )
                    }
                },
                bottomBar = {
                    if (showTopLevelChrome && !useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            windowInsets = WindowInsets.navigationBars,
                        ) {
                            guestTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { switchTab(tab.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes),
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag(tab.testTag),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = ClinicRoutes.HOME,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    composable(ClinicRoutes.HOME) {
                        HomeScreen(
                            profileState = UiState.Success(null),
                            activeAppointment = null,
                            recordsState = UiState.Success(emptyList()),
                            unpaidBillCount = 0,
                            totalUnpaidAmount = 0.0,
                            onOpenProfile = {
                                bindDialogReason = "绑定账号后可管理个人档案、手机号与医保卡号，并安全同步全部就诊记录。"
                            },
                            onOpenFloorGuide = { showFloorGuideDialog = true },
                            onNavigateAiTriage = { navController.navigate(ClinicRoutes.AI_TRIAGE) },
                            onNavigateBooking = { navController.navigate(ClinicRoutes.booking()) },
                            onNavigateAppointments = { switchTab(ClinicRoutes.APPOINTMENTS) },
                            onNavigateRecords = { switchTab(ClinicRoutes.RECORDS) },
                            onNavigateBilling = { switchTab(ClinicRoutes.BILLING) },
                            onOpenAppointmentDetail = {},
                            onOpenRecordDetail = {},
                            isGuest = true,
                            onBindAccount = {
                                bindDialogReason = "绑定 Google 账号后，即可同步您的挂号记录、电子病历与门诊缴费账单。"
                            },
                        )
                    }

                    composable(ClinicRoutes.AI_TRIAGE) {
                        AiTriageScreen(
                            viewModel = aiTriageViewModel,
                            onBack = { navController.popBackStack() },
                            onBookDoctor = { doctorId ->
                                navController.navigate(ClinicRoutes.booking(doctorId))
                            },
                        )
                    }

                    composable(ClinicRoutes.APPOINTMENTS) {
                        GuestBindTabScreen(
                            title = "预约挂号记录",
                            subtitle = "绑定账号后可查看并管理您的挂号单与叫号进度；您也可先浏览科室与医生信息。",
                            icon = Icons.Rounded.CalendarMonth,
                            primaryActionLabel = "绑定账号查看记录",
                            secondaryActionLabel = "先浏览科室与医生",
                            isSigningIn = isSigningIn,
                            onPrimaryAction = { triggerBindSignIn() },
                            onSecondaryAction = { navController.navigate(ClinicRoutes.booking()) },
                        )
                    }

                    composable(
                        route = ClinicRoutes.BOOKING,
                        arguments = listOf(
                            navArgument("doctorId") {
                                type = NavType.StringType
                                nullable = true
                                defaultValue = null
                            }
                        ),
                    ) { backStack ->
                        val doctorId = backStack.arguments?.getString("doctorId")
                        BookingScreen(
                            preselectedDoctorId = doctorId,
                            patientName = "未绑定账号（提交前请先绑定）",
                            isBusy = isSigningIn,
                            onBack = { navController.popBackStack() },
                            onConfirmBooking = { _, _, _, _ ->
                                bindDialogReason = "提交预约挂号并生成就诊号需要绑定账号，绑定后将自动同步至您的个人记录。"
                            },
                        )
                    }

                    composable(ClinicRoutes.RECORDS) {
                        GuestBindTabScreen(
                            title = "电子病历",
                            subtitle = "病历档案属于个人隐私数据，绑定账号后将为您安全加密展示门诊诊断、检查摘要与电子处方。",
                            icon = Icons.Rounded.MedicalInformation,
                            primaryActionLabel = "绑定账号查阅病历",
                            secondaryActionLabel = "先试试 AI 智能导诊",
                            isSigningIn = isSigningIn,
                            onPrimaryAction = { triggerBindSignIn() },
                            onSecondaryAction = { navController.navigate(ClinicRoutes.AI_TRIAGE) },
                        )
                    }

                    composable(ClinicRoutes.BILLING) {
                        GuestBindTabScreen(
                            title = "门诊缴费",
                            subtitle = "绑定账号后可查看待缴费账单、医保统筹报销测算与已支付电子票据。",
                            icon = Icons.Rounded.Payments,
                            primaryActionLabel = "绑定账号查看账单",
                            secondaryActionLabel = "返回首页",
                            isSigningIn = isSigningIn,
                            onPrimaryAction = { triggerBindSignIn() },
                            onSecondaryAction = { switchTab(ClinicRoutes.HOME) },
                        )
                    }
                }
            }
        }
    }

    if (showFloorGuideDialog) {
        HospitalFloorGuideDialog(onDismiss = { showFloorGuideDialog = false })
    }

    val reason = bindDialogReason
    if (reason != null) {
        AlertDialog(
            onDismissRequest = { if (!isSigningIn) bindDialogReason = null },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.AccountCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            title = { Text("绑定账号以同步记录") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(reason, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "说明：绑定后可在「患者档案」中维护手机号与医保就诊卡号。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { triggerBindSignIn() },
                    enabled = !isSigningIn,
                    modifier = Modifier.testTag("guest_dialog_bind_confirm"),
                ) {
                    if (isSigningIn) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("绑定中…")
                    } else {
                        Text("绑定 Google 账号")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { bindDialogReason = null },
                    enabled = !isSigningIn,
                ) {
                    Text("稍后再说")
                }
            },
        )
    }
}

@Composable
private fun GuestBindTabScreen(
    title: String,
    subtitle: String,
    icon: ImageVector,
    primaryActionLabel: String,
    secondaryActionLabel: String,
    isSigningIn: Boolean,
    onPrimaryAction: () -> Unit,
    onSecondaryAction: () -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp),
            contentPadding = PaddingValues(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(22.dp))
                        Button(
                            onClick = onPrimaryAction,
                            enabled = !isSigningIn,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("guest_tab_bind_button"),
                        ) {
                            if (isSigningIn) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("正在绑定…")
                            } else {
                                Text(primaryActionLabel)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        TextButton(
                            onClick = onSecondaryAction,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(secondaryActionLabel)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "云端严格账号隔离，仅本人可查看个人数据",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
