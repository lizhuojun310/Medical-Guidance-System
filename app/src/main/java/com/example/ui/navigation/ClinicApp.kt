package com.example.ui.navigation

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MedicalInformation
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MedicalInformation
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.repository.ClinicRepository
import com.example.ui.auth.signOutUser
import com.example.ui.components.HospitalFloorGuideDialog
import com.example.ui.components.PatientProfileDialog
import com.example.ui.screens.AiTriageScreen
import com.example.ui.screens.AppointmentDetailScreen
import com.example.ui.screens.AppointmentsScreen
import com.example.ui.screens.BillDetailScreen
import com.example.ui.screens.BillingScreen
import com.example.ui.screens.BookingScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.RecordDetailScreen
import com.example.ui.screens.RecordsScreen
import com.example.ui.viewmodel.AiTriageViewModel
import com.example.ui.viewmodel.ClinicViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.firestore.FirebaseFirestore

object ClinicRoutes {
    const val HOME = "home"
    const val AI_TRIAGE = "ai_triage"
    const val APPOINTMENTS = "appointments"
    const val BOOKING = "booking?doctorId={doctorId}"
    const val APPOINTMENT_DETAIL = "appointment_detail/{appointmentId}"
    const val RECORDS = "records"
    const val RECORD_DETAIL = "record_detail/{recordId}"
    const val BILLING = "billing"
    const val BILL_DETAIL = "bill_detail/{billId}"

    fun booking(doctorId: String? = null): String =
        if (doctorId.isNullOrBlank()) "booking" else "booking?doctorId=$doctorId"

    fun appointmentDetail(appointmentId: String): String = "appointment_detail/$appointmentId"
    fun recordDetail(recordId: String): String = "record_detail/$recordId"
    fun billDetail(billId: String): String = "bill_detail/$billId"
}

