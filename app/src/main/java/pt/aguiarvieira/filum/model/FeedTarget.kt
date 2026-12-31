package pt.aguiarvieira.filum.model

/** Which listing a feed shows. Maps to FeedKey.subreddit (null = front page). */
sealed interface FeedTarget {
    val subreddit: String?
    val title: String
    val id: String get() = subreddit?.lowercase() ?: "frontpage"
    val isSubreddit: Boolean get() = this is Subreddit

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

    companion object {
        fun of(subreddit: String?): FeedTarget = when (subreddit?.lowercase()) {
            null, "" -> Home
            "popular" -> Popular
            "all" -> All
            else -> Subreddit(subreddit)
        }

        /** Accepts "androiddev", "r/androiddev", "/r/androiddev/" or "a+b" multis. */
        fun parseSubredditInput(input: String): String? {
            val name = input.trim().removePrefix("/").removePrefix("r/").removePrefix("/").trimEnd('/')
            return name.takeIf { it.matches(Regex("[A-Za-z0-9_+]{2,100}")) }
        }
    }
}
