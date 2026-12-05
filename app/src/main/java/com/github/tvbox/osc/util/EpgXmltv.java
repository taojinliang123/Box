package com.github.tvbox.osc.util;

import android.util.Xml;

import com.github.tvbox.osc.bean.Epginfo;
import com.lzy.okgo.OkGo;
import okhttp3.Response;

import org.xmlpull.v1.XmlPullParser;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.zip.GZIPInputStream;

/**
 * XMLTV 格式 EPG（.xml/.xml.gz 地址）：整表下载解析后按频道 + 日期查询，结果在内存里缓存 6 小时。
 * 与既有 DIYP 服务格式（地址带 {name}/{date} 或 ?ch=&date=）并存，LivePlayActivity 按地址后缀分流。
 */
public class EpgXmltv {

    private static class Prog {
        long start;
        long end;
        String title;
        String desc;
    }

    private static final long CACHE_MS = 6 * 3600 * 1000L;
    private static Map<String, List<Prog>> programmes = null;
    private static Map<String, String> channelNames = new HashMap<>();
    private static Map<String, String> channelIcons = new HashMap<>();
    private static String loadedUrl = null;
    private static long loadedAt = 0;
    private static boolean loading = false;

    public static boolean isXmltv(String url) {
        if (url == null) return false;
        String u = url.toLowerCase(Locale.ROOT);
        int q = u.indexOf('?');
        if (q > 0) u = u.substring(0, q);
        return u.endsWith(".xml") || u.endsWith(".xml.gz") || u.endsWith(".gz");
    }

