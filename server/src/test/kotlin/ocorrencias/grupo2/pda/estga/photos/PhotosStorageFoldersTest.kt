package ocorrencias.grupo2.pda.estga.photos

import ocorrencias.grupo2.pda.estga.bd.DbConfig
import ocorrencias.grupo2.pda.estga.comum.Configuracao
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PhotosStorageFoldersTest {

    private val root = Files.createTempDirectory("pda-photo-folders-test")

    @AfterTest
    fun tearDown() {
        root.toFile().deleteRecursively()
    }

    private fun jpeg(marker: Int) = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), marker.toByte())

    private fun storage(schema: String) = PhotosStorage.fromConfig(
        Configuracao(
            porta = 0,
            bd = DbConfig(url = "", user = "", password = "", schema = schema),
            jwtSegredo = "",
            fotosDir = root.toString(),
        ),
    )

    private fun files(dir: Path): List<String> =
        Files.list(dir).use { paths -> paths.filter(Files::isRegularFile).map { it.fileName.toString() }.toList() }

    @Test
    fun `each schema stores and sees only its own photos`() {
        val dev = storage("dev")
        val ref = dev.save(jpeg(1))

        assertEquals(listOf(ref), files(root.resolve("dev")))
        assertEquals(emptyList(), files(root))
        assertContentEquals(jpeg(1), dev.load(ref)?.bytes)
        assertNull(storage("pda_demo").load(ref))
        assertTrue(storage("pda_demo").loadOrDefault(ref).isDefault)
    }

    @Test
    fun `photos from before the folders are still read but never deleted`() {
        Files.write(root.resolve("antiga.jpg"), jpeg(1))
        Files.write(root.resolve("repetida.jpg"), jpeg(2))
        val dev = storage("dev")
        Files.write(root.resolve("dev/repetida.jpg"), jpeg(3))

        assertContentEquals(jpeg(1), dev.load("antiga.jpg")?.bytes)
        assertContentEquals(jpeg(1), dev.loadOrDefault("antiga.jpg").bytes)
        assertContentEquals(jpeg(3), dev.load("repetida.jpg")?.bytes)

        dev.delete("antiga.jpg")
        dev.delete("repetida.jpg")

        assertEquals(setOf("antiga.jpg", "repetida.jpg"), files(root).toSet())
        assertEquals(emptyList(), files(root.resolve("dev")))
    }

    @Test
    fun `references cannot leave the folder`() {
        val ref = storage("pda_demo").save(jpeg(1))
        val dev = storage("dev")

        for (path in listOf("../pda_demo/$ref", "pda_demo/$ref", "../$ref", "dev", "..")) {
            assertNull(dev.load(path), path)
            assertTrue(dev.loadOrDefault(path).isDefault, path)
        }
    }
}
