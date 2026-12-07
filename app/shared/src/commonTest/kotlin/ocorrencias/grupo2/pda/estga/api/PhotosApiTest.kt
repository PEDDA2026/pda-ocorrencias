package ocorrencias.grupo2.pda.estga.api

import kotlin.test.Test
import kotlin.test.assertEquals

class PhotosApiTest {

    @Test
    fun `buildPhotoPath falls back to default when ref is empty or blank`() {
        assertEquals("photos/${PhotosApi.DEFAULT_REF}", PhotosApi.buildPhotoPath(""))
        assertEquals("photos/${PhotosApi.DEFAULT_REF}", PhotosApi.buildPhotoPath("   "))
    }

    @Test
    fun `buildPhotoPath trims and url encodes reference`() {
        assertEquals("photos/abc-123.jpeg", PhotosApi.buildPhotoPath("abc-123.jpeg"))
        assertEquals("photos/abc-123.jpeg", PhotosApi.buildPhotoPath("  abc-123.jpeg  "))
        assertEquals("photos/foto%201.jpg", PhotosApi.buildPhotoPath("foto 1.jpg"))
    }
}
