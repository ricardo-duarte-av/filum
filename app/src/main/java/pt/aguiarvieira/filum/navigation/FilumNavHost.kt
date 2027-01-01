package pt.aguiarvieira.filum.navigation

import pt.aguiarvieira.filum.ui.mod.NewModmailRoute
import pt.aguiarvieira.filum.ui.mod.ModmailThreadRoute
import pt.aguiarvieira.filum.ui.mod.ModRoute
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.Icons
import androidx.compose.material3.adaptive.navigation.BackNavigationBehavior
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import pt.aguiarvieira.filum.ui.drawer.AppDrawer
import pt.aguiarvieira.filum.ui.settings.SettingsRoute
import pt.aguiarvieira.filum.ui.about.AboutRoute
import pt.aguiarvieira.filum.ui.drawer.DrawerActions
import pt.aguiarvieira.filum.ui.inbox.InboxRoute
import pt.aguiarvieira.filum.ui.inbox.NewMessageRoute
import pt.aguiarvieira.filum.ui.search.SearchRoute
import pt.aguiarvieira.filum.ui.user.UserRoute
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import pt.aguiarvieira.filum.di.LocalAppContainer
import pt.aguiarvieira.filum.ui.account.launchRedditLogin
import pt.aguiarvieira.filum.ui.compose.ComposerRoute
import pt.aguiarvieira.filum.ui.submit.SubmitRoute
import androidx.compose.material3.HorizontalSharedAxisNavigationTransitions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import pt.aguiarvieira.filum.model.FeedTarget
import pt.aguiarvieira.filum.ui.account.AccountRoute
import pt.aguiarvieira.filum.model.MediaItem
import pt.aguiarvieira.filum.model.Post
import pt.aguiarvieira.filum.ui.feed.FeedRoute
import pt.aguiarvieira.filum.ui.media.MediaViewerRoute
import pt.aguiarvieira.filum.ui.motion.MediaViewerDestination
import pt.aguiarvieira.filum.ui.markdown.LocalRedditLinkHandler
import pt.aguiarvieira.filum.ui.markdown.RedditLink
import pt.aguiarvieira.filum.ui.markdown.openInCustomTab
import pt.aguiarvieira.filum.ui.motion.ContainerTransformDestination
import pt.aguiarvieira.filum.ui.motion.SharedKeys
import pt.aguiarvieira.filum.ui.motion.morphTarget
import pt.aguiarvieira.filum.ui.motion.Destination
import pt.aguiarvieira.filum.ui.motion.LocalSharedTransitionScope
import pt.aguiarvieira.filum.ui.post.PostRoute
import pt.aguiarvieira.filum.ui.setup.ClientSetupRoute

/** Metadata of list destinations; the detail pane shows [PostPlaceholder] until a post opens. */
private val listPane = ListDetailSceneStrategy.listPane(detailPlaceholder = { PostPlaceholder() })

