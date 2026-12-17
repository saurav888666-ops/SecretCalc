package com.example.secretcalc

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.widget.*
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.io.FileOutputStream
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec

class MainActivity : Activity() {
    private lateinit var display: TextView
    private var expression = ""
    private val vaultCode = "0508"
    private val requestImport = 41
    private val alias = "SecretCalcVaultKey"
    private val vaultDir by lazy { File(filesDir, "vault").apply { mkdirs() } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showCalculator()
    }

    private fun base(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(Color.rgb(250, 250, 250))
        setPadding(18, 18, 18, 18)
    }

    private fun showCalculator() {
        val root = base()
        display = TextView(this).apply {
            text = if (expression.isEmpty()) "0" else expression
            textSize = 38f; gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setTextColor(Color.BLACK); typeface = Typeface.DEFAULT
            setPadding(8, 30, 8, 30)
        }
        root.addView(display, LinearLayout.LayoutParams(-1, 0, 1f))
        val rows = listOf(
            listOf("AC", "( )", "%", "÷"),
            listOf("7", "8", "9", "×"),
            listOf("4", "5", "6", "−"),
            listOf("1", "2", "3", "+"),
            listOf("±", "0", ".", "=")
        )
        rows.forEach { row ->
            val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.forEach { label ->
                val b = Button(this).apply {
                    text = label; textSize = 20f
                    setOnClickListener { press(label) }
                }
                line.addView(b, LinearLayout.LayoutParams(0, 68, 1f).apply { setMargins(3, 3, 3, 3) })
            }
            root.addView(line)
        }
        setContentView(root)
    }

    private fun press(key: String) {
        if (key == "AC") expression = ""
        else if (key == "=") {
            if (expression == vaultCode) { expression = ""; showVault(); return }
            expression = try { calculate(expression).toString() } catch (_: Exception) { "Error" }
        } else if (key == "±") {
            if (expression.isNotEmpty()) expression = if (expression.startsWith("-")) expression.drop(1) else "-$expression"
        } else {
            if (expression == "Error") expression = ""
            expression += when (key) { "÷" -> "/"; "×" -> "*"; "−" -> "-"; else -> key }
        }
        display.text = if (expression.isEmpty()) "0" else expression
    }

    // Recursive-descent arithmetic parser with normal operator precedence.
    private fun calculate(input: String): Double {
        val parser = ExpressionParser(input.replace("×", "*").replace("÷", "/").replace("−", "-").replace(" ", ""))
        val result = parser.parse()
        if (!result.isFinite()) throw ArithmeticException("Invalid result")
        return result
    }

    private class ExpressionParser(private val s: String) {
        private var i = 0
        fun parse(): Double { val v = sum(); if (i != s.length) error("Unexpected input"); return v }
        private fun sum(): Double { var v = product(); while (i < s.length && (s[i] == '+' || s[i] == '-')) { val op=s[i++]; val r=product(); v=if(op=='+') v+r else v-r }; return v }
        private fun product(): Double { var v = factor(); while (i < s.length && (s[i] == '*' || s[i] == '/')) { val op=s[i++]; val r=factor(); v=if(op=='*') v*r else v/r }; return v }
        private fun factor(): Double {
            if (i >= s.length) error("Value expected")
            if (s[i] == '+') { i++; return factor() }
            if (s[i] == '-') { i++; return -factor() }
            if (s[i] == '(') { i++; val v=sum(); if (i >= s.length || s[i] != ')') error("Missing )"); i++; return v }
            val start=i; while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
            if (start == i) error("Number expected")
            return s.substring(start, i).toDouble()
        }
    }

    private fun showVault() {
        val root = base()
        val header = TextView(this).apply { text="Private vault"; textSize=27f; setTextColor(Color.BLACK); setPadding(4,12,4,16) }
        root.addView(header)
        val note = TextView(this).apply { text="Files are encrypted on this device. Imported originals are not deleted."; textSize=13f; setTextColor(Color.DKGRAY) }
        root.addView(note)
        val add = Button(this).apply { text="＋  Add files"; setOnClickListener {
            val intent=Intent(Intent.ACTION_OPEN_DOCUMENT).apply { type="*/*"; addCategory(Intent.CATEGORY_OPENABLE); putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true) }
            startActivityForResult(intent, requestImport)
        } }
        root.addView(add)
        val scroll=ScrollView(this); val list=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        val files=vaultDir.listFiles()?.sortedBy { it.name } ?: emptyList()
        if(files.isEmpty()) list.addView(TextView(this).apply { text="Your vault is empty."; textSize=16f; setPadding(8,24,8,8); setTextColor(Color.DKGRAY) })
        files.forEach { file ->
            val row=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL }
            val name=TextView(this).apply { text=file.name.removeSuffix(".vault"); textSize=15f; setTextColor(Color.BLACK); setPadding(8,12,8,12) }
            row.addView(name, LinearLayout.LayoutParams(0,-2,1f))
            val del=Button(this).apply { text="Delete"; setOnClickListener { file.delete(); showVault() } }
            row.addView(del); list.addView(row)
            val divider=View(this).apply { setBackgroundColor(Color.LTGRAY) }; list.addView(divider, LinearLayout.LayoutParams(-1,1))
        }
        scroll.addView(list); root.addView(scroll, LinearLayout.LayoutParams(-1,0,1f))
        root.addView(Button(this).apply { text="Back to calculator"; setOnClickListener { expression=""; showCalculator() } })
        setContentView(root)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if(requestCode!=requestImport || resultCode!=RESULT_OK || data==null) return
        try {
            val uris= mutableListOf<Uri>()
            data.clipData?.let { clip -> for(i in 0 until clip.itemCount) uris.add(clip.getItemAt(i).uri) }
            if(uris.isEmpty()) data.data?.let { uris.add(it) }
            uris.forEach { uri ->
                val name=queryName(uri).replace(Regex("[^A-Za-z0-9._ -]"), "_").ifBlank { "file_${System.currentTimeMillis()}" }
                val target=File(vaultDir, "${System.currentTimeMillis()}_$name.vault")
                encryptInto(uri, target)
            }
            Toast.makeText(this,"Imported ${uris.size} file(s)",Toast.LENGTH_SHORT).show(); showVault()
        } catch(e:Exception) { Toast.makeText(this,"Import failed: ${e.message}",Toast.LENGTH_LONG).show(); showVault() }
    }

    private fun queryName(uri: Uri): String {
        var name="file"
        contentResolver.query(uri,arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),null,null,null)?.use { c -> if(c.moveToFirst()) name=c.getString(0) ?: name }
        return name
    }

    private fun getKey(): java.security.Key {
        val ks=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        if(ks.containsAlias(alias)) return ks.getKey(alias,null)
        val kg=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore")
        kg.init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setRandomizedEncryptionRequired(true).build())
        return kg.generateKey()
    }

    private fun encryptInto(uri: Uri, outFile: File) {
        val cipher=Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.ENCRYPT_MODE,getKey())
        FileOutputStream(outFile).use { out -> out.write(cipher.iv); val cos=javax.crypto.CipherOutputStream(out,cipher); contentResolver.openInputStream(uri)!!.use { input -> input.copyTo(cos) }; cos.close() }
    }
}
