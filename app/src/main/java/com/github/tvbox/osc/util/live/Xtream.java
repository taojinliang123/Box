package com.github.tvbox.osc.util.live;

import com.lzy.okgo.OkGo;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Xtream Codes 协议源：直播地址可填一段 JSON 规格（酷9 的 LIVE_URLS 写法）：
 * {"url":"http://host:port","user":"u","pass":"p","format":"xtream"}
 * 拉取 player_api 的分类与直播流，拼成 m3u 文本后交给 TxtSubscribe 走原有解析。
 */
public class Xtream {

    /** 识别 Xtream JSON 规格，不是则返回 null（普通 txt/m3u 地址不受影响）。 */
    public static JSONObject parseSpec(String url) {
        if (url == null) return null;
        String u = url.trim();
        if (!u.startsWith("{")) return null;
        try {
            JSONObject spec = new JSONObject(u);
            if (!spec.has("url") || !spec.has("user") || !spec.has("pass")) return null;
            String format = spec.optString("format", spec.optString("type", "xtream"));
            if (!"xtream".equalsIgnoreCase(format)) return null;
            return spec;
        } catch (Exception e) {
            return null;
        }
    }

    /** 同步拉取并拼装 m3u（在后台线程调用）。 */
    public static String fetchM3u(JSONObject spec) throws Exception {
        String base = spec.getString("url").trim();
        if (base.endsWith("/")) base = base.substring(0, base.length() - 1);
        String user = spec.getString("user");
        String pass = spec.getString("pass");
        String auth = "username=" + user + "&password=" + pass;

        JSONObject categories = new JSONObject();
        String catBody = get(base + "/player_api.php?" + auth + "&action=get_live_categories");
        JSONArray catArray = new JSONArray(catBody);
        for (int i = 0; i < catArray.length(); i++) {
            JSONObject cat = catArray.getJSONObject(i);
            categories.put(cat.optString("category_id"), cat.optString("category_name", "未分类"));
        }

        String streamsBody = get(base + "/player_api.php?" + auth + "&action=get_live_streams");
        JSONArray streams = new JSONArray(streamsBody);
        StringBuilder m3u = new StringBuilder("#EXTM3U\n");
        for (int i = 0; i < streams.length(); i++) {
            JSONObject stream = streams.getJSONObject(i);
            String name = stream.optString("name").replace("\"", "'");
            if (name.isEmpty()) continue;
            String group = categories.optString(stream.optString("category_id"), "未分类").replace("\"", "'");
            String icon = stream.optString("stream_icon", "").replace("\"", "'");
            String streamUrl = base + "/live/" + user + "/" + pass + "/" + stream.getString("stream_id") + ".m3u8";
            m3u.append("#EXTINF:-1 group-title=\"").append(group).append("\"");
            if (!icon.isEmpty()) m3u.append(" tvg-logo=\"").append(icon).append("\"");
            m3u.append(",").append(name).append("\n");
            m3u.append(streamUrl).append("\n");
        }
        return m3u.toString();
    }

    private static String get(String url) throws Exception {
        com.lzy.okgo.model.Response response = OkGo.<String>get(url).execute();
        if (response == null || response.body() == null) throw new Exception("empty response");
        return response.body().string();
    }
}
