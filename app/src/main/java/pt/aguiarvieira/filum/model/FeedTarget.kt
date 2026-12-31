package pt.aguiarvieira.filum.model

/** Which listing a feed shows. Maps to FeedKey (null subreddit = front page). */
sealed interface FeedTarget {
    val subreddit: String?
    val title: String
    val id: String get() = subreddit?.lowercase() ?: "frontpage"
    val isSubreddit: Boolean get() = this is Subreddit

    /** Listing path before the sort, e.g. `r/androiddev`, `user/me/m/news`; null = front page. */
    val basePath: String? get() = subreddit?.let { "r/$it" }

    data object Home : FeedTarget {
        override val subreddit: String? = null
        override val title = "Home"
    }

    data object Popular : FeedTarget {
        override val subreddit = "popular"
        override val title = "Popular"
    }

    data object All : FeedTarget {
        override val subreddit = "all"
        override val title = "All"
    }

    data class Subreddit(val name: String) : FeedTarget {
        override val subreddit: String get() = name
        override val title: String get() = "r/$name"
    }

    /** A custom feed (multireddit); [path] is Reddit's, e.g. `/user/name/m/news`. */
    data class Multi(val path: String, val name: String) : FeedTarget {
        override val subreddit: String? = null
        override val title: String get() = name
        override val id: String get() = "multi:" + path.lowercase().trim('/')
        override val basePath: String get() = path.trim('/')
    }

    companion object {
        fun of(subreddit: String?, multiPath: String? = null, multiName: String? = null): FeedTarget {
            if (multiPath != null) return Multi(multiPath, multiName ?: multiPath.trimEnd('/').substringAfterLast('/'))
            return when (subreddit?.lowercase()) {
                null, "" -> Home
                "popular" -> Popular
                "all" -> All
                else -> Subreddit(subreddit)
            }
        }

        /** Accepts "androiddev", "r/androiddev", "/r/androiddev/" or "a+b" multis. */
        fun parseSubredditInput(input: String): String? {
            val name = input.trim().removePrefix("/").removePrefix("r/").removePrefix("/").trimEnd('/')
            return name.takeIf { it.matches(Regex("[A-Za-z0-9_+]{2,100}")) }
        }
    }
}
