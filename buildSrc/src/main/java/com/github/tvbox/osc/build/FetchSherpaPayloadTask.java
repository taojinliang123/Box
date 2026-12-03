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
 * 构建时拉取 sherpa-onnx 载荷（AI 字幕语音识别）：
 * 从 k2-fsa/sherpa-onnx 官方 v2.0.3 发布下载 AAR，SHA-256 校验后解出双 ABI 的 .so 与 classes.jar；
 * 再从 HuggingFace 下载 silero VAD 模型（1.8MB）作为 assets 打包。
 * 识别大模型（SenseVoice，约 228MB）不进包，由应用运行时按需下载。二进制不进仓库。
 */
public abstract class FetchSherpaPayloadTask extends DefaultTask {

    private static final String AAR_URL = "https://github.com/k2-fsa/sherpa-onnx/releases/download/v2.0.3/sherpa-onnx-2.0.3.aar";
    private static final String AAR_SHA256 = "4c766e2e74c9d33d595338c21fe3b305c73ba45d47e96a235675c33142a2ec50";
    private static final String VAD_URL = "https://huggingface.co/csukuangfj/vad/resolve/main/silero_vad.onnx";
    private static final String VAD_SHA256 = "a35ebf52fd3ce5f1469b2a36158dba761bc47b973ea3382b3186ca15b1f5af28";
    private static final String[] ABIS = {"arm64-v8a", "armeabi-v7a"};

    @OutputDirectory
    public abstract DirectoryProperty getLibsDir();

    @OutputDirectory
    public abstract DirectoryProperty getJarDir();

    @OutputDirectory
    public abstract DirectoryProperty getAssetsDir();

    @TaskAction
    public void fetch() throws Exception {
        File libsDir = getLibsDir().get().getAsFile();
        File jarDir = getJarDir().get().getAsFile();
        File assetsDir = getAssetsDir().get().getAsFile();

        File jarFile = new File(jarDir, "sherpa-onnx-classes.jar");
        File libMarker = new File(libsDir, ".sha256");
        boolean libsReady = libMarker.isFile()
                && Files.readString(libMarker.toPath()).trim().equals(AAR_SHA256)
                && new File(libsDir, "arm64-v8a/libsherpa-onnx-jni.so").isFile()
                && jarFile.isFile();
        if (!libsReady) {
            File aar = download(AAR_URL);
            String actual = sha256(aar);
            if (!actual.equals(AAR_SHA256)) {
                throw new IllegalStateException("sherpa-onnx AAR sha256 mismatch: " + actual);
            }
            extractAar(aar, libsDir, jarFile);
            Files.writeString(libMarker.toPath(), AAR_SHA256);
            //noinspection ResultOfMethodCallIgnored
            aar.delete();
            getLogger().lifecycle("sherpa-onnx payload ready");
        } else {
            getLogger().lifecycle("sherpa-onnx payload up-to-date");
        }

        File vadFile = new File(assetsDir, "silero_vad.onnx");
        File vadMarker = new File(assetsDir, ".vad.sha256");
        boolean vadReady = vadMarker.isFile()
                && Files.readString(vadMarker.toPath()).trim().equals(VAD_SHA256)
                && vadFile.isFile();
        if (!vadReady) {
            File tmp = download(VAD_URL);
            String actual = sha256(tmp);
            if (!actual.equals(VAD_SHA256)) {
                throw new IllegalStateException("silero_vad.onnx sha256 mismatch: " + actual);
            }
            //noinspection ResultOfMethodCallIgnored
            assetsDir.mkdirs();
            Files.copy(tmp.toPath(), vadFile.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            Files.writeString(vadMarker.toPath(), VAD_SHA256);
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            getLogger().lifecycle("silero vad model ready");
        }
    }

    private void extractAar(File aar, File libsDir, File jarFile) throws IOException {
        try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(aar.toPath()))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                String name = entry.getName();
                if (entry.isDirectory()) continue;
                if (name.equals("classes.jar")) {
                    //noinspection ResultOfMethodCallIgnored
                    jarFile.getParentFile().mkdirs();
                    try (FileOutputStream out = new FileOutputStream(jarFile)) {
                        zip.transferTo(out);
                    }
                } else if (name.startsWith("jni/") && name.endsWith(".so")) {
                    String rest = name.substring("jni/".length());
                    String abi = rest.substring(0, rest.indexOf('/'));
                    boolean wanted = false;
                    for (String a : ABIS) {
                        if (a.equals(abi)) {
                            wanted = true;
                            break;
                        }
                    }
                    if (!wanted) continue;
                    File target = new File(libsDir, rest);
                    //noinspection ResultOfMethodCallIgnored
                    target.getParentFile().mkdirs();
                    try (FileOutputStream out = new FileOutputStream(target)) {
                        zip.transferTo(out);
                    }
                }
            }
        }
    }

    private File download(String url) throws IOException {
        IOException last = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                File tmp = File.createTempFile("sherpa-fetch", ".tmp");
                HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setConnectTimeout(30000);
                conn.setReadTimeout(120000);
                conn.setInstanceFollowRedirects(true);
                conn.setRequestProperty("User-Agent", "Box-build");
                try (InputStream in = conn.getInputStream(); FileOutputStream out = new FileOutputStream(tmp)) {
                    in.transferTo(out);
                }
                if (tmp.length() == 0) throw new IOException("empty download: " + url);
                return tmp;
            } catch (IOException e) {
                last = e;
            }
        }
        throw last;
    }

    private String sha256(File file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream in = Files.newInputStream(file.toPath())) {
            byte[] buf = new byte[64 * 1024];
            int len;
            while ((len = in.read(buf)) != -1) digest.update(buf, 0, len);
        }
        StringBuilder sb = new StringBuilder();
        for (byte b : digest.digest()) sb.append(String.format("%02x", b));
        return sb.toString();
    }
}
