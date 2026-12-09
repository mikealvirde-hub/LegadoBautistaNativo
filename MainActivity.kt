package mx.alvirde.legadobautista

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.webkit.WebViewAssetLoader
import java.io.File

/**
 * Legado Bautista — aplicación nativa Android (Kotlin).
 * Muestra el contenido (Biblia, Himnario, Artículos, Historia, UNFBMM...) desde los
 * archivos guardados dentro del APK, por lo que funciona sin internet.
 * Los datos del usuario se guardan en el almacenamiento del dispositivo (IndexedDB).
 */
class MainActivity : AppCompatActivity() {

    companion object {
        private const val ASSET_HOST = "appassets.androidplatform.net"
        private const val START_URL = "https://$ASSET_HOST/assets/index.html"
        private var renderGoneCount = 0

        // Botón "Atrás": cierra lectores, vuelve a Mi Perfil y, al final, sale de la app
        private const val BACK_JS = """
            (function(){
              var vis=function(id){var e=document.getElementById(id);return !!e&&e.style.display==='block';};
              if(vis('hymnReader')){showHymnBrowse();return 'ok';}
              if(vis('unfReader')){showUnfList();return 'ok';}
              var a=document.querySelector('.tab-btn.active');
              if(a&&a.dataset.tab!=='perfil'){switchTab('perfil');return 'ok';}
              return 'exit';
            })()
        """
    }

    private lateinit var webView: WebView
    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private var pendingBackupText: String? = null

    // Selector de archivos (importar respaldo)
    private val fileChooser =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val uris = WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
            filePathCallback?.onReceiveValue(uris)
            filePathCallback = null
        }

    // Guardar respaldo (exportar .json)
    private val createDocument =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            val text = pendingBackupText
            pendingBackupText = null
            if (uri != null && text != null) {
                try {
                    contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                    toast("Respaldo guardado")
                } catch (e: Exception) {
                    toast("No se pudo guardar el respaldo")
                }
            }
        }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        installCrashLogger()
        super.onCreate(savedInstanceState)

        webView = WebView(this)
        setContentView(webView)
        showLastCrashIfAny()

        val assetLoader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        val s = webView.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        s.allowFileAccess = false
        s.allowContentAccess = false
        s.setSupportZoom(false)
        s.builtInZoomControls = false
        s.cacheMode = WebSettings.LOAD_DEFAULT

        webView.addJavascriptInterface(NativeBridge(), "AndroidNative")

        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                val url = request?.url ?: return null
                return assetLoader.shouldInterceptRequest(url)
            }

            override fun onRenderProcessGone(
                view: WebView?,
                detail: RenderProcessGoneDetail?
            ): Boolean {
                writeCrashNote("El visor web se detuvo (posible falta de memoria). Fallo interno: ${detail?.didCrash()}")
                runOnUiThread {
                    renderGoneCount++
                    if (renderGoneCount > 2) {
                        finish()
                    } else {
                        toast("El visor se reinició")
                        recreate()
                    }
                }
                return true
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val url = request?.url ?: return false
                if (url.host == ASSET_HOST) {
                    val path = url.path ?: ""
                    if (path.endsWith(".pdf", ignoreCase = true)) {
                        openPdf(path.removePrefix("/assets/"))
                        return true
                    }
                    return false
                }
                openExternal(url)
                return true
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                this@MainActivity.filePathCallback?.onReceiveValue(null)
                this@MainActivity.filePathCallback = filePathCallback
                return try {
                    fileChooser.launch(fileChooserParams!!.createIntent())
                    true
                } catch (e: Exception) {
                    this@MainActivity.filePathCallback = null
                    false
                }
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                webView.evaluateJavascript(BACK_JS) { r ->
                    if (r != "\"ok\"") finish()
                }
            }
        })

        webView.loadUrl(START_URL)
    }

    private fun installCrashLogger() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            writeCrashNote(Log.getStackTraceString(error))
            previous?.uncaughtException(thread, error)
        }
    }

    private fun writeCrashNote(text: String) {
        try {
            File(filesDir, "ultimo_error.txt").writeText(text)
        } catch (e: Exception) {
            // sin permiso o sin espacio: se ignora
        }
    }

    /** Si la app se cerró antes, muestra el motivo para poder copiarlo y enviarlo. */
    private fun showLastCrashIfAny() {
        try {
            val f = File(filesDir, "ultimo_error.txt")
            if (!f.exists()) return
            val txt = f.readText().take(3500)
            f.delete()
            AlertDialog.Builder(this)
                .setTitle("La app se cerró antes")
                .setMessage(txt)
                .setPositiveButton("Copiar") { _, _ ->
                    val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("error", txt))
                    toast("Error copiado")
                }
                .setNegativeButton("Cerrar", null)
                .show()
        } catch (e: Exception) {
            // no bloquear el inicio por esto
        }
    }

    override fun onResume() {
        super.onResume()
        webView.onResume()
    }

    override fun onPause() {
        webView.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.destroy()
        super.onDestroy()
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    private fun openExternal(uri: Uri) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (e: ActivityNotFoundException) {
            toast("No hay una aplicación para abrir este enlace")
        }
    }

    /** Abre un PDF incluido en la app con el lector de PDF del teléfono. */
    private fun openPdf(assetName: String) {
        try {
            val dir = File(cacheDir, "pdfs").apply { mkdirs() }
            val out = File(dir, assetName)
            if (!out.exists()) {
                assets.open(assetName).use { input -> out.outputStream().use { input.copyTo(it) } }
            }
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", out)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            toast("Instala un lector de PDF para abrir este archivo")
        } catch (e: Exception) {
            toast("No se pudo abrir el PDF")
        }
    }

    /** Funciones nativas que la página puede llamar como AndroidNative.xxx() */
    inner class NativeBridge {
        @JavascriptInterface
        fun saveFile(filename: String, text: String) {
            runOnUiThread {
                pendingBackupText = text
                try {
                    createDocument.launch(filename)
                } catch (e: Exception) {
                    toast("No se pudo abrir el selector de archivos")
                }
            }
        }
    }
}
