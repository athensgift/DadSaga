package app.dadsaga.application

import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/** The Swift core's `LoadContentCatalogUseCaseTests` (in `UseCaseTests`). */
class LoadContentCatalogUseCaseTests {
    @Test
    fun `Given a repository with content, when executing, then the catalog is returned`() =
        runTest {
            val sut = DefaultLoadContentCatalogUseCase(StubContentRepository(Stub.catalog))

            assertEquals(Stub.catalog, sut.execute())
        }

    @Test
    fun `Given a failing repository, when executing, then the error is propagated`() =
        runTest {
            val sut = DefaultLoadContentCatalogUseCase(StubContentRepository(Result.failure(StubError())))

            assertThrows<StubError> { sut.execute() }
        }
}
