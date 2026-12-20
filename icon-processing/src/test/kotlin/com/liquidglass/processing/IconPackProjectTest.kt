package com.liquidglass.processing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

class IconPackProjectTest {

    private val icons = listOf(
        PackIcon("com.example.app", "com.example.app.Main", byteArrayOf(1, 2, 3)),
        PackIcon("org.test.Two", "org.test.Two\$Launcher", byteArrayOf(4, 5)),
    )

    private fun entries(bytes: ByteArray): Map<String, ByteArray> {
        val map = LinkedHashMap<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                map[entry.name] = zip.readBytes()
            }
        }
        return map
    }

    @Test
    fun resourceNamesAreValidAndUnique() {
        val names = icons.mapIndexed { i, icon -> IconPackProject.resourceName(i, icon.packageName) }
        assertEquals(names.size, names.toSet().size)
        for (name in names) {
            assertTrue(Regex("^[a-z][a-z0-9_]*$").matches(name))
        }
    }

    @Test
    fun appFilterListsEveryComponent() {
        val xml = IconPackProject.appFilter(icons)
        assertTrue(xml.contains("ComponentInfo{com.example.app/com.example.app.Main}"))
        assertTrue(xml.contains("ComponentInfo{org.test.Two/org.test.Two\$Launcher}"))
        assertEquals(2, Regex("<item ").findAll(xml).count())
    }

    @Test
    fun appFilterEscapesAttributeCharacters() {
        val xml = IconPackProject.appFilter(listOf(PackIcon("a.b", "a.b.X&Y", byteArrayOf(0))))
        assertTrue(xml.contains("X&amp;Y"))
    }

    @Test
    fun manifestDeclaresLauncherThemeActions() {
        val manifest = IconPackProject.manifest("com.liquidglass.iconpack", "glass_000_a")
        assertTrue(manifest.contains("org.adw.launcher.THEMES"))
        assertTrue(manifest.contains("com.novalauncher.THEME"))
        assertTrue(manifest.contains("com.anddoes.launcher.THEME"))
    }

    @Test
    fun projectZipContainsBuildFilesResourcesAndImages() {
        val out = ByteArrayOutputStream()
        IconPackProject.write(out, "com.liquidglass.iconpack", "Liquid Glass Pack", icons)
        val files = entries(out.toByteArray())
        val root = "liquid-glass-pack"
        assertTrue(files.containsKey("$root/settings.gradle.kts"))
        assertTrue(files.containsKey("$root/app/build.gradle.kts"))
        assertTrue(files.containsKey("$root/app/src/main/AndroidManifest.xml"))
        assertTrue(files.containsKey("$root/app/src/main/res/xml/appfilter.xml"))
        assertTrue(files.containsKey("$root/app/src/main/assets/appfilter.xml"))
        assertTrue(files.containsKey("$root/app/src/main/java/com/liquidglass/iconpack/PackActivity.java"))
        val first = IconPackProject.resourceName(0, icons[0].packageName)
        assertTrue(files["$root/app/src/main/res/drawable-nodpi/$first.png"]!!.contentEquals(byteArrayOf(1, 2, 3)))
    }

    @Test
    fun invalidPackageIdFallsBackToDefault() {
        assertEquals(IconPackProject.DEFAULT_PACKAGE_ID, IconPackProject.resolvePackageId("Not A Package"))
        assertEquals("org.me.pack", IconPackProject.resolvePackageId("org.me.pack"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun emptyPackIsRejected() {
        IconPackProject.write(ByteArrayOutputStream(), "com.liquidglass.iconpack", "Empty", emptyList())
    }
}
