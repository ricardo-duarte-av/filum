package pt.aguiarvieira.filum.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pt.aguiarvieira.filum.data.CommentTree
import pt.aguiarvieira.filum.data.ContentFilters
import pt.aguiarvieira.filum.data.reddit.CommentSort
import pt.aguiarvieira.filum.sample.SampleComments
import pt.aguiarvieira.filum.ui.media.MediaViewerScreen
import pt.aguiarvieira.filum.data.reddit.FeedSort
import pt.aguiarvieira.filum.data.reddit.RateLimit
import pt.aguiarvieira.filum.data.reddit.TimeRange
import pt.aguiarvieira.filum.model.FeedLayout
import pt.aguiarvieira.filum.model.FeedTarget
import pt.aguiarvieira.filum.sample.SamplePosts
import pt.aguiarvieira.filum.ui.account.AccountScreen
import pt.aguiarvieira.filum.ui.feed.FeedScreen
import pt.aguiarvieira.filum.ui.feed.PostActions
import pt.aguiarvieira.filum.ui.feed.obscureLabel
import pt.aguiarvieira.filum.ui.post.PostDetailScreen
import pt.aguiarvieira.filum.ui.post.CommentActions
import pt.aguiarvieira.filum.ui.compose.ComposerScreen
import pt.aguiarvieira.filum.navigation.ComposeMode
import androidx.compose.foundation.text.input.TextFieldState
import pt.aguiarvieira.filum.ui.setup.ClientSetupScreen
import pt.aguiarvieira.filum.ui.theme.FilumTheme
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.dp
import pt.aguiarvieira.filum.data.Appearance
import pt.aguiarvieira.filum.data.ThemeMode
import pt.aguiarvieira.filum.ui.common.FeedSkeleton
import pt.aguiarvieira.filum.ui.settings.SettingsScreen
import pt.aguiarvieira.filum.ui.about.AboutScreen
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.rememberDrawerState
import pt.aguiarvieira.filum.model.Community
import pt.aguiarvieira.filum.model.CustomFeed
import pt.aguiarvieira.filum.model.UserComment
import pt.aguiarvieira.filum.model.UserProfile
import pt.aguiarvieira.filum.model.Vote
import pt.aguiarvieira.filum.ui.drawer.AppDrawer
import pt.aguiarvieira.filum.ui.drawer.DrawerActions
import pt.aguiarvieira.filum.ui.feed.SubredditHeader
import pt.aguiarvieira.filum.ui.user.UserCommentRow

