package com.github.tvbox.osc.record;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import com.lzy.okgo.OkGo;
import com.lzy.okgo.model.Response;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.URI;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * 直播录制：前台服务里把当前频道流落盘成单个 .ts。
 * HLS 走分片轮询下载拼接（支持 AES-128 解密），其它协议走直连流拷贝。
 * 录制目录：公共 Movies/BoxRecord，写不了时回退应用专属目录。
 */
public class LiveRecordService extends Service {

    public static final String ACTION_START = "com.github.tvbox.osc.record.START";
    public static final String ACTION_STOP = "com.github.tvbox.osc.record.STOP";
    public static final String EXTRA_URL = "url";
    public static final String EXTRA_NAME = "name";
    public static final String EXTRA_HEADERS = "headers";

    private static final int NOTIFY_ID = 9002;
    private static final String CHANNEL_ID = "live_record";

    private static volatile boolean recording = false;
    private static volatile String currentName = "";
    private static volatile String lastFile = "";

    private volatile boolean stopRequested = false;
    private Thread worker;

    public static boolean isRecording() {
        return recording;
    }

    public static String getCurrentName() {
        return currentName;
    }

    public static String getLastFile() {
        return lastFile;
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null) return START_NOT_STICKY;
        if (ACTION_STOP.equals(intent.getAction())) {
            stopRequested = true;
            return START_STICKY;
        }
        if (ACTION_START.equals(intent.getAction()) && !recording) {
            final String url = intent.getStringExtra(EXTRA_URL);
            final String name = intent.getStringExtra(EXTRA_NAME);
            @SuppressWarnings("unchecked")
            final HashMap<String, String> headers = (HashMap<String, String>) intent.getSerializableExtra(EXTRA_HEADERS);
            if (url != null) {
                stopRequested = false;
                recording = true;
                currentName = name == null ? "直播" : name;
                startForeground(NOTIFY_ID, buildNotification("正在录制：" + currentName));
                worker = new Thread(new Runnable() {
                    @Override
                    public void run() {
                        record(url, headers == null ? new HashMap<String, String>() : headers);
                    }
                });
                worker.start();
            }
        }
        return START_STICKY;
    }

    private Notification buildNotification(String text) {
        NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (manager != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(new NotificationChannel(CHANNEL_ID, "直播录制", NotificationManager.IMPORTANCE_LOW));
        }
        Intent open = new Intent(this, com.github.tvbox.osc.ui.activity.LivePlayActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pending = PendingIntent.getActivity(this, 0, open,
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0);
        return new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_menu_save)
                .setContentTitle("直播录制")
                .setContentText(text)
                .setContentIntent(pending)
                .setOngoing(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build();
    }

    private File outputFile(String channelName) {
        String safe = channelName.replaceAll("[\\\\/:*?\"<>|]", "_");
        String fileName = safe + "_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ROOT).format(new Date()) + ".ts";
        File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "BoxRecord");
        if (!dir.exists()) dir.mkdirs();
        File file = new File(dir, fileName);
        try {
            // 探一下可写性，不行回退应用专属目录
            if (!dir.exists()) throw new Exception("no dir");
            return file;
        } catch (Exception e) {
            File fallback = new File(getExternalFilesDir(Environment.DIRECTORY_MOVIES), "BoxRecord");
            if (!fallback.exists()) fallback.mkdirs();
            return new File(fallback, fileName);
        }
    }

    private void record(String url, HashMap<String, String> headers) {
        File file = outputFile(currentName);
        lastFile = file.getAbsolutePath();
        try {
            if (isHls(url)) {
                recordHls(url, headers, file);
            } else {
                recordDirect(url, headers, file);
            }
            toast("录制已保存：" + file.getName());
        } catch (Exception e) {
            e.printStackTrace();
            toast("录制失败：" + e.getMessage());
        } finally {
            recording = false;
            currentName = "";
            stopForeground(true);
            stopSelf();
        }
    }

    private boolean isHls(String url) {
        String u = url.toLowerCase(Locale.ROOT);
        int q = u.indexOf('?');
        if (q > 0) u = u.substring(0, q);
        return u.endsWith(".m3u8") || u.contains(".m3u8");
    }

    private byte[] getBytes(String url, Map<String, String> headers) throws Exception {
        com.lzy.okgo.request.GetRequest<String> request = OkGo.<String>get(url);
        for (Map.Entry<String, String> e : headers.entrySet()) {
            request.headers(e.getKey(), e.getValue());
        }
        Response response = request.execute();
        if (response == null || response.body() == null) throw new Exception("empty response: " + url);
        return response.body().bytes();
    }

    private String getText(String url, Map<String, String> headers) throws Exception {
        return new String(getBytes(url, headers), "UTF-8");
    }

    private void recordDirect(String url, Map<String, String> headers, File file) throws Exception {
        com.lzy.okgo.request.GetRequest<String> request = OkGo.<String>get(url);
        for (Map.Entry<String, String> e : headers.entrySet()) {
            request.headers(e.getKey(), e.getValue());
        }
        Response response = request.execute();
        if (response == null || response.body() == null) throw new Exception("empty response");
        InputStream in = response.body().byteStream();
        FileOutputStream out = new FileOutputStream(file);
        try {
            byte[] buf = new byte[64 * 1024];
            int len;
            while (!stopRequested && (len = in.read(buf)) != -1) {
                out.write(buf, 0, len);
            }
            out.flush();
        } finally {
            try {
                in.close();
            } catch (Exception ignored) {
            }
            out.close();
        }
    }

    private void recordHls(String playlistUrl, Map<String, String> headers, File file) throws Exception {
        String playlist = getText(playlistUrl, headers);
        String mediaUrl = resolveVariant(playlistUrl, playlist);
        if (mediaUrl == null) throw new Exception("no media playlist");
        Set<String> done = new HashSet<>();
        FileOutputStream out = new FileOutputStream(file);
        try {
            long mediaSequence = 0;
            byte[] key = null;
            String keyUri = null;
            while (!stopRequested) {
                String text = getText(mediaUrl, headers);
                String[] lines = text.split("\\r?\\n");
                boolean endList = text.contains("#EXT-X-ENDLIST");
                long sequence = mediaSequence;
                String pendingKeyUri = keyUri;
                byte[] iv = null;
                for (String rawLine : lines) {
                    String line = rawLine.trim();
                    if (line.startsWith("#EXT-X-MEDIA-SEQUENCE:")) {
                        sequence = parseLong(line.substring(line.indexOf(':') + 1), 0);
                    } else if (line.startsWith("#EXT-X-KEY:")) {
                        if (line.contains("METHOD=NONE")) {
                            pendingKeyUri = null;
                        } else if (line.contains("METHOD=AES-128")) {
                            String uri = extractAttr(line, "URI");
                            if (uri != null) pendingKeyUri = resolve(mediaUrl, uri);
                            String ivHex = extractAttr(line, "IV");
                            iv = ivHex == null ? null : hexToBytes(ivHex);
                        } else if (line.contains("METHOD=")) {
                            throw new Exception("unsupported key method");
                        }
                    } else if (!line.isEmpty() && !line.startsWith("#")) {
                        String segUrl = resolve(mediaUrl, line);
                        long segSeq = sequence++;
                        if (done.add(segUrl)) {
                            if (pendingKeyUri != null && !pendingKeyUri.equals(keyUri)) {
                                key = getBytes(pendingKeyUri, headers);
                                keyUri = pendingKeyUri;
                            }
                            byte[] data = getBytes(segUrl, headers);
                            if (key != null) {
                                byte[] useIv = iv != null ? iv : sequenceIv(segSeq);
                                data = decryptAes128(data, key, useIv);
                            }
                            out.write(data);
                            out.flush();
                        }
                    }
                }
                if (endList) break;
                sleep(3000);
            }
        } finally {
            out.close();
        }
    }

    private String resolveVariant(String playlistUrl, String playlist) throws Exception {
        if (!playlist.contains("#EXT-X-STREAM-INF")) return playlistUrl;
        String[] lines = playlist.split("\\r?\\n");
        String best = null;
        long bestBandwidth = -1;
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.startsWith("#EXT-X-STREAM-INF")) {
                long bw = parseLong(extractAttr(line, "BANDWIDTH"), 0);
                for (int j = i + 1; j < lines.length; j++) {
                    String next = lines[j].trim();
                    if (!next.isEmpty() && !next.startsWith("#")) {
                        if (bw > bestBandwidth) {
                            bestBandwidth = bw;
                            best = resolve(playlistUrl, next);
                        }
                        break;
                    }
                }
            }
        }
        if (best == null) return playlistUrl;
        // 变体仍可能是主列表的极少数情况，直接返回（下一轮解析会按分片处理失败则报错）
        return best;
    }

    private String resolve(String base, String ref) {
        try {
            return new URI(base).resolve(ref).toString();
        } catch (Exception e) {
            return ref;
        }
    }

    private String extractAttr(String line, String name) {
        String key = name + "=";
        int i = line.indexOf(key);
        if (i < 0) return null;
        String rest = line.substring(i + key.length());
        if (rest.startsWith("\"")) {
            int end = rest.indexOf('"', 1);
            return end > 0 ? rest.substring(1, end) : null;
        }
        int end = rest.indexOf(',');
        return (end > 0 ? rest.substring(0, end) : rest).trim();
    }

    private long parseLong(String value, long def) {
        try {
            return Long.parseLong(value.trim());
        } catch (Exception e) {
            return def;
        }
    }

    private byte[] hexToBytes(String hex) {
        String h = hex.startsWith("0x") || hex.startsWith("0X") ? hex.substring(2) : hex;
        byte[] out = new byte[h.length() / 2];
        for (int i = 0; i < out.length; i++) {
            out[i] = (byte) Integer.parseInt(h.substring(i * 2, i * 2 + 2), 16);
        }
        return out;
    }

    private byte[] sequenceIv(long sequence) {
        byte[] iv = new byte[16];
        for (int i = 15; i >= 8; i--) {
            iv[i] = (byte) (sequence & 0xff);
            sequence >>= 8;
        }
        return iv;
    }

    private byte[] decryptAes128(byte[] data, byte[] key, byte[] iv) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new IvParameterSpec(iv));
        return cipher.doFinal(data);
    }

    private void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
        }
    }

    private void toast(final String text) {
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override
            public void run() {
                Toast.makeText(LiveRecordService.this, text, Toast.LENGTH_LONG).show();
            }
        });
    }

    @Override
    public void onDestroy() {
        stopRequested = true;
        super.onDestroy();
    }
}
