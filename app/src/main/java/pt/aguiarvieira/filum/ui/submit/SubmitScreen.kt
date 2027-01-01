package pt.aguiarvieira.filum.ui.submit

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.runtime.produceState
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import pt.aguiarvieira.filum.data.reddit.SubmitKind
import pt.aguiarvieira.filum.di.LocalAppContainer
import pt.aguiarvieira.filum.ui.account.launchRedditLogin
import pt.aguiarvieira.filum.ui.compose.FormattingBar
import pt.aguiarvieira.filum.ui.compose.MarkdownEditor
import pt.aguiarvieira.filum.ui.compose.WritePreviewSwitch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubmitRoute(
    subreddit: String?,
    onPosted: (postId: String) -> Unit,
    onBack: () -> Unit,
    /** Image posts: Reddit doesn't say the new id, so show the profile where it appears. */
    onPostedImage: () -> Unit = onBack,
    /** Kind picked from the new-post menu (SubmitKind name). */
    initialKind: String? = null,
) {
    val container = LocalAppContainer.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val vm = viewModel(key = "submit:${subreddit.orEmpty()}") {
        SubmitViewModel(subreddit, container.api, container.interactions, container.drafts, context.applicationContext.contentResolver)
    }
    val state by vm.state.collectAsStateWithLifecycle()
    var kindApplied by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!kindApplied) {
            SubmitKind.entries.firstOrNull { it.name == initialKind }?.let(vm::setKind)
            kindApplied = true
        }
    }
    LaunchedEffect(state.createdPostId) { state.createdPostId?.let(onPosted) }
    LaunchedEffect(state.postedImage) {
        if (state.postedImage) {
            container.messenger.show("Posted. It will appear on your profile once Reddit has processed it")
            onPostedImage()
        }
    }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.setImage(uri.toString())
    }
    val pickVideo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.setVideo(uri.toString())
    }
    var preview by rememberSaveable { mutableStateOf(false) }
    val busy = state.sending
    val motion = MaterialTheme.motionScheme

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("New post") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Rounded.Close, contentDescription = "Close (draft is kept)") }
                },
                actions = {
                    Button(onClick = vm::send, enabled = !busy, shapes = ButtonDefaults.shapes(), modifier = Modifier.padding(end = 8.dp)) {
                        if (busy) LoadingIndicator(Modifier.size(20.dp)) else Icon(Icons.AutoMirrored.Rounded.Send, null, Modifier.size(18.dp))
                        Text("  Post")
                    }
                },
            )
        },
        bottomBar = {
            if (state.kind == SubmitKind.Self) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.imePadding()) {
                    Column(Modifier.navigationBarsPadding()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        FormattingBar(vm.body, enabled = !preview && !busy, modifier = Modifier.padding(horizontal = 4.dp))
                    }
                }
            }
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                state = vm.subreddit,
                label = { Text("Community") },
                prefix = { Text("r/") },
                enabled = !busy,
                lineLimits = TextFieldLineLimits.SingleLine,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next, keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
            KindSwitch(state.kind, onKindChange = vm::setKind)
            OutlinedTextField(
                state = vm.title,
                label = { Text("Title") },
                enabled = !busy,
                supportingText = { Text("${vm.title.text.length}/${SubmitViewModel.TITLE_MAX}") },
                isError = vm.title.text.length > SubmitViewModel.TITLE_MAX,
                lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 4),
                textStyle = MaterialTheme.typography.titleLarge,
                modifier = Modifier.fillMaxWidth(),
            )
            AnimatedContent(
                targetState = state.kind,
                label = "submit-kind",
                transitionSpec = { fadeIn(motion.defaultEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec()) },
            ) { kind ->
                when (kind) {
                    SubmitKind.Self -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            WritePreviewSwitch(preview, onPreviewChange = { preview = it })
                        }
                        MarkdownEditor(vm.body, preview = preview, label = "Text (optional)", enabled = !busy)
                    }
                    SubmitKind.Image -> ImagePickerCard(
                        imageUri = state.imageUri,
                        enabled = !busy,
                        onPick = { pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        onRemove = { vm.setImage(null) },
                    )
                    SubmitKind.Video -> VideoPickerCard(
                        videoUri = state.videoUri,
                        enabled = !busy,
                        onPick = { pickVideo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                        onRemove = { vm.setVideo(null) },
                    )
                    SubmitKind.Link -> OutlinedTextField(
                        state = vm.url,
                        label = { Text("Link") },
                        placeholder = { Text("https://") },
                        enabled = !busy,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            if (state.flairsLoading || state.flairs.isNotEmpty()) {
                Text("Flair", style = MaterialTheme.typography.titleSmallEmphasized, color = MaterialTheme.colorScheme.primary)
                if (state.flairsLoading) {
                    LoadingIndicator(Modifier.size(32.dp))
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.flairs.forEach { flair ->
                            val selected = state.flair?.id == flair.id
                            FilterChip(
                                selected = selected,
                                onClick = { vm.setFlair(if (selected) null else flair) },
                                label = { Text(flair.text.ifBlank { "(no text)" }) },
                                leadingIcon = if (selected) ({ Icon(Icons.Rounded.Check, null, Modifier.size(18.dp)) }) else null,
                            )
                        }
                    }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = state.nsfw, onClick = { vm.setNsfw(!state.nsfw) }, label = { Text("NSFW") })
                FilterChip(selected = state.spoiler, onClick = { vm.setSpoiler(!state.spoiler) }, label = { Text("Spoiler") })
            }
            ListItem(
                onClick = { vm.setSendReplies(!state.sendReplies) },
                trailingContent = { Switch(checked = state.sendReplies, onCheckedChange = vm::setSendReplies) },
                supportingContent = { Text("Get inbox notifications for comments") },
            ) { Text("Send replies to my inbox") }
            AnimatedVisibility(visible = state.progress != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LoadingIndicator(Modifier.size(32.dp))
                    Text(state.progress.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                }
            }
            AnimatedVisibility(visible = state.error != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(state.error.orEmpty(), color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                    if (state.needsLogin) {
                        TextButton(onClick = { scope.launch { launchRedditLogin(context, container.auth) } }) { Text("Log in") }
                    }
                }
            }
        }
    }
}

