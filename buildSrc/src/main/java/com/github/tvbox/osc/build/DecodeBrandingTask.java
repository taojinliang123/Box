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
 * 构建时解码成真 PNG——图标进 generated res 的 drawable/app_icon.png（清单引用不变，
 * 旧的同名 PNG 已从 res 删除避免重复），默认启动图进 generated assets 的
 * splash_default.png（壳配置 loginPng 留空时由 HomeActivity 以
 * file:///android_asset/splash_default.png 加载）。解码后校验 PNG 文件头，坏数据直接让构建失败。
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
        writePng(getIconB64().get().getAsFile(), new File(drawableDir, "app_icon.png"));
        writePng(getSplashB64().get().getAsFile(), new File(getAssetsDir().get().getAsFile(), "splash_default.png"));
    }

    private void writePng(File b64File, File outFile) throws Exception {
        String text = new String(Files.readAllBytes(b64File.toPath()), StandardCharsets.US_ASCII).replaceAll("\\s", "");
        byte[] data = Base64.getDecoder().decode(text);
        if (data.length < 4 || (data[0] & 0xFF) != 0x89 || data[1] != 'P' || data[2] != 'N' || data[3] != 'G') {
            throw new IllegalStateException("branding decode: not a PNG: " + b64File);
        }
        File parent = outFile.getParentFile();
        if (parent != null) parent.mkdirs();
        Files.write(outFile.toPath(), data);
    }
}
