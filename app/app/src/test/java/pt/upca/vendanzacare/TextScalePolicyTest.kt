package pt.upca.vendanzacare

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.upca.vendanzacare.domain.LARGE_TEXT_SCALE
import pt.upca.vendanzacare.domain.MAX_TEXT_SCALE
import pt.upca.vendanzacare.domain.NORMAL_TEXT_SCALE
import pt.upca.vendanzacare.domain.normalizeTextScale

/** JVM tests for domain text-scale normalization and Clean Architecture layer boundaries. */
class TextScalePolicyTest {

    @Test
    fun normalizesCurrentLegacyAndOutOfRangeScales() {
        assertEquals(NORMAL_TEXT_SCALE, normalizeTextScale(0.5f), 0.0001f)
        assertEquals(NORMAL_TEXT_SCALE, normalizeTextScale(1.0f), 0.0001f)
        assertEquals(NORMAL_TEXT_SCALE, normalizeTextScale(1.24f), 0.0001f)
        assertEquals(LARGE_TEXT_SCALE, normalizeTextScale(1.25f), 0.0001f)
        assertEquals(LARGE_TEXT_SCALE, normalizeTextScale(1.3f), 0.0001f)
        assertEquals(LARGE_TEXT_SCALE, normalizeTextScale(1.5f), 0.0001f)
        assertEquals(LARGE_TEXT_SCALE, normalizeTextScale(1.54f), 0.0001f)
        assertEquals(MAX_TEXT_SCALE, normalizeTextScale(1.55f), 0.0001f)
        assertEquals(MAX_TEXT_SCALE, normalizeTextScale(1.6f), 0.0001f)
        assertEquals(MAX_TEXT_SCALE, normalizeTextScale(2.0f), 0.0001f)
        assertEquals(MAX_TEXT_SCALE, normalizeTextScale(3.0f), 0.0001f)
    }

    @Test
    fun repositoriesHaveZeroUiImportsAndDomainHasZeroFrameworkImports() {
        val mainRoot = listOf(
            File("src/main/java/pt/upca/vendanzacare"),
            File("app/src/main/java/pt/upca/vendanzacare"),
        ).first { it.isDirectory }

        val repoViolations = File(mainRoot, "repositories").walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .flatMap { file ->
                file.readLines()
                    .filter { it.trimStart().startsWith("import pt.upca.vendanzacare.ui.") }
                    .map { "${file.name}: $it" }
            }
            .toList()
        assertTrue("repositories/ must not import from ui/: $repoViolations", repoViolations.isEmpty())

        val domainViolations = (File(mainRoot, "domain").walkTopDown() + File(mainRoot, "models").walkTopDown())
            .filter { it.isFile && it.extension == "kt" }
            .flatMap { file ->
                file.readLines()
                    .filter { line ->
                        val trimmed = line.trimStart()
                        trimmed.startsWith("import android.") ||
                            trimmed.startsWith("import androidx.") ||
                            trimmed.startsWith("import com.google.firebase.")
                    }
                    .map { "${file.name}: $it" }
            }
            .toList()
        assertTrue("domain/ and models/ must not import Android or Firebase SDKs: $domainViolations", domainViolations.isEmpty())

        val uiViolations = File(mainRoot, "ui").walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .flatMap { file ->
                file.readLines()
                    .filter { line ->
                        val trimmed = line.trimStart()
                        trimmed.startsWith("import com.google.firebase.") ||
                            trimmed.startsWith("import androidx.room.") ||
                            trimmed.startsWith("import pt.upca.vendanzacare.database.") ||
                            trimmed.startsWith("import pt.upca.vendanzacare.services.")
                    }
                    .map { "${file.name}: $it" }
            }
            .toList()
        assertTrue("ui/ must not import Firebase, Room, database/ or services/: $uiViolations", uiViolations.isEmpty())
    }
}
