package ocorrencias.grupo2.pda.estga.photos

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import ocorrencias.grupo2.pda.estga.comum.ErroNegocio
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.*

class PhotoPersistenceTest {

    private lateinit var tempDir: Path
    private lateinit var storage: PhotosStorage

    @BeforeTest
    fun setUp() {
        tempDir = Files.createTempDirectory("pda-photo-persistence-test")
        storage = PhotosStorage(photosDir = tempDir)
    }

    @AfterTest
    fun tearDown() {
        tempDir.toFile().deleteRecursively()
    }

    private fun jpegBytes(size: Int = 16): ByteArray =
        ByteArray(size).apply {
            this[0] = 0xFF.toByte()
            this[1] = 0xD8.toByte()
            this[2] = 0xFF.toByte()
        }

    private fun storedFileCount(): Long =
        Files.list(tempDir).use { it.count() }

    @Test
    fun successfulOperationKeepsPhotos() = runBlocking {
        val references = storage.withSavedPhotos(
            listOf(jpegBytes(), jpegBytes()),
        ) { refs ->
            refs
        }

        assertEquals(2, references.size)
        assertEquals(2L, storedFileCount())

        references.forEach { reference ->
            assertTrue(Files.exists(tempDir.resolve(reference)))
        }
    }

    @Test
    fun confirmedRollbackRemovesSavedPhotos() = runBlocking {
        assertFailsWith<IllegalStateException> {
            storage.withSavedPhotos(
                listOf(jpegBytes(), jpegBytes()),
            ) {
                throw PhotoOperationRolledBackException(
                    IllegalStateException("Database operation rolled back"),
                )
            }
        }

        assertEquals(0L, storedFileCount())
    }

    @Test
    fun invalidSecondPhotoRemovesFirstPhoto() = runBlocking {
        var operationExecuted = false

        assertFailsWith<ErroNegocio> {
            storage.withSavedPhotos(
                listOf(
                    jpegBytes(),
                    "invalid-image".encodeToByteArray(),
                ),
            ) {
                operationExecuted = true
            }
        }

        assertFalse(operationExecuted)
        assertEquals(0L, storedFileCount())
    }

    @Test
    fun operationWithoutPhotosStillExecutes() = runBlocking {
        var operationExecuted = false

        val result = storage.withSavedPhotos(emptyList()) { refs ->
            operationExecuted = true

            assertTrue(refs.isEmpty())

            "success"
        }

        assertTrue(operationExecuted)
        assertEquals("success", result)
        assertEquals(0L, storedFileCount())
    }

    @Test
    fun confirmedRollbackDoesNotRemoveExistingPhotos() = runBlocking {
        val existingReference = storage.save(jpegBytes())

        assertFailsWith<IllegalStateException> {
            storage.withSavedPhotos(
                listOf(jpegBytes(), jpegBytes()),
            ) {
                throw PhotoOperationRolledBackException(
                    IllegalStateException("Database operation rolled back"),
                )
            }
        }

        assertEquals(1L, storedFileCount())
        assertTrue(Files.exists(tempDir.resolve(existingReference)))
    }

    @Test
    fun originalExceptionIsPreserved() = runBlocking {
        val originalFailure =
            IllegalStateException("Original database error")

        val actualFailure = assertFailsWith<IllegalStateException> {
            storage.withSavedPhotos(
                listOf(jpegBytes()),
            ) {
                throw PhotoOperationRolledBackException(originalFailure)
            }
        }

        assertSame(originalFailure, actualFailure)
        assertEquals(0L, storedFileCount())
    }

    @Test
    fun generatedReferencesMatchSavedPhotos() = runBlocking {
        val firstPhoto = jpegBytes(16)
        val secondPhoto = jpegBytes(32)

        storage.withSavedPhotos(
            listOf(firstPhoto, secondPhoto),
        ) { refs ->
            assertEquals(2, refs.size)
            assertNotEquals(refs[0], refs[1])

            refs.forEach { reference ->
                assertTrue(reference.endsWith(".jpeg"))
                assertTrue(Files.exists(tempDir.resolve(reference)))
            }

            assertContentEquals(
                firstPhoto,
                Files.readAllBytes(tempDir.resolve(refs[0])),
            )

            assertContentEquals(
                secondPhoto,
                Files.readAllBytes(tempDir.resolve(refs[1])),
            )
        }

        assertEquals(2L, storedFileCount())
    }

    @Test
    fun cancellationDuringOperationRetainsSavedPhotos() = runBlocking {
        val operationStarted = CompletableDeferred<Unit>()

        val job = launch {
            storage.withSavedPhotos(
                listOf(jpegBytes(), jpegBytes()),
            ) {
                operationStarted.complete(Unit)
                awaitCancellation()
            }
        }

        operationStarted.await()

        assertEquals(2L, storedFileCount())

        job.cancelAndJoin()

        assertTrue(job.isCancelled)
        assertEquals(2L, storedFileCount())
    }

    @Test
    fun atomicSavePreservesPhotoContents() {
        val bytes = jpegBytes(1024)

        val reference = storage.save(bytes)

        val target = tempDir.resolve(reference)

        assertTrue(Files.isRegularFile(target))
        assertContentEquals(bytes, Files.readAllBytes(target))
        assertEquals(1L, storedFileCount())
    }

    @Test
    fun successfulSaveLeavesNoTemporaryFiles() {
        repeat(3) {
            storage.save(jpegBytes())
        }

        assertEquals(3L, storedFileCount())

        val hasTemporaryFiles = Files.list(tempDir).use { files ->
            files.anyMatch { path ->
                path.fileName.toString().endsWith(".tmp")
            }
        }

        assertFalse(hasTemporaryFiles)
    }

    @Test
    fun rejectedImageLeavesNoFiles() {
        assertFailsWith<ErroNegocio> {
            storage.save("invalid-image".encodeToByteArray())
        }

        assertEquals(0L, storedFileCount())
    }

    @Test
    fun unknownOperationOutcomeRetainsSavedPhotos() = runBlocking {
        val originalFailure =
            IllegalStateException("Database connection lost during commit")

        val actualFailure = assertFailsWith<IllegalStateException> {
            storage.withSavedPhotos(
                listOf(jpegBytes(), jpegBytes()),
            ) {
                throw originalFailure
            }
        }

        assertSame(originalFailure, actualFailure)
        assertEquals(2L, storedFileCount())
    }

    @Test
    fun failureAfterCommitDoesNotDeleteReferencedPhotos() = runBlocking {
        var committedReferences = emptyList<String>()

        assertFailsWith<IllegalStateException> {
            storage.withSavedPhotos(
                listOf(jpegBytes(), jpegBytes()),
            ) { references ->
                // Simulate a successful database commit.
                committedReferences = references.toList()

                // Simulate a failure after the commit.
                throw IllegalStateException("Failure after commit")
            }
        }

        assertEquals(2, committedReferences.size)
        assertEquals(2L, storedFileCount())

        committedReferences.forEach { reference ->
            assertTrue(Files.exists(tempDir.resolve(reference)))
        }
    }
}