    public static void loadAsync(final String url, final Runnable done) {
        if (programmes != null && url.equals(loadedUrl) && System.currentTimeMillis() - loadedAt < CACHE_MS) {
            done.run();
            return;
        }
        synchronized (EpgXmltv.class) {
            if (loading) {
                // 已有一次加载在进行，本次先按现有缓存（可能为空）返回
                done.run();
                return;
            }
            loading = true;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    load(url);
                } catch (Exception e) {
                    e.printStackTrace();
                } finally {
                    synchronized (EpgXmltv.class) {
                        loading = false;
                    }
                }
                done.run();
            }
        }).start();
    }

    private static void load(String url) throws Exception {
        Response response = OkGo.<String>get(url).execute();
        if (response == null || !response.isSuccessful() || response.body() == null) return;
        byte[] bytes = response.body().bytes();
        if (bytes == null || bytes.length == 0) return;
        InputStream in = new ByteArrayInputStream(bytes);
        if (bytes.length > 2 && (bytes[0] & 0xff) == 0x1f && (bytes[1] & 0xff) == 0x8b) {
            in = new GZIPInputStream(in);
        }
        Map<String, List<Prog>> progs = new HashMap<>();
        Map<String, String> names = new HashMap<>();
        Map<String, String> icons = new HashMap<>();
        parseInto(in, progs, names, icons);
        programmes = progs;
        channelNames = names;
        channelIcons = icons;
        loadedUrl = url;
        loadedAt = System.currentTimeMillis();
    }

    private static void parseInto(InputStream in, Map<String, List<Prog>> progs, Map<String, String> names, Map<String, String> icons) throws Exception {
        XmlPullParser parser = Xml.newPullParser();
        parser.setInput(in, null);
        String currentChannel = null;
        String currentDisplayName = null;
        Prog currentProg = null;
        String text = null;
        int event = parser.getEventType();
        while (event != XmlPullParser.END_DOCUMENT) {
            switch (event) {
                case XmlPullParser.START_TAG:
                    if ("channel".equals(parser.getName())) {
                        currentChannel = parser.getAttributeValue(null, "id");
                        currentDisplayName = null;
                    } else if ("programme".equals(parser.getName())) {
                        currentProg = new Prog();
                        currentProg.start = parseXmltvTime(parser.getAttributeValue(null, "start"));
                        currentProg.end = parseXmltvTime(parser.getAttributeValue(null, "stop"));
                        String ch = parser.getAttributeValue(null, "channel");
                        List<Prog> list = progs.get(ch);
                        if (list == null) {
                            list = new ArrayList<>();
                            progs.put(ch, list);
                        }
                        list.add(currentProg);
                    } else if ("icon".equals(parser.getName()) && currentChannel != null) {
                        // XMLTV 频道自带台标：<channel><icon src="..."/></channel>（programme 内的 icon 不在此分支，currentChannel 只在 channel 元素内非空）
                        String src = parser.getAttributeValue(null, "src");
                        if (src != null && !src.trim().isEmpty() && !icons.containsKey(currentChannel))
                            icons.put(currentChannel, src.trim());
                    }
                    break;
                case XmlPullParser.TEXT:
                    text = parser.getText();
                    break;
                case XmlPullParser.END_TAG:
                    if ("display-name".equals(parser.getName()) && currentChannel != null && text != null) {
                        if (currentDisplayName == null) currentDisplayName = text.trim();
                    } else if ("title".equals(parser.getName()) && currentProg != null && text != null) {
                        if (currentProg.title == null) currentProg.title = text.trim();
                    } else if ("desc".equals(parser.getName()) && currentProg != null && text != null) {
                        if (currentProg.desc == null) currentProg.desc = text.trim();
                    } else if ("channel".equals(parser.getName())) {
                        if (currentChannel != null && currentDisplayName != null)
                            names.put(currentChannel, currentDisplayName);
                        currentChannel = null;
                    } else if ("programme".equals(parser.getName())) {
                        currentProg = null;
                    }
                    text = null;
                    break;
            }
            event = parser.next();
        }
        for (List<Prog> list : progs.values()) {
            Collections.sort(list, new Comparator<Prog>() {
                @Override
                public int compare(Prog a, Prog b) {
                    return a.start < b.start ? -1 : (a.start == b.start ? 0 : 1);
                }
            });
        }
    }

    // "20231203120000 +0800" -> epoch 毫秒；无时区标注时按 +0800
    private static long parseXmltvTime(String value) {
        if (value == null) return 0;
        try {
            String v = value.trim();
            if (v.length() < 14) return 0;
            String digits = v.substring(0, 14);
            String zone = "GMT+08:00";
            int sp = v.indexOf(' ');
            if (sp > 0 && v.length() > sp + 1) {
                String tz = v.substring(sp + 1).trim();
                if (tz.length() >= 5) {
                    zone = "GMT" + tz.substring(0, 1) + tz.substring(1, 3) + ":" + tz.substring(3, 5);
                }
            }
            SimpleDateFormat fmt = new SimpleDateFormat("yyyyMMddHHmmss", Locale.ROOT);
            fmt.setTimeZone(TimeZone.getTimeZone(zone));
            Date d = fmt.parse(digits);
            return d == null ? 0 : d.getTime();
        } catch (Exception e) {
            return 0;
        }
    }

    public static ArrayList<Epginfo> query(String channelName, String epgId, Date date) {
        if (programmes == null) return new ArrayList<>();
        return queryFrom(programmes, channelNames, channelName, epgId, date);
    }

    // 接口直接返回 XMLTV 文档时（地址不以 .xml 结尾也可能返回 XML）：解析给定文本，查本频道当天
    public static ArrayList<Epginfo> parseText(String xml, String channelName, String epgId, Date date) {
        Map<String, List<Prog>> progs = new HashMap<>();
        Map<String, String> names = new HashMap<>();
        Map<String, String> icons = new HashMap<>();
        try {
            parseInto(new ByteArrayInputStream(xml.getBytes("UTF-8")), progs, names, icons);
        } catch (Exception e) {
            return new ArrayList<>();
        }
        // 图标/名称映射并入整表缓存，显示侧 iconFor 才能查到（节目数据本身仍按本次查询返回）
        channelNames.putAll(names);
        channelIcons.putAll(icons);
        return queryFrom(progs, names, channelName, epgId, date);
    }

    // EPG 自带台标查询：按 epgid / 频道名 / display-name 依次匹配（与 queryFrom 的频道定位一致）
    public static String iconFor(String channelName, String epgId) {
        if (channelIcons.isEmpty()) return null;
        String id = null;
        if (epgId != null && channelIcons.containsKey(epgId)) {
            id = epgId;
        } else if (channelName != null && channelIcons.containsKey(channelName)) {
            id = channelName;
        } else if (channelName != null) {
            for (Map.Entry<String, String> e : channelNames.entrySet()) {
                if (channelName.equals(e.getValue()) && channelIcons.containsKey(e.getKey())) {
                    id = e.getKey();
                    break;
                }
            }
        }
        return id == null ? null : channelIcons.get(id);
    }

    private static ArrayList<Epginfo> queryFrom(Map<String, List<Prog>> programmes, Map<String, String> channelNames, String channelName, String epgId, Date date) {
        ArrayList<Epginfo> result = new ArrayList<>();
        String channelId = null;
        if (epgId != null && programmes.containsKey(epgId)) {
            channelId = epgId;
        } else if (channelName != null && programmes.containsKey(channelName)) {
            channelId = channelName;
        } else if (channelName != null) {
            for (Map.Entry<String, String> e : channelNames.entrySet()) {
                if (channelName.equals(e.getValue())) {
                    channelId = e.getKey();
                    break;
                }
            }
        }
        if (channelId == null) return result;
        List<Prog> list = programmes.get(channelId);
        if (list == null) return result;
        TimeZone tz8 = TimeZone.getTimeZone("GMT+8:00");
        SimpleDateFormat dayFmt = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
        dayFmt.setTimeZone(tz8);
        SimpleDateFormat hmFmt = new SimpleDateFormat("HH:mm", Locale.ROOT);
        hmFmt.setTimeZone(tz8);
        String targetDay = dayFmt.format(date);
        int index = 0;
        for (Prog prog : list) {
            if (prog.start == 0) continue;
            if (!targetDay.equals(dayFmt.format(new Date(prog.start)))) continue;
            String endDay = dayFmt.format(new Date(prog.end));
            // 跨天节目在本日视角下封顶 23:59，避免 Epginfo 里结束时间早于开始
            String endStr = endDay.compareTo(targetDay) > 0 ? "23:59" : hmFmt.format(new Date(prog.end));
            Epginfo info = new Epginfo(date, prog.title == null ? "" : prog.title, date,
                    hmFmt.format(new Date(prog.start)), endStr, index++);
            if (prog.desc != null) info.desc = prog.desc;
            result.add(info);
        }
        return result;
    }
}
