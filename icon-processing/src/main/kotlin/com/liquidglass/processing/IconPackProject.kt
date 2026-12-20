package com.liquidglass.processing

import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class PackIcon(
    val packageName: String,
    val activityName: String,
    val pngBytes: ByteArray,
)

object IconPackProject {

    private val packageIdPattern = Regex("^[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+$")
    const val DEFAULT_PACKAGE_ID = "com.liquidglass.iconpack"

    private val launcherActions = listOf(
        "org.adw.launcher.THEMES",
        "com.novalauncher.THEME",
        "com.anddoes.launcher.THEME",
        "com.fede.launcher.THEME_ICONPACK",
        "com.gau.go.launcherex.theme",
    )

    fun resourceName(index: Int, packageName: String): String {
        val clean = packageName.lowercase().replace(Regex("[^a-z0-9]"), "_")
        return "glass_${index.toString().padStart(3, '0')}_$clean".take(90)
    }

    fun resolvePackageId(requested: String): String =
        if (packageIdPattern.matches(requested)) requested else DEFAULT_PACKAGE_ID

    fun appFilter(icons: List<PackIcon>): String {
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n    <scale factor=\"1.0\" />\n")
        icons.forEachIndexed { index, icon ->
            val component = "ComponentInfo{${icon.packageName}/${icon.activityName}}"
            sb.append("    <item component=\"").append(escape(component)).append("\" drawable=\"")
                .append(resourceName(index, icon.packageName)).append("\" />\n")
        }
        sb.append("</resources>\n")
        return sb.toString()
    }

    fun drawableList(icons: List<PackIcon>): String {
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n    <version>1</version>\n    <category title=\"Liquid Glass\" />\n")
        icons.forEachIndexed { index, icon ->
            sb.append("    <item drawable=\"").append(resourceName(index, icon.packageName)).append("\" />\n")
        }
        sb.append("</resources>\n")
        return sb.toString()
    }

    fun manifest(packageId: String, firstDrawable: String): String {
        val filters = launcherActions.joinToString("\n") { action ->
            "            <intent-filter>\n                <action android:name=\"$action\" />\n                <category android:name=\"android.intent.category.DEFAULT\" />\n            </intent-filter>"
        }
        return "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
            "<manifest xmlns:android=\"http://schemas.android.com/apk/res/android\">\n" +
            "    <application\n" +
            "        android:allowBackup=\"false\"\n" +
            "        android:icon=\"@drawable/$firstDrawable\"\n" +
            "        android:label=\"@string/app_name\">\n" +
            "        <activity\n" +
            "            android:name=\".PackActivity\"\n" +
            "            android:exported=\"true\"\n" +
            "            android:theme=\"@android:style/Theme.NoDisplay\">\n" +
            "            <intent-filter>\n" +
            "                <action android:name=\"android.intent.action.MAIN\" />\n" +
            "                <category android:name=\"android.intent.category.LAUNCHER\" />\n" +
            "            </intent-filter>\n" +
            filters + "\n" +
            "        </activity>\n" +
            "    </application>\n" +
            "</manifest>\n"
    }

    fun write(out: OutputStream, packageId: String, label: String, icons: List<PackIcon>) {
        require(icons.isNotEmpty()) { "An icon pack needs at least one icon" }
        val id = resolvePackageId(packageId)
        val root = label.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifEmpty { "liquid-glass-icon-pack" }
        val filter = appFilter(icons)
        val javaPath = id.replace('.', '/')
        ZipOutputStream(out).use { zip ->
            fun text(path: String, content: String) {
                zip.putNextEntry(ZipEntry("$root/$path"))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            text("settings.gradle.kts", SETTINGS_GRADLE)
            text("build.gradle.kts", ROOT_GRADLE)
            text("gradle.properties", GRADLE_PROPERTIES)
            text("app/build.gradle.kts", appGradle(id))
            text("app/src/main/AndroidManifest.xml", manifest(id, resourceName(0, icons[0].packageName)))
            text("app/src/main/java/$javaPath/PackActivity.java", activitySource(id))
            text("app/src/main/res/values/strings.xml", strings(label))
            text("app/src/main/res/xml/appfilter.xml", filter)
            text("app/src/main/res/xml/drawable.xml", drawableList(icons))
            text("app/src/main/assets/appfilter.xml", filter)
            text("README.txt", readme(label, icons.size))
            icons.forEachIndexed { index, icon ->
                zip.putNextEntry(ZipEntry("$root/app/src/main/res/drawable-nodpi/${resourceName(index, icon.packageName)}.png"))
                zip.write(icon.pngBytes)
                zip.closeEntry()
            }
        }
    }

    private fun escape(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun strings(label: String): String =
        "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n    <string name=\"app_name\">" + escape(label) + "</string>\n</resources>\n"

    private fun appGradle(id: String): String = """
plugins {
    id("com.android.application")
}

android {
    namespace = "$id"
    compileSdk = 36

    defaultConfig {
        applicationId = "$id"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
""".trimStart()

    private fun activitySource(id: String): String = """
package $id;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Toast;

public class PackActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Toast.makeText(this, "Choose this icon pack in your launcher settings.", Toast.LENGTH_LONG).show();
        finish();
    }
}
""".trimStart()

    private fun readme(label: String, count: Int): String = """
$label
Generated by Liquid Glass Icon Engine - $count icons.

This folder is an Android Studio project. Android only loads icon packs from an installed APK,
so the pack has to be built once:

1. Open this folder in Android Studio and let it sync (it creates the Gradle wrapper).
2. Run Build > Build APK(s), or from a terminal: gradle assembleDebug
3. Install app/build/outputs/apk/debug/app-debug.apk on the phone.
4. In your launcher's settings, pick "$label" as the icon pack.

The pack declares the ADW, Nova, Apex, Fede and GO launcher theme actions and ships appfilter.xml
both in res/xml and in assets. Whether a given launcher applies it is decided by that launcher.
""".trimStart()

    private val SETTINGS_GRADLE = """
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "IconPack"
include(":app")
""".trimStart()

    private val ROOT_GRADLE = """
plugins {
    id("com.android.application") version "8.13.0" apply false
}
""".trimStart()

    private val GRADLE_PROPERTIES = """
org.gradle.jvmargs=-Xmx2g -Dfile.encoding=UTF-8
android.useAndroidX=true
""".trimStart()
}
