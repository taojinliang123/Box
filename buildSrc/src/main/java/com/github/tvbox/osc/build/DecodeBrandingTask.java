package com.github.tvbox.osc.build;

import org.gradle.api.DefaultTask;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.tasks.InputFile;
import org.gradle.api.tasks.OutputDirectory;
import org.gradle.api.tasks.TaskAction;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Base64;

/**
 * 品牌图构建时解码：仓库里只存 base64 文本（app/branding/*.b64，推送通道只能传文本），
 * 构建时解码还原——图标进 generated res 的 drawable/app_icon.png（清单引用不变，
 * 旧的同名 PNG 已从 res 删除避免重复），默认启动图进 generated assets 的
 * splash_default.jpg（壳配置 loginPng 留空时由 HomeActivity 以
 * file:///android_asset/splash_default.jpg 加载）。注意用户给的两个源文件都叫 .png、
 * 实际都是 JPEG 数据：图标已转存为真 PNG（图标资源必须是 PNG），启动图保留 JPEG
 * （assets 不挑格式、体积还小）。解码后按各自格式校验文件头，坏数据直接让构建失败。
 */
public abstract class DecodeBrandingTask extends DefaultTask {

    @InputFile
    public abstract RegularFileProperty getIconB64();

    @InputFile
    public abstract RegularFileProperty getSplashB64();

    @OutputDirectory
    public abstract DirectoryProperty getResDir();

    @OutputDirectory
    public abstract DirectoryProperty getAssetsDir();

    @TaskAction
    public void decode() throws Exception {
        File drawableDir = new File(getResDir().get().getAsFile(), "drawable");
        writeImage(getIconB64().get().getAsFile(), new File(drawableDir, "app_icon.png"), true);
        writeImage(getSplashB64().get().getAsFile(), new File(getAssetsDir().get().getAsFile(), "splash_default.jpg"), false);
    }

    private void writeImage(File b64File, File outFile, boolean png) throws Exception {
        String text = new String(Files.readAllBytes(b64File.toPath()), StandardCharsets.US_ASCII).replaceAll("\\s", "");
        byte[] data = Base64.getDecoder().decode(text);
        boolean ok = png
                ? data.length >= 4 && (data[0] & 0xFF) == 0x89 && data[1] == 'P' && data[2] == 'N' && data[3] == 'G'
                : data.length >= 3 && (data[0] & 0xFF) == 0xFF && (data[1] & 0xFF) == 0xD8 && (data[2] & 0xFF) == 0xFF;
        if (!ok) {
            throw new IllegalStateException("branding decode: not a " + (png ? "PNG" : "JPEG") + ": " + b64File);
        }
        File parent = outFile.getParentFile();
        if (parent != null) parent.mkdirs();
        Files.write(outFile.toPath(), data);
    }
}
