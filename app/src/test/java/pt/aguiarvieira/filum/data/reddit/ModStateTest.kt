package pt.aguiarvieira.filum.data.reddit

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.aguiarvieira.filum.model.ModReport

class ModStateTest {
    private fun array(raw: String): JsonArray = Json.parseToJsonElement(raw).jsonArray

    @Test fun `no moderator fields means no moderator view`() {
        assertNull(modState(false, false, false, null, null, null, null, false))
        assertNull(modState(false, false, false, null, null, JsonArray(emptyList()), JsonArray(emptyList()), false))
    }

    @Test fun `user and moderator reports are read from mixed arrays`() {
        val state = modState(
            approved = false, removed = false, spam = false, approvedBy = null, bannedBy = null,
            modReports = array("""[["Rule 2", "some_mod"]]"""),
            userReports = array("""[["Spam", 3, false, false], [null, 1, false, false]]"""),
            ignoreReports = false,
        )!!
        assertEquals(
            listOf(ModReport("Spam", 3), ModReport("No reason given", 1), ModReport("Rule 2", 1, "some_mod")),
            state.reports,
        )
        assertEquals(5, state.reportCount)
    }

    @Test fun `banned_by names the remover, or Reddit when it is just true`() {
        val byMod = modState(false, true, false, null, JsonPrimitive("a_mod"), null, null, false)!!
        assertTrue(byMod.isRemoved)
        assertEquals("a_mod", byMod.actedBy)
        val byReddit = modState(false, false, true, null, JsonPrimitive(true), null, null, false)!!
        assertTrue(byReddit.isRemoved && byReddit.isSpam)
        assertEquals("Reddit", byReddit.actedBy)
    }
}
