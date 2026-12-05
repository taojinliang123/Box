package com.github.tvbox.osc.util;

import com.github.tvbox.osc.bean.Epginfo;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 在线接口 EPG 的宽容解析（LivePlayActivity.getEpg 的非 XMLTV 分支用）：
 * 同一个入口按内容识别——JSON 多种结构（DIYP 的 epg_data、裸数组、data/programs/list/result 键，
 * 字段别名 title/name、start/begin、end/stop，时间可为 HH:mm、完整日期时间或时间戳）与
 * 纯文本行（一行一条：HH:mm 标题 / HH:mm-HH:mm 标题 / HH:mm~HH:mm 标题，可带日期分段）。
 * 识别不了就返回空表（上层按无节目单处理）。带完整日期的条目按天过滤，只留所查那天。
 */
public class EpgText {

    private static final TimeZone TZ8 = TimeZone.getTimeZone("GMT+8:00");
    private static final Pattern DAY_LINE = Pattern.compile("^(\\d{4}-\\d{2}-\\d{2})\\b.*$");
    private static final Pattern RANGE_LINE = Pattern.compile("^(\\d{1,2}):(\\d{2})(?::\\d{2})?\\s*(?:-|~|—|–|至|到)\\s*(\\d{1,2}):(\\d{2})(?::\\d{2})?\\s*[、，,．.、\\s]*(.+)$");
    private static final Pattern START_LINE = Pattern.compile("^(\\d{1,2}):(\\d{2})(?::\\d{2})?\\s+(.+)$");
    private static final Pattern HM = Pattern.compile("^(\\d{1,2}):(\\d{2})(?::(\\d{2}))?$");
    private static final String[] ARRAY_KEYS = {"epg_data", "data", "programs", "programme", "list", "result", "items", "epg", "channels"};
    private static final String[] TITLE_KEYS = {"title", "name", "program", "programme", "subject", "text"};
    private static final String[] START_KEYS = {"start", "begin", "start_time", "starttime", "startTime", "begin_time"};
    private static final String[] END_KEYS = {"end", "stop", "end_time", "endtime", "endTime", "finish", "stop_time"};
    private static final String[] DESC_KEYS = {"desc", "description", "info", "content"};

    public static ArrayList<Epginfo> parse(String body, Date date) {
        ArrayList<Epginfo> empty = new ArrayList<>();
        if (body == null) return empty;
        String text = body.trim();
        if (text.isEmpty()) return empty;
        try {
            if (text.startsWith("{") || text.startsWith("[")) {
                return parseJson(text, date);
            }
            return parseTxt(text, date);
        } catch (Exception e) {
            return empty;
        }
    }

    // ---------- JSON ----------

    private static ArrayList<Epginfo> parseJson(String text, Date date) throws Exception {
        JSONArray array = null;
        if (text.startsWith("[")) {
            array = new JSONArray(text);
        } else {
            array = findArray(new JSONObject(text), 0);
        }
        ArrayList<Epginfo> result = new ArrayList<>();
        if (array == null) return result;
        SimpleDateFormat dayFmt = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
        dayFmt.setTimeZone(TZ8);
        String targetDay = dayFmt.format(date);
        ArrayList<String[]> rows = new ArrayList<>(); // {startHm, endHm(可空), title, desc}
        for (int i = 0; i < array.length(); i++) {
            Object el = array.get(i);
            if (!(el instanceof JSONObject)) continue;
            JSONObject o = (JSONObject) el;
            String title = firstString(o, TITLE_KEYS);
            if (title == null || title.isEmpty()) continue;
            Object startRaw = firstValue(o, START_KEYS);
            Object endRaw = firstValue(o, END_KEYS);
            String startDay = dayOf(startRaw);
            if (startDay != null && !startDay.equals(targetDay)) continue; // 整表多日数据：只留当天
            String startHm = hmOf(startRaw);
            if (startHm == null) continue;
            String endHm = hmOf(endRaw);
            String desc = firstString(o, DESC_KEYS);
            rows.add(new String[]{startHm, endHm, title, desc == null ? "" : desc});
        }
        Collections.sort(rows, new Comparator<String[]>() {
            @Override
            public int compare(String[] a, String[] b) {
                return a[0].compareTo(b[0]);
            }
        });
        fillEnds(rows);
        for (int i = 0; i < rows.size(); i++) {
            String[] r = rows.get(i);
            Epginfo info = new Epginfo(date, r[2], date, r[0], r[1], i);
            if (!r[3].isEmpty()) info.desc = r[3];
            result.add(info);
        }
        return result;
    }

    private static JSONArray findArray(JSONObject obj, int depth) throws JSONException {
        for (String key : ARRAY_KEYS) {
            Object v = obj.opt(key);
            if (v instanceof JSONArray) return (JSONArray) v;
        }
        if (depth >= 1) return null;
        // 未知结构：找第一个元素像节目条目的数组（值里兜底扫一层）
        JSONArray names = obj.names();
        if (names == null) return null;
        for (int i = 0; i < names.length(); i++) {
            Object v = obj.opt(names.getString(i));
            if (v instanceof JSONObject) {
                JSONArray sub = findArray((JSONObject) v, depth + 1);
                if (sub != null) return sub;
            }
        }
        return null;
    }

    private static Object firstValue(JSONObject o, String[] keys) {
        for (String key : keys) {
            if (o.has(key) && !o.isNull(key)) return o.opt(key);
        }
        return null;
    }

