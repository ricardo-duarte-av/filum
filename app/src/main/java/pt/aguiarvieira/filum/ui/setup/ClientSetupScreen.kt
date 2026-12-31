package pt.aguiarvieira.filum.ui.setup

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import pt.aguiarvieira.filum.data.reddit.auth.ClientCredentials
import pt.aguiarvieira.filum.data.reddit.auth.RedditAuth
import pt.aguiarvieira.filum.di.LocalAppContainer
import pt.aguiarvieira.filum.ui.account.launchRedditLogin

/** Stateful: validates the credentials against Reddit before storing them. */
@Composable
fun ClientSetupRoute(onDone: () -> Unit = {}, onBack: (() -> Unit)? = null) {
    val auth = LocalAppContainer.current.auth
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var clientId by rememberSaveable { mutableStateOf("") }
    var secret by rememberSaveable { mutableStateOf("") }
    var busy by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    ClientSetupScreen(
        clientId = clientId,
        clientSecret = secret,
        onClientIdChange = { clientId = it.trim(); error = null },
        onClientSecretChange = { secret = it.trim(); error = null },
        busy = busy,
        error = error,
        onBack = onBack,
        onSubmit = {
            val creds = ClientCredentials(clientId, secret)
            busy = true
            scope.launch {
                runCatching { auth.verifyClient(creds) }
                    .onSuccess {
                        auth.setClient(creds)
                        // Go straight on to logging in; cancelling it leaves you browsing logged out.
                        launchRedditLogin(context, auth)
                        onDone()
                    }
                    .onFailure { error = it.message ?: "Could not reach Reddit" }
                busy = false
            }
        },
    )
}

@Composable
fun ClientSetupScreen(
    clientId: String,
    clientSecret: String,
    onClientIdChange: (String) -> Unit,
    onClientSecretChange: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    busy: Boolean = false,
    error: String? = null,
    onBack: (() -> Unit)? = null,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Surface(
                shape = MaterialShapes.Cookie12Sided.toShape(),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(88.dp).align(Alignment.CenterHorizontally),
            ) {}
            Text(
                "Connect Filum to Reddit",
                style = MaterialTheme.typography.headlineMediumEmphasized,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Text(
                "Filum uses your own Reddit API app. Nothing is bundled with the app; your " +
                    "credentials stay encrypted on this device.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                shape = MaterialTheme.shapes.large,
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("On reddit.com/prefs/apps", style = MaterialTheme.typography.titleSmallEmphasized)
                    Text("1. Use an existing app (script, web or installed).", style = MaterialTheme.typography.bodyMedium)
                    Text("2. Set its redirect URI to:", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        RedditAuth.REDIRECT_URI,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        "3. Copy the ID under the app's name and, for script/web apps, the secret.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        "Script apps only let their developer accounts log in.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            OutlinedTextField(
                value = clientId,
                onValueChange = onClientIdChange,
                label = { Text("Client ID") },
                singleLine = true,
                enabled = !busy,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = clientSecret,
                onValueChange = onClientSecretChange,
                label = { Text("Secret (empty for installed apps)") },
                singleLine = true,
                enabled = !busy,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth(),
            )
            AnimatedVisibility(visible = error != null) {
                Text(
                    error.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Button(
                onClick = onSubmit,
                enabled = !busy && clientId.length >= 10,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shapes = ButtonDefaults.shapes(),
            ) {
                if (busy) LoadingIndicator(Modifier.size(24.dp), color = MaterialTheme.colorScheme.onPrimary)
                else Text("Connect", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
