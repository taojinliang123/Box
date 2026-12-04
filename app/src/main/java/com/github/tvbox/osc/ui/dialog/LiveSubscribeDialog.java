package com.github.tvbox.osc.ui.dialog;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;

import com.github.tvbox.osc.R;
import com.github.tvbox.osc.util.HawkConfig;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.common.BitMatrix;
import com.orhanobut.hawk.Hawk;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;

/**
 * 订阅弹窗（酷9 风格）：扫码输入（二维码指向本机 9978 服务页，可在手机上贴地址提交）
 * + 手动输入新增 + 历史订阅列表（点击启用、长按删除，当前启用项高亮）。
 */
public class LiveSubscribeDialog extends BaseDialog {

    public static final int TYPE_LIVE = 0;
    public static final int TYPE_EPG = 1;

    public interface OnSubscribeListener {
        void onActivate(String url);

        void onDelete(String url, ArrayList<String> data);
    }

    private final ArrayList<String> entries;
    private final String currentUrl;
    private final ArrayAdapter<String> adapter;

    public LiveSubscribeDialog(@NonNull @NotNull Context context, int type, final OnSubscribeListener listener) {
        super(context);
        setOwnerActivity((Activity) context);
        setContentView(R.layout.dialog_live_subscribe);

        final boolean isLive = type == TYPE_LIVE;
        entries = new ArrayList<>(Hawk.get(isLive ? HawkConfig.LIVE_HISTORY : HawkConfig.EPG_HISTORY, new ArrayList<String>()));
        currentUrl = Hawk.get(isLive ? HawkConfig.LIVE_URL : HawkConfig.EPG_URL, "");

        TextView tvTitle = findViewById(R.id.subTitle);
        tvTitle.setText(isLive ? "列表订阅" : "EPG订阅");
        final EditText input = findViewById(R.id.subInput);
        input.setHint(isLive ? "粘贴直播地址（txt/m3u 链接或 Xtream 的 JSON）" : "粘贴 EPG 地址（DIYP / XMLTV）");

        String inputUrl = "http://" + localIp() + ":9978/";
        TextView tvInputUrl = findViewById(R.id.subInputUrl);
        tvInputUrl.setText("扫码输入：手机打开后贴地址提交\n" + inputUrl);
        ImageView ivQr = findViewById(R.id.subQr);
        Bitmap qr = makeQr(inputUrl);
        if (qr != null) ivQr.setImageBitmap(qr);

        ListView listView = findViewById(R.id.subList);
        adapter = new ArrayAdapter<String>(context, android.R.layout.simple_list_item_1, entries) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                View view = super.getView(position, convertView, parent);
                TextView tv = (TextView) view;
                tv.setTextColor(getItem(position).equals(currentUrl) ? 0xFF4EA8FF : getContext().getResources().getColor(R.color.color_FFFFFF));
                tv.setSingleLine(true);
                tv.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);
                return view;
            }
        };
        listView.setAdapter(adapter);
        listView.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                dismiss();
                if (listener != null) listener.onActivate(entries.get(position));
            }
        });
        listView.setOnItemLongClickListener(new AdapterView.OnItemLongClickListener() {
            @Override
            public boolean onItemLongClick(AdapterView<?> parent, View view, int position, long id) {
                String removed = entries.remove(position);
                adapter.notifyDataSetChanged();
                if (listener != null) listener.onDelete(removed, new ArrayList<>(entries));
                Toast.makeText(getContext(), "已删除订阅", Toast.LENGTH_SHORT).show();
                return true;
            }
        });

        Button add = findViewById(R.id.subAdd);
        add.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String url = input.getText().toString().trim();
                if (url.isEmpty()) {
                    Toast.makeText(getContext(), "请先输入地址", Toast.LENGTH_SHORT).show();
                    return;
                }
                dismiss();
                if (listener != null) listener.onActivate(url);
            }
        });
    }

    private static String localIp() {
        try {
            java.util.Enumeration<java.net.NetworkInterface> nis = java.net.NetworkInterface.getNetworkInterfaces();
            while (nis.hasMoreElements()) {
                java.util.Enumeration<java.net.InetAddress> addrs = nis.nextElement().getInetAddresses();
                while (addrs.hasMoreElements()) {
                    java.net.InetAddress addr = addrs.nextElement();
                    if (!addr.isLoopbackAddress() && addr instanceof java.net.Inet4Address)
                        return addr.getHostAddress();
                }
            }
        } catch (Throwable ignored) {
        }
        return "127.0.0.1";
    }

    private static Bitmap makeQr(String text) {
        try {
            BitMatrix matrix = new MultiFormatWriter().encode(text, BarcodeFormat.QR_CODE, 480, 480);
            Bitmap bitmap = Bitmap.createBitmap(480, 480, Bitmap.Config.RGB_565);
            for (int x = 0; x < 480; x++)
                for (int y = 0; y < 480; y++)
                    bitmap.setPixel(x, y, matrix.get(x, y) ? 0xFF000000 : 0xFFFFFFFF);
            return bitmap;
        } catch (Throwable th) {
            return null;
        }
    }
}
