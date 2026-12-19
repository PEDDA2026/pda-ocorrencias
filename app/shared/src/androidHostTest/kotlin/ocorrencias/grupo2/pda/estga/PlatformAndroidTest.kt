package ocorrencias.grupo2.pda.estga

import kotlin.test.Test
import kotlin.test.assertEquals

class PlatformAndroidTest {

    @Test
    fun `android identifies itself to the api`() {
        assertEquals("android", getPlatform().apiId)
    }
}