@Composable
private fun KindSwitch(kind: SubmitKind, onKindChange: (SubmitKind) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween), modifier = Modifier.fillMaxWidth()) {
        ToggleButton(
            checked = kind == SubmitKind.Self,
            onCheckedChange = { onKindChange(SubmitKind.Self) },
            shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
            modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
        ) {
            Icon(Icons.AutoMirrored.Rounded.Notes, contentDescription = null)
            Text("  Text")
        }
        ToggleButton(
            checked = kind == SubmitKind.Image,
            onCheckedChange = { onKindChange(SubmitKind.Image) },
            shapes = ButtonGroupDefaults.connectedMiddleButtonShapes(),
            modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
        ) {
            Icon(Icons.Rounded.Image, contentDescription = null)
            Text("  Image")
        }
        ToggleButton(
            checked = kind == SubmitKind.Video,
            onCheckedChange = { onKindChange(SubmitKind.Video) },
            shapes = ButtonGroupDefaults.connectedMiddleButtonShapes(),
            modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
        ) {
            Icon(Icons.Rounded.Videocam, contentDescription = null)
            Text("  Video")
        }
        ToggleButton(
            checked = kind == SubmitKind.Link,
            onCheckedChange = { onKindChange(SubmitKind.Link) },
            shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
            modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
        ) {
            Icon(Icons.Rounded.Link, contentDescription = null)
            Text("  Link")
        }
    }
}

@Composable
private fun ImagePickerCard(imageUri: String?, enabled: Boolean, onPick: () -> Unit, onRemove: () -> Unit) {
    Surface(
        onClick = onPick,
        enabled = enabled,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp),
    ) {
        if (imageUri == null) {
            Column(
                Modifier.padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                Text("Choose an image", style = MaterialTheme.typography.titleMedium)
                Text("JPEG, PNG or GIF, up to 20 MB", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            Box {
                AsyncImage(
                    model = imageUri,
                    contentDescription = "Selected image",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                )
                FilledTonalIconButton(onClick = onRemove, enabled = enabled, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Remove image")
                }
            }
        }
    }
}

@Composable
private fun VideoPickerCard(videoUri: String?, enabled: Boolean, onPick: () -> Unit, onRemove: () -> Unit) {
    val context = LocalContext.current
    // First frame, as a preview of the picked video.
    val frame by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, videoUri) {
        value = videoUri?.let { uri ->
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val retriever = android.media.MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(context, android.net.Uri.parse(uri))
                        retriever.getFrameAtTime(0)?.asImageBitmap()
                    } finally {
                        retriever.release()
                    }
                }.getOrNull()
            }
        }
    }
    Surface(
        onClick = onPick,
        enabled = enabled,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp),
    ) {
        if (videoUri == null) {
            Column(
                Modifier.padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.VideoLibrary, contentDescription = null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                Text("Choose a video", style = MaterialTheme.typography.titleMedium)
                Text("MP4 or MOV, up to 1 GB and 15 minutes", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            Box(contentAlignment = Alignment.Center) {
                frame?.let {
                    androidx.compose.foundation.Image(
                        bitmap = it,
                        contentDescription = "Selected video",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                    )
                }
                Icon(Icons.Rounded.PlayCircle, contentDescription = null, Modifier.size(56.dp), tint = androidx.compose.ui.graphics.Color.White)
                FilledTonalIconButton(onClick = onRemove, enabled = enabled, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Remove video")
                }
            }
        }
    }
}
