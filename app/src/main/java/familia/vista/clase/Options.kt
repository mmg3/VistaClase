package familia.vista.clase

import android.app.*
import android.content.*
import android.net.Uri
import android.text.InputType
import android.util.*
import android.widget.*
import java.security.*
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlin.concurrent.thread

class Options(private val a: Activity) {
    private val prefs = a.getSharedPreferences("options",0)
    private val email get() = prefs.getString("mail","").orEmpty()
    private val telegram get() = prefs.getBoolean("telegram",false)
    private fun notify(s: String) = Toast.makeText(a,s,Toast.LENGTH_LONG).show()
    fun enabled() = telegram || email.isNotEmpty()
    fun status() = if (!enabled()) "Solo local · Envíos desactivados" else
        "Envío manual · " + listOfNotNull(if (telegram) "Telegram" else null,if (email.isNotEmpty()) "Correo" else null).joinToString(" y ")

    private fun secret(title: String) = EditText(a).apply {
        hint = title
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
    }
    private fun derive(pass: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pass.toCharArray(),salt,600000,256)
        return try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded }
        finally { spec.clearPassword() }
    }
    private fun compute(job: () -> ByteArray, done: (ByteArray) -> Unit) {
        notify("Procesando contraseña…")
        thread {
            val data = runCatching(job).getOrNull()
            a.runOnUiThread {
                if (!a.isFinishing && !a.isDestroyed) {
                    if (data == null) notify("No se pudo procesar la contraseña.") else done(data)
                }
            }
        }
    }
    private fun allow(next: () -> Unit) {
        val saved = prefs.getString("key",null) ?: return next()
        val field = secret("Contraseña familiar")
        AlertDialog.Builder(a).setTitle("Acceso familiar").setView(field)
            .setNegativeButton("Cancelar",null).setPositiveButton("Continuar") { _,_ ->
                val pass = field.text.toString()
                val key = Base64.decode(saved,Base64.NO_WRAP)
                compute({ derive(pass,key.copyOf(16)) }) {
                    if (MessageDigest.isEqual(it,key.copyOfRange(16,key.size))) next()
                    else notify("Contraseña incorrecta.")
                }
            }.show()
    }

    fun open(refresh: () -> Unit) = allow {
        val box = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setPadding(40,10,40,10) }
        val mail = EditText(a).apply {
            hint = "Correo opcional"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            setText(email)
        }
        val tg = CheckBox(a).apply { text = "Compartir por Telegram"; isChecked = telegram }
        val pass = secret("Nueva contraseña opcional")
        val repeat = secret("Repetir contraseña")
        val clear = CheckBox(a).apply { text = "Quitar contraseña"; isEnabled = prefs.contains("key") }
        box.addView(TextView(a).apply { text = "Deja el correo vacío para desactivarlo. Los envíos requieren confirmación. La contraseña protege ajustes y envíos. Déjala vacía para conservar la actual." })
        listOf(mail,tg,pass,repeat,clear).forEach { box.addView(it) }
        val dialog = AlertDialog.Builder(a).setTitle("Configuración").setView(ScrollView(a).apply { addView(box) })
            .setPositiveButton("Guardar",null).setNegativeButton("Cancelar",null).show()
        dialog.getButton(-1).setOnClickListener {
            val address = mail.text.toString().trim()
            val password = pass.text.toString()
            if (address.isNotEmpty() && !Patterns.EMAIL_ADDRESS.matcher(address).matches()) {
                mail.error = "Correo inválido"
                return@setOnClickListener
            }
            if (password != repeat.text.toString() || (password.isNotEmpty() && (password.length < 10 || clear.isChecked))) {
                notify("Usa al menos 10 caracteres, repite la clave y desmarca Quitar contraseña.")
                return@setOnClickListener
            }
            val editor = prefs.edit().putString("mail",address).putBoolean("telegram",tg.isChecked)
            if (clear.isChecked) editor.remove("key")
            dialog.dismiss()
            if (password.isEmpty()) { editor.apply(); refresh() }
            else {
                val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
                compute({ derive(password,salt) }) {
                    editor.putString("key",Base64.encodeToString(salt+it,Base64.NO_WRAP)).apply()
                    refresh()
                }
            }
        }
    }

    fun share(report: String) = allow {
        val preview = AlertDialog.Builder(a).setTitle("Revisar resumen").setMessage(report).setNegativeButton("Cancelar",null)
        if (email.isNotEmpty()) preview.setPositiveButton("Correo") { _,_ ->
            launch(Intent(Intent.ACTION_SENDTO,Uri.parse("mailto:"+Uri.encode(email,"@")+"?subject=Vista%20Clase&body="+Uri.encode(report))))
        }
        if (telegram) preview.setNeutralButton("Telegram") { _,_ ->
            launch(Intent(Intent.ACTION_SEND).setType("text/plain").setPackage("org.telegram.messenger").putExtra(Intent.EXTRA_TEXT,report))
        }
        preview.show()
        Unit
    }
    private fun launch(intent: Intent) {
        try { a.startActivity(intent) }
        catch (_: ActivityNotFoundException) { notify("Instala la aplicación correspondiente para compartir.") }
    }
}
