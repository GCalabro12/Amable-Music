package club.practicaintegral.music;

import android.Manifest;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ContentValues;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import org.json.JSONObject;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Amable Music para Android: la web https://amable-music.web.app en una ventana propia, más un servicio de música
 * (MusicService) que mantiene vivo el audio con la pantalla apagada y pone los botones ⏮ ⏯ ⏭ en la notificación.
 * La web se actualiza sola: no hace falta reinstalar la app para recibir novedades.
 */
public class MainActivity extends Activity {
    static final String WEB = "https://amable-music.web.app/";
    private static final int PEDIR_ARCHIVO = 41;

    static MainActivity instancia;

    private FrameLayout raiz;
    private WebView web;
    private View vistaCompleta;
    private WebChromeClient.CustomViewCallback avisoCompleta;
    private ValueCallback<Uri[]> selector;
    volatile boolean sonando = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        instancia = this;

        raiz = new FrameLayout(this);
        web = new WebView(this);
        raiz.addView(web, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(raiz);

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setAllowFileAccess(false);
        s.setSupportMultipleWindows(false);

        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(true);
        cookies.setAcceptThirdPartyCookies(web, true);   // los reproductores de YouTube, Spotify y Suno

        web.addJavascriptInterface(new Puente(), "AndroidMusic");

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                if (vistaCompleta != null) { callback.onCustomViewHidden(); return; }
                vistaCompleta = view;
                avisoCompleta = callback;
                raiz.addView(view, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
                web.setVisibility(View.GONE);
                getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
            }

            @Override
            public void onHideCustomView() {
                cerrarPantallaCompleta();
            }

            @Override
            public boolean onShowFileChooser(WebView w, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (selector != null) selector.onReceiveValue(null);
                selector = callback;
                try {
                    startActivityForResult(params.createIntent(), PEDIR_ARCHIVO);
                } catch (ActivityNotFoundException e) {
                    selector = null;
                    return false;
                }
                return true;
            }
        });

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                if (!req.isForMainFrame()) return false;
                Uri u = req.getUrl();
                String host = u.getHost() == null ? "" : u.getHost();
                if (host.equals("amable-music.web.app") || host.equals("mi-reproductor-web.web.app") || "file".equals(u.getScheme())) return false;
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, u));   // los demás enlaces, en el navegador
                } catch (Exception ignorar) { }
                return true;
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest req, WebResourceError err) {
                if (req.isForMainFrame()) view.loadUrl("file:///android_asset/sin-conexion.html");
            }
        });

        web.loadUrl(WEB);
    }

    private void cerrarPantallaCompleta() {
        if (vistaCompleta == null) return;
        raiz.removeView(vistaCompleta);
        vistaCompleta = null;
        web.setVisibility(View.VISIBLE);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
        if (avisoCompleta != null) avisoCompleta.onCustomViewHidden();
        avisoCompleta = null;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == PEDIR_ARCHIVO) {
            if (selector != null) selector.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(resultCode, data));
            selector = null;
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    @Override
    protected void onPause() {
        // Si suena música, el WebView NO se pausa: así el audio sigue con la pantalla apagada o en otra app.
        if (!sonando) web.onPause();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        if (vistaCompleta != null) { cerrarPantallaCompleta(); return; }
        if (web.canGoBack()) web.goBack();
        else moveTaskToBack(true);   // no se cierra: la música sigue
    }

    @Override
    protected void onDestroy() {
        if (instancia == this) instancia = null;
        MusicService.parar(getApplicationContext());
        web.destroy();
        super.onDestroy();
    }

    /** Lo usa el servicio cuando se pulsa un botón de la notificación: se lo pasa a la web. */
    static void ctl(final String accion) {
        final MainActivity a = instancia;
        if (a == null || a.web == null) return;
        a.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                a.web.evaluateJavascript("window.nativoCtl && window.nativoCtl('" + accion + "')", null);
            }
        });
    }

    /** Lo que la web puede pedirle a la app (window.AndroidMusic). */
    private class Puente {
        @JavascriptInterface
        public boolean esNativa() {
            return true;
        }

        /** La web avisa de qué suena y si está en marcha: la app mantiene la notificación y el servicio. */
        @JavascriptInterface
        public void estado(String titulo, boolean suena) {
            sonando = suena;
            MusicService.actualizar(getApplicationContext(), titulo == null ? "" : titulo, suena);
        }

        /** Entrar con Google con el selector de cuentas de Android; la vuelta llega a window.googleNativo(token, error). */
        @JavascriptInterface
        public void entrarGoogle(String clientId) {
            runOnUiThread(() -> Google.entrar(MainActivity.this, clientId, (token, error) ->
                runOnUiThread(() -> web.evaluateJavascript("window.googleNativo && window.googleNativo("
                    + JSONObject.quote(token) + "," + JSONObject.quote(error) + ")", null))));
        }

        /** Versión de esta app de Android (la web la enseña en la pantalla de entrar). */
        @JavascriptInterface
        public String version() {
            try { return MainActivity.this.getPackageManager().getPackageInfo(MainActivity.this.getPackageName(), 0).versionName; }
            catch (Exception e) { return "?"; }
        }

        /** Abre un enlace en Brave (que sigue reproduciendo YouTube de fondo). Devuelve "ok", "sin-brave" (abierto con otro) o "error". */
        @JavascriptInterface
        public String abrirEnBrave(String url) {
            Uri u = Uri.parse(url);
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, u).setPackage("com.brave.browser").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                return "ok";
            } catch (ActivityNotFoundException e) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, u).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    return "sin-brave";
                } catch (Exception e2) {
                    return "error";
                }
            }
        }

        /** navigator.share no funciona en el WebView: se abre el menú de compartir de Android. */
        @JavascriptInterface
        public void compartir(String texto) {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT, texto);
            Intent elegir = Intent.createChooser(i, "Compartir");
            elegir.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(elegir);
        }

        /** Guarda la copia de seguridad en la carpeta Descargas. Devuelve "" si va bien, o el motivo del fallo. */
        @JavascriptInterface
        public String guardarArchivo(String nombre, String contenido) {
            if (Build.VERSION.SDK_INT < 29) return "Esta versión de Android no deja guardar desde la app. Usa Android 10 o más.";
            try {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.MediaColumns.DISPLAY_NAME, nombre);
                cv.put(MediaStore.MediaColumns.MIME_TYPE, "application/json");
                cv.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                if (uri == null) return "No se pudo crear el archivo.";
                try (OutputStream o = getContentResolver().openOutputStream(uri)) {
                    o.write(contenido.getBytes(StandardCharsets.UTF_8));
                }
                return "";
            } catch (Exception e) {
                return String.valueOf(e.getMessage());
            }
        }
    }
}
