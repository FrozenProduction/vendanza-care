package pt.upca.vendanzacare

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/** Enforces inward-only Clean Architecture package imports across app layers. */
class ArchitectureBoundaryTest {

    @Test
    fun enforcesCleanArchitectureImportBoundaries() {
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
