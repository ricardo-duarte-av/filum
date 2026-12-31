package pt.aguiarvieira.filum.data

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/** Thrown when an action needs a Reddit account; the snackbar offers to log in. */
class LoginRequiredException(action: String) : Exception("Log in to $action")

data class UserMessage(
    val text: String,
    val offerLogin: Boolean = false,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null,
)

/** App-wide snackbar messages (results and errors of actions taken anywhere). */
class Messenger {
    private val _messages = MutableSharedFlow<UserMessage>(extraBufferCapacity = 8)
    val messages: SharedFlow<UserMessage> = _messages.asSharedFlow()

    fun show(text: String, actionLabel: String? = null, onAction: (() -> Unit)? = null) {
        _messages.tryEmit(UserMessage(text, actionLabel = actionLabel, onAction = onAction))
    }

    fun error(error: Throwable, fallback: String = "Something went wrong") {
        _messages.tryEmit(
            UserMessage(error.message ?: fallback, offerLogin = error is LoginRequiredException),
        )
    }
}