    private static String firstString(JSONObject o, String[] keys) {
        Object v = firstValue(o, keys);
        return v == null ? null : String.valueOf(v).trim();
    }

    // 原始时间值 -> "HH:mm"（GMT+8）；支持 HH:mm / HH:mm:ss / 完整日期时间 / 秒或毫秒时间戳
    private static String hmOf(Object raw) {
        if (raw == null) return null;
        if (raw instanceof Number) return hmOfEpoch(((Number) raw).longValue());
        String s = String.valueOf(raw).trim();
        if (s.isEmpty()) return null;
        Matcher m = HM.matcher(s);
        if (m.matches()) {
            int h = Integer.parseInt(m.group(1));
            if (h > 24) return null;
            return String.format(Locale.ROOT, "%02d:%s", h, m.group(2));
        }
        if (s.matches("^\\d{10,13}$")) {
            try {
                return hmOfEpoch(Long.parseLong(s));
            } catch (NumberFormatException e) {
                return null;
            }
        }
        String[] patterns = {"yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd HH:mm", "yyyy/MM/dd HH:mm:ss", "yyyy/MM/dd HH:mm"};
        for (String p : patterns) {
            try {
                SimpleDateFormat fmt = new SimpleDateFormat(p, Locale.ROOT);
                fmt.setTimeZone(TZ8);
                fmt.setLenient(false);
                Date d = fmt.parse(s);
                if (d != null) {
                    SimpleDateFormat hm = new SimpleDateFormat("HH:mm", Locale.ROOT);
                    hm.setTimeZone(TZ8);
                    return hm.format(d);
                }
            } catch (Exception ignored) {
            }
        }
        return null;
    }

    private static String hmOfEpoch(long v) {
        long ms = v > 100000000000L ? v : v * 1000L;
        SimpleDateFormat hm = new SimpleDateFormat("HH:mm", Locale.ROOT);
        hm.setTimeZone(TZ8);
        return hm.format(new Date(ms));
    }

    // 原始时间值若带完整日期，返回其 "yyyy-MM-dd"（GMT+8）；只有时刻则返回 null
    private static String dayOf(Object raw) {
        if (raw == null) return null;
        SimpleDateFormat dayFmt = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
        dayFmt.setTimeZone(TZ8);
        if (raw instanceof Number) {
            long v = ((Number) raw).longValue();
            return dayFmt.format(new Date(v > 100000000000L ? v : v * 1000L));
        }
        String s = String.valueOf(raw).trim();
        if (s.matches("^\\d{10,13}$")) {
            try {
                long v = Long.parseLong(s);
                return dayFmt.format(new Date(v > 100000000000L ? v : v * 1000L));
            } catch (NumberFormatException e) {
                return null;
            }
        }
        if (s.length() >= 10 && s.charAt(4) == '-' && s.charAt(7) == '-') return s.substring(0, 10);
        if (s.length() >= 10 && s.charAt(4) == '/' && s.charAt(7) == '/') return s.substring(0, 10).replace('/', '-');
        return null;
    }

    // ---------- TXT ----------

    private static ArrayList<Epginfo> parseTxt(String text, Date date) {
        SimpleDateFormat dayFmt = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
        dayFmt.setTimeZone(TZ8);
        String targetDay = dayFmt.format(date);
        ArrayList<String[]> rows = new ArrayList<>();
        String sectionDay = null;
        boolean hasSections = Pattern.compile("(?m)^\\d{4}-\\d{2}-\\d{2}\\b").matcher(text).find();
        for (String rawLine : text.split("\\r?\\n")) {
            String line = rawLine.trim();
            if (line.isEmpty()) continue;
            Matcher dm = DAY_LINE.matcher(line);
            if (dm.matches() && line.length() <= 30) {
                sectionDay = dm.group(1);
                continue;
            }
            if (hasSections && sectionDay != null && !sectionDay.equals(targetDay)) continue;
            Matcher rm = RANGE_LINE.matcher(line);
            if (rm.matches()) {
                String title = rm.group(5).trim();
                if (!title.isEmpty())
                    rows.add(new String[]{hm(rm.group(1), rm.group(2)), hm(rm.group(3), rm.group(4)), title, ""});
                continue;
            }
            Matcher sm = START_LINE.matcher(line);
            if (sm.matches()) {
                String title = sm.group(3).trim();
                if (!title.isEmpty())
                    rows.add(new String[]{hm(sm.group(1), sm.group(2)), null, title, ""});
            }
        }
        Collections.sort(rows, new Comparator<String[]>() {
            @Override
            public int compare(String[] a, String[] b) {
                return a[0].compareTo(b[0]);
            }
        });
        fillEnds(rows);
        ArrayList<Epginfo> result = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            String[] r = rows.get(i);
            result.add(new Epginfo(date, r[2], date, r[0], r[1], i));
        }
        return result;
    }

    private static String hm(String h, String m) {
        return String.format(Locale.ROOT, "%02d:%s", Integer.parseInt(h), m);
    }

    // 结束时间缺失的行：取下一条的开始；最后一条到 23:59
    private static void fillEnds(ArrayList<String[]> rows) {
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i)[1] == null || rows.get(i)[1].isEmpty()) {
                rows.get(i)[1] = i + 1 < rows.size() ? rows.get(i + 1)[0] : "23:59";
            }
        }
    }
}
