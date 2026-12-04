package com.github.tvbox.osc.build;

import org.gradle.api.DefaultTask;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.tasks.OutputDirectory;
import org.gradle.api.tasks.TaskAction;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * 构建时拉取 MPV 原生载荷：从 mpv-android 官方发布（2025-08-25）
 * 下载两个单 ABI 发布包，SHA-256 校验通过后把其中的 .so 解到输出目录，
 * 供 app 的 jniLibs 打包。二进制不进仓库，版本与哈希都钉死在本类里；
 * Java/Kotlin 桥 MPVLib.kt 仍用 2026-09-17 提交那份——桥的 JNI 函数集（17 个）
 * 已逐一核对与本构建的 libplayer.so 完全一致，.so 清单（10 个/ABI）也相同。
 * 为何不用最新 2026-09-17 构建：它在用户手机上 MPV 只出一帧、无声、假暂停，
 * 换这套更早的官方构建（mpv/ffmpeg 快照不同）做对照，定位是否为构建问题。
 */
public abstract class FetchMpvPayloadTask extends DefaultTask {

    private static final String[][] PAYLOADS = {
            {"arm64-v8a", "https://github.com/mpv-android/mpv-android/releases/download/2025-08-25/app-default-arm64-v8a-release.apk", "ba121364ea27db747a4031d924d6d2c06749bf03b9ae6052544640460821826b"},
            {"armeabi-v7a", "https://github.com/mpv-android/mpv-android/releases/download/2025-08-25/app-default-armeabi-v7a-release.apk", "c7c28d4c41e5ac8708497f24e29299855ba3a6a575b1d37f77391b05dd21b15e"},
    };

    @OutputDirectory
    public abstract DirectoryProperty getOutputDir();

    @TaskAction
    public void fetch() throws Exception {
        File outDir = getOutputDir().get().getAsFile();
        for (String[] payload : PAYLOADS) {
            String abi = payload[0], url = payload[1], sha256 = payload[2];
            File abiDir = new File(outDir, abi);
            File marker = new File(abiDir, ".sha256");
            if (marker.isFile() && Files.readString(marker.toPath()).trim().equals(sha256) && new File(abiDir, "libmpv.so").isFile()) {
                getLogger().lifecycle("MPV payload {} up-to-date", abi);
                continue;
            }
            File apk = download(url);
            String actual = sha256(apk);
            if (!actual.equals(sha256)) {
                throw new IllegalStateException("MPV payload sha256 mismatch for " + abi + ": " + actual);
            }
            extractLibs(apk, abi, abiDir);
            Files.writeString(marker.toPath(), sha256);
            //noinspection ResultOfMethodCallIgnored
            apk.delete();
            getLogger().lifecycle("MPV payload {} ready", abi);
        }
    }

    private File download(String url) throws IOException {
        IOException last = null;
        for (int attempt = 1; attempt <= 3; attempt++) {
            HttpURLConnection connection = null;
            try {
                File file = File.createTempFile("mpv-payload", ".apk");
                connection = (HttpURLConnection) new URL(url).openConnection();
                connection.setConnectTimeout(30000);
                connection.setReadTimeout(120000);
                connection.setInstanceFollowRedirects(true);
                try (InputStream in = connection.getInputStream(); FileOutputStream out = new FileOutputStream(file)) {
                    byte[] buffer = new byte[64 * 1024];
                    int read;
                    while ((read = in.read(buffer)) != -1) out.write(buffer, 0, read);
                }
                return file;
            } catch (IOException e) {
                last = e;
                getLogger().warn("MPV payload download attempt {} failed: {}", attempt, e.getMessage());
            } finally {
                if (connection != null) connection.disconnect();
            }
        }
        throw last == null ? new IOException("download failed: " + url) : last;
    }

    private void extractLibs(File apk, String abi, File abiDir) throws IOException {
        if (abiDir.exists()) deleteRecursively(abiDir);
        //noinspection ResultOfMethodCallIgnored
        abiDir.mkdirs();
        String prefix = "lib/" + abi + "/";
        int count = 0;
        try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(apk.toPath()))) {
            ZipEntry entry;
            byte[] buffer = new byte[64 * 1024];
            while ((entry = zip.getNextEntry()) != null) {
                if (!entry.getName().startsWith(prefix) || !entry.getName().endsWith(".so")) continue;
                File target = new File(abiDir, entry.getName().substring(prefix.length()));
                try (FileOutputStream out = new FileOutputStream(target)) {
                    int read;
                    while ((read = zip.read(buffer)) != -1) out.write(buffer, 0, read);
                }
                count++;
            }
        }
        if (count == 0 || !new File(abiDir, "libmpv.so").isFile() || !new File(abiDir, "libplayer.so").isFile()) {
            throw new IllegalStateException("MPV payload incomplete for " + abi + ": " + count + " libs");
        }
    }

    private static String sha256(File file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream in = Files.newInputStream(file.toPath())) {
            byte[] buffer = new byte[64 * 1024];
            int read;
            while ((read = in.read(buffer)) != -1) digest.update(buffer, 0, read);
        }
        StringBuilder sb = new StringBuilder();
        for (byte b : digest.digest()) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    private static void deleteRecursively(File file) throws IOException {
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) for (File child : children) deleteRecursively(child);
        }
        Files.deleteIfExists(file.toPath());
    }
}
