package app.mealtracker

import org.junit.Assert.assertTrue
import org.junit.Test

class BuildInfoTest {
    @Test
    fun schemaVersionIsPositive() {
        assertTrue(BuildInfo.SCHEMA_VERSION >= 1)
    }
}