private data class NavTabItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val mainTabs = listOf(
    NavTabItem(ClinicRoutes.HOME, R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_tab_home"),
    NavTabItem(ClinicRoutes.APPOINTMENTS, R.string.nav_appointments, Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_tab_appointments"),
    NavTabItem(ClinicRoutes.RECORDS, R.string.nav_records, Icons.Rounded.MedicalInformation, Icons.Outlined.MedicalInformation, "nav_tab_records"),
    NavTabItem(ClinicRoutes.BILLING, R.string.nav_billing, Icons.Rounded.Payments, Icons.Outlined.Payments, "nav_tab_billing"),
)

@Composable
fun ClinicApp(
    currentUserId: String,
    displayNameHint: String,
    onSignedOut: () -> Unit,
) {
    val clinicViewModel: ClinicViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ClinicViewModel(
                    repository = ClinicRepository(db),
                    currentUserId = currentUserId,
                    displayNameHint = displayNameHint,
                )
            }
        }
    )

    val aiTriageViewModel: AiTriageViewModel = viewModel(key = "${currentUserId}_ai_triage")

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    var showProfileDialog by remember { mutableStateOf(false) }
    var showFloorGuideDialog by remember { mutableStateOf(false) }

    val profileState by clinicViewModel.profileState.collectAsStateWithLifecycle()
    val appointmentsState by clinicViewModel.appointmentsState.collectAsStateWithLifecycle()
    val recordsState by clinicViewModel.recordsState.collectAsStateWithLifecycle()
    val billsState by clinicViewModel.billsState.collectAsStateWithLifecycle()
    val unpaidBillCount by clinicViewModel.unpaidBillCount.collectAsStateWithLifecycle()
    val totalUnpaidAmount by clinicViewModel.totalUnpaidAmount.collectAsStateWithLifecycle()
    val totalPaidAmount by clinicViewModel.totalPaidAmount.collectAsStateWithLifecycle()
    val totalInsuranceSaved by clinicViewModel.totalInsuranceSaved.collectAsStateWithLifecycle()
    val activeAppointment by clinicViewModel.activeAppointment.collectAsStateWithLifecycle()
    val isBusy by clinicViewModel.isBusy.collectAsStateWithLifecycle()

    LaunchedEffect(clinicViewModel) {
        clinicViewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message.text)
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showTopLevelChrome = currentRoute in mainTabs.map { it.route }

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
                    mainTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = { switchTab(tab.route) },
                            icon = {
                                NavTabIcon(
                                    tab = tab,
                                    selected = selected,
                                    unpaidCount = unpaidBillCount,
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
                            tonalElevation = 2.dp,
                            windowInsets = WindowInsets.navigationBars,
                        ) {
                            mainTabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { switchTab(tab.route) },
                                    icon = {
                                        NavTabIcon(
                                            tab = tab,
                                            selected = selected,
                                            unpaidCount = unpaidBillCount,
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
                            profileState = profileState,
                            activeAppointment = activeAppointment,
                            recordsState = recordsState,
                            unpaidBillCount = unpaidBillCount,
                            totalUnpaidAmount = totalUnpaidAmount,
                            onOpenProfile = { showProfileDialog = true },
                            onOpenFloorGuide = { showFloorGuideDialog = true },
                            onNavigateAiTriage = { navController.navigate(ClinicRoutes.AI_TRIAGE) },
                            onNavigateBooking = { navController.navigate(ClinicRoutes.booking()) },
                            onNavigateAppointments = { switchTab(ClinicRoutes.APPOINTMENTS) },
                            onNavigateRecords = { switchTab(ClinicRoutes.RECORDS) },
                            onNavigateBilling = { switchTab(ClinicRoutes.BILLING) },
                            onOpenAppointmentDetail = { apptId ->
                                navController.navigate(ClinicRoutes.appointmentDetail(apptId))
                            },
                            onOpenRecordDetail = { recId ->
                                navController.navigate(ClinicRoutes.recordDetail(recId))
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
                        AppointmentsScreen(
                            appointmentsState = appointmentsState,
                            onBookNew = { doctorId ->
                                navController.navigate(ClinicRoutes.booking(doctorId))
                            },
                            onOpenDetail = { apptId ->
                                navController.navigate(ClinicRoutes.appointmentDetail(apptId))
                            },
                            onRebook = { doctorId ->
                                navController.navigate(ClinicRoutes.booking(doctorId))
                            },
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
                            patientName = clinicViewModel.currentPatientName(),
                            isBusy = isBusy,
                            onBack = { navController.popBackStack() },
                            onConfirmBooking = { doctor, date, slot, note ->
                                clinicViewModel.bookAppointment(doctor, date, slot, note) { _, billId ->
                                    navController.navigate(ClinicRoutes.billDetail(billId)) {
                                        popUpTo(ClinicRoutes.BOOKING) { inclusive = true }
                                    }
                                }
                            },
                        )
                    }

                    composable(
                        route = ClinicRoutes.APPOINTMENT_DETAIL,
                        arguments = listOf(navArgument("appointmentId") { type = NavType.StringType }),
                    ) { backStack ->
                        val apptId = backStack.arguments?.getString("appointmentId").orEmpty()
                        val allAppts = (appointmentsState as? UiState.Success)?.data.orEmpty()
                        val allBills = (billsState as? UiState.Success)?.data.orEmpty()
                        val allRecords = (recordsState as? UiState.Success)?.data.orEmpty()
                        val appt = allAppts.firstOrNull { it.id == apptId }
                        AppointmentDetailScreen(
                            appointment = appt,
                            linkedBills = allBills.filter { it.appointmentId == apptId },
                            linkedRecords = allRecords.filter { it.appointmentId == apptId },
                            isBusy = isBusy,
                            onBack = { navController.popBackStack() },
                            onAdvanceStatus = { clinicViewModel.advanceAppointment(it) },
                            onUpdateSymptom = { id, note ->
                                clinicViewModel.updateAppointmentSymptom(id, note)
                            },
                            onCancelAppointment = { target ->
                                clinicViewModel.cancelAppointment(target) {
                                    navController.popBackStack()
                                }
                            },
                            onOpenBill = { billId -> navController.navigate(ClinicRoutes.billDetail(billId)) },
                            onOpenRecord = { recId -> navController.navigate(ClinicRoutes.recordDetail(recId)) },
                        )
                    }

                    composable(ClinicRoutes.RECORDS) {
                        RecordsScreen(
                            recordsState = recordsState,
                            onOpenRecordDetail = { recId ->
                                navController.navigate(ClinicRoutes.recordDetail(recId))
                            },
                            onAddExternalRecord = { dept, doctor, date, type, complaint, diagnosis, exam, advice ->
                                clinicViewModel.addExternalRecord(
                                    departmentName = dept,
                                    doctorName = doctor,
                                    visitDate = date,
                                    recordType = type,
                                    chiefComplaint = complaint,
                                    diagnosis = diagnosis,
                                    examinationSummary = exam,
                                    treatmentAdvice = advice,
                                )
                            },
                        )
                    }

                    composable(
                        route = ClinicRoutes.RECORD_DETAIL,
                        arguments = listOf(navArgument("recordId") { type = NavType.StringType }),
                    ) { backStack ->
                        val recordId = backStack.arguments?.getString("recordId").orEmpty()
                        val allRecords = (recordsState as? UiState.Success)?.data.orEmpty()
                        val allBills = (billsState as? UiState.Success)?.data.orEmpty()
                        val record = allRecords.firstOrNull { it.id == recordId }
                        val linkedBill = allBills.firstOrNull { it.recordId == recordId }
                        RecordDetailScreen(
                            record = record,
                            linkedBill = linkedBill,
                            onBack = { navController.popBackStack() },
                            onOpenBill = { billId -> navController.navigate(ClinicRoutes.billDetail(billId)) },
                            onUpdateRecord = { id, complaint, diagnosis, exam, advice, vitals ->
                                clinicViewModel.updateMedicalRecord(id, complaint, diagnosis, exam, advice, vitals)
                            },
                            onDeleteRecord = { id ->
                                clinicViewModel.deleteMedicalRecord(id) {
                                    navController.popBackStack()
                                }
                            },
                        )
                    }

                    composable(ClinicRoutes.BILLING) {
                        BillingScreen(
                            billsState = billsState,
                            totalUnpaidAmount = totalUnpaidAmount,
                            totalPaidAmount = totalPaidAmount,
                            totalInsuranceSaved = totalInsuranceSaved,
                            onOpenBillDetail = { billId ->
                                navController.navigate(ClinicRoutes.billDetail(billId))
                            },
                            onPayBatch = { billIds, method ->
                                clinicViewModel.payBillsBatch(billIds, method)
                            },
                        )
                    }

                    composable(
                        route = ClinicRoutes.BILL_DETAIL,
                        arguments = listOf(navArgument("billId") { type = NavType.StringType }),
                    ) { backStack ->
                        val billId = backStack.arguments?.getString("billId").orEmpty()
                        val allBills = (billsState as? UiState.Success)?.data.orEmpty()
                        val bill = allBills.firstOrNull { it.id == billId }
                        BillDetailScreen(
                            bill = bill,
                            isBusy = isBusy,
                            onBack = { navController.popBackStack() },
                            onPay = { id, method ->
                                clinicViewModel.payBill(id, method)
                            },
                        )
                    }
                }
            }
        }
    }

    if (showProfileDialog) {
        PatientProfileDialog(
            profile = (profileState as? UiState.Success)?.data,
            onDismiss = { showProfileDialog = false },
            onSave = { name, gender, age, phone, medicare, allergy ->
                clinicViewModel.updateProfile(
                    patientName = name,
                    gender = gender,
                    age = age,
                    phone = phone,
                    medicareCardNo = medicare,
                    allergyInfo = allergy,
                ) {
                    showProfileDialog = false
                }
            },
            onSignOut = {
                showProfileDialog = false
                signOutUser(
                    credentialManager = credentialManager,
                    scope = scope,
                    onSignOutComplete = onSignedOut,
                )
            },
        )
    }

    if (showFloorGuideDialog) {
        HospitalFloorGuideDialog(onDismiss = { showFloorGuideDialog = false })
    }
}

@Composable
private fun NavTabIcon(
    tab: NavTabItem,
    selected: Boolean,
    unpaidCount: Int,
) {
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    val label = stringResource(tab.labelRes)
    if (tab.route == ClinicRoutes.BILLING && unpaidCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = Color.White,
                ) {
                    Text("$unpaidCount")
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = label)
    }
}
