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
    fun status() = if (!enabled()) "Envío manual desactivado" else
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
        val p = Daily.prefs(a)
        val old = p.getString("mode","").orEmpty()
        val box = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setPadding(36,16,36,24) }
        fun title(s: String) = box.addView(TextView(a).apply {
            text = s; textSize = 19f; setTextColor(0xff087671.toInt()); setPadding(0,30,0,10)
        })
        fun note(s: String) = box.addView(TextView(a).apply { text = s; textSize = 15f })
        fun field(h: String, value: String) = EditText(a).apply { hint=h; setText(value); isSingleLine=true }
        title("1 · Informes diarios")
        note("Comparte con la persona indicada las aplicaciones, horas y duración de uso del día anterior. Se muestra un aviso en este teléfono. Funciona aunque cierres la ventana.")
        val group = RadioGroup(a)
        val modes = listOf("","Telegram","Correo")
        modes.forEachIndexed { i,m ->
            group.addView(RadioButton(a).apply { id=100+i; text=if(i==0) "Desactivados" else m })
        }
        group.check(100+modes.indexOf(old).coerceAtLeast(0))
        box.addView(group)
        var time = p.getString("time","08:00")!!
        val clock = Button(a).apply {
            text = "Hora local aproximada · $time"
            setOnClickListener {
                val t = java.time.LocalTime.parse(time)
                TimePickerDialog(a,{ _,h,m ->
                    time = java.time.LocalTime.of(h,m).toString()
                    text = "Hora local aproximada · $time"
                },t.hour,t.minute,true).show()
            }
        }
        val help = TextView(a)
        val address = field("",p.getString("to","").orEmpty())
        val from = field("Remitente verificado en Resend",p.getString("from","").orEmpty())
        val token = secret("")
        val consent = CheckBox(a).apply {
            text="Autorizo el envío diario de la cronología al destino indicado y he informado a quien usa el teléfono."
            isChecked=old.isNotEmpty()
        }
        listOf(clock,help,address,from,token,consent).forEach { box.addView(it) }
        fun showMode() {
            val index = group.checkedRadioButtonId-100
            listOf(clock,help,address,token,consent).forEach { it.visibility=if(index==0) 8 else 0 }
            from.visibility=if(index==2) 0 else 8
            help.text=if(index==1) "Crea un bot exclusivo con @BotFather e inicia el chat con él. Usa el ID numérico de tu chat privado y el token del bot. Nunca escribas tu contraseña de Telegram."
                else "El correo automático requiere Resend, un remitente verificado y una clave API de solo envío. No uses la contraseña de tu correo."
            address.hint=if(index==1) "ID del chat privado" else "Correo de destino"
            token.hint=(if(index==1) "Token del bot" else "Clave API de Resend") + if(old==modes[index]) " · vacío conserva la actual" else ""
        }
        showMode()
        group.setOnCheckedChangeListener { _,_ ->
            address.setText(if(modes[group.checkedRadioButtonId-100]==old) p.getString("to","") else "")
            token.text.clear(); consent.isChecked=false; showMode()
        }
        title("2 · Compartir manualmente")
        note("Opcional. Abre un borrador para revisar y enviar el resumen desde este teléfono.")
        val mail = field("Correo del destinatario",email)
        val tg = CheckBox(a).apply { text = "Mostrar botón de Telegram"; isChecked = telegram }
        box.addView(mail); box.addView(tg)
        title("3 · Contraseña familiar")
        note("Solo protege los ajustes y el envío manual de Vista Clase. El historial permanece visible. Deja ambos campos vacíos para conservar la configuración actual.")
        val pass=secret("Nueva clave familiar · mínimo 10 caracteres")
        val repeat=secret("Repetir clave familiar")
        val clear=CheckBox(a).apply { text="Quitar clave familiar"; isEnabled=prefs.contains("key") }
        listOf(pass,repeat,clear).forEach { box.addView(it) }
        val dialog=AlertDialog.Builder(a).setTitle("Configuración").setView(ScrollView(a).apply { addView(box) })
            .setPositiveButton("Guardar",null).setNegativeButton("Cancelar",null).show()
        dialog.getButton(-1).setOnClickListener {
            val mode=modes[group.checkedRadioButtonId-100]
            val on=mode.isNotEmpty()
            val dest=if(on) address.text.toString().trim() else ""
            val sender=if(mode=="Correo") from.text.toString().trim() else ""
            val manual=mail.text.toString().trim()
            val password=pass.text.toString()
            val raw=token.text.toString().trim()
            fun valid(s: String)=Patterns.EMAIL_ADDRESS.matcher(s).matches()
            if (manual.isNotEmpty() && !valid(manual)) return@setOnClickListener notify("Revisa el correo manual.")
            if (password!=repeat.text.toString() || password.isNotEmpty() && (password.length<10 || clear.isChecked))
                return@setOnClickListener notify("Repite la clave familiar de al menos 10 caracteres y desmarca Quitar.")
            if (on && !consent.isChecked) return@setOnClickListener notify("Confirma la autorización del envío diario.")
            if (on && !Daily.notices(a)) return@setOnClickListener notify("Activa las notificaciones de Vista Clase antes de programar envíos.")
            if (mode=="Correo" && (!valid(dest)||!valid(sender))) return@setOnClickListener notify("Revisa el destinatario y remitente de Resend.")
            if (mode=="Telegram" && !dest.matches(Regex("[1-9][0-9]{0,18}"))) return@setOnClickListener notify("Escribe el ID numérico de tu chat privado.")
            if (on && (raw.isNotEmpty() || old!=mode || !p.contains("secret"))) {
                val pattern=if(mode=="Telegram") "[0-9]+:[A-Za-z0-9_-]{20,}" else "re_[A-Za-z0-9_-]{10,}"
                if (!raw.matches(Regex(pattern))) return@setOnClickListener notify("Revisa el token o la clave API de $mode.")
            }
            val encrypted=if(on && raw.isNotEmpty()) runCatching { Daily.protect(raw) }.getOrNull()
                ?: return@setOnClickListener notify("No se pudo proteger la credencial.") else null
            val editor=prefs.edit().putString("mail",manual).putBoolean("telegram",tg.isChecked)
            if(clear.isChecked) editor.remove("key")
            fun save() {
                editor.apply()
                val changed=old!=mode || dest!=p.getString("to","") || sender!=p.getString("from","") || encrypted!=null
                if(changed || time!=p.getString("time","")) {
                    val daily=p.edit().putString("mode",mode).putString("to",dest).putString("from",sender)
                        .putString("time",time).putLong("revision",System.currentTimeMillis()).remove("state")
                    if(!on) daily.remove("secret")
                    if(encrypted!=null) daily.putString("secret",encrypted)
                    if(changed) daily.remove("last").putString("next",java.time.LocalDate.now().minusDays(1).toString())
                    daily.apply()
                    Daily.schedule(a)
                }
                refresh()
            }
            dialog.dismiss()
            if(password.isEmpty()) save() else {
                val salt=ByteArray(16).also { SecureRandom().nextBytes(it) }
                compute({derive(password,salt)}) {
                    editor.putString("key",Base64.encodeToString(salt+it,Base64.NO_WRAP))
                    save()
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
