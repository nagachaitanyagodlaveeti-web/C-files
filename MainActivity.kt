package com.cfiles.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    private val authVm: AuthViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    val state by authVm.state.collectAsState()
                    if (state.user != null && state.user!!.isEmailVerified) {
                        FilesScreen(authVm, state)
                    } else {
                        LoginScreen(authVm, state)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- LOGIN

@Composable
fun LoginScreen(vm: AuthViewModel, state: AuthState) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPw by remember { mutableStateOf(false) }
    var mode by remember { mutableStateOf("login") } // login | signup | reset

    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("CFiles", style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(4.dp))
        Text(
            when (mode) { "signup" -> "Create account"; "reset" -> "Reset password"; else -> "Log in" },
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(Modifier.height(24.dp))

        OutlinedTextField(
            value = email, onValueChange = { email = it; vm.clearMessages() },
            label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        )
        if (mode != "reset") {
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = password, onValueChange = { password = it; vm.clearMessages() },
                label = { Text("Password") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                visualTransformation = if (showPw) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    IconButton({ showPw = !showPw }) {
                        Icon(if (showPw) Icons.Default.VisibilityOff else Icons.Default.Visibility, "Toggle password")
                    }
                },
            )
        }

        state.error?.let { Spacer(Modifier.height(12.dp)); Text(it, color = MaterialTheme.colorScheme.error) }
        state.info?.let { Spacer(Modifier.height(12.dp)); Text(it, color = MaterialTheme.colorScheme.primary) }

        Spacer(Modifier.height(20.dp))
        Button(
            onClick = {
                when (mode) {
                    "signup" -> vm.signUp(email, password)
                    "reset" -> vm.resetPassword(email)
                    else -> vm.signIn(email, password)
                }
            },
            enabled = !state.loading,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (state.loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            else Text(when (mode) { "signup" -> "Sign up"; "reset" -> "Send reset link"; else -> "Log in" })
        }

        Spacer(Modifier.height(8.dp))
        if (mode == "login") {
            TextButton({ mode = "reset"; vm.clearMessages() }) { Text("Forgot password?") }
            TextButton({ mode = "signup"; vm.clearMessages() }) { Text("New here? Create account") }
        } else {
            TextButton({ mode = "login"; vm.clearMessages() }) { Text("Back to log in") }
        }
    }
}

// ---------------------------------------------------------------- FILES

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilesScreen(vm: AuthViewModel, state: AuthState) {
    val ctx = LocalContext.current
    val repo = remember { FileRepository(ctx) }
    var files by remember { mutableStateOf(repo.list()) }
    var editing by remember { mutableStateOf<String?>(null) }
    var showNew by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun refresh() { files = repo.list() }
    fun attempt(block: () -> Unit) {
        try { block(); refresh() } catch (e: Exception) { message = e.message ?: "Error" }
    }

    if (editing != null) {
        EditorScreen(repo, editing!!, onClose = { editing = null; refresh() })
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My files") },
                actions = {
                    IconButton({ showDelete = true }) { Icon(Icons.Default.PersonRemove, "Delete account") }
                    IconButton({ vm.signOut() }) { Icon(Icons.Default.Logout, "Log out") }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton({ showNew = true }) { Icon(Icons.Default.Add, "New file") }
        },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            if (files.isEmpty()) {
                Text("No files yet. Tap + to create one.", Modifier.align(Alignment.Center))
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(files, key = { it }) { name ->
                        ListItem(
                            headlineContent = { Text(name) },
                            leadingContent = { Icon(Icons.Default.Description, null) },
                            trailingContent = {
                                IconButton({ attempt { repo.delete(name) } }) {
                                    Icon(Icons.Default.Delete, "Delete $name")
                                }
                            },
                            modifier = Modifier.clickableRow { editing = name },
                        )
                        HorizontalDivider()
                    }
                }
            }
            message?.let {
                Snackbar(Modifier.align(Alignment.BottomCenter).padding(16.dp),
                    action = { TextButton({ message = null }) { Text("OK") } }) { Text(it) }
            }
        }
    }

    if (showNew) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNew = false },
            title = { Text("New file") },
            text = { OutlinedTextField(name, { name = it }, label = { Text("File name (e.g. notes.txt)") }, singleLine = true) },
            confirmButton = { TextButton({ attempt { repo.create(name) }; showNew = false; if (message == null) editing = name.trim() }) { Text("Create") } },
            dismissButton = { TextButton({ showNew = false }) { Text("Cancel") } },
        )
    }

    if (showDelete) {
        var pw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showDelete = false },
            title = { Text("Delete account?") },
            text = {
                Column {
                    Text("This permanently deletes your account. Enter your password to confirm.")
                    OutlinedTextField(pw, { pw = it }, label = { Text("Password") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation())
                }
            },
            confirmButton = { TextButton({ vm.deleteAccount(pw); showDelete = false }) { Text("Delete") } },
            dismissButton = { TextButton({ showDelete = false }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(repo: FileRepository, name: String, onClose: () -> Unit) {
    var text by remember { mutableStateOf(runCatching { repo.read(name) }.getOrDefault("")) }
    var saved by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(name) },
                navigationIcon = { IconButton(onClose) { Icon(Icons.Default.ArrowBack, "Back") } },
                actions = {
                    IconButton({ repo.save(name, text); saved = true }) { Icon(Icons.Default.Save, "Save") }
                },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).padding(12.dp).fillMaxSize()) {
            OutlinedTextField(
                value = text, onValueChange = { text = it; saved = false },
                modifier = Modifier.fillMaxSize(),
            )
            if (saved) Text("Saved", color = MaterialTheme.colorScheme.primary)
        }
    }
}

private fun Modifier.clickableRow(onClick: () -> Unit): Modifier =
    this.then(Modifier.clickable(onClick = onClick))
