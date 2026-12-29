package club.practicaintegral.music;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

/**
 * Servicio de música: mientras suena algo (o hay una canción en pausa), Android lo trata como app en primer plano.
 * Así no corta el audio al apagar la pantalla, y en la notificación salen el título y los botones ⏮ ⏯ ⏭ ✕.
 * La música la reproduce la web; este servicio solo la mantiene viva y le manda los botones (MainActivity.ctl).
 */
public class MusicService extends Service {
    private static final String CANAL = "musica";
    private static final int ID = 7;
    static volatile boolean enMarcha = false;

    private String titulo = "";
    private boolean suena = false;
    private boolean primerPlano = false;
    private PowerManager.WakeLock bloqueo;

    /** La web dice qué suena. Un título vacío significa que ya no hay nada: el servicio se para. */
    static void actualizar(Context c, String titulo, boolean suena) {
        if (titulo.isEmpty() && !enMarcha) return;
        Intent i = new Intent(c, MusicService.class).setAction("estado").putExtra("titulo", titulo).putExtra("suena", suena);
        try {
            if (!enMarcha) c.startForegroundService(i);
            else c.startService(i);
        } catch (Exception ignorar) {
            // En segundo plano y sin servicio en marcha, Android no deja arrancarlo: se arrancará al volver a la app.
        }
    }

    static void parar(Context c) {
        try {
            c.stopService(new Intent(c, MusicService.class));
        } catch (Exception ignorar) { }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        enMarcha = true;
        NotificationChannel canal = new NotificationChannel(CANAL, "Música", NotificationManager.IMPORTANCE_LOW);
        canal.setShowBadge(false);
        getSystemService(NotificationManager.class).createNotificationChannel(canal);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String accion = intent == null ? "" : String.valueOf(intent.getAction());

        // Android exige llamar a startForeground enseguida cuando nos arrancan con startForegroundService
        if (!primerPlano) ponerPrimerPlano();

        if ("estado".equals(accion)) {
            titulo = intent.getStringExtra("titulo") == null ? "" : intent.getStringExtra("titulo");
            suena = intent.getBooleanExtra("suena", false);
            if (titulo.isEmpty()) { terminar(); return START_NOT_STICKY; }
            ajustarBloqueo();
            getSystemService(NotificationManager.class).notify(ID, construir());
        } else if ("prev".equals(accion) || "play".equals(accion) || "next".equals(accion)) {
            if (MainActivity.instancia == null) { terminar(); return START_NOT_STICKY; }
            MainActivity.ctl(accion);
        } else if ("cerrar".equals(accion)) {
            MainActivity.ctl("pause");
            terminar();
            return START_NOT_STICKY;
        }
        return START_NOT_STICKY;
    }

    private void ponerPrimerPlano() {
        Notification n = construir();
        if (Build.VERSION.SDK_INT >= 29) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        else startForeground(ID, n);
        primerPlano = true;
    }

    private void terminar() {
        soltarBloqueo();
        stopForeground(STOP_FOREGROUND_REMOVE);
        primerPlano = false;
        stopSelf();
    }

    private void ajustarBloqueo() {
        if (suena) {
            if (bloqueo == null) {
                PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
                bloqueo = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "AmableMusic:audio");
            }
            bloqueo.acquire(15 * 60 * 1000L);   // se renueva con cada aviso de la web
        } else {
            soltarBloqueo();
        }
    }

    private void soltarBloqueo() {
        if (bloqueo != null && bloqueo.isHeld()) bloqueo.release();
    }

    private Notification.Action boton(int icono, String texto, String accion) {
        PendingIntent pi = PendingIntent.getService(this, accion.hashCode(),
                new Intent(this, MusicService.class).setAction(accion),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Action.Builder(Icon.createWithResource(this, icono), texto, pi).build();
    }

    private Notification construir() {
        PendingIntent abrir = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this, CANAL)
                .setSmallIcon(R.drawable.ic_stat_music)
                .setContentTitle(titulo.isEmpty() ? "Amable Music" : titulo)
                .setContentText(titulo.isEmpty() ? "" : "Amable Music")
                .setContentIntent(abrir)
                .setOngoing(true)
                .setShowWhen(false)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .addAction(boton(R.drawable.ic_prev, "Anterior", "prev"))
                .addAction(boton(suena ? R.drawable.ic_pause : R.drawable.ic_play, suena ? "Pausa" : "Play", "play"))
                .addAction(boton(R.drawable.ic_next, "Siguiente", "next"))
                .addAction(boton(R.drawable.ic_close, "Cerrar", "cerrar"))
                .setStyle(new Notification.MediaStyle().setShowActionsInCompactView(0, 1, 2))
                .build();
    }

    @Override
    public void onDestroy() {
        soltarBloqueo();
        enMarcha = false;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
