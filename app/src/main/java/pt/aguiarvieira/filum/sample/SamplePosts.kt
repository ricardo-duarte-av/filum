package pt.aguiarvieira.filum.sample

import pt.aguiarvieira.filum.model.MediaItem
import pt.aguiarvieira.filum.model.Post
import pt.aguiarvieira.filum.model.PostMedia
import pt.aguiarvieira.filum.model.SampleScene

/** Deterministic fake content used by previews, screenshot tests and the M0 shell. */
object SamplePosts {
    val all: List<Post> = listOf(
        Post(
            id = "s1", subreddit = "ComposeDevs", author = "compose_fan",
            title = "Material 3 Expressive is finally stable: what changed for Compose apps",
            body = "Spring-based motion schemes, shape morphing, flexible app bars and a brand new " +
                "set of components. Here's a rundown of migrating a medium-sized app.",
            score = 4210, commentCount = 312, ageLabel = "4h", flair = "News",
        ),
        Post(
            id = "s2", subreddit = "MistyValleys", author = "trailhead",
            title = "Morning fog rolling through the valley, Serra da Estrela [4032×3024]",
            score = 18_400, commentCount = 221, ageLabel = "7h", domain = "i.redd.it",
            media = PostMedia(aspectRatio = 4f / 3f, placeholderArgb = 0xFF5E7C6B, sampleScene = SampleScene.Valley),
        ),
        Post(
            id = "s3", subreddit = "LisbonDaily", author = "pastel_de_nata",
            title = "Lisbon trams at golden hour",
            score = 2_930, commentCount = 87, ageLabel = "2h", domain = "i.redd.it",
            media = PostMedia(aspectRatio = 3f / 4f, placeholderArgb = 0xFFD08A3E, galleryCount = 6, sampleScene = SampleScene.City),
            // Blank URLs: screenshots render the placeholder frame instead of fetching.
            mediaItems = List(6) { i ->
                MediaItem.Image(
                    url = "",
                    width = 1200,
                    height = 1600,
                    caption = if (i == 1) "Tram 28 climbing to Graça, just before sunset" else null,
                )
            },
        ),
        Post(
            id = "s4", subreddit = "Kotlin", author = "coroutine_scope",
            title = "Kotlin 2.5: context parameters are stable, what are you using them for?",
            body = "I've started replacing a bunch of DI boilerplate with context parameters and " +
                "honestly it's lovely. Curious what patterns others have landed on.",
            score = 812, commentCount = 140, ageLabel = "11h", flair = "Discussion",
        ),
        Post(
            id = "s5", subreddit = "GoodDogs", author = "goodboy_lover",
            title = "He learned to open the fridge. We are doomed.",
            score = 51_002, commentCount = 1_204, ageLabel = "5h", domain = "v.redd.it",
            media = PostMedia(aspectRatio = 9f / 16f, placeholderArgb = 0xFF8C6E5A, isVideo = true, sampleScene = SampleScene.Pet),
        ),
        Post(
            id = "s6", subreddit = "DeepSkyImages", author = "jwst_daily",
            title = "The Pillars of Creation in mid-infrared",
            score = 9_870, commentCount = 301, ageLabel = "1d", domain = "i.redd.it",
            media = PostMedia(aspectRatio = 1f, placeholderArgb = 0xFF3A3F7A, sampleScene = SampleScene.Nebula),
            isSpoiler = true,
        ),
        Post(
            id = "s7", subreddit = "AskAnything", author = "curious_cat",
            title = "What's a small habit that genuinely improved your life?",
            score = 23_110, commentCount = 8_402, ageLabel = "9h",
        ),
        Post(
            id = "s8", subreddit = "MechanicalKeyboards", author = "thock_enjoyer",
            title = "Finished my first build: walnut case, tactile switches",
            score = 1_540, commentCount = 96, ageLabel = "3h", domain = "i.redd.it",
            media = PostMedia(aspectRatio = 16f / 9f, placeholderArgb = 0xFF6B4A33, sampleScene = SampleScene.Keyboard),
            isSpoiler = false,
        ),
    )

    fun byId(id: String): Post = all.firstOrNull { it.id == id } ?: all.first()
}
