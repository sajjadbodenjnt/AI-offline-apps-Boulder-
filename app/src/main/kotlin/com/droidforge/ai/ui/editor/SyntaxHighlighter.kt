package com.droidforge.ai.ui.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

enum class CodeLanguage(val label: String) {
    KOTLIN("Kotlin"),
    JAVA("Java"),
    XML("XML"),
    CPP("C++"),
    GRADLE("Gradle"),
    HTML("HTML"),
    CSS("CSS"),
    JAVASCRIPT("JavaScript"),
    JSON("JSON"),
    PYTHON("Python"),
    MARKDOWN("Markdown"),
    PLAIN("Plain Text");

    companion object {
        fun fromFileName(name: String): CodeLanguage {
            val lower = name.lowercase()
            return when {
                lower.endsWith(".kt") -> KOTLIN
                lower.endsWith(".kts") || lower.endsWith(".gradle") -> GRADLE
                lower.endsWith(".java") -> JAVA
                lower.endsWith(".xml") -> XML
                lower.endsWith(".cpp") || lower.endsWith(".cc") || lower.endsWith(".c") || lower.endsWith(".h") || lower.endsWith(".hpp") -> CPP
                lower.endsWith(".html") || lower.endsWith(".htm") -> HTML
                lower.endsWith(".css") -> CSS
                lower.endsWith(".js") || lower.endsWith(".ts") || lower.endsWith(".jsx") || lower.endsWith(".tsx") -> JAVASCRIPT
                lower.endsWith(".json") -> JSON
                lower.endsWith(".py") -> PYTHON
                lower.endsWith(".md") -> MARKDOWN
                else -> PLAIN
            }
        }
    }
}

class SyntaxHighlightTransformation(
    private val language: CodeLanguage
) : VisualTransformation {

    override fun filter(text: AnnotatedString): TransformedText {
        return TransformedText(highlight(text.text, language), OffsetMapping.Identity)
    }

    companion object {
        private val KEYWORD_COLOR = Color(0xFFC084FC)
        private val TYPE_COLOR = Color(0xFF38BDF8)
        private val STRING_COLOR = Color(0xFF4ADE80)
        private val COMMENT_COLOR = Color(0xFF64748B)
        private val NUMBER_COLOR = Color(0xFFFBBF24)
        private val TAG_COLOR = Color(0xFF60A5FA)

        private val CODE_KEYWORDS = setOf(
            "package", "import", "class", "interface", "object", "fun", "val", "var",
            "override", "private", "public", "internal", "protected", "return", "if",
            "else", "when", "for", "while", "try", "catch", "finally", "suspend", "data",
            "enum", "sealed", "true", "false", "null", "void", "int", "long", "boolean",
            "double", "float", "new", "static", "final", "const", "function", "let",
            "export", "def", "async", "await", "include", "plugins", "android", "dependencies",
            "implementation", "namespace", "defaultConfig"
        )

        private val STRING_REGEX = Regex("""("(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*')""")
        private val COMMENT_REGEX = Regex("""(//[^\n]*|/\*[\s\S]*?\*/|#[^\n]*|<!--[\s\S]*?-->)""")
        private val NUMBER_REGEX = Regex("""\b\d+(?:\.\d+)?[fFlLuU]?\b""")
        private val WORD_REGEX = Regex("""\b[A-Za-z_][A-Za-z0-9_]*\b""")
        private val XML_TAG_REGEX = Regex("""</?[A-Za-z0-9_.:-]+|/?>""")

        fun highlight(source: String, language: CodeLanguage): AnnotatedString {
            if (source.length > 80_000 || language == CodeLanguage.PLAIN) {
                return AnnotatedString(source)
            }
            return buildAnnotatedString {
                append(source)
                if (language == CodeLanguage.XML || language == CodeLanguage.HTML) {
                    XML_TAG_REGEX.findAll(source).forEach { m ->
                        addStyle(SpanStyle(color = TAG_COLOR, fontWeight = FontWeight.Medium), m.range.first, m.range.last + 1)
                    }
                } else {
                    WORD_REGEX.findAll(source).forEach { m ->
                        val w = m.value
                        when {
                            w in CODE_KEYWORDS -> addStyle(SpanStyle(color = KEYWORD_COLOR, fontWeight = FontWeight.Medium), m.range.first, m.range.last + 1)
                            w.first().isUpperCase() -> addStyle(SpanStyle(color = TYPE_COLOR), m.range.first, m.range.last + 1)
                        }
                    }
                    NUMBER_REGEX.findAll(source).forEach { m ->
                        addStyle(SpanStyle(color = NUMBER_COLOR), m.range.first, m.range.last + 1)
                    }
                }
                STRING_REGEX.findAll(source).forEach { m ->
                    addStyle(SpanStyle(color = STRING_COLOR), m.range.first, m.range.last + 1)
                }
                COMMENT_REGEX.findAll(source).forEach { m ->
                    addStyle(SpanStyle(color = COMMENT_COLOR), m.range.first, m.range.last + 1)
                }
            }
        }
    }
}