/**
 * Store-style screenshots rendered on the JVM (Robolectric native graphics) from fixed sample data.
 * Run with `./gradlew recordRoborazziDebug`; images land in app/screenshots/.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class ScreenshotTests {

    @get:Rule
    val compose = createComposeRule()

    @Test fun feed_list_light() = feed(FeedLayout.List, dark = false)
    @Test fun feed_list_dark() = feed(FeedLayout.List, dark = true)
    @Test fun feed_card_light() = feed(FeedLayout.Card, dark = false)
    @Test fun feed_card_dark() = feed(FeedLayout.Card, dark = true)
    @Test fun feed_gallery_light() = feed(FeedLayout.Gallery, dark = false)
    @Test fun feed_gallery_dark() = feed(FeedLayout.Gallery, dark = true)

    @Test fun subreddit_top_light() = feed(
        FeedLayout.Card,
        dark = false,
        name = "subreddit_top_light",
        target = FeedTarget.Subreddit("EarthPorn"),
        sort = FeedSort.Top,
        time = TimeRange.Week,
        pushed = true,
        header = {
            SubredditHeader(
                community = Community(
                    name = "EarthPorn",
                    description = "Images of natural landscapes. No people, animals or man-made objects.",
                    subscribers = 24_100_000,
                    activeUsers = 3_400,
                ),
                onToggleSubscribe = {},
            )
        },
    )

    @Test fun feed_loading_light() = snap("feed_loading_light", dark = false) {
        androidx.compose.material3.Surface {
            FeedSkeleton(FeedLayout.Card, PaddingValues(top = 16.dp))
        }
    }

    @Test fun feed_loading_list_dark() = snap("feed_loading_list_dark", dark = true) {
        androidx.compose.material3.Surface {
            FeedSkeleton(FeedLayout.List, PaddingValues(top = 16.dp))
        }
    }

    @Test fun about_light() = snap("about_light", dark = false) {
        AboutScreen(onBack = {}, onOpen = {})
    }

    /** Wide window: the card feed keeps a readable width instead of stretching edge to edge. */
    @Config(qualifiers = RobolectricDeviceQualifiers.MediumTablet)
    @Test fun feed_card_tablet_light() = feed(FeedLayout.Card, dark = false, name = "feed_card_tablet_light")

    @Test fun settings_dark() = snap("settings_dark", dark = true) {
        SettingsScreen(
            appearance = Appearance(themeMode = ThemeMode.Dark, pureBlack = true),
            filters = ContentFilters(),
            onBack = {},
            onThemeMode = {},
            onPureBlack = {},
            onDynamicColor = {},
            onImageColors = {},
            onBlurNsfw = {},
            onBlurSpoilers = {},
        )
    }

    @Test fun drawer_light() = snap("drawer_light", dark = false) {
        AppDrawer(
            drawerState = rememberDrawerState(DrawerValue.Open),
            current = FeedTarget.Home,
            username = "filum",
            profile = UserProfile(name = "filum", totalKarma = 12_480, accountAge = "4y"),
            unreadCount = 3,
            subscriptions = listOf("Android", "EarthPorn", "dashcam", "kotlin", "MaterialDesign", "photography").map { Community(name = it, isSubscribed = true) },
            customFeeds = listOf(CustomFeed(name = "tech", displayName = "Tech", path = "/user/filum/m/tech/", subreddits = listOf("Android", "kotlin"))),
            actions = DrawerActions({}, {}, {}, {}, {}, {}, {}),
        )
    }

    @Test fun profile_comment_dark() = snap("profile_comment_dark", dark = true) {
        androidx.compose.material3.Surface {
            UserCommentRow(
                comment = UserComment(
                    id = "c1",
                    fullname = "t1_c1",
                    postId = "s1",
                    postTitle = "Golden hour over the Dolomites, shot on a phone",
                    subreddit = "EarthPorn",
                    author = "filum",
                    body = "That light on the *ridge* is unreal. Which phone was this?",
                    score = 214,
                    vote = Vote.None,
                    ageLabel = "5h",
                ),
                onClick = {},
                onOpenSubreddit = {},
            )
        }
    }

    @Test fun media_viewer_dark() = snap("media_viewer_dark", dark = true) {
        MediaViewerScreen(
            post = SamplePosts.byId("s3"),
            initialIndex = 1,
            sharedKey = null,
            onBack = {},
            resolve = { error("not used") },
            onDownload = { _, _ -> },
            onShare = {},
            onOpenExternal = {},
        )
    }

    @Test fun post_detail_light() = snap("post_detail_light", dark = false) {
        PostDetailScreen(post = SamplePosts.byId("s2"), onBack = {})
    }

    @Test fun post_detail_dark() = snap("post_detail_dark", dark = true) {
        PostDetailScreen(
            post = SamplePosts.byId("s1"),
            onBack = {},
            rows = CommentTree.flatten(SampleComments.thread, SampleComments.collapsed),
            sort = CommentSort.Confidence,
            selectedCommentId = SampleComments.thread.first().id,
            commentActions = CommentActions(onSelect = {}, onVote = { _, _ -> }, onReply = {}, onSave = { _, _ -> }, onMore = {}),
        )
    }

    @Test fun composer_light() = snap("composer_light", dark = false) {
        ComposerScreen(
            mode = ComposeMode.Reply,
            contextAuthor = "photon_pilot",
            contextText = "Spent the weekend shooting the harbour at blue hour. Which one is your favourite?",
            text = TextFieldState("Number **three**, easily. The reflections are unreal.\n\n> blue hour"),
            sending = false,
            error = null,
            onSend = {},
            onBack = {},
        )
    }

    @Test fun post_comments_light() = snap("post_comments_light", dark = false) {
        PostDetailScreen(
            post = SamplePosts.byId("s4"),
            onBack = {},
            rows = CommentTree.flatten(SampleComments.thread, emptySet()),
            sort = CommentSort.Top,
            loadingMore = setOf("m:t1_c1:c9"),
        )
    }

    @Test fun setup_light() = snap("setup_light", dark = false) {
        ClientSetupScreen(
            clientId = "",
            clientSecret = "",
            onClientIdChange = {},
            onClientSecretChange = {},
            onSubmit = {},
        )
    }

    @Test fun account_dark() = snap("account_dark", dark = true) {
        AccountScreen(
            username = "filum",
            clientId = "AbCdEfGhIjKlMn",
            rateLimit = RateLimit(used = 42, remaining = 958f),
            onBack = {},
            onLogin = {},
            onLogout = {},
            onChangeClient = {},
        )
    }

    private fun feed(
        layout: FeedLayout,
        dark: Boolean,
        name: String = "feed_${layout.name.lowercase()}_${if (dark) "dark" else "light"}",
        target: FeedTarget = FeedTarget.Home,
        sort: FeedSort = FeedSort.Best,
        time: TimeRange? = null,
        pushed: Boolean = false,
        header: (@Composable () -> Unit)? = null,
    ) = snap(name, dark) {
        val posts = flowOf(
            PagingData.from(
                SamplePosts.all,
                sourceLoadStates = LoadStates(
                    refresh = LoadState.NotLoading(endOfPaginationReached = false),
                    prepend = LoadState.NotLoading(endOfPaginationReached = true),
                    append = LoadState.NotLoading(endOfPaginationReached = false),
                ),
            ),
        ).collectAsLazyPagingItems()
        FeedScreen(
            feed = target,
            posts = posts,
            layout = layout,
            onLayoutChange = {},
            sort = sort,
            time = time,
            onSortChange = { _, _ -> },
            actions = PostActions(
                obscureLabel = { obscureLabel(it, ContentFilters(), revealed = false) },
                onVote = { _, _ -> },
                onSave = { _, _ -> },
                onMenu = {},
            ),
            onSubmit = if (pushed) ({}) else null,
            onOpenDrawer = if (pushed) null else ({}),
            unreadCount = if (pushed) 0 else 3,
            onSearch = {},
            onBack = if (pushed) ({}) else null,
            header = header,
        )
    }

    private fun snap(name: String, dark: Boolean, content: @Composable () -> Unit) {
        compose.setContent {
            FilumTheme(darkTheme = dark, dynamicColor = false, content = content)
        }
        compose.onRoot().captureRoboImage("screenshots/$name.png")
    }
}