@Composable
private fun PostPlaceholder() {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxSize()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize(),
        ) {
            Icon(
                Icons.AutoMirrored.Rounded.Article,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(56.dp),
            )
            Text(
                "Pick a post to read it here",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}

@Composable
fun FilumNavHost(accountName: String?) {
    val backStack = rememberNavBackStack(FeedKey())
    val density = LocalDensity.current
    val context = LocalContext.current
    val scrim = HorizontalSharedAxisNavigationTransitions.scrimColor
    val pop: () -> Unit = { if (backStack.size > 1) backStack.removeLastOrNull() }
    // Tablets, foldables and wide windows: lists (feeds, profiles, search, inbox) stay on the left and
    // posts open beside them. Phones get a single pane, exactly as before (the strategy yields).
    val listDetail = rememberListDetailSceneStrategy<NavKey>(
        backNavigationBehavior = BackNavigationBehavior.PopUntilContentChange,
    )
    val twoPane = listDetail.directive.maxHorizontalPartitions > 1
    // Keys must be unique in the back stack: re-opening something already open brings it to the top
    // (or pops back to it when it's the root).
    val navigate: (NavKey) -> Unit = navigate@{ key ->
        val target = key.destination()
        // Side by side, a new post replaces the one in the detail pane instead of piling up.
        val detail = key is PostKey || key is ModmailThreadKey || key is NewModmailKey
        val lastIsDetail = backStack.lastOrNull().let { it is PostKey || it is ModmailThreadKey || it is NewModmailKey }
        if (twoPane && detail && lastIsDetail && backStack.none { it.destination() == target }) {
            backStack[backStack.lastIndex] = key
            return@navigate
        }
        when (val index = backStack.indexOfFirst { it.destination() == target }) {
            -1 -> backStack.add(key)
            0 -> while (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
            backStack.lastIndex -> Unit
            else -> {
                backStack.removeAt(index)
                backStack.add(key)
            }
        }
    }
    val openSubreddit: (String) -> Unit = { name -> navigate(FeedKey(name)) }
    val openUser: (String) -> Unit = { name -> navigate(UserKey(name)) }
    val replaceRoot: (NavKey) -> Unit = { key ->
        backStack.removeAll { it == key }
        if (backStack.isEmpty()) backStack.add(key) else backStack[0] = key
    }

    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    var resolving by remember { mutableStateOf(false) }

    lateinit var linkHandler: (RedditLink) -> Unit
    linkHandler = { link ->
        when (link) {
            is RedditLink.Subreddit -> openSubreddit(link.name)
            is RedditLink.Post -> navigate(PostKey(link.postId, link.commentId))
            is RedditLink.User -> navigate(UserKey(link.name))
            is RedditLink.External -> openInCustomTab(context, link.url)
            is RedditLink.Image, is RedditLink.Redgifs -> linkMediaPost(link)?.let { post ->
                container.posts.remember(post)
                navigate(MediaKey(post.id))
            }
            // Share links and v.redd.it: ask Reddit where they point, then route the result.
            is RedditLink.Redirect -> if (!resolving) {
                resolving = true
                scope.launch {
                    val target = container.api.expand(link)
                    resolving = false
                    linkHandler(target)
                }
            }
        }
    }

    // Links from other apps (reddit.com, redd.it, redgifs…), taken once the host is up.
    val pendingLink by container.links.pending.collectAsStateWithLifecycle()
    LaunchedEffect(pendingLink) {
        container.links.take()?.let { url -> linkHandler(RedditLink.parse(url)) }
    }

    val openCompose: (ComposeKey) -> Unit = { key -> navigate(key) }
    val editPost: (Post) -> Unit = { post ->
        container.drafts.seed("${ComposeMode.EditPost}:${post.fullname}", post.body.orEmpty())
        navigate(ComposeKey(ComposeMode.EditPost, post.id, post.fullname))
    }

    val openMedia: (Post, String) -> Unit = { post, origin ->
        when (val first = post.mediaItems.firstOrNull()) {
            null -> navigate(PostKey(post.id))
            // Links (articles, YouTube, other reddit posts) skip the viewer.
            is MediaItem.External -> linkHandler(RedditLink.parse(first.url))
            else -> navigate(MediaKey(post.id, 0, origin))
        }
    }

    val snackbars = remember { SnackbarHostState() }
    LaunchedEffect(container.messenger) {
        container.messenger.messages.collect { message ->
            launch {
                val result = snackbars.showSnackbar(
                    message = message.text,
                    actionLabel = when {
                        message.offerLogin -> "Log in"
                        else -> message.actionLabel
                    },
                    withDismissAction = message.offerLogin || message.actionLabel != null,
                    duration = SnackbarDuration.Short,
                )
                if (result == SnackbarResult.ActionPerformed) {
                    if (message.offerLogin) launchRedditLogin(context, container.auth) else message.onAction?.invoke()
                }
            }
        }
    }

    // The drawer belongs to the root feed: swiping it open elsewhere would fight back gestures.
    val rootKey = backStack.firstOrNull() as? FeedKey
    val atRoot = backStack.size == 1 && rootKey != null
    val currentFeed = rootKey?.let { FeedTarget.of(it.subreddit, it.multiPath, it.multiName) } ?: FeedTarget.Home
    val subscriptions by container.communities.subscriptions.collectAsStateWithLifecycle()
    val customFeeds by container.communities.customFeeds.collectAsStateWithLifecycle()
    val me by container.users.me.collectAsStateWithLifecycle()
    val unread by container.users.unreadCount.collectAsStateWithLifecycle()
    val moderated by container.communities.moderated.collectAsStateWithLifecycle()
    val modmailUnread by container.moderation.unreadModmail.collectAsStateWithLifecycle()
    // Modmail badge: refreshed once the moderated list is known, and whenever the drawer opens.
    LaunchedEffect(moderated.isNotEmpty(), drawerState.targetValue) {
        if (drawerState.targetValue == DrawerValue.Open || moderated.isNotEmpty()) {
            runCatching { container.moderation.refreshUnread(moderated.isNotEmpty()) }
        }
    }
    LaunchedEffect(accountName) {
        launch { runCatching { container.communities.refresh(accountName != null) } }
        launch { runCatching { container.users.refreshMe(accountName != null) } }
    }
    // Refresh the unread count whenever the drawer opens.
    LaunchedEffect(drawerState.targetValue) {
        if (drawerState.targetValue == DrawerValue.Open && accountName != null) runCatching { container.users.refreshMe(true) }
    }
    val closeThen: (() -> Unit) -> Unit = { action ->
        scope.launch { drawerState.close() }
        action()
    }
    val drawerActions = DrawerActions(
        onSelectFeed = { target ->
            closeThen {
                when (target) {
                    // Communities push on top of the root; Home / Popular / All / custom feeds become the root.
                    is FeedTarget.Subreddit -> openSubreddit(target.name)
                    is FeedTarget.Multi -> replaceRoot(FeedKey(multiPath = target.path, multiName = target.name))
                    else -> replaceRoot(FeedKey(target.subreddit))
                }
            }
        },
        onSearch = { closeThen { navigate(SearchKey()) } },
        onInbox = { closeThen { navigate(InboxKey) } },
        onProfile = { closeThen { accountName?.let(openUser) } },
        onSaved = { closeThen { accountName?.let { navigate(UserKey(it, "Saved")) } } },
        onAccount = { closeThen { navigate(AccountKey) } },
        onSettings = { closeThen { navigate(SettingsKey) } },
        onModeration = { closeThen { navigate(ModKey()) } },
        onLogin = { closeThen { scope.launch { launchRedditLogin(context, container.auth) } } },
    )

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = atRoot || drawerState.isOpen,
        drawerContent = {
            AppDrawer(
                drawerState = drawerState,
                current = currentFeed,
                username = accountName,
                profile = me,
                unreadCount = unread,
                subscriptions = subscriptions,
                customFeeds = customFeeds,
                actions = drawerActions,
                isModerator = moderated.isNotEmpty(),
                modmailUnread = modmailUnread,
            )
        },
    ) {
    Box(Modifier.fillMaxSize()) {
    SharedTransitionLayout {
        CompositionLocalProvider(
            LocalSharedTransitionScope provides this,
            LocalRedditLinkHandler provides linkHandler,
        ) {
            NavDisplay(
                backStack = backStack,
                onBack = pop,
                entryDecorators = listOf(
                    rememberSaveableStateHolderNavEntryDecorator(),
                    rememberViewModelStoreNavEntryDecorator(),
                ),
                sharedTransitionScope = this,
                sceneStrategies = listOf(listDetail),
                // Material 3 horizontal shared axis, matching the system's cross-activity motion.
                transitionSpec = { HorizontalSharedAxisNavigationTransitions.forwardTransform() },
                popTransitionSpec = { HorizontalSharedAxisNavigationTransitions.backwardTransform() },
                // Gesture phase of predictive back: scale + edge pivot + scrim, as the system does.
                predictivePopTransformSpec = { backEvent ->
                    HorizontalSharedAxisNavigationTransitions.predictiveBackTransform(
                        backEvent = backEvent,
                        density = density,
                        scrimColor = scrim,
                    )
                },
                entryProvider = entryProvider {
                    entry<FeedKey>(metadata = { _: FeedKey -> listPane }) { key ->
                        val isRoot = backStack.firstOrNull() == key
                        val target = FeedTarget.of(key.subreddit, key.multiPath, key.multiName)
                        Destination {
                            FeedRoute(
                                feed = target,
                                accountName = accountName,
                                onOpenPost = { post -> navigate(PostKey(post.id)) },
                                onOpenMedia = { post -> openMedia(post, "feed") },
                                onOpenSubreddit = openSubreddit,
                                onOpenDrawer = if (isRoot) ({ scope.launch { drawerState.open() } }) else null,
                                onSearch = { navigate(SearchKey(subreddit = (target as? FeedTarget.Subreddit)?.name, morphFrom = SharedKeys.searchButton(target.id))) },
                                onBack = if (isRoot) null else pop,
                                onOpenUser = openUser,
                                onEditPost = editPost,
                                onSubmit = if (accountName != null) {
                                    { kind ->
                                        val subreddit = (target as? FeedTarget.Subreddit)?.name?.takeIf { '+' !in it }
                                        navigate(SubmitKey(subreddit, morphFrom = SharedKeys.SUBMIT_FAB, kind = kind?.name))
                                    }
                                } else {
                                    null
                                },
                                onOpenSubredditMorph = { name, from -> navigate(FeedKey(name, morphFrom = from)) },
                                onOpenUserMorph = { name, from -> navigate(UserKey(name, morphFrom = from)) },
                                titleMorphKey = key.morphFrom,
                                onModTools = { name -> navigate(ModKey(name)) },
                            )
                        }
                    }
                    entry<ModKey>(metadata = { _: ModKey -> listPane }) { key ->
                        Destination {
                            ModRoute(
                                initialSubreddit = key.subreddit,
                                onBack = pop,
                                onOpenPost = { postId, commentId -> navigate(PostKey(postId, commentId)) },
                                onOpenModmail = { id -> navigate(ModmailThreadKey(id)) },
                                onNewModmail = { sub, to -> navigate(NewModmailKey(sub, to)) },
                                onOpenUser = openUser,
                            )
                        }
                    }
                    entry<NewModmailKey>(metadata = { _: NewModmailKey -> ListDetailSceneStrategy.detailPane() }) { key ->
                        Destination {
                            NewModmailRoute(
                                subreddit = key.subreddit,
                                to = key.to,
                                onSent = { id ->
                                    pop()
                                    navigate(ModmailThreadKey(id))
                                },
                                onBack = pop,
                            )
                        }
                    }
                    entry<ModmailThreadKey>(metadata = { _: ModmailThreadKey -> ListDetailSceneStrategy.detailPane() }) { key ->
                        Destination { ModmailThreadRoute(conversationId = key.conversationId, onBack = pop, onOpenUser = openUser) }
                    }
                    entry<PostKey>(
                        // Posts morph out of the card or row they were opened from; other focused
                        // threads (continue this thread, links) use shared axis.
                        metadata = { key: PostKey ->
                            (if (key.focusCommentId == null || key.morphFrom != null) ContainerTransformDestination.metadata else emptyMap()) +
                                ListDetailSceneStrategy.detailPane()
                        },
                    ) { key ->
                        Destination {
                            PostRoute(
                                postId = key.postId,
                                focusCommentId = key.focusCommentId,
                                onBack = pop,
                                onOpenSubreddit = openSubreddit,
                                onOpenThread = { postId, commentId -> navigate(PostKey(postId, commentId)) },
                                useContainerTransform = key.focusCommentId == null || key.morphFrom != null,
                                containerKey = key.morphFrom,
                                onOpenMedia = { post -> openMedia(post, "detail") },
                                onCompose = openCompose,
                            )
                        }
                    }
                    entry<MediaKey>(metadata = MediaViewerDestination.metadata) { key ->
                        Destination {
                            MediaViewerRoute(postId = key.postId, index = key.index, origin = key.origin, onBack = pop)
                        }
                    }
                    entry<AccountKey> {
                        Destination {
                            AccountRoute(onBack = pop, onChangeClient = { navigate(ClientSetupKey) })
                        }
                    }
                    entry<SettingsKey> {
                        Destination { SettingsRoute(onBack = pop, onAbout = { navigate(AboutKey) }) }
                    }
                    entry<AboutKey> {
                        Destination { AboutRoute(onBack = pop) }
                    }
                    entry<ClientSetupKey> {
                        Destination { ClientSetupRoute(onDone = pop, onBack = pop) }
                    }
                    entry<ComposeKey>(
                        metadata = { k: ComposeKey -> if (k.morphFrom != null) ContainerTransformDestination.metadata else emptyMap() },
                    ) { key ->
                        Destination { Morph(key.morphFrom) { ComposerRoute(key = key, onDone = pop, onBack = pop) } }
                    }
                    entry<SubmitKey>(
                        metadata = { k: SubmitKey -> if (k.morphFrom != null) ContainerTransformDestination.metadata else emptyMap() },
                    ) { key ->
                        Destination { Morph(key.morphFrom) {
                            SubmitRoute(
                                subreddit = key.subreddit,
                                initialKind = key.kind,
                                onPosted = { postId ->
                                    // Replace the form with the new post.
                                    backStack.remove(key)
                                    navigate(PostKey(postId))
                                },
                                onBack = pop,
                                onPostedImage = {
                                    backStack.remove(key)
                                    accountName?.let { navigate(UserKey(it)) }
                                },
                            )
                        } }
                    }
                    entry<SearchKey>(
                        metadata = { k: SearchKey -> (if (k.morphFrom != null) ContainerTransformDestination.metadata else emptyMap()) + listPane },
                    ) { key ->
                        Destination { Morph(key.morphFrom) {
                            SearchRoute(
                                initialQuery = key.query,
                                subreddit = key.subreddit,
                                onBack = pop,
                                onOpenPost = { post -> navigate(PostKey(post.id)) },
                                onOpenMedia = { post -> openMedia(post, "feed") },
                                onOpenSubreddit = openSubreddit,
                                onOpenUser = openUser,
                            )
                        } }
                    }
                    entry<UserKey>(metadata = { _: UserKey -> listPane }) { key ->
                        Destination {
                            UserRoute(
                                name = key.name,
                                titleMorphKey = key.morphFrom,
                                initialTab = key.tab,
                                onBack = pop,
                                onOpenPost = { post -> navigate(PostKey(post.id)) },
                                onOpenComment = { postId, commentId, from -> navigate(PostKey(postId, commentId, morphFrom = from)) },
                                onOpenMedia = { post -> openMedia(post, "feed") },
                                onOpenSubreddit = openSubreddit,
                                onOpenUser = openUser,
                                onMessage = if (accountName != null) ({ to -> navigate(NewMessageKey(to)) }) else null,
                            )
                        }
                    }
                    entry<InboxKey>(metadata = { _: InboxKey -> listPane }) {
                        Destination {
                            InboxRoute(
                                onBack = pop,
                                onOpenComment = { postId, commentId, from -> navigate(PostKey(postId, commentId, morphFrom = from)) },
                                onOpenUser = openUser,
                                onReply = { message ->
                                    navigate(
                                        ComposeKey(
                                            mode = ComposeMode.Reply,
                                            postId = message.postId.orEmpty(),
                                            targetFullname = message.fullname,
                                            contextAuthor = message.author,
                                            contextText = message.body,
                                        ),
                                    )
                                },
                                onNewMessage = { navigate(NewMessageKey(morphFrom = SharedKeys.MESSAGE_FAB)) },
                            )
                        }
                    }
                    entry<NewMessageKey>(
                        metadata = { k: NewMessageKey -> if (k.morphFrom != null) ContainerTransformDestination.metadata else emptyMap() },
                    ) { key ->
                        Destination { Morph(key.morphFrom) { NewMessageRoute(to = key.to, subject = key.subject, onDone = pop, onBack = pop) } }
                    }
                },
            )
        }
    }
    SnackbarHost(
        hostState = snackbars,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .imePadding()
            .navigationBarsPadding()
            .padding(bottom = 88.dp),
    )
    if (resolving) {
        LoadingIndicator(Modifier.align(Alignment.Center).size(64.dp))
    }
    }
    }
}

/** Destination side of a button -> screen container transform (no-op without a source). */
@Composable
private fun Morph(from: String?, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().morphTarget(from)) { content() }
}
