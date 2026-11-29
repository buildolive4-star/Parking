package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.GoogleSignInHelper
import com.example.data.ParkProLocalRepository
import com.example.data.local.AppDatabase
import com.example.data.model.UserRole
import com.example.data.remote.ParkProCloudRepository
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.GoogleAuthGateScreen
import com.example.ui.screens.RoleAccessPortalScreen
import com.example.ui.screens.StaffPanelScreen
import com.example.ui.theme.ParkProTheme
import com.example.ui.viewmodel.ParkProViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ParkProRoot()
        }
    }
}

@Composable
private fun ParkProRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    var firebaseUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            firebaseUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    var autoSignInDone by remember { mutableStateOf(Firebase.auth.currentUser != null) }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            GoogleSignInHelper.attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    firebaseUser = Firebase.auth.currentUser
                    autoSignInDone = true
                },
                onUnauthenticated = { autoSignInDone = true },
                scope = scope
            )
        } else {
            autoSignInDone = true
        }
    }

    if (!autoSignInDone && firebaseUser == null) {
        ParkProTheme(darkTheme = false) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        return
    }

    val user = firebaseUser
    if (user == null) {
        ParkProTheme(darkTheme = false) {
            GoogleAuthGateScreen(
                onAuthSuccess = {
                    firebaseUser = Firebase.auth.currentUser
                    autoSignInDone = true
                }
            )
        }
    } else {
        key(user.uid) {
            AuthenticatedWorkspace(
                user = user,
                onGoogleSignOut = {
                    GoogleSignInHelper.signOut(
                        credentialManager = credentialManager,
                        scope = scope,
                        onSignOutComplete = { firebaseUser = null }
                    )
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedWorkspace(
    user: FirebaseUser,
    onGoogleSignOut: () -> Unit
) {
    val appContext = LocalContext.current.applicationContext
    val viewModel: ParkProViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val cloudRepo = ParkProCloudRepository(appContext)
                val localRepo = ParkProLocalRepository(AppDatabase.getInstance(appContext).parkProDao())
                ParkProViewModel(
                    cloudRepo = cloudRepo,
                    localRepo = localRepo,
                    currentUserId = user.uid,
                    currentUserEmail = user.email ?: "",
                    isEmailVerified = user.isEmailVerified
                )
            }
        }
    )

    val session by viewModel.session.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val zones by viewModel.zones.collectAsStateWithLifecycle()
    val slots by viewModel.slots.collectAsStateWithLifecycle()
    val plans by viewModel.pricingPlans.collectAsStateWithLifecycle()
    val drivers by viewModel.drivers.collectAsStateWithLifecycle()
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    val staffAccounts by viewModel.staffAccounts.collectAsStateWithLifecycle()
    val coAdmins by viewModel.coAdmins.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val localBackupSummary by viewModel.localBackupSummary.collectAsStateWithLifecycle()
    val lastCreatedEntry by viewModel.lastCreatedEntry.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(toastMessage) {
        val msg = toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearToast()
    }

    ParkProTheme(darkTheme = session.isDarkTheme) {
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                session.role == UserRole.NONE && session.isBusy -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                session.role == UserRole.NONE -> {
                    RoleAccessPortalScreen(
                        googleEmail = user.email ?: "",
                        isMainAdminEmail = viewModel.isMainAdminEmailUser,
                        session = session,
                        onEnterMainAdmin = { viewModel.enterMainAdminPanel() },
                        onLoginCoAdmin = { name, pass -> viewModel.loginAsCoAdmin(name, pass) },
                        onLoginStaff = { id, pass -> viewModel.loginAsStaff(id, pass) },
                        onEnterLocalPractice = { asAdmin -> viewModel.enterLocalPracticeMode(asAdmin) },
                        onDismissEviction = { viewModel.dismissEvictionNotice() },
                        onClearError = { viewModel.clearAuthError() },
                        onSignOutGoogle = {
                            viewModel.exitRolePanel()
                            onGoogleSignOut()
                        }
                    )
                }
                session.role == UserRole.STAFF || session.isAdminSwitchingToStaff -> {
                    StaffPanelScreen(
                        viewModel = viewModel,
                        session = session,
                        settings = settings,
                        slots = slots,
                        plans = plans,
                        drivers = drivers,
                        entries = entries,
                        lastCreatedEntry = lastCreatedEntry
                    )
                }
                else -> {
                    AdminPanelScreen(
                        viewModel = viewModel,
                        session = session,
                        settings = settings,
                        zones = zones,
                        slots = slots,
                        plans = plans,
                        drivers = drivers,
                        entries = entries,
                        staffAccounts = staffAccounts,
                        coAdmins = coAdmins,
                        auditLogs = auditLogs,
                        localBackupSummary = localBackupSummary,
                        onShowMessage = { msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    )
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 68.dp, start = 12.dp, end = 12.dp)
            )
        }
    }
}
