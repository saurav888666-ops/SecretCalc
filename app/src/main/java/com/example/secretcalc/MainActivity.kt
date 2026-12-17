
package com.example.secretcalc

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.widget.*
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.io.FileOutputStream
import java.math.BigDecimal
import java.security.Key
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.CipherOutputStream
import javax.crypto.KeyGenerator

class MainActivity : Activity() {

    private lateinit var display: TextView

    private var expression = ""

    private val vaultCode = "0508"
    private val requestImport = 41
    private val alias = "SecretCalcVaultKey"

    private val vaultDir by lazy {
        File(filesDir, "vault").apply { mkdirs() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showCalculator()
    }

    // MAIN BACKGROUND

    private fun base(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(250, 250, 250))
            setPadding(14, 14, 14, 14)
        }
    }

    // CALCULATOR UI

    private fun showCalculator() {

        val root = base()

        display = TextView(this).apply {
            text = if (expression.isEmpty()) "0" else expression
            textSize = 42f
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setTextColor(Color.BLACK)
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            setPadding(12, 20, 12, 20)
            maxLines = 2
        }

        root.addView(
            display,
            LinearLayout.LayoutParams(
                -1, 0, 1f
            )
        )

        val keypad = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val rows = listOf(
            listOf("AC", "( )", "%", "⌫"),
            listOf("7", "8", "9", "÷"),
            listOf("4", "5", "6", "×"),
            listOf("1", "2", "3", "−"),
            listOf("±", "0", ".", "+"),
            listOf("", "=", "", "")
        )

        rows.forEach { row ->

            val line = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }

            row.forEach { label ->

                val button = TextView(this).apply {

                    text = label
                    textSize = 23f
                    gravity = Gravity.CENTER
                    setTextColor(Color.BLACK)
                    typeface = Typeface.DEFAULT
                    isClickable = true
                    isFocusable = true

                    val bgColor = when {
                        label == "=" ->
                            Color.rgb(100, 149, 237)

                        label in listOf("÷", "×", "−", "+") ->
                            Color.rgb(220, 230, 250)

                        label in listOf("AC", "⌫", "%", "( )", "±") ->
                            Color.rgb(220, 220, 220)

                        else ->
                            Color.rgb(240, 240, 240)
                    }

                    background = GradientDrawable().apply {
                        setColor(bgColor)
                        cornerRadius = 14f
                    }

                    if (label.isNotEmpty()) {
                        setOnClickListener {
                            press(label)
                        }
                    }
                }

                line.addView(
                    button,
                    LinearLayout.LayoutParams(
                        0, 0, 1f
                    ).apply {
                        setMargins(4, 5, 4, 5)
                    }
                )
            }

            keypad.addView(
                line,
                LinearLayout.LayoutParams(
                    -1, 0, 1f
                )
            )
        }

        root.addView(
            keypad,
            LinearLayout.LayoutParams(
                -1, 0, 2.3f
            )
        )

        setContentView(root)
    }

    // BUTTON INPUT

    private fun press(key: String) {

        if (key == "AC") {
            expression = ""
        }

        else if (key == "⌫") {
            if (expression.isNotEmpty()) {
                expression = expression.dropLast(1)
            }
        }

        else if (key == "=") {

            if (expression == vaultCode) {
                expression = ""
                showVault()
                return
            }

            if (expression.isNotEmpty()) {
                expression = try {
                    formatResult(calculate(expression))
                } catch (e: Exception) {
                    "Error"
                }
            }
        }

        else if (key == "±") {
            toggleSign()
        }

        else if (key == "( )") {
            insertParenthesis()
        }

        else if (key == "%") {
            if (expression.isNotEmpty() &&
                expression.last().isDigit() ||
                expression.isNotEmpty() && expression.last() == ')'
            ) {
                expression += "%"
            }
        }

        else if (key == ".") {

            if (expression.isEmpty() ||
                expression.last() in "+-*/("
            ) {
                expression += "0."
            } else {
                val lastNumber = expression
                    .takeLastWhile {
                        it.isDigit() || it == '.'
                    }

                if (!lastNumber.contains(".")) {
                    expression += "."
                }
            }
        }

        else {

            if (expression == "Error") {
                expression = ""
            }

            val value = when (key) {
                "÷" -> "/"
                "×" -> "*"
                "−" -> "-"
                else -> key
            }

            if (value in listOf("+", "-", "*", "/")) {

                if (expression.isEmpty()) {
                    if (value == "-") expression = "-"
                }

                else if (expression.last() in "+-*/") {
                    if (value == "-" && expression.last() in "*/") {
                        expression += value
                    } else {
                        expression = expression.dropLast(1) + value
                    }
                }

                else if (expression.last() != '(') {
                    expression += value
                }
            }

            else {

                if (expression.endsWith(")") ||
                    expression.endsWith("%")
                ) {
                    expression += "*"
                }

                expression += value
            }
        }

        display.text = if (expression.isEmpty()) "0" else expression
    }

    private fun toggleSign() {

        if (expression.isEmpty()) return

        expression = if (
            expression.startsWith("-(") &&
            expression.endsWith(")")
        ) {
            expression.substring(2, expression.length - 1)
        } else {
            "-($expression)"
        }
    }

    private fun insertParenthesis() {

        if (expression.isEmpty()) {
            expression += "("
            return
        }

        val open = expression.count { it == '(' }
        val close = expression.count { it == ')' }

        val last = expression.last()

        if (last in "+-*/(") {
            expression += "("
        }

        else if (open > close) {
            expression += ")"
        }

        else {
            expression += "*("
        }
    }

    // CALCULATOR RESULT FORMATTING

    private fun formatResult(value: Double): String {

        if (!value.isFinite()) return "Error"

        return BigDecimal.valueOf(value)
            .stripTrailingZeros()
            .toPlainString()
    }

    // MATHEMATICAL PARSER

    private fun calculate(input: String): Double {

        val parser = ExpressionParser(
            input.replace("×", "*")
                .replace("÷", "/")
                .replace("−", "-")
                .replace(" ", "")
        )

        val result = parser.parse()

        if (!result.isFinite()) {
            throw ArithmeticException("Invalid result")
        }

        return result
    }

    private class ExpressionParser(private val s: String) {

        private var i = 0

        fun parse(): Double {
            val value = sum()

            if (i != s.length) {
                error("Unexpected input")
            }

            return value
        }

        private fun sum(): Double {

            var value = product()

            while (
                i < s.length &&
                (s[i] == '+' || s[i] == '-')
            ) {

                val op = s[i++]
                val right = product()

                value = if (op == '+') {
                    value + right
                } else {
                    value - right
                }
            }

            return value
        }

        private fun product(): Double {

            var value = factor()

            while (
                i < s.length &&
                (s[i] == '*' || s[i] == '/')
            ) {

                val op = s[i++]
                val right = factor()

                value = if (op == '*') {
                    value * right
                } else {
                    value / right
                }
            }

            return value
        }

        private fun factor(): Double {

            if (i >= s.length) {
                error("Value expected")
            }

            if (s[i] == '+') {
                i++
                return factor()
            }

            if (s[i] == '-') {
                i++
                return -factor()
            }

            var value: Double

            if (s[i] == '(') {

                i++
                value = sum()

                if (i >= s.length || s[i] != ')') {
                    error("Missing closing parenthesis")
                }

                i++

            } else {

                val start = i

                while (
                    i < s.length &&
                    (s[i].isDigit() || s[i] == '.')
                ) {
                    i++
                }

                if (start == i) {
                    error("Number expected")
                }

                value = s.substring(start, i).toDouble()
            }

            while (i < s.length && s[i] == '%') {
                i++
                value /= 100.0
            }

            return value
        }
    }

    // PRIVATE VAULT

    private fun showVault() {

        val root = base()

        val header = TextView(this).apply {
            text = "Private Vault"
            textSize = 29f
            setTextColor(Color.BLACK)
            setPadding(4, 16, 4, 16)
        }

        root.addView(header)

        val note = TextView(this).apply {
            text = "Files are encrypted on this device.\nImported originals are not deleted."
            textSize = 14f
            setTextColor(Color.DKGRAY)
            setPadding(4, 4, 4, 16)
        }

        root.addView(note)

        val add = Button(this).apply {
            text = "＋  Add files"
            setTextColor(Color.BLACK)

            setOnClickListener {

                val intent = Intent(
                    Intent.ACTION_OPEN_DOCUMENT
                ).apply {
                    type = "*/*"
                    addCategory(Intent.CATEGORY_OPENABLE)
                    putExtra(
                        Intent.EXTRA_ALLOW_MULTIPLE,
                        true
                    )
                }

                startActivityForResult(intent, requestImport)
            }
        }

        root.addView(add)

        val scroll = ScrollView(this)

        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val files = vaultDir.listFiles()
            ?.filter { it.isFile }
            ?.sortedBy { it.name }
            ?: emptyList()

        if (files.isEmpty()) {

            list.addView(
                TextView(this).apply {
                    text = "Your vault is empty."
                    textSize = 16f
                    setTextColor(Color.DKGRAY)
                    setPadding(8, 24, 8, 8)
                }
            )
        }

        files.forEach { file ->

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            val name = TextView(this).apply {
                text = file.name
                    .removeSuffix(".vault")
                textSize = 14f
                setTextColor(Color.BLACK)
                setPadding(8, 12, 8, 12)
            }

            row.addView(
                name,
                LinearLayout.LayoutParams(0, -2, 1f)
            )

            val delete = Button(this).apply {

                text = "Delete"
                setTextColor(Color.BLACK)

                setOnClickListener {

                    file.delete()
                    showVault()
                }
            }

            row.addView(delete)
            list.addView(row)

            val divider = View(this).apply {
                setBackgroundColor(Color.LTGRAY)
            }

            list.addView(
                divider,
                LinearLayout.LayoutParams(-1, 1)
            )
        }

        scroll.addView(list)

        root.addView(
            scroll,
            LinearLayout.LayoutParams(-1, 0, 1f)
        )

        val back = Button(this).apply {

            text = "Back to calculator"
            setTextColor(Color.BLACK)

            setOnClickListener {
                expression = ""
                showCalculator()
            }
        }

        root.addView(back)

        setContentView(root)
    }

    // FILE IMPORT

    @Deprecated("Deprecated Android API, retained for compatibility")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {

        super.onActivityResult(
            requestCode,
            resultCode,
            data
        )

        if (
            requestCode != requestImport ||
            resultCode != RESULT_OK ||
            data == null
        ) return

        try {

            val uris = mutableListOf<Uri>()

            data.clipData?.let { clip ->

                for (i in 0 until clip.itemCount) {
                    uris.add(clip.getItemAt(i).uri)
                }
            }

            if (uris.isEmpty()) {
                data.data?.let { uris.add(it) }
            }

            uris.forEach { uri ->

                val name = queryName(uri)
                    .replace(
                        Regex("[^A-Za-z0-9._ -]"),
                        "_"
                    )
                    .ifBlank { "file" }

                val target = File(
                    vaultDir,
                    "${UUID.randomUUID()}_$name.vault"
                )

                encryptInto(uri, target)
            }

            Toast.makeText(
                this,
                "Imported ${uris.size} file(s)",
                Toast.LENGTH_SHORT
            ).show()

            showVault()

        } catch (e: Exception) {

            Toast.makeText(
                this,
                "Import failed: ${e.message}",
                Toast.LENGTH_LONG
            ).show()

            showVault()
        }
    }

    private fun queryName(uri: Uri): String {

        var name = "file"

        contentResolver.query(
            uri,
            arrayOf(
                android.provider.OpenableColumns.DISPLAY_NAME
            ),
            null,
            null,
            null
        )?.use { cursor ->

            if (cursor.moveToFirst()) {
                name = cursor.getString(0) ?: name
            }
        }

        return name
    }

    // ANDROID KEYSTORE ENCRYPTION

    private fun getKey(): Key {

        val keyStore = KeyStore.getInstance(
            "AndroidKeyStore"
        ).apply {
            load(null)
        }

        if (keyStore.containsAlias(alias)) {
            return keyStore.getKey(alias, null)
        }

        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            "AndroidKeyStore"
        )

        generator.init(
            KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or
                    KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(
                    KeyProperties.BLOCK_MODE_GCM
                )
                .setEncryptionPaddings(
                    KeyProperties.ENCRYPTION_PADDING_NONE
                )
                .setRandomizedEncryptionRequired(true)
                .build()
        )

        return generator.generateKey()
    }

    private fun encryptInto(
        uri: Uri,
        outFile: File
    ) {

        try {

            val cipher = Cipher.getInstance(
                "AES/GCM/NoPadding"
            )

            cipher.init(
                Cipher.ENCRYPT_MODE,
                getKey()
            )

            FileOutputStream(outFile).use { output ->

                // Store the IV at the beginning of the file.
                output.write(cipher.iv)

                CipherOutputStream(
                    output,
                    cipher
                ).use { encryptedOutput ->

                    val input = contentResolver
                        .openInputStream(uri)
                        ?: throw IllegalStateException(
                            "Cannot open selected file"
                        )

                    input.use {
                        it.copyTo(encryptedOutput)
                    }
                }
            }

        } catch (e: Exception) {

            outFile.delete()
            throw e
        }
    }
}
