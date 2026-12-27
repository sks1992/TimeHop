package sk.sksv.timepassapp.core.common

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppResultTest {

    @Test
    fun runCatchingResult_returnsSuccessWhenBlockSucceeds() = runTest {
        val result = runCatchingResult { "ok" }

        assertEquals(AppResult.Success("ok"), result)
    }

    @Test
    fun runCatchingResult_returnsErrorWhenBlockThrows() = runTest {
        val result = runCatchingResult { error("boom") }

        assertTrue(result is AppResult.Error)
        assertEquals("boom", (result as AppResult.Error).message)
    }

    @Test(expected = CancellationException::class)
    fun runCatchingResult_rethrowsCancellationException() = runTest {
        runCatchingResult { throw CancellationException("cancelled") }
    }
}
