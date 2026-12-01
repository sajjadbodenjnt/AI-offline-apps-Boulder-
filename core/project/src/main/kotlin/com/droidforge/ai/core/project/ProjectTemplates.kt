package com.droidforge.ai.core.project

object ProjectTemplates {

    fun generateFiles(
        appName: String,
        packageName: String,
        template: ProjectTemplate,
        minSdk: Int = 26,
        targetSdk: Int = 34,
        compileSdk: Int = 34
    ): Map<String, String> {
        val pkgPath = packageName.replace('.', '/')
        return when (template) {
            ProjectTemplate.COMPOSE_STARTER -> composeStarter(appName, packageName, pkgPath, minSdk, targetSdk, compileSdk)
            ProjectTemplate.CALCULATOR_PRO -> calculatorPro(appName, packageName, pkgPath, minSdk, targetSdk, compileSdk)
            ProjectTemplate.JAVA_ANDROID_STARTER -> javaStarter(appName, packageName, pkgPath, minSdk, targetSdk, compileSdk)
        }
    }

    private fun composeStarter(
        appName: String,
        packageName: String,
        pkgPath: String,
        minSdk: Int,
        targetSdk: Int,
        compileSdk: Int
    ): Map<String, String> = mapOf(
        "settings.gradle.kts" to """
            pluginManagement {
                repositories {
                    google()
                    mavenCentral()
                    gradlePluginPortal()
                }
            }
            dependencyResolutionManagement {
                repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
                repositories {
                    google()
                    mavenCentral()
                }
            }
            rootProject.name = "${appName.replace("\"", "")}"
            include(":app")
        """.trimIndent() + "\n",

        "build.gradle.kts" to """
            plugins {
                id("com.android.application") version "8.5.2" apply false
                id("org.jetbrains.kotlin.android") version "2.0.21" apply false
                id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
            }
        """.trimIndent() + "\n",

        "gradle.properties" to """
            org.gradle.jvmargs=-Xmx1536m -Dfile.encoding=UTF-8
            android.useAndroidX=true
            kotlin.code.style=official
        """.trimIndent() + "\n",

        "app/build.gradle.kts" to """
            plugins {
                id("com.android.application")
                id("org.jetbrains.kotlin.android")
                id("org.jetbrains.kotlin.plugin.compose")
            }

            android {
                namespace = "$packageName"
                compileSdk = $compileSdk

                defaultConfig {
                    applicationId = "$packageName"
                    minSdk = $minSdk
                    targetSdk = $targetSdk
                    versionCode = 1
                    versionName = "1.0.0"
                }

                buildFeatures {
                    compose = true
                }

                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17
                }

                kotlinOptions {
                    jvmTarget = "17"
                }
            }

            dependencies {
                implementation(platform("androidx.compose:compose-bom:2024.09.03"))
                implementation("androidx.core:core-ktx:1.13.1")
                implementation("androidx.activity:activity-compose:1.9.2")
                implementation("androidx.compose.material3:material3")
                implementation("androidx.compose.ui:ui")
                implementation("androidx.compose.ui:ui-tooling-preview")
            }
        """.trimIndent() + "\n",

        "app/src/main/AndroidManifest.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                <application
                    android:allowBackup="true"
                    android:label="@string/app_name"
                    android:theme="@style/Theme.App">
                    <activity
                        android:name=".MainActivity"
                        android:exported="true">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN" />
                            <category android:name="android.intent.category.LAUNCHER" />
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
        """.trimIndent() + "\n",

        "app/src/main/res/values/strings.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <string name="app_name">$appName</string>
            </resources>
        """.trimIndent() + "\n",

        "app/src/main/res/values/themes.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <style name="Theme.App" parent="android:Theme.Material.Light.NoActionBar" />
            </resources>
        """.trimIndent() + "\n",

        "app/src/main/kotlin/$pkgPath/MainActivity.kt" to """
            package $packageName

            import android.os.Bundle
            import androidx.activity.ComponentActivity
            import androidx.activity.compose.setContent
            import androidx.compose.foundation.layout.Arrangement
            import androidx.compose.foundation.layout.Column
            import androidx.compose.foundation.layout.fillMaxSize
            import androidx.compose.foundation.layout.padding
            import androidx.compose.material3.Button
            import androidx.compose.material3.MaterialTheme
            import androidx.compose.material3.Surface
            import androidx.compose.material3.Text
            import androidx.compose.runtime.getValue
            import androidx.compose.runtime.mutableIntStateOf
            import androidx.compose.runtime.remember
            import androidx.compose.runtime.setValue
            import androidx.compose.ui.Alignment
            import androidx.compose.ui.Modifier
            import androidx.compose.ui.unit.dp

            class MainActivity : ComponentActivity() {
                override fun onCreate(savedInstanceState: Bundle?) {
                    super.onCreate(savedInstanceState)
                    setContent {
                        MaterialTheme {
                            Surface(modifier = Modifier.fillMaxSize()) {
                                var count by remember { mutableIntStateOf(0) }
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(24.dp),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(text = "$appName", style = MaterialTheme.typography.headlineMedium)
                                    Text(
                                        text = "Tap count: ${'$'}count",
                                        modifier = Modifier.padding(vertical = 16.dp)
                                    )
                                    Button(onClick = { count++ }) {
                                        Text("Increment")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        """.trimIndent() + "\n"
    )

    private fun calculatorPro(
        appName: String,
        packageName: String,
        pkgPath: String,
        minSdk: Int,
        targetSdk: Int,
        compileSdk: Int
    ): Map<String, String> {
        val base = composeStarter(appName, packageName, pkgPath, minSdk, targetSdk, compileSdk).toMutableMap()
        base["app/src/main/kotlin/$pkgPath/MainActivity.kt"] = """
            package $packageName

            import android.os.Bundle
            import androidx.activity.ComponentActivity
            import androidx.activity.compose.setContent
            import androidx.compose.foundation.background
            import androidx.compose.foundation.layout.*
            import androidx.compose.foundation.lazy.LazyColumn
            import androidx.compose.foundation.lazy.items
            import androidx.compose.material3.*
            import androidx.compose.runtime.*
            import androidx.compose.ui.Alignment
            import androidx.compose.ui.Modifier
            import androidx.compose.ui.graphics.Color
            import androidx.compose.ui.text.font.FontWeight
            import androidx.compose.ui.text.style.TextAlign
            import androidx.compose.ui.unit.dp
            import androidx.compose.ui.unit.sp

            class MainActivity : ComponentActivity() {
                override fun onCreate(savedInstanceState: Bundle?) {
                    super.onCreate(savedInstanceState)
                    setContent {
                        MaterialTheme(colorScheme = darkColorScheme()) {
                            CalculatorScreen()
                        }
                    }
                }
            }

            @Composable
            fun CalculatorScreen() {
                var display by remember { mutableStateOf("0") }
                var expression by remember { mutableStateOf("") }
                val history = remember { mutableStateListOf<String>() }

                fun evaluate(expr: String): String {
                    return try {
                        val clean = expr.replace("×", "*").replace("÷", "/")
                        val parts = Regex("(-?\\d+(?:\\.\\d+)?)\\s*([+\\-*/])\\s*(-?\\d+(?:\\.\\d+)?)").find(clean)
                        if (parts != null) {
                            val a = parts.groupValues[1].toDouble()
                            val op = parts.groupValues[2]
                            val b = parts.groupValues[3].toDouble()
                            val res = when (op) {
                                "+" -> a + b
                                "-" -> a - b
                                "*" -> a * b
                                "/" -> if (b != 0.0) a / b else Double.NaN
                                else -> Double.NaN
                            }
                            if (res.isNaN()) "Error" else if (res % 1.0 == 0.0) res.toLong().toString() else "%.4f".format(res).trimEnd('0').trimEnd('.')
                        } else expr
                    } catch (_: Exception) {
                        "Error"
                    }
                }

                Column(
                    modifier = Modifier.fillMaxSize().background(Color(0xFF0B0F17)).padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), reverseLayout = true) {
                        items(history.reversed()) { item ->
                            Text(
                                text = item,
                                color = Color(0xFF94A3B8),
                                fontSize = 14.sp,
                                textAlign = TextAlign.End,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.End, modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
                        Text(text = expression, color = Color(0xFF64748B), fontSize = 20.sp)
                        Text(text = display, color = Color.White, fontSize = 48.sp, fontWeight = FontWeight.Bold)
                    }

                    val rows = listOf(
                        listOf("C", "⌫", "÷", "×"),
                        listOf("7", "8", "9", "-"),
                        listOf("4", "5", "6", "+"),
                        listOf("1", "2", "3", "="),
                        listOf("0", ".", "", "")
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        rows.forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                row.filter { it.isNotEmpty() }.forEach { key ->
                                    Button(
                                        onClick = {
                                            when (key) {
                                                "C" -> { display = "0"; expression = "" }
                                                "⌫" -> display = if (display.length > 1) display.dropLast(1) else "0"
                                                "=" -> {
                                                    val full = "${'
                                                    val res = evaluate(full)
                                                    history.add("${'
                                                    display = res
                                                    expression = ""
                                                }
                                                "+", "-", "×", "÷" -> {
                                                    expression = "${'
                                                    display = "0"
                                                }
                                                else -> display = if (display == "0") key else display + key
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(64.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (key in listOf("+", "-", "×", "÷", "=")) Color(0xFF2563EB) else Color(0xFF1E293B)
                                        )
                                    ) {
                                        Text(key, fontSize = 22.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        """.trimIndent() + "\n"
        return base
    }

    private fun javaStarter(
        appName: String,
        packageName: String,
        pkgPath: String,
        minSdk: Int,
        targetSdk: Int,
        compileSdk: Int
    ): Map<String, String> = mapOf(
        "settings.gradle.kts" to """
            rootProject.name = "${appName.replace("\"", "")}"
            include(":app")
        """.trimIndent() + "\n",

        "build.gradle.kts" to """
            plugins {
                id("com.android.application") version "8.5.2" apply false
            }
        """.trimIndent() + "\n",

        "app/build.gradle.kts" to """
            plugins {
                id("com.android.application")
            }

            android {
                namespace = "$packageName"
                compileSdk = $compileSdk

                defaultConfig {
                    applicationId = "$packageName"
                    minSdk = $minSdk
                    targetSdk = $targetSdk
                    versionCode = 1
                    versionName = "1.0.0"
                }

                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17
                }
            }
        """.trimIndent() + "\n",

        "app/src/main/AndroidManifest.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="$packageName">
                <application
                    android:allowBackup="true"
                    android:label="@string/app_name"
                    android:theme="@android:style/Theme.Material.Light.NoActionBar">
                    <activity
                        android:name=".MainActivity"
                        android:exported="true">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN" />
                            <category android:name="android.intent.category.LAUNCHER" />
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
        """.trimIndent() + "\n",

        "app/src/main/res/values/strings.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <string name="app_name">$appName</string>
            </resources>
        """.trimIndent() + "\n",

        "app/src/main/java/$pkgPath/MainActivity.java" to """
            package $packageName;

            import android.app.Activity;
            import android.os.Bundle;
            import android.view.Gravity;
            import android.widget.Button;
            import android.widget.LinearLayout;
            import android.widget.TextView;

            public class MainActivity extends Activity {
                private int count = 0;

                @Override
                protected void onCreate(Bundle savedInstanceState) {
                    super.onCreate(savedInstanceState);
                    LinearLayout layout = new LinearLayout(this);
                    layout.setOrientation(LinearLayout.VERTICAL);
                    layout.setGravity(Gravity.CENTER);
                    layout.setPadding(48, 48, 48, 48);

                    TextView title = new TextView(this);
                    title.setText("$appName");
                    title.setTextSize(24f);
                    layout.addView(title);

                    TextView counter = new TextView(this);
                    counter.setText("Clicks: 0");
                    counter.setTextSize(18f);
                    layout.addView(counter);

                    Button btn = new Button(this);
                    btn.setText("Tap Me");
                    btn.setOnClickListener(v -> {
                        count++;
                        counter.setText("Clicks: " + count);
                    });
                    layout.addView(btn);

                    setContentView(layout);
                }
            }
        """.trimIndent() + "\n"
    )
}
}expression${'
                                                    val res = evaluate(full)
                                                    history.add("$full = $res")
                                                    display = res
                                                    expression = ""
                                                }
                                                "+", "-", "×", "÷" -> {
                                                    expression = "$display $key "
                                                    display = "0"
                                                }
                                                else -> display = if (display == "0") key else display + key
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(64.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (key in listOf("+", "-", "×", "÷", "=")) Color(0xFF2563EB) else Color(0xFF1E293B)
                                        )
                                    ) {
                                        Text(key, fontSize = 22.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        """.trimIndent() + "\n"
        return base
    }

    private fun javaStarter(
        appName: String,
        packageName: String,
        pkgPath: String,
        minSdk: Int,
        targetSdk: Int,
        compileSdk: Int
    ): Map<String, String> = mapOf(
        "settings.gradle.kts" to """
            rootProject.name = "${appName.replace("\"", "")}"
            include(":app")
        """.trimIndent() + "\n",

        "build.gradle.kts" to """
            plugins {
                id("com.android.application") version "8.5.2" apply false
            }
        """.trimIndent() + "\n",

        "app/build.gradle.kts" to """
            plugins {
                id("com.android.application")
            }

            android {
                namespace = "$packageName"
                compileSdk = $compileSdk

                defaultConfig {
                    applicationId = "$packageName"
                    minSdk = $minSdk
                    targetSdk = $targetSdk
                    versionCode = 1
                    versionName = "1.0.0"
                }

                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17
                }
            }
        """.trimIndent() + "\n",

        "app/src/main/AndroidManifest.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="$packageName">
                <application
                    android:allowBackup="true"
                    android:label="@string/app_name"
                    android:theme="@android:style/Theme.Material.Light.NoActionBar">
                    <activity
                        android:name=".MainActivity"
                        android:exported="true">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN" />
                            <category android:name="android.intent.category.LAUNCHER" />
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
        """.trimIndent() + "\n",

        "app/src/main/res/values/strings.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <string name="app_name">$appName</string>
            </resources>
        """.trimIndent() + "\n",

        "app/src/main/java/$pkgPath/MainActivity.java" to """
            package $packageName;

            import android.app.Activity;
            import android.os.Bundle;
            import android.view.Gravity;
            import android.widget.Button;
            import android.widget.LinearLayout;
            import android.widget.TextView;

            public class MainActivity extends Activity {
                private int count = 0;

                @Override
                protected void onCreate(Bundle savedInstanceState) {
                    super.onCreate(savedInstanceState);
                    LinearLayout layout = new LinearLayout(this);
                    layout.setOrientation(LinearLayout.VERTICAL);
                    layout.setGravity(Gravity.CENTER);
                    layout.setPadding(48, 48, 48, 48);

                    TextView title = new TextView(this);
                    title.setText("$appName");
                    title.setTextSize(24f);
                    layout.addView(title);

                    TextView counter = new TextView(this);
                    counter.setText("Clicks: 0");
                    counter.setTextSize(18f);
                    layout.addView(counter);

                    Button btn = new Button(this);
                    btn.setText("Tap Me");
                    btn.setOnClickListener(v -> {
                        count++;
                        counter.setText("Clicks: " + count);
                    });
                    layout.addView(btn);

                    setContentView(layout);
                }
            }
        """.trimIndent() + "\n"
    )
}
}display"
                                                    val res = evaluate(full)
                                                    history.add("$full = $res")
                                                    display = res
                                                    expression = ""
                                                }
                                                "+", "-", "×", "÷" -> {
                                                    expression = "$display $key "
                                                    display = "0"
                                                }
                                                else -> display = if (display == "0") key else display + key
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(64.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (key in listOf("+", "-", "×", "÷", "=")) Color(0xFF2563EB) else Color(0xFF1E293B)
                                        )
                                    ) {
                                        Text(key, fontSize = 22.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        """.trimIndent() + "\n"
        return base
    }

    private fun javaStarter(
        appName: String,
        packageName: String,
        pkgPath: String,
        minSdk: Int,
        targetSdk: Int,
        compileSdk: Int
    ): Map<String, String> = mapOf(
        "settings.gradle.kts" to """
            rootProject.name = "${appName.replace("\"", "")}"
            include(":app")
        """.trimIndent() + "\n",

        "build.gradle.kts" to """
            plugins {
                id("com.android.application") version "8.5.2" apply false
            }
        """.trimIndent() + "\n",

        "app/build.gradle.kts" to """
            plugins {
                id("com.android.application")
            }

            android {
                namespace = "$packageName"
                compileSdk = $compileSdk

                defaultConfig {
                    applicationId = "$packageName"
                    minSdk = $minSdk
                    targetSdk = $targetSdk
                    versionCode = 1
                    versionName = "1.0.0"
                }

                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17
                }
            }
        """.trimIndent() + "\n",

        "app/src/main/AndroidManifest.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="$packageName">
                <application
                    android:allowBackup="true"
                    android:label="@string/app_name"
                    android:theme="@android:style/Theme.Material.Light.NoActionBar">
                    <activity
                        android:name=".MainActivity"
                        android:exported="true">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN" />
                            <category android:name="android.intent.category.LAUNCHER" />
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
        """.trimIndent() + "\n",

        "app/src/main/res/values/strings.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <string name="app_name">$appName</string>
            </resources>
        """.trimIndent() + "\n",

        "app/src/main/java/$pkgPath/MainActivity.java" to """
            package $packageName;

            import android.app.Activity;
            import android.os.Bundle;
            import android.view.Gravity;
            import android.widget.Button;
            import android.widget.LinearLayout;
            import android.widget.TextView;

            public class MainActivity extends Activity {
                private int count = 0;

                @Override
                protected void onCreate(Bundle savedInstanceState) {
                    super.onCreate(savedInstanceState);
                    LinearLayout layout = new LinearLayout(this);
                    layout.setOrientation(LinearLayout.VERTICAL);
                    layout.setGravity(Gravity.CENTER);
                    layout.setPadding(48, 48, 48, 48);

                    TextView title = new TextView(this);
                    title.setText("$appName");
                    title.setTextSize(24f);
                    layout.addView(title);

                    TextView counter = new TextView(this);
                    counter.setText("Clicks: 0");
                    counter.setTextSize(18f);
                    layout.addView(counter);

                    Button btn = new Button(this);
                    btn.setText("Tap Me");
                    btn.setOnClickListener(v -> {
                        count++;
                        counter.setText("Clicks: " + count);
                    });
                    layout.addView(btn);

                    setContentView(layout);
                }
            }
        """.trimIndent() + "\n"
    )
}
}full = ${'
                                                    display = res
                                                    expression = ""
                                                }
                                                "+", "-", "×", "÷" -> {
                                                    expression = "$display $key "
                                                    display = "0"
                                                }
                                                else -> display = if (display == "0") key else display + key
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(64.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (key in listOf("+", "-", "×", "÷", "=")) Color(0xFF2563EB) else Color(0xFF1E293B)
                                        )
                                    ) {
                                        Text(key, fontSize = 22.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        """.trimIndent() + "\n"
        return base
    }

    private fun javaStarter(
        appName: String,
        packageName: String,
        pkgPath: String,
        minSdk: Int,
        targetSdk: Int,
        compileSdk: Int
    ): Map<String, String> = mapOf(
        "settings.gradle.kts" to """
            rootProject.name = "${appName.replace("\"", "")}"
            include(":app")
        """.trimIndent() + "\n",

        "build.gradle.kts" to """
            plugins {
                id("com.android.application") version "8.5.2" apply false
            }
        """.trimIndent() + "\n",

        "app/build.gradle.kts" to """
            plugins {
                id("com.android.application")
            }

            android {
                namespace = "$packageName"
                compileSdk = $compileSdk

                defaultConfig {
                    applicationId = "$packageName"
                    minSdk = $minSdk
                    targetSdk = $targetSdk
                    versionCode = 1
                    versionName = "1.0.0"
                }

                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17
                }
            }
        """.trimIndent() + "\n",

        "app/src/main/AndroidManifest.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="$packageName">
                <application
                    android:allowBackup="true"
                    android:label="@string/app_name"
                    android:theme="@android:style/Theme.Material.Light.NoActionBar">
                    <activity
                        android:name=".MainActivity"
                        android:exported="true">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN" />
                            <category android:name="android.intent.category.LAUNCHER" />
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
        """.trimIndent() + "\n",

        "app/src/main/res/values/strings.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <string name="app_name">$appName</string>
            </resources>
        """.trimIndent() + "\n",

        "app/src/main/java/$pkgPath/MainActivity.java" to """
            package $packageName;

            import android.app.Activity;
            import android.os.Bundle;
            import android.view.Gravity;
            import android.widget.Button;
            import android.widget.LinearLayout;
            import android.widget.TextView;

            public class MainActivity extends Activity {
                private int count = 0;

                @Override
                protected void onCreate(Bundle savedInstanceState) {
                    super.onCreate(savedInstanceState);
                    LinearLayout layout = new LinearLayout(this);
                    layout.setOrientation(LinearLayout.VERTICAL);
                    layout.setGravity(Gravity.CENTER);
                    layout.setPadding(48, 48, 48, 48);

                    TextView title = new TextView(this);
                    title.setText("$appName");
                    title.setTextSize(24f);
                    layout.addView(title);

                    TextView counter = new TextView(this);
                    counter.setText("Clicks: 0");
                    counter.setTextSize(18f);
                    layout.addView(counter);

                    Button btn = new Button(this);
                    btn.setText("Tap Me");
                    btn.setOnClickListener(v -> {
                        count++;
                        counter.setText("Clicks: " + count);
                    });
                    layout.addView(btn);

                    setContentView(layout);
                }
            }
        """.trimIndent() + "\n"
    )
}
}expression${'
                                                    val res = evaluate(full)
                                                    history.add("$full = $res")
                                                    display = res
                                                    expression = ""
                                                }
                                                "+", "-", "×", "÷" -> {
                                                    expression = "$display $key "
                                                    display = "0"
                                                }
                                                else -> display = if (display == "0") key else display + key
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(64.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (key in listOf("+", "-", "×", "÷", "=")) Color(0xFF2563EB) else Color(0xFF1E293B)
                                        )
                                    ) {
                                        Text(key, fontSize = 22.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        """.trimIndent() + "\n"
        return base
    }

    private fun javaStarter(
        appName: String,
        packageName: String,
        pkgPath: String,
        minSdk: Int,
        targetSdk: Int,
        compileSdk: Int
    ): Map<String, String> = mapOf(
        "settings.gradle.kts" to """
            rootProject.name = "${appName.replace("\"", "")}"
            include(":app")
        """.trimIndent() + "\n",

        "build.gradle.kts" to """
            plugins {
                id("com.android.application") version "8.5.2" apply false
            }
        """.trimIndent() + "\n",

        "app/build.gradle.kts" to """
            plugins {
                id("com.android.application")
            }

            android {
                namespace = "$packageName"
                compileSdk = $compileSdk

                defaultConfig {
                    applicationId = "$packageName"
                    minSdk = $minSdk
                    targetSdk = $targetSdk
                    versionCode = 1
                    versionName = "1.0.0"
                }

                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17
                }
            }
        """.trimIndent() + "\n",

        "app/src/main/AndroidManifest.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="$packageName">
                <application
                    android:allowBackup="true"
                    android:label="@string/app_name"
                    android:theme="@android:style/Theme.Material.Light.NoActionBar">
                    <activity
                        android:name=".MainActivity"
                        android:exported="true">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN" />
                            <category android:name="android.intent.category.LAUNCHER" />
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
        """.trimIndent() + "\n",

        "app/src/main/res/values/strings.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <string name="app_name">$appName</string>
            </resources>
        """.trimIndent() + "\n",

        "app/src/main/java/$pkgPath/MainActivity.java" to """
            package $packageName;

            import android.app.Activity;
            import android.os.Bundle;
            import android.view.Gravity;
            import android.widget.Button;
            import android.widget.LinearLayout;
            import android.widget.TextView;

            public class MainActivity extends Activity {
                private int count = 0;

                @Override
                protected void onCreate(Bundle savedInstanceState) {
                    super.onCreate(savedInstanceState);
                    LinearLayout layout = new LinearLayout(this);
                    layout.setOrientation(LinearLayout.VERTICAL);
                    layout.setGravity(Gravity.CENTER);
                    layout.setPadding(48, 48, 48, 48);

                    TextView title = new TextView(this);
                    title.setText("$appName");
                    title.setTextSize(24f);
                    layout.addView(title);

                    TextView counter = new TextView(this);
                    counter.setText("Clicks: 0");
                    counter.setTextSize(18f);
                    layout.addView(counter);

                    Button btn = new Button(this);
                    btn.setText("Tap Me");
                    btn.setOnClickListener(v -> {
                        count++;
                        counter.setText("Clicks: " + count);
                    });
                    layout.addView(btn);

                    setContentView(layout);
                }
            }
        """.trimIndent() + "\n"
    )
}
}display"
                                                    val res = evaluate(full)
                                                    history.add("$full = $res")
                                                    display = res
                                                    expression = ""
                                                }
                                                "+", "-", "×", "÷" -> {
                                                    expression = "$display $key "
                                                    display = "0"
                                                }
                                                else -> display = if (display == "0") key else display + key
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(64.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (key in listOf("+", "-", "×", "÷", "=")) Color(0xFF2563EB) else Color(0xFF1E293B)
                                        )
                                    ) {
                                        Text(key, fontSize = 22.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        """.trimIndent() + "\n"
        return base
    }

    private fun javaStarter(
        appName: String,
        packageName: String,
        pkgPath: String,
        minSdk: Int,
        targetSdk: Int,
        compileSdk: Int
    ): Map<String, String> = mapOf(
        "settings.gradle.kts" to """
            rootProject.name = "${appName.replace("\"", "")}"
            include(":app")
        """.trimIndent() + "\n",

        "build.gradle.kts" to """
            plugins {
                id("com.android.application") version "8.5.2" apply false
            }
        """.trimIndent() + "\n",

        "app/build.gradle.kts" to """
            plugins {
                id("com.android.application")
            }

            android {
                namespace = "$packageName"
                compileSdk = $compileSdk

                defaultConfig {
                    applicationId = "$packageName"
                    minSdk = $minSdk
                    targetSdk = $targetSdk
                    versionCode = 1
                    versionName = "1.0.0"
                }

                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17
                }
            }
        """.trimIndent() + "\n",

        "app/src/main/AndroidManifest.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="$packageName">
                <application
                    android:allowBackup="true"
                    android:label="@string/app_name"
                    android:theme="@android:style/Theme.Material.Light.NoActionBar">
                    <activity
                        android:name=".MainActivity"
                        android:exported="true">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN" />
                            <category android:name="android.intent.category.LAUNCHER" />
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
        """.trimIndent() + "\n",

        "app/src/main/res/values/strings.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <string name="app_name">$appName</string>
            </resources>
        """.trimIndent() + "\n",

        "app/src/main/java/$pkgPath/MainActivity.java" to """
            package $packageName;

            import android.app.Activity;
            import android.os.Bundle;
            import android.view.Gravity;
            import android.widget.Button;
            import android.widget.LinearLayout;
            import android.widget.TextView;

            public class MainActivity extends Activity {
                private int count = 0;

                @Override
                protected void onCreate(Bundle savedInstanceState) {
                    super.onCreate(savedInstanceState);
                    LinearLayout layout = new LinearLayout(this);
                    layout.setOrientation(LinearLayout.VERTICAL);
                    layout.setGravity(Gravity.CENTER);
                    layout.setPadding(48, 48, 48, 48);

                    TextView title = new TextView(this);
                    title.setText("$appName");
                    title.setTextSize(24f);
                    layout.addView(title);

                    TextView counter = new TextView(this);
                    counter.setText("Clicks: 0");
                    counter.setTextSize(18f);
                    layout.addView(counter);

                    Button btn = new Button(this);
                    btn.setText("Tap Me");
                    btn.setOnClickListener(v -> {
                        count++;
                        counter.setText("Clicks: " + count);
                    });
                    layout.addView(btn);

                    setContentView(layout);
                }
            }
        """.trimIndent() + "\n"
    )
}
}res")
                                                    display = res
                                                    expression = ""
                                                }
                                                "+", "-", "×", "÷" -> {
                                                    expression = "$display $key "
                                                    display = "0"
                                                }
                                                else -> display = if (display == "0") key else display + key
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(64.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (key in listOf("+", "-", "×", "÷", "=")) Color(0xFF2563EB) else Color(0xFF1E293B)
                                        )
                                    ) {
                                        Text(key, fontSize = 22.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        """.trimIndent() + "\n"
        return base
    }

    private fun javaStarter(
        appName: String,
        packageName: String,
        pkgPath: String,
        minSdk: Int,
        targetSdk: Int,
        compileSdk: Int
    ): Map<String, String> = mapOf(
        "settings.gradle.kts" to """
            rootProject.name = "${appName.replace("\"", "")}"
            include(":app")
        """.trimIndent() + "\n",

        "build.gradle.kts" to """
            plugins {
                id("com.android.application") version "8.5.2" apply false
            }
        """.trimIndent() + "\n",

        "app/build.gradle.kts" to """
            plugins {
                id("com.android.application")
            }

            android {
                namespace = "$packageName"
                compileSdk = $compileSdk

                defaultConfig {
                    applicationId = "$packageName"
                    minSdk = $minSdk
                    targetSdk = $targetSdk
                    versionCode = 1
                    versionName = "1.0.0"
                }

                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17
                }
            }
        """.trimIndent() + "\n",

        "app/src/main/AndroidManifest.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="$packageName">
                <application
                    android:allowBackup="true"
                    android:label="@string/app_name"
                    android:theme="@android:style/Theme.Material.Light.NoActionBar">
                    <activity
                        android:name=".MainActivity"
                        android:exported="true">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN" />
                            <category android:name="android.intent.category.LAUNCHER" />
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
        """.trimIndent() + "\n",

        "app/src/main/res/values/strings.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <string name="app_name">$appName</string>
            </resources>
        """.trimIndent() + "\n",

        "app/src/main/java/$pkgPath/MainActivity.java" to """
            package $packageName;

            import android.app.Activity;
            import android.os.Bundle;
            import android.view.Gravity;
            import android.widget.Button;
            import android.widget.LinearLayout;
            import android.widget.TextView;

            public class MainActivity extends Activity {
                private int count = 0;

                @Override
                protected void onCreate(Bundle savedInstanceState) {
                    super.onCreate(savedInstanceState);
                    LinearLayout layout = new LinearLayout(this);
                    layout.setOrientation(LinearLayout.VERTICAL);
                    layout.setGravity(Gravity.CENTER);
                    layout.setPadding(48, 48, 48, 48);

                    TextView title = new TextView(this);
                    title.setText("$appName");
                    title.setTextSize(24f);
                    layout.addView(title);

                    TextView counter = new TextView(this);
                    counter.setText("Clicks: 0");
                    counter.setTextSize(18f);
                    layout.addView(counter);

                    Button btn = new Button(this);
                    btn.setText("Tap Me");
                    btn.setOnClickListener(v -> {
                        count++;
                        counter.setText("Clicks: " + count);
                    });
                    layout.addView(btn);

                    setContentView(layout);
                }
            }
        """.trimIndent() + "\n"
    )
}
}expression${'
                                                    val res = evaluate(full)
                                                    history.add("$full = $res")
                                                    display = res
                                                    expression = ""
                                                }
                                                "+", "-", "×", "÷" -> {
                                                    expression = "$display $key "
                                                    display = "0"
                                                }
                                                else -> display = if (display == "0") key else display + key
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(64.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (key in listOf("+", "-", "×", "÷", "=")) Color(0xFF2563EB) else Color(0xFF1E293B)
                                        )
                                    ) {
                                        Text(key, fontSize = 22.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        """.trimIndent() + "\n"
        return base
    }

    private fun javaStarter(
        appName: String,
        packageName: String,
        pkgPath: String,
        minSdk: Int,
        targetSdk: Int,
        compileSdk: Int
    ): Map<String, String> = mapOf(
        "settings.gradle.kts" to """
            rootProject.name = "${appName.replace("\"", "")}"
            include(":app")
        """.trimIndent() + "\n",

        "build.gradle.kts" to """
            plugins {
                id("com.android.application") version "8.5.2" apply false
            }
        """.trimIndent() + "\n",

        "app/build.gradle.kts" to """
            plugins {
                id("com.android.application")
            }

            android {
                namespace = "$packageName"
                compileSdk = $compileSdk

                defaultConfig {
                    applicationId = "$packageName"
                    minSdk = $minSdk
                    targetSdk = $targetSdk
                    versionCode = 1
                    versionName = "1.0.0"
                }

                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17
                }
            }
        """.trimIndent() + "\n",

        "app/src/main/AndroidManifest.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="$packageName">
                <application
                    android:allowBackup="true"
                    android:label="@string/app_name"
                    android:theme="@android:style/Theme.Material.Light.NoActionBar">
                    <activity
                        android:name=".MainActivity"
                        android:exported="true">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN" />
                            <category android:name="android.intent.category.LAUNCHER" />
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
        """.trimIndent() + "\n",

        "app/src/main/res/values/strings.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <string name="app_name">$appName</string>
            </resources>
        """.trimIndent() + "\n",

        "app/src/main/java/$pkgPath/MainActivity.java" to """
            package $packageName;

            import android.app.Activity;
            import android.os.Bundle;
            import android.view.Gravity;
            import android.widget.Button;
            import android.widget.LinearLayout;
            import android.widget.TextView;

            public class MainActivity extends Activity {
                private int count = 0;

                @Override
                protected void onCreate(Bundle savedInstanceState) {
                    super.onCreate(savedInstanceState);
                    LinearLayout layout = new LinearLayout(this);
                    layout.setOrientation(LinearLayout.VERTICAL);
                    layout.setGravity(Gravity.CENTER);
                    layout.setPadding(48, 48, 48, 48);

                    TextView title = new TextView(this);
                    title.setText("$appName");
                    title.setTextSize(24f);
                    layout.addView(title);

                    TextView counter = new TextView(this);
                    counter.setText("Clicks: 0");
                    counter.setTextSize(18f);
                    layout.addView(counter);

                    Button btn = new Button(this);
                    btn.setText("Tap Me");
                    btn.setOnClickListener(v -> {
                        count++;
                        counter.setText("Clicks: " + count);
                    });
                    layout.addView(btn);

                    setContentView(layout);
                }
            }
        """.trimIndent() + "\n"
    )
}
}display"
                                                    val res = evaluate(full)
                                                    history.add("$full = $res")
                                                    display = res
                                                    expression = ""
                                                }
                                                "+", "-", "×", "÷" -> {
                                                    expression = "$display $key "
                                                    display = "0"
                                                }
                                                else -> display = if (display == "0") key else display + key
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(64.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (key in listOf("+", "-", "×", "÷", "=")) Color(0xFF2563EB) else Color(0xFF1E293B)
                                        )
                                    ) {
                                        Text(key, fontSize = 22.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        """.trimIndent() + "\n"
        return base
    }

    private fun javaStarter(
        appName: String,
        packageName: String,
        pkgPath: String,
        minSdk: Int,
        targetSdk: Int,
        compileSdk: Int
    ): Map<String, String> = mapOf(
        "settings.gradle.kts" to """
            rootProject.name = "${appName.replace("\"", "")}"
            include(":app")
        """.trimIndent() + "\n",

        "build.gradle.kts" to """
            plugins {
                id("com.android.application") version "8.5.2" apply false
            }
        """.trimIndent() + "\n",

        "app/build.gradle.kts" to """
            plugins {
                id("com.android.application")
            }

            android {
                namespace = "$packageName"
                compileSdk = $compileSdk

                defaultConfig {
                    applicationId = "$packageName"
                    minSdk = $minSdk
                    targetSdk = $targetSdk
                    versionCode = 1
                    versionName = "1.0.0"
                }

                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17
                }
            }
        """.trimIndent() + "\n",

        "app/src/main/AndroidManifest.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="$packageName">
                <application
                    android:allowBackup="true"
                    android:label="@string/app_name"
                    android:theme="@android:style/Theme.Material.Light.NoActionBar">
                    <activity
                        android:name=".MainActivity"
                        android:exported="true">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN" />
                            <category android:name="android.intent.category.LAUNCHER" />
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
        """.trimIndent() + "\n",

        "app/src/main/res/values/strings.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <string name="app_name">$appName</string>
            </resources>
        """.trimIndent() + "\n",

        "app/src/main/java/$pkgPath/MainActivity.java" to """
            package $packageName;

            import android.app.Activity;
            import android.os.Bundle;
            import android.view.Gravity;
            import android.widget.Button;
            import android.widget.LinearLayout;
            import android.widget.TextView;

            public class MainActivity extends Activity {
                private int count = 0;

                @Override
                protected void onCreate(Bundle savedInstanceState) {
                    super.onCreate(savedInstanceState);
                    LinearLayout layout = new LinearLayout(this);
                    layout.setOrientation(LinearLayout.VERTICAL);
                    layout.setGravity(Gravity.CENTER);
                    layout.setPadding(48, 48, 48, 48);

                    TextView title = new TextView(this);
                    title.setText("$appName");
                    title.setTextSize(24f);
                    layout.addView(title);

                    TextView counter = new TextView(this);
                    counter.setText("Clicks: 0");
                    counter.setTextSize(18f);
                    layout.addView(counter);

                    Button btn = new Button(this);
                    btn.setText("Tap Me");
                    btn.setOnClickListener(v -> {
                        count++;
                        counter.setText("Clicks: " + count);
                    });
                    layout.addView(btn);

                    setContentView(layout);
                }
            }
        """.trimIndent() + "\n"
    )
}
}display ${'
                                                    display = "0"
                                                }
                                                else -> display = if (display == "0") key else display + key
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(64.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (key in listOf("+", "-", "×", "÷", "=")) Color(0xFF2563EB) else Color(0xFF1E293B)
                                        )
                                    ) {
                                        Text(key, fontSize = 22.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        """.trimIndent() + "\n"
        return base
    }

    private fun javaStarter(
        appName: String,
        packageName: String,
        pkgPath: String,
        minSdk: Int,
        targetSdk: Int,
        compileSdk: Int
    ): Map<String, String> = mapOf(
        "settings.gradle.kts" to """
            rootProject.name = "${appName.replace("\"", "")}"
            include(":app")
        """.trimIndent() + "\n",

        "build.gradle.kts" to """
            plugins {
                id("com.android.application") version "8.5.2" apply false
            }
        """.trimIndent() + "\n",

        "app/build.gradle.kts" to """
            plugins {
                id("com.android.application")
            }

            android {
                namespace = "$packageName"
                compileSdk = $compileSdk

                defaultConfig {
                    applicationId = "$packageName"
                    minSdk = $minSdk
                    targetSdk = $targetSdk
                    versionCode = 1
                    versionName = "1.0.0"
                }

                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17
                }
            }
        """.trimIndent() + "\n",

        "app/src/main/AndroidManifest.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="$packageName">
                <application
                    android:allowBackup="true"
                    android:label="@string/app_name"
                    android:theme="@android:style/Theme.Material.Light.NoActionBar">
                    <activity
                        android:name=".MainActivity"
                        android:exported="true">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN" />
                            <category android:name="android.intent.category.LAUNCHER" />
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
        """.trimIndent() + "\n",

        "app/src/main/res/values/strings.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <string name="app_name">$appName</string>
            </resources>
        """.trimIndent() + "\n",

        "app/src/main/java/$pkgPath/MainActivity.java" to """
            package $packageName;

            import android.app.Activity;
            import android.os.Bundle;
            import android.view.Gravity;
            import android.widget.Button;
            import android.widget.LinearLayout;
            import android.widget.TextView;

            public class MainActivity extends Activity {
                private int count = 0;

                @Override
                protected void onCreate(Bundle savedInstanceState) {
                    super.onCreate(savedInstanceState);
                    LinearLayout layout = new LinearLayout(this);
                    layout.setOrientation(LinearLayout.VERTICAL);
                    layout.setGravity(Gravity.CENTER);
                    layout.setPadding(48, 48, 48, 48);

                    TextView title = new TextView(this);
                    title.setText("$appName");
                    title.setTextSize(24f);
                    layout.addView(title);

                    TextView counter = new TextView(this);
                    counter.setText("Clicks: 0");
                    counter.setTextSize(18f);
                    layout.addView(counter);

                    Button btn = new Button(this);
                    btn.setText("Tap Me");
                    btn.setOnClickListener(v -> {
                        count++;
                        counter.setText("Clicks: " + count);
                    });
                    layout.addView(btn);

                    setContentView(layout);
                }
            }
        """.trimIndent() + "\n"
    )
}
}expression${'
                                                    val res = evaluate(full)
                                                    history.add("$full = $res")
                                                    display = res
                                                    expression = ""
                                                }
                                                "+", "-", "×", "÷" -> {
                                                    expression = "$display $key "
                                                    display = "0"
                                                }
                                                else -> display = if (display == "0") key else display + key
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(64.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (key in listOf("+", "-", "×", "÷", "=")) Color(0xFF2563EB) else Color(0xFF1E293B)
                                        )
                                    ) {
                                        Text(key, fontSize = 22.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        """.trimIndent() + "\n"
        return base
    }

    private fun javaStarter(
        appName: String,
        packageName: String,
        pkgPath: String,
        minSdk: Int,
        targetSdk: Int,
        compileSdk: Int
    ): Map<String, String> = mapOf(
        "settings.gradle.kts" to """
            rootProject.name = "${appName.replace("\"", "")}"
            include(":app")
        """.trimIndent() + "\n",

        "build.gradle.kts" to """
            plugins {
                id("com.android.application") version "8.5.2" apply false
            }
        """.trimIndent() + "\n",

        "app/build.gradle.kts" to """
            plugins {
                id("com.android.application")
            }

            android {
                namespace = "$packageName"
                compileSdk = $compileSdk

                defaultConfig {
                    applicationId = "$packageName"
                    minSdk = $minSdk
                    targetSdk = $targetSdk
                    versionCode = 1
                    versionName = "1.0.0"
                }

                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17
                }
            }
        """.trimIndent() + "\n",

        "app/src/main/AndroidManifest.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="$packageName">
                <application
                    android:allowBackup="true"
                    android:label="@string/app_name"
                    android:theme="@android:style/Theme.Material.Light.NoActionBar">
                    <activity
                        android:name=".MainActivity"
                        android:exported="true">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN" />
                            <category android:name="android.intent.category.LAUNCHER" />
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
        """.trimIndent() + "\n",

        "app/src/main/res/values/strings.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <string name="app_name">$appName</string>
            </resources>
        """.trimIndent() + "\n",

        "app/src/main/java/$pkgPath/MainActivity.java" to """
            package $packageName;

            import android.app.Activity;
            import android.os.Bundle;
            import android.view.Gravity;
            import android.widget.Button;
            import android.widget.LinearLayout;
            import android.widget.TextView;

            public class MainActivity extends Activity {
                private int count = 0;

                @Override
                protected void onCreate(Bundle savedInstanceState) {
                    super.onCreate(savedInstanceState);
                    LinearLayout layout = new LinearLayout(this);
                    layout.setOrientation(LinearLayout.VERTICAL);
                    layout.setGravity(Gravity.CENTER);
                    layout.setPadding(48, 48, 48, 48);

                    TextView title = new TextView(this);
                    title.setText("$appName");
                    title.setTextSize(24f);
                    layout.addView(title);

                    TextView counter = new TextView(this);
                    counter.setText("Clicks: 0");
                    counter.setTextSize(18f);
                    layout.addView(counter);

                    Button btn = new Button(this);
                    btn.setText("Tap Me");
                    btn.setOnClickListener(v -> {
                        count++;
                        counter.setText("Clicks: " + count);
                    });
                    layout.addView(btn);

                    setContentView(layout);
                }
            }
        """.trimIndent() + "\n"
    )
}
}display"
                                                    val res = evaluate(full)
                                                    history.add("$full = $res")
                                                    display = res
                                                    expression = ""
                                                }
                                                "+", "-", "×", "÷" -> {
                                                    expression = "$display $key "
                                                    display = "0"
                                                }
                                                else -> display = if (display == "0") key else display + key
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(64.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (key in listOf("+", "-", "×", "÷", "=")) Color(0xFF2563EB) else Color(0xFF1E293B)
                                        )
                                    ) {
                                        Text(key, fontSize = 22.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        """.trimIndent() + "\n"
        return base
    }

    private fun javaStarter(
        appName: String,
        packageName: String,
        pkgPath: String,
        minSdk: Int,
        targetSdk: Int,
        compileSdk: Int
    ): Map<String, String> = mapOf(
        "settings.gradle.kts" to """
            rootProject.name = "${appName.replace("\"", "")}"
            include(":app")
        """.trimIndent() + "\n",

        "build.gradle.kts" to """
            plugins {
                id("com.android.application") version "8.5.2" apply false
            }
        """.trimIndent() + "\n",

        "app/build.gradle.kts" to """
            plugins {
                id("com.android.application")
            }

            android {
                namespace = "$packageName"
                compileSdk = $compileSdk

                defaultConfig {
                    applicationId = "$packageName"
                    minSdk = $minSdk
                    targetSdk = $targetSdk
                    versionCode = 1
                    versionName = "1.0.0"
                }

                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17
                }
            }
        """.trimIndent() + "\n",

        "app/src/main/AndroidManifest.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="$packageName">
                <application
                    android:allowBackup="true"
                    android:label="@string/app_name"
                    android:theme="@android:style/Theme.Material.Light.NoActionBar">
                    <activity
                        android:name=".MainActivity"
                        android:exported="true">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN" />
                            <category android:name="android.intent.category.LAUNCHER" />
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
        """.trimIndent() + "\n",

        "app/src/main/res/values/strings.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <string name="app_name">$appName</string>
            </resources>
        """.trimIndent() + "\n",

        "app/src/main/java/$pkgPath/MainActivity.java" to """
            package $packageName;

            import android.app.Activity;
            import android.os.Bundle;
            import android.view.Gravity;
            import android.widget.Button;
            import android.widget.LinearLayout;
            import android.widget.TextView;

            public class MainActivity extends Activity {
                private int count = 0;

                @Override
                protected void onCreate(Bundle savedInstanceState) {
                    super.onCreate(savedInstanceState);
                    LinearLayout layout = new LinearLayout(this);
                    layout.setOrientation(LinearLayout.VERTICAL);
                    layout.setGravity(Gravity.CENTER);
                    layout.setPadding(48, 48, 48, 48);

                    TextView title = new TextView(this);
                    title.setText("$appName");
                    title.setTextSize(24f);
                    layout.addView(title);

                    TextView counter = new TextView(this);
                    counter.setText("Clicks: 0");
                    counter.setTextSize(18f);
                    layout.addView(counter);

                    Button btn = new Button(this);
                    btn.setText("Tap Me");
                    btn.setOnClickListener(v -> {
                        count++;
                        counter.setText("Clicks: " + count);
                    });
                    layout.addView(btn);

                    setContentView(layout);
                }
            }
        """.trimIndent() + "\n"
    )
}
}full = ${'
                                                    display = res
                                                    expression = ""
                                                }
                                                "+", "-", "×", "÷" -> {
                                                    expression = "$display $key "
                                                    display = "0"
                                                }
                                                else -> display = if (display == "0") key else display + key
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(64.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (key in listOf("+", "-", "×", "÷", "=")) Color(0xFF2563EB) else Color(0xFF1E293B)
                                        )
                                    ) {
                                        Text(key, fontSize = 22.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        """.trimIndent() + "\n"
        return base
    }

    private fun javaStarter(
        appName: String,
        packageName: String,
        pkgPath: String,
        minSdk: Int,
        targetSdk: Int,
        compileSdk: Int
    ): Map<String, String> = mapOf(
        "settings.gradle.kts" to """
            rootProject.name = "${appName.replace("\"", "")}"
            include(":app")
        """.trimIndent() + "\n",

        "build.gradle.kts" to """
            plugins {
                id("com.android.application") version "8.5.2" apply false
            }
        """.trimIndent() + "\n",

        "app/build.gradle.kts" to """
            plugins {
                id("com.android.application")
            }

            android {
                namespace = "$packageName"
                compileSdk = $compileSdk

                defaultConfig {
                    applicationId = "$packageName"
                    minSdk = $minSdk
                    targetSdk = $targetSdk
                    versionCode = 1
                    versionName = "1.0.0"
                }

                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17
                }
            }
        """.trimIndent() + "\n",

        "app/src/main/AndroidManifest.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="$packageName">
                <application
                    android:allowBackup="true"
                    android:label="@string/app_name"
                    android:theme="@android:style/Theme.Material.Light.NoActionBar">
                    <activity
                        android:name=".MainActivity"
                        android:exported="true">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN" />
                            <category android:name="android.intent.category.LAUNCHER" />
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
        """.trimIndent() + "\n",

        "app/src/main/res/values/strings.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <string name="app_name">$appName</string>
            </resources>
        """.trimIndent() + "\n",

        "app/src/main/java/$pkgPath/MainActivity.java" to """
            package $packageName;

            import android.app.Activity;
            import android.os.Bundle;
            import android.view.Gravity;
            import android.widget.Button;
            import android.widget.LinearLayout;
            import android.widget.TextView;

            public class MainActivity extends Activity {
                private int count = 0;

                @Override
                protected void onCreate(Bundle savedInstanceState) {
                    super.onCreate(savedInstanceState);
                    LinearLayout layout = new LinearLayout(this);
                    layout.setOrientation(LinearLayout.VERTICAL);
                    layout.setGravity(Gravity.CENTER);
                    layout.setPadding(48, 48, 48, 48);

                    TextView title = new TextView(this);
                    title.setText("$appName");
                    title.setTextSize(24f);
                    layout.addView(title);

                    TextView counter = new TextView(this);
                    counter.setText("Clicks: 0");
                    counter.setTextSize(18f);
                    layout.addView(counter);

                    Button btn = new Button(this);
                    btn.setText("Tap Me");
                    btn.setOnClickListener(v -> {
                        count++;
                        counter.setText("Clicks: " + count);
                    });
                    layout.addView(btn);

                    setContentView(layout);
                }
            }
        """.trimIndent() + "\n"
    )
}
}expression${'
                                                    val res = evaluate(full)
                                                    history.add("$full = $res")
                                                    display = res
                                                    expression = ""
                                                }
                                                "+", "-", "×", "÷" -> {
                                                    expression = "$display $key "
                                                    display = "0"
                                                }
                                                else -> display = if (display == "0") key else display + key
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(64.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (key in listOf("+", "-", "×", "÷", "=")) Color(0xFF2563EB) else Color(0xFF1E293B)
                                        )
                                    ) {
                                        Text(key, fontSize = 22.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        """.trimIndent() + "\n"
        return base
    }

    private fun javaStarter(
        appName: String,
        packageName: String,
        pkgPath: String,
        minSdk: Int,
        targetSdk: Int,
        compileSdk: Int
    ): Map<String, String> = mapOf(
        "settings.gradle.kts" to """
            rootProject.name = "${appName.replace("\"", "")}"
            include(":app")
        """.trimIndent() + "\n",

        "build.gradle.kts" to """
            plugins {
                id("com.android.application") version "8.5.2" apply false
            }
        """.trimIndent() + "\n",

        "app/build.gradle.kts" to """
            plugins {
                id("com.android.application")
            }

            android {
                namespace = "$packageName"
                compileSdk = $compileSdk

                defaultConfig {
                    applicationId = "$packageName"
                    minSdk = $minSdk
                    targetSdk = $targetSdk
                    versionCode = 1
                    versionName = "1.0.0"
                }

                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17
                }
            }
        """.trimIndent() + "\n",

        "app/src/main/AndroidManifest.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="$packageName">
                <application
                    android:allowBackup="true"
                    android:label="@string/app_name"
                    android:theme="@android:style/Theme.Material.Light.NoActionBar">
                    <activity
                        android:name=".MainActivity"
                        android:exported="true">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN" />
                            <category android:name="android.intent.category.LAUNCHER" />
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
        """.trimIndent() + "\n",

        "app/src/main/res/values/strings.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <string name="app_name">$appName</string>
            </resources>
        """.trimIndent() + "\n",

        "app/src/main/java/$pkgPath/MainActivity.java" to """
            package $packageName;

            import android.app.Activity;
            import android.os.Bundle;
            import android.view.Gravity;
            import android.widget.Button;
            import android.widget.LinearLayout;
            import android.widget.TextView;

            public class MainActivity extends Activity {
                private int count = 0;

                @Override
                protected void onCreate(Bundle savedInstanceState) {
                    super.onCreate(savedInstanceState);
                    LinearLayout layout = new LinearLayout(this);
                    layout.setOrientation(LinearLayout.VERTICAL);
                    layout.setGravity(Gravity.CENTER);
                    layout.setPadding(48, 48, 48, 48);

                    TextView title = new TextView(this);
                    title.setText("$appName");
                    title.setTextSize(24f);
                    layout.addView(title);

                    TextView counter = new TextView(this);
                    counter.setText("Clicks: 0");
                    counter.setTextSize(18f);
                    layout.addView(counter);

                    Button btn = new Button(this);
                    btn.setText("Tap Me");
                    btn.setOnClickListener(v -> {
                        count++;
                        counter.setText("Clicks: " + count);
                    });
                    layout.addView(btn);

                    setContentView(layout);
                }
            }
        """.trimIndent() + "\n"
    )
}
}display"
                                                    val res = evaluate(full)
                                                    history.add("$full = $res")
                                                    display = res
                                                    expression = ""
                                                }
                                                "+", "-", "×", "÷" -> {
                                                    expression = "$display $key "
                                                    display = "0"
                                                }
                                                else -> display = if (display == "0") key else display + key
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(64.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (key in listOf("+", "-", "×", "÷", "=")) Color(0xFF2563EB) else Color(0xFF1E293B)
                                        )
                                    ) {
                                        Text(key, fontSize = 22.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        """.trimIndent() + "\n"
        return base
    }

    private fun javaStarter(
        appName: String,
        packageName: String,
        pkgPath: String,
        minSdk: Int,
        targetSdk: Int,
        compileSdk: Int
    ): Map<String, String> = mapOf(
        "settings.gradle.kts" to """
            rootProject.name = "${appName.replace("\"", "")}"
            include(":app")
        """.trimIndent() + "\n",

        "build.gradle.kts" to """
            plugins {
                id("com.android.application") version "8.5.2" apply false
            }
        """.trimIndent() + "\n",

        "app/build.gradle.kts" to """
            plugins {
                id("com.android.application")
            }

            android {
                namespace = "$packageName"
                compileSdk = $compileSdk

                defaultConfig {
                    applicationId = "$packageName"
                    minSdk = $minSdk
                    targetSdk = $targetSdk
                    versionCode = 1
                    versionName = "1.0.0"
                }

                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17
                }
            }
        """.trimIndent() + "\n",

        "app/src/main/AndroidManifest.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="$packageName">
                <application
                    android:allowBackup="true"
                    android:label="@string/app_name"
                    android:theme="@android:style/Theme.Material.Light.NoActionBar">
                    <activity
                        android:name=".MainActivity"
                        android:exported="true">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN" />
                            <category android:name="android.intent.category.LAUNCHER" />
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
        """.trimIndent() + "\n",

        "app/src/main/res/values/strings.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <string name="app_name">$appName</string>
            </resources>
        """.trimIndent() + "\n",

        "app/src/main/java/$pkgPath/MainActivity.java" to """
            package $packageName;

            import android.app.Activity;
            import android.os.Bundle;
            import android.view.Gravity;
            import android.widget.Button;
            import android.widget.LinearLayout;
            import android.widget.TextView;

            public class MainActivity extends Activity {
                private int count = 0;

                @Override
                protected void onCreate(Bundle savedInstanceState) {
                    super.onCreate(savedInstanceState);
                    LinearLayout layout = new LinearLayout(this);
                    layout.setOrientation(LinearLayout.VERTICAL);
                    layout.setGravity(Gravity.CENTER);
                    layout.setPadding(48, 48, 48, 48);

                    TextView title = new TextView(this);
                    title.setText("$appName");
                    title.setTextSize(24f);
                    layout.addView(title);

                    TextView counter = new TextView(this);
                    counter.setText("Clicks: 0");
                    counter.setTextSize(18f);
                    layout.addView(counter);

                    Button btn = new Button(this);
                    btn.setText("Tap Me");
                    btn.setOnClickListener(v -> {
                        count++;
                        counter.setText("Clicks: " + count);
                    });
                    layout.addView(btn);

                    setContentView(layout);
                }
            }
        """.trimIndent() + "\n"
    )
}
}res")
                                                    display = res
                                                    expression = ""
                                                }
                                                "+", "-", "×", "÷" -> {
                                                    expression = "$display $key "
                                                    display = "0"
                                                }
                                                else -> display = if (display == "0") key else display + key
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(64.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (key in listOf("+", "-", "×", "÷", "=")) Color(0xFF2563EB) else Color(0xFF1E293B)
                                        )
                                    ) {
                                        Text(key, fontSize = 22.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        """.trimIndent() + "\n"
        return base
    }

    private fun javaStarter(
        appName: String,
        packageName: String,
        pkgPath: String,
        minSdk: Int,
        targetSdk: Int,
        compileSdk: Int
    ): Map<String, String> = mapOf(
        "settings.gradle.kts" to """
            rootProject.name = "${appName.replace("\"", "")}"
            include(":app")
        """.trimIndent() + "\n",

        "build.gradle.kts" to """
            plugins {
                id("com.android.application") version "8.5.2" apply false
            }
        """.trimIndent() + "\n",

        "app/build.gradle.kts" to """
            plugins {
                id("com.android.application")
            }

            android {
                namespace = "$packageName"
                compileSdk = $compileSdk

                defaultConfig {
                    applicationId = "$packageName"
                    minSdk = $minSdk
                    targetSdk = $targetSdk
                    versionCode = 1
                    versionName = "1.0.0"
                }

                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17
                }
            }
        """.trimIndent() + "\n",

        "app/src/main/AndroidManifest.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="$packageName">
                <application
                    android:allowBackup="true"
                    android:label="@string/app_name"
                    android:theme="@android:style/Theme.Material.Light.NoActionBar">
                    <activity
                        android:name=".MainActivity"
                        android:exported="true">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN" />
                            <category android:name="android.intent.category.LAUNCHER" />
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
        """.trimIndent() + "\n",

        "app/src/main/res/values/strings.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <string name="app_name">$appName</string>
            </resources>
        """.trimIndent() + "\n",

        "app/src/main/java/$pkgPath/MainActivity.java" to """
            package $packageName;

            import android.app.Activity;
            import android.os.Bundle;
            import android.view.Gravity;
            import android.widget.Button;
            import android.widget.LinearLayout;
            import android.widget.TextView;

            public class MainActivity extends Activity {
                private int count = 0;

                @Override
                protected void onCreate(Bundle savedInstanceState) {
                    super.onCreate(savedInstanceState);
                    LinearLayout layout = new LinearLayout(this);
                    layout.setOrientation(LinearLayout.VERTICAL);
                    layout.setGravity(Gravity.CENTER);
                    layout.setPadding(48, 48, 48, 48);

                    TextView title = new TextView(this);
                    title.setText("$appName");
                    title.setTextSize(24f);
                    layout.addView(title);

                    TextView counter = new TextView(this);
                    counter.setText("Clicks: 0");
                    counter.setTextSize(18f);
                    layout.addView(counter);

                    Button btn = new Button(this);
                    btn.setText("Tap Me");
                    btn.setOnClickListener(v -> {
                        count++;
                        counter.setText("Clicks: " + count);
                    });
                    layout.addView(btn);

                    setContentView(layout);
                }
            }
        """.trimIndent() + "\n"
    )
}
}expression${'
                                                    val res = evaluate(full)
                                                    history.add("$full = $res")
                                                    display = res
                                                    expression = ""
                                                }
                                                "+", "-", "×", "÷" -> {
                                                    expression = "$display $key "
                                                    display = "0"
                                                }
                                                else -> display = if (display == "0") key else display + key
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(64.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (key in listOf("+", "-", "×", "÷", "=")) Color(0xFF2563EB) else Color(0xFF1E293B)
                                        )
                                    ) {
                                        Text(key, fontSize = 22.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        """.trimIndent() + "\n"
        return base
    }

    private fun javaStarter(
        appName: String,
        packageName: String,
        pkgPath: String,
        minSdk: Int,
        targetSdk: Int,
        compileSdk: Int
    ): Map<String, String> = mapOf(
        "settings.gradle.kts" to """
            rootProject.name = "${appName.replace("\"", "")}"
            include(":app")
        """.trimIndent() + "\n",

        "build.gradle.kts" to """
            plugins {
                id("com.android.application") version "8.5.2" apply false
            }
        """.trimIndent() + "\n",

        "app/build.gradle.kts" to """
            plugins {
                id("com.android.application")
            }

            android {
                namespace = "$packageName"
                compileSdk = $compileSdk

                defaultConfig {
                    applicationId = "$packageName"
                    minSdk = $minSdk
                    targetSdk = $targetSdk
                    versionCode = 1
                    versionName = "1.0.0"
                }

                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17
                }
            }
        """.trimIndent() + "\n",

        "app/src/main/AndroidManifest.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="$packageName">
                <application
                    android:allowBackup="true"
                    android:label="@string/app_name"
                    android:theme="@android:style/Theme.Material.Light.NoActionBar">
                    <activity
                        android:name=".MainActivity"
                        android:exported="true">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN" />
                            <category android:name="android.intent.category.LAUNCHER" />
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
        """.trimIndent() + "\n",

        "app/src/main/res/values/strings.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <string name="app_name">$appName</string>
            </resources>
        """.trimIndent() + "\n",

        "app/src/main/java/$pkgPath/MainActivity.java" to """
            package $packageName;

            import android.app.Activity;
            import android.os.Bundle;
            import android.view.Gravity;
            import android.widget.Button;
            import android.widget.LinearLayout;
            import android.widget.TextView;

            public class MainActivity extends Activity {
                private int count = 0;

                @Override
                protected void onCreate(Bundle savedInstanceState) {
                    super.onCreate(savedInstanceState);
                    LinearLayout layout = new LinearLayout(this);
                    layout.setOrientation(LinearLayout.VERTICAL);
                    layout.setGravity(Gravity.CENTER);
                    layout.setPadding(48, 48, 48, 48);

                    TextView title = new TextView(this);
                    title.setText("$appName");
                    title.setTextSize(24f);
                    layout.addView(title);

                    TextView counter = new TextView(this);
                    counter.setText("Clicks: 0");
                    counter.setTextSize(18f);
                    layout.addView(counter);

                    Button btn = new Button(this);
                    btn.setText("Tap Me");
                    btn.setOnClickListener(v -> {
                        count++;
                        counter.setText("Clicks: " + count);
                    });
                    layout.addView(btn);

                    setContentView(layout);
                }
            }
        """.trimIndent() + "\n"
    )
}
}display"
                                                    val res = evaluate(full)
                                                    history.add("$full = $res")
                                                    display = res
                                                    expression = ""
                                                }
                                                "+", "-", "×", "÷" -> {
                                                    expression = "$display $key "
                                                    display = "0"
                                                }
                                                else -> display = if (display == "0") key else display + key
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(64.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (key in listOf("+", "-", "×", "÷", "=")) Color(0xFF2563EB) else Color(0xFF1E293B)
                                        )
                                    ) {
                                        Text(key, fontSize = 22.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        """.trimIndent() + "\n"
        return base
    }

    private fun javaStarter(
        appName: String,
        packageName: String,
        pkgPath: String,
        minSdk: Int,
        targetSdk: Int,
        compileSdk: Int
    ): Map<String, String> = mapOf(
        "settings.gradle.kts" to """
            rootProject.name = "${appName.replace("\"", "")}"
            include(":app")
        """.trimIndent() + "\n",

        "build.gradle.kts" to """
            plugins {
                id("com.android.application") version "8.5.2" apply false
            }
        """.trimIndent() + "\n",

        "app/build.gradle.kts" to """
            plugins {
                id("com.android.application")
            }

            android {
                namespace = "$packageName"
                compileSdk = $compileSdk

                defaultConfig {
                    applicationId = "$packageName"
                    minSdk = $minSdk
                    targetSdk = $targetSdk
                    versionCode = 1
                    versionName = "1.0.0"
                }

                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17
                }
            }
        """.trimIndent() + "\n",

        "app/src/main/AndroidManifest.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="$packageName">
                <application
                    android:allowBackup="true"
                    android:label="@string/app_name"
                    android:theme="@android:style/Theme.Material.Light.NoActionBar">
                    <activity
                        android:name=".MainActivity"
                        android:exported="true">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN" />
                            <category android:name="android.intent.category.LAUNCHER" />
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
        """.trimIndent() + "\n",

        "app/src/main/res/values/strings.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <string name="app_name">$appName</string>
            </resources>
        """.trimIndent() + "\n",

        "app/src/main/java/$pkgPath/MainActivity.java" to """
            package $packageName;

            import android.app.Activity;
            import android.os.Bundle;
            import android.view.Gravity;
            import android.widget.Button;
            import android.widget.LinearLayout;
            import android.widget.TextView;

            public class MainActivity extends Activity {
                private int count = 0;

                @Override
                protected void onCreate(Bundle savedInstanceState) {
                    super.onCreate(savedInstanceState);
                    LinearLayout layout = new LinearLayout(this);
                    layout.setOrientation(LinearLayout.VERTICAL);
                    layout.setGravity(Gravity.CENTER);
                    layout.setPadding(48, 48, 48, 48);

                    TextView title = new TextView(this);
                    title.setText("$appName");
                    title.setTextSize(24f);
                    layout.addView(title);

                    TextView counter = new TextView(this);
                    counter.setText("Clicks: 0");
                    counter.setTextSize(18f);
                    layout.addView(counter);

                    Button btn = new Button(this);
                    btn.setText("Tap Me");
                    btn.setOnClickListener(v -> {
                        count++;
                        counter.setText("Clicks: " + count);
                    });
                    layout.addView(btn);

                    setContentView(layout);
                }
            }
        """.trimIndent() + "\n"
    )
}
}key "
                                                    display = "0"
                                                }
                                                else -> display = if (display == "0") key else display + key
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(64.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (key in listOf("+", "-", "×", "÷", "=")) Color(0xFF2563EB) else Color(0xFF1E293B)
                                        )
                                    ) {
                                        Text(key, fontSize = 22.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        """.trimIndent() + "\n"
        return base
    }

    private fun javaStarter(
        appName: String,
        packageName: String,
        pkgPath: String,
        minSdk: Int,
        targetSdk: Int,
        compileSdk: Int
    ): Map<String, String> = mapOf(
        "settings.gradle.kts" to """
            rootProject.name = "${appName.replace("\"", "")}"
            include(":app")
        """.trimIndent() + "\n",

        "build.gradle.kts" to """
            plugins {
                id("com.android.application") version "8.5.2" apply false
            }
        """.trimIndent() + "\n",

        "app/build.gradle.kts" to """
            plugins {
                id("com.android.application")
            }

            android {
                namespace = "$packageName"
                compileSdk = $compileSdk

                defaultConfig {
                    applicationId = "$packageName"
                    minSdk = $minSdk
                    targetSdk = $targetSdk
                    versionCode = 1
                    versionName = "1.0.0"
                }

                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17
                }
            }
        """.trimIndent() + "\n",

        "app/src/main/AndroidManifest.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="$packageName">
                <application
                    android:allowBackup="true"
                    android:label="@string/app_name"
                    android:theme="@android:style/Theme.Material.Light.NoActionBar">
                    <activity
                        android:name=".MainActivity"
                        android:exported="true">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN" />
                            <category android:name="android.intent.category.LAUNCHER" />
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
        """.trimIndent() + "\n",

        "app/src/main/res/values/strings.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <string name="app_name">$appName</string>
            </resources>
        """.trimIndent() + "\n",

        "app/src/main/java/$pkgPath/MainActivity.java" to """
            package $packageName;

            import android.app.Activity;
            import android.os.Bundle;
            import android.view.Gravity;
            import android.widget.Button;
            import android.widget.LinearLayout;
            import android.widget.TextView;

            public class MainActivity extends Activity {
                private int count = 0;

                @Override
                protected void onCreate(Bundle savedInstanceState) {
                    super.onCreate(savedInstanceState);
                    LinearLayout layout = new LinearLayout(this);
                    layout.setOrientation(LinearLayout.VERTICAL);
                    layout.setGravity(Gravity.CENTER);
                    layout.setPadding(48, 48, 48, 48);

                    TextView title = new TextView(this);
                    title.setText("$appName");
                    title.setTextSize(24f);
                    layout.addView(title);

                    TextView counter = new TextView(this);
                    counter.setText("Clicks: 0");
                    counter.setTextSize(18f);
                    layout.addView(counter);

                    Button btn = new Button(this);
                    btn.setText("Tap Me");
                    btn.setOnClickListener(v -> {
                        count++;
                        counter.setText("Clicks: " + count);
                    });
                    layout.addView(btn);

                    setContentView(layout);
                }
            }
        """.trimIndent() + "\n"
    )
}
}expression${'
                                                    val res = evaluate(full)
                                                    history.add("$full = $res")
                                                    display = res
                                                    expression = ""
                                                }
                                                "+", "-", "×", "÷" -> {
                                                    expression = "$display $key "
                                                    display = "0"
                                                }
                                                else -> display = if (display == "0") key else display + key
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(64.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (key in listOf("+", "-", "×", "÷", "=")) Color(0xFF2563EB) else Color(0xFF1E293B)
                                        )
                                    ) {
                                        Text(key, fontSize = 22.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        """.trimIndent() + "\n"
        return base
    }

    private fun javaStarter(
        appName: String,
        packageName: String,
        pkgPath: String,
        minSdk: Int,
        targetSdk: Int,
        compileSdk: Int
    ): Map<String, String> = mapOf(
        "settings.gradle.kts" to """
            rootProject.name = "${appName.replace("\"", "")}"
            include(":app")
        """.trimIndent() + "\n",

        "build.gradle.kts" to """
            plugins {
                id("com.android.application") version "8.5.2" apply false
            }
        """.trimIndent() + "\n",

        "app/build.gradle.kts" to """
            plugins {
                id("com.android.application")
            }

            android {
                namespace = "$packageName"
                compileSdk = $compileSdk

                defaultConfig {
                    applicationId = "$packageName"
                    minSdk = $minSdk
                    targetSdk = $targetSdk
                    versionCode = 1
                    versionName = "1.0.0"
                }

                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17
                }
            }
        """.trimIndent() + "\n",

        "app/src/main/AndroidManifest.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="$packageName">
                <application
                    android:allowBackup="true"
                    android:label="@string/app_name"
                    android:theme="@android:style/Theme.Material.Light.NoActionBar">
                    <activity
                        android:name=".MainActivity"
                        android:exported="true">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN" />
                            <category android:name="android.intent.category.LAUNCHER" />
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
        """.trimIndent() + "\n",

        "app/src/main/res/values/strings.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <string name="app_name">$appName</string>
            </resources>
        """.trimIndent() + "\n",

        "app/src/main/java/$pkgPath/MainActivity.java" to """
            package $packageName;

            import android.app.Activity;
            import android.os.Bundle;
            import android.view.Gravity;
            import android.widget.Button;
            import android.widget.LinearLayout;
            import android.widget.TextView;

            public class MainActivity extends Activity {
                private int count = 0;

                @Override
                protected void onCreate(Bundle savedInstanceState) {
                    super.onCreate(savedInstanceState);
                    LinearLayout layout = new LinearLayout(this);
                    layout.setOrientation(LinearLayout.VERTICAL);
                    layout.setGravity(Gravity.CENTER);
                    layout.setPadding(48, 48, 48, 48);

                    TextView title = new TextView(this);
                    title.setText("$appName");
                    title.setTextSize(24f);
                    layout.addView(title);

                    TextView counter = new TextView(this);
                    counter.setText("Clicks: 0");
                    counter.setTextSize(18f);
                    layout.addView(counter);

                    Button btn = new Button(this);
                    btn.setText("Tap Me");
                    btn.setOnClickListener(v -> {
                        count++;
                        counter.setText("Clicks: " + count);
                    });
                    layout.addView(btn);

                    setContentView(layout);
                }
            }
        """.trimIndent() + "\n"
    )
}
}display"
                                                    val res = evaluate(full)
                                                    history.add("$full = $res")
                                                    display = res
                                                    expression = ""
                                                }
                                                "+", "-", "×", "÷" -> {
                                                    expression = "$display $key "
                                                    display = "0"
                                                }
                                                else -> display = if (display == "0") key else display + key
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(64.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (key in listOf("+", "-", "×", "÷", "=")) Color(0xFF2563EB) else Color(0xFF1E293B)
                                        )
                                    ) {
                                        Text(key, fontSize = 22.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        """.trimIndent() + "\n"
        return base
    }

    private fun javaStarter(
        appName: String,
        packageName: String,
        pkgPath: String,
        minSdk: Int,
        targetSdk: Int,
        compileSdk: Int
    ): Map<String, String> = mapOf(
        "settings.gradle.kts" to """
            rootProject.name = "${appName.replace("\"", "")}"
            include(":app")
        """.trimIndent() + "\n",

        "build.gradle.kts" to """
            plugins {
                id("com.android.application") version "8.5.2" apply false
            }
        """.trimIndent() + "\n",

        "app/build.gradle.kts" to """
            plugins {
                id("com.android.application")
            }

            android {
                namespace = "$packageName"
                compileSdk = $compileSdk

                defaultConfig {
                    applicationId = "$packageName"
                    minSdk = $minSdk
                    targetSdk = $targetSdk
                    versionCode = 1
                    versionName = "1.0.0"
                }

                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17
                }
            }
        """.trimIndent() + "\n",

        "app/src/main/AndroidManifest.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="$packageName">
                <application
                    android:allowBackup="true"
                    android:label="@string/app_name"
                    android:theme="@android:style/Theme.Material.Light.NoActionBar">
                    <activity
                        android:name=".MainActivity"
                        android:exported="true">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN" />
                            <category android:name="android.intent.category.LAUNCHER" />
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
        """.trimIndent() + "\n",

        "app/src/main/res/values/strings.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <string name="app_name">$appName</string>
            </resources>
        """.trimIndent() + "\n",

        "app/src/main/java/$pkgPath/MainActivity.java" to """
            package $packageName;

            import android.app.Activity;
            import android.os.Bundle;
            import android.view.Gravity;
            import android.widget.Button;
            import android.widget.LinearLayout;
            import android.widget.TextView;

            public class MainActivity extends Activity {
                private int count = 0;

                @Override
                protected void onCreate(Bundle savedInstanceState) {
                    super.onCreate(savedInstanceState);
                    LinearLayout layout = new LinearLayout(this);
                    layout.setOrientation(LinearLayout.VERTICAL);
                    layout.setGravity(Gravity.CENTER);
                    layout.setPadding(48, 48, 48, 48);

                    TextView title = new TextView(this);
                    title.setText("$appName");
                    title.setTextSize(24f);
                    layout.addView(title);

                    TextView counter = new TextView(this);
                    counter.setText("Clicks: 0");
                    counter.setTextSize(18f);
                    layout.addView(counter);

                    Button btn = new Button(this);
                    btn.setText("Tap Me");
                    btn.setOnClickListener(v -> {
                        count++;
                        counter.setText("Clicks: " + count);
                    });
                    layout.addView(btn);

                    setContentView(layout);
                }
            }
        """.trimIndent() + "\n"
    )
}
}full = ${'
                                                    display = res
                                                    expression = ""
                                                }
                                                "+", "-", "×", "÷" -> {
                                                    expression = "$display $key "
                                                    display = "0"
                                                }
                                                else -> display = if (display == "0") key else display + key
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(64.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (key in listOf("+", "-", "×", "÷", "=")) Color(0xFF2563EB) else Color(0xFF1E293B)
                                        )
                                    ) {
                                        Text(key, fontSize = 22.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        """.trimIndent() + "\n"
        return base
    }

    private fun javaStarter(
        appName: String,
        packageName: String,
        pkgPath: String,
        minSdk: Int,
        targetSdk: Int,
        compileSdk: Int
    ): Map<String, String> = mapOf(
        "settings.gradle.kts" to """
            rootProject.name = "${appName.replace("\"", "")}"
            include(":app")
        """.trimIndent() + "\n",

        "build.gradle.kts" to """
            plugins {
                id("com.android.application") version "8.5.2" apply false
            }
        """.trimIndent() + "\n",

        "app/build.gradle.kts" to """
            plugins {
                id("com.android.application")
            }

            android {
                namespace = "$packageName"
                compileSdk = $compileSdk

                defaultConfig {
                    applicationId = "$packageName"
                    minSdk = $minSdk
                    targetSdk = $targetSdk
                    versionCode = 1
                    versionName = "1.0.0"
                }

                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17
                }
            }
        """.trimIndent() + "\n",

        "app/src/main/AndroidManifest.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="$packageName">
                <application
                    android:allowBackup="true"
                    android:label="@string/app_name"
                    android:theme="@android:style/Theme.Material.Light.NoActionBar">
                    <activity
                        android:name=".MainActivity"
                        android:exported="true">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN" />
                            <category android:name="android.intent.category.LAUNCHER" />
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
        """.trimIndent() + "\n",

        "app/src/main/res/values/strings.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <string name="app_name">$appName</string>
            </resources>
        """.trimIndent() + "\n",

        "app/src/main/java/$pkgPath/MainActivity.java" to """
            package $packageName;

            import android.app.Activity;
            import android.os.Bundle;
            import android.view.Gravity;
            import android.widget.Button;
            import android.widget.LinearLayout;
            import android.widget.TextView;

            public class MainActivity extends Activity {
                private int count = 0;

                @Override
                protected void onCreate(Bundle savedInstanceState) {
                    super.onCreate(savedInstanceState);
                    LinearLayout layout = new LinearLayout(this);
                    layout.setOrientation(LinearLayout.VERTICAL);
                    layout.setGravity(Gravity.CENTER);
                    layout.setPadding(48, 48, 48, 48);

                    TextView title = new TextView(this);
                    title.setText("$appName");
                    title.setTextSize(24f);
                    layout.addView(title);

                    TextView counter = new TextView(this);
                    counter.setText("Clicks: 0");
                    counter.setTextSize(18f);
                    layout.addView(counter);

                    Button btn = new Button(this);
                    btn.setText("Tap Me");
                    btn.setOnClickListener(v -> {
                        count++;
                        counter.setText("Clicks: " + count);
                    });
                    layout.addView(btn);

                    setContentView(layout);
                }
            }
        """.trimIndent() + "\n"
    )
}
}expression${'
                                                    val res = evaluate(full)
                                                    history.add("$full = $res")
                                                    display = res
                                                    expression = ""
                                                }
                                                "+", "-", "×", "÷" -> {
                                                    expression = "$display $key "
                                                    display = "0"
                                                }
                                                else -> display = if (display == "0") key else display + key
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(64.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (key in listOf("+", "-", "×", "÷", "=")) Color(0xFF2563EB) else Color(0xFF1E293B)
                                        )
                                    ) {
                                        Text(key, fontSize = 22.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        """.trimIndent() + "\n"
        return base
    }

    private fun javaStarter(
        appName: String,
        packageName: String,
        pkgPath: String,
        minSdk: Int,
        targetSdk: Int,
        compileSdk: Int
    ): Map<String, String> = mapOf(
        "settings.gradle.kts" to """
            rootProject.name = "${appName.replace("\"", "")}"
            include(":app")
        """.trimIndent() + "\n",

        "build.gradle.kts" to """
            plugins {
                id("com.android.application") version "8.5.2" apply false
            }
        """.trimIndent() + "\n",

        "app/build.gradle.kts" to """
            plugins {
                id("com.android.application")
            }

            android {
                namespace = "$packageName"
                compileSdk = $compileSdk

                defaultConfig {
                    applicationId = "$packageName"
                    minSdk = $minSdk
                    targetSdk = $targetSdk
                    versionCode = 1
                    versionName = "1.0.0"
                }

                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17
                }
            }
        """.trimIndent() + "\n",

        "app/src/main/AndroidManifest.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="$packageName">
                <application
                    android:allowBackup="true"
                    android:label="@string/app_name"
                    android:theme="@android:style/Theme.Material.Light.NoActionBar">
                    <activity
                        android:name=".MainActivity"
                        android:exported="true">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN" />
                            <category android:name="android.intent.category.LAUNCHER" />
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
        """.trimIndent() + "\n",

        "app/src/main/res/values/strings.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <string name="app_name">$appName</string>
            </resources>
        """.trimIndent() + "\n",

        "app/src/main/java/$pkgPath/MainActivity.java" to """
            package $packageName;

            import android.app.Activity;
            import android.os.Bundle;
            import android.view.Gravity;
            import android.widget.Button;
            import android.widget.LinearLayout;
            import android.widget.TextView;

            public class MainActivity extends Activity {
                private int count = 0;

                @Override
                protected void onCreate(Bundle savedInstanceState) {
                    super.onCreate(savedInstanceState);
                    LinearLayout layout = new LinearLayout(this);
                    layout.setOrientation(LinearLayout.VERTICAL);
                    layout.setGravity(Gravity.CENTER);
                    layout.setPadding(48, 48, 48, 48);

                    TextView title = new TextView(this);
                    title.setText("$appName");
                    title.setTextSize(24f);
                    layout.addView(title);

                    TextView counter = new TextView(this);
                    counter.setText("Clicks: 0");
                    counter.setTextSize(18f);
                    layout.addView(counter);

                    Button btn = new Button(this);
                    btn.setText("Tap Me");
                    btn.setOnClickListener(v -> {
                        count++;
                        counter.setText("Clicks: " + count);
                    });
                    layout.addView(btn);

                    setContentView(layout);
                }
            }
        """.trimIndent() + "\n"
    )
}
}display"
                                                    val res = evaluate(full)
                                                    history.add("$full = $res")
                                                    display = res
                                                    expression = ""
                                                }
                                                "+", "-", "×", "÷" -> {
                                                    expression = "$display $key "
                                                    display = "0"
                                                }
                                                else -> display = if (display == "0") key else display + key
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(64.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (key in listOf("+", "-", "×", "÷", "=")) Color(0xFF2563EB) else Color(0xFF1E293B)
                                        )
                                    ) {
                                        Text(key, fontSize = 22.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        """.trimIndent() + "\n"
        return base
    }

    private fun javaStarter(
        appName: String,
        packageName: String,
        pkgPath: String,
        minSdk: Int,
        targetSdk: Int,
        compileSdk: Int
    ): Map<String, String> = mapOf(
        "settings.gradle.kts" to """
            rootProject.name = "${appName.replace("\"", "")}"
            include(":app")
        """.trimIndent() + "\n",

        "build.gradle.kts" to """
            plugins {
                id("com.android.application") version "8.5.2" apply false
            }
        """.trimIndent() + "\n",

        "app/build.gradle.kts" to """
            plugins {
                id("com.android.application")
            }

            android {
                namespace = "$packageName"
                compileSdk = $compileSdk

                defaultConfig {
                    applicationId = "$packageName"
                    minSdk = $minSdk
                    targetSdk = $targetSdk
                    versionCode = 1
                    versionName = "1.0.0"
                }

                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17
                }
            }
        """.trimIndent() + "\n",

        "app/src/main/AndroidManifest.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="$packageName">
                <application
                    android:allowBackup="true"
                    android:label="@string/app_name"
                    android:theme="@android:style/Theme.Material.Light.NoActionBar">
                    <activity
                        android:name=".MainActivity"
                        android:exported="true">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN" />
                            <category android:name="android.intent.category.LAUNCHER" />
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
        """.trimIndent() + "\n",

        "app/src/main/res/values/strings.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <string name="app_name">$appName</string>
            </resources>
        """.trimIndent() + "\n",

        "app/src/main/java/$pkgPath/MainActivity.java" to """
            package $packageName;

            import android.app.Activity;
            import android.os.Bundle;
            import android.view.Gravity;
            import android.widget.Button;
            import android.widget.LinearLayout;
            import android.widget.TextView;

            public class MainActivity extends Activity {
                private int count = 0;

                @Override
                protected void onCreate(Bundle savedInstanceState) {
                    super.onCreate(savedInstanceState);
                    LinearLayout layout = new LinearLayout(this);
                    layout.setOrientation(LinearLayout.VERTICAL);
                    layout.setGravity(Gravity.CENTER);
                    layout.setPadding(48, 48, 48, 48);

                    TextView title = new TextView(this);
                    title.setText("$appName");
                    title.setTextSize(24f);
                    layout.addView(title);

                    TextView counter = new TextView(this);
                    counter.setText("Clicks: 0");
                    counter.setTextSize(18f);
                    layout.addView(counter);

                    Button btn = new Button(this);
                    btn.setText("Tap Me");
                    btn.setOnClickListener(v -> {
                        count++;
                        counter.setText("Clicks: " + count);
                    });
                    layout.addView(btn);

                    setContentView(layout);
                }
            }
        """.trimIndent() + "\n"
    )
}
}res")
                                                    display = res
                                                    expression = ""
                                                }
                                                "+", "-", "×", "÷" -> {
                                                    expression = "$display $key "
                                                    display = "0"
                                                }
                                                else -> display = if (display == "0") key else display + key
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(64.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (key in listOf("+", "-", "×", "÷", "=")) Color(0xFF2563EB) else Color(0xFF1E293B)
                                        )
                                    ) {
                                        Text(key, fontSize = 22.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        """.trimIndent() + "\n"
        return base
    }

    private fun javaStarter(
        appName: String,
        packageName: String,
        pkgPath: String,
        minSdk: Int,
        targetSdk: Int,
        compileSdk: Int
    ): Map<String, String> = mapOf(
        "settings.gradle.kts" to """
            rootProject.name = "${appName.replace("\"", "")}"
            include(":app")
        """.trimIndent() + "\n",

        "build.gradle.kts" to """
            plugins {
                id("com.android.application") version "8.5.2" apply false
            }
        """.trimIndent() + "\n",

        "app/build.gradle.kts" to """
            plugins {
                id("com.android.application")
            }

            android {
                namespace = "$packageName"
                compileSdk = $compileSdk

                defaultConfig {
                    applicationId = "$packageName"
                    minSdk = $minSdk
                    targetSdk = $targetSdk
                    versionCode = 1
                    versionName = "1.0.0"
                }

                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17
                }
            }
        """.trimIndent() + "\n",

        "app/src/main/AndroidManifest.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="$packageName">
                <application
                    android:allowBackup="true"
                    android:label="@string/app_name"
                    android:theme="@android:style/Theme.Material.Light.NoActionBar">
                    <activity
                        android:name=".MainActivity"
                        android:exported="true">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN" />
                            <category android:name="android.intent.category.LAUNCHER" />
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
        """.trimIndent() + "\n",

        "app/src/main/res/values/strings.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <string name="app_name">$appName</string>
            </resources>
        """.trimIndent() + "\n",

        "app/src/main/java/$pkgPath/MainActivity.java" to """
            package $packageName;

            import android.app.Activity;
            import android.os.Bundle;
            import android.view.Gravity;
            import android.widget.Button;
            import android.widget.LinearLayout;
            import android.widget.TextView;

            public class MainActivity extends Activity {
                private int count = 0;

                @Override
                protected void onCreate(Bundle savedInstanceState) {
                    super.onCreate(savedInstanceState);
                    LinearLayout layout = new LinearLayout(this);
                    layout.setOrientation(LinearLayout.VERTICAL);
                    layout.setGravity(Gravity.CENTER);
                    layout.setPadding(48, 48, 48, 48);

                    TextView title = new TextView(this);
                    title.setText("$appName");
                    title.setTextSize(24f);
                    layout.addView(title);

                    TextView counter = new TextView(this);
                    counter.setText("Clicks: 0");
                    counter.setTextSize(18f);
                    layout.addView(counter);

                    Button btn = new Button(this);
                    btn.setText("Tap Me");
                    btn.setOnClickListener(v -> {
                        count++;
                        counter.setText("Clicks: " + count);
                    });
                    layout.addView(btn);

                    setContentView(layout);
                }
            }
        """.trimIndent() + "\n"
    )
}
}expression${'
                                                    val res = evaluate(full)
                                                    history.add("$full = $res")
                                                    display = res
                                                    expression = ""
                                                }
                                                "+", "-", "×", "÷" -> {
                                                    expression = "$display $key "
                                                    display = "0"
                                                }
                                                else -> display = if (display == "0") key else display + key
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(64.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (key in listOf("+", "-", "×", "÷", "=")) Color(0xFF2563EB) else Color(0xFF1E293B)
                                        )
                                    ) {
                                        Text(key, fontSize = 22.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        """.trimIndent() + "\n"
        return base
    }

    private fun javaStarter(
        appName: String,
        packageName: String,
        pkgPath: String,
        minSdk: Int,
        targetSdk: Int,
        compileSdk: Int
    ): Map<String, String> = mapOf(
        "settings.gradle.kts" to """
            rootProject.name = "${appName.replace("\"", "")}"
            include(":app")
        """.trimIndent() + "\n",

        "build.gradle.kts" to """
            plugins {
                id("com.android.application") version "8.5.2" apply false
            }
        """.trimIndent() + "\n",

        "app/build.gradle.kts" to """
            plugins {
                id("com.android.application")
            }

            android {
                namespace = "$packageName"
                compileSdk = $compileSdk

                defaultConfig {
                    applicationId = "$packageName"
                    minSdk = $minSdk
                    targetSdk = $targetSdk
                    versionCode = 1
                    versionName = "1.0.0"
                }

                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17
                }
            }
        """.trimIndent() + "\n",

        "app/src/main/AndroidManifest.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="$packageName">
                <application
                    android:allowBackup="true"
                    android:label="@string/app_name"
                    android:theme="@android:style/Theme.Material.Light.NoActionBar">
                    <activity
                        android:name=".MainActivity"
                        android:exported="true">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN" />
                            <category android:name="android.intent.category.LAUNCHER" />
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
        """.trimIndent() + "\n",

        "app/src/main/res/values/strings.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <string name="app_name">$appName</string>
            </resources>
        """.trimIndent() + "\n",

        "app/src/main/java/$pkgPath/MainActivity.java" to """
            package $packageName;

            import android.app.Activity;
            import android.os.Bundle;
            import android.view.Gravity;
            import android.widget.Button;
            import android.widget.LinearLayout;
            import android.widget.TextView;

            public class MainActivity extends Activity {
                private int count = 0;

                @Override
                protected void onCreate(Bundle savedInstanceState) {
                    super.onCreate(savedInstanceState);
                    LinearLayout layout = new LinearLayout(this);
                    layout.setOrientation(LinearLayout.VERTICAL);
                    layout.setGravity(Gravity.CENTER);
                    layout.setPadding(48, 48, 48, 48);

                    TextView title = new TextView(this);
                    title.setText("$appName");
                    title.setTextSize(24f);
                    layout.addView(title);

                    TextView counter = new TextView(this);
                    counter.setText("Clicks: 0");
                    counter.setTextSize(18f);
                    layout.addView(counter);

                    Button btn = new Button(this);
                    btn.setText("Tap Me");
                    btn.setOnClickListener(v -> {
                        count++;
                        counter.setText("Clicks: " + count);
                    });
                    layout.addView(btn);

                    setContentView(layout);
                }
            }
        """.trimIndent() + "\n"
    )
}
}display"
                                                    val res = evaluate(full)
                                                    history.add("$full = $res")
                                                    display = res
                                                    expression = ""
                                                }
                                                "+", "-", "×", "÷" -> {
                                                    expression = "$display $key "
                                                    display = "0"
                                                }
                                                else -> display = if (display == "0") key else display + key
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(64.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (key in listOf("+", "-", "×", "÷", "=")) Color(0xFF2563EB) else Color(0xFF1E293B)
                                        )
                                    ) {
                                        Text(key, fontSize = 22.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        """.trimIndent() + "\n"
        return base
    }

    private fun javaStarter(
        appName: String,
        packageName: String,
        pkgPath: String,
        minSdk: Int,
        targetSdk: Int,
        compileSdk: Int
    ): Map<String, String> = mapOf(
        "settings.gradle.kts" to """
            rootProject.name = "${appName.replace("\"", "")}"
            include(":app")
        """.trimIndent() + "\n",

        "build.gradle.kts" to """
            plugins {
                id("com.android.application") version "8.5.2" apply false
            }
        """.trimIndent() + "\n",

        "app/build.gradle.kts" to """
            plugins {
                id("com.android.application")
            }

            android {
                namespace = "$packageName"
                compileSdk = $compileSdk

                defaultConfig {
                    applicationId = "$packageName"
                    minSdk = $minSdk
                    targetSdk = $targetSdk
                    versionCode = 1
                    versionName = "1.0.0"
                }

                compileOptions {
                    sourceCompatibility = JavaVersion.VERSION_17
                    targetCompatibility = JavaVersion.VERSION_17
                }
            }
        """.trimIndent() + "\n",

        "app/src/main/AndroidManifest.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android"
                package="$packageName">
                <application
                    android:allowBackup="true"
                    android:label="@string/app_name"
                    android:theme="@android:style/Theme.Material.Light.NoActionBar">
                    <activity
                        android:name=".MainActivity"
                        android:exported="true">
                        <intent-filter>
                            <action android:name="android.intent.action.MAIN" />
                            <category android:name="android.intent.category.LAUNCHER" />
                        </intent-filter>
                    </activity>
                </application>
            </manifest>
        """.trimIndent() + "\n",

        "app/src/main/res/values/strings.xml" to """
            <?xml version="1.0" encoding="utf-8"?>
            <resources>
                <string name="app_name">$appName</string>
            </resources>
        """.trimIndent() + "\n",

        "app/src/main/java/$pkgPath/MainActivity.java" to """
            package $packageName;

            import android.app.Activity;
            import android.os.Bundle;
            import android.view.Gravity;
            import android.widget.Button;
            import android.widget.LinearLayout;
            import android.widget.TextView;

            public class MainActivity extends Activity {
                private int count = 0;

                @Override
                protected void onCreate(Bundle savedInstanceState) {
                    super.onCreate(savedInstanceState);
                    LinearLayout layout = new LinearLayout(this);
                    layout.setOrientation(LinearLayout.VERTICAL);
                    layout.setGravity(Gravity.CENTER);
                    layout.setPadding(48, 48, 48, 48);

                    TextView title = new TextView(this);
                    title.setText("$appName");
                    title.setTextSize(24f);
                    layout.addView(title);

                    TextView counter = new TextView(this);
                    counter.setText("Clicks: 0");
                    counter.setTextSize(18f);
                    layout.addView(counter);

                    Button btn = new Button(this);
                    btn.setText("Tap Me");
                    btn.setOnClickListener(v -> {
                        count++;
                        counter.setText("Clicks: " + count);
                    });
                    layout.addView(btn);

                    setContentView(layout);
                }
            }
        """.trimIndent() + "\n"
    )
}
