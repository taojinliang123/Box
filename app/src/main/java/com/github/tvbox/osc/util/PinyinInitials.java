package com.github.tvbox.osc.util;

/**
 * 汉字拼音首字母（频道搜索用）：按 GB2312 一级字库的拼音排序，用 GBK 编码值对边界表查首字母。
 * 非汉字保留小写字母与数字、其余字符跳过。多音字取字库排序读音（如「重」归 z），搜索场景够用。
 */
public class PinyinInitials {

    // 啊芭擦搭蛾发噶哈击喀拉妈拿哦啪期然撒塌挖昔压匝 的 GBK 编码
    private static final int[] BOUNDARY = {
            0xB0A1, 0xB0C5, 0xB2C1, 0xB4EE, 0xB6B5, 0xB7A2, 0xB8C1, 0xB9FE, 0xBBF7, 0xBFA6,
            0xC0AC, 0xC2E8, 0xC4C3, 0xC5B6, 0xC5BE, 0xC6DA, 0xC8BB, 0xC8F3, 0xCBFA, 0xCDDA,
            0xCEF4, 0xD1B9, 0xD4D1
    };
    private static final char[] LETTER = {
            'a', 'b', 'c', 'd', 'e', 'f', 'g', 'h', 'j', 'k', 'l', 'm', 'n', 'o', 'p', 'q',
            'r', 's', 't', 'w', 'x', 'y', 'z'
    };

    public static String of(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder();
        try {
            byte[] gbk = s.getBytes("GBK");
            for (int i = 0; i < gbk.length; i++) {
                int b = gbk[i] & 0xFF;
                if (b < 0x80) {
                    char c = (char) b;
                    if ((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')) sb.append(c);
                    else if (c >= 'A' && c <= 'Z') sb.append((char) (c + 32));
                } else if (i + 1 < gbk.length) {
                    int code = b * 256 + (gbk[i + 1] & 0xFF);
                    char ini = initialOf(code);
                    if (ini != 0) sb.append(ini);
                    i++;
                }
            }
        } catch (Exception e) {
            return "";
        }
        return sb.toString();
    }

    private static char initialOf(int code) {
        for (int i = BOUNDARY.length - 1; i >= 0; i--) {
            if (code >= BOUNDARY[i]) return LETTER[i];
        }
        return 0;
    }
}
