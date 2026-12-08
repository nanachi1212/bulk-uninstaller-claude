package app.batchuninstall;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.IBinder;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import rikka.shizuku.Shizuku;

public class UninstallService extends Service {
    static final String EXTRA_PKGS = "pkgs";
    private static final String CH = "uninstall";
    private NotificationManager nm;
    private Thread worker;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel(CH, "解除安裝進度", NotificationManager.IMPORTANCE_LOW));
        startForeground(1, note("準備中…", "", 0, 0), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
        String[] pkgs = intent == null ? null : intent.getStringArrayExtra(EXTRA_PKGS);
        // ponytail: 執行中再按一次會被忽略，要排隊再加佇列
        if (pkgs == null || (worker != null && worker.isAlive())) return START_NOT_STICKY;
        worker = new Thread(() -> run(pkgs));
        worker.start();
        return START_NOT_STICKY;
    }

    private void run(String[] pkgs) {
        List<String> failed = new ArrayList<>();
        for (int i = 0; i < pkgs.length; i++) {
            nm.notify(1, note("解除安裝中 " + (i + 1) + "/" + pkgs.length, pkgs[i], i, pkgs.length));
            String out;
            try {
                out = shell("pm", "uninstall", pkgs[i]);
            } catch (Exception e) {
                out = String.valueOf(e);
            }
            if (!out.contains("Success")) failed.add(pkgs[i] + "：" + out.trim());
        }
        stopForeground(STOP_FOREGROUND_REMOVE);
        String title = "完成：成功 " + (pkgs.length - failed.size()) + "，失敗 " + failed.size();
        nm.notify(2, note(title, String.join("\n", failed), 0, 0));
        stopSelf();
    }

    /** 透過 Shizuku 以 shell 身分執行指令，回傳 stdout+stderr。 */
    private static String shell(String... cmd) throws Exception {
        // Shizuku 13 把 newProcess 改成 private，官方建議改用 UserService；這裡只跑一行 pm，用反射最省
        Method m = Shizuku.class.getDeclaredMethod("newProcess", String[].class, String[].class, String.class);
        m.setAccessible(true);
        Process p = (Process) m.invoke(null, cmd, null, null);
        String out = read(p.getInputStream()) + read(p.getErrorStream());
        p.waitFor();
        return out;
    }

    private static String read(InputStream in) throws Exception {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        in.transferTo(bo);
        return bo.toString();
    }

    private Notification note(String title, String text, int progress, int max) {
        return new Notification.Builder(this, CH)
                .setSmallIcon(android.R.drawable.ic_menu_delete)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setProgress(max, progress, false)
                .setOnlyAlertOnce(true)
                .build();
    }

    @Override
    public IBinder onBind(Intent i) { return null; }
}
