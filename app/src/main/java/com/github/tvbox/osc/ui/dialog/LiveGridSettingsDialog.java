package com.github.tvbox.osc.ui.dialog;

import android.content.Context;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.github.tvbox.osc.R;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

/**
 * 通用网格设置弹窗（与 MPV 设置同风格）：字段两列排布，点击单元格循环切换取值，
 * 恢复默认只重置表单，保存才回调落盘。IJK / EXO 设置共用。
 */
public class LiveGridSettingsDialog extends BaseDialog {

    public static class Field {
        public final String label;
        public final String[] options;
        public final int defaultIndex;
        public int index;

        public Field(String label, String[] options, int index, int defaultIndex) {
            this.label = label;
            this.options = options;
            this.index = index;
            this.defaultIndex = defaultIndex;
        }
    }

    public interface OnSaveListener {
        void onSaved(int[] indices);
    }

    private final List<Field> mFields;
    private final List<TextView> mValueViews = new ArrayList<>();

    public LiveGridSettingsDialog(@NonNull @NotNull Context context, String title, List<Field> fields, final OnSaveListener saveListener) {
        super(context);
        mFields = fields;
        setContentView(R.layout.dialog_live_grid_settings);
        ((TextView) findViewById(R.id.gridTitle)).setText(title);
        buildGrid();
        findViewById(R.id.gridReset).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                for (int i = 0; i < mFields.size(); i++) {
                    mFields.get(i).index = mFields.get(i).defaultIndex;
                    mValueViews.get(i).setText(mFields.get(i).options[mFields.get(i).index]);
                }
            }
        });
        findViewById(R.id.gridSave).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int[] indices = new int[mFields.size()];
                for (int i = 0; i < mFields.size(); i++) indices[i] = mFields.get(i).index;
                dismiss();
                if (saveListener != null) saveListener.onSaved(indices);
            }
        });
    }

    private void buildGrid() {
        Context context = getContext();
        LinearLayout container = findViewById(R.id.gridContainer);
        int padH = context.getResources().getDimensionPixelSize(R.dimen.vs_15);
        int padV = context.getResources().getDimensionPixelSize(R.dimen.vs_12);
        int gap = context.getResources().getDimensionPixelSize(R.dimen.vs_10);
        int rowTop = context.getResources().getDimensionPixelSize(R.dimen.vs_15);
        float textPx = context.getResources().getDimension(R.dimen.ts_22);
        View firstCell = null;
        for (int rowStart = 0; rowStart < mFields.size(); rowStart += 2) {
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rowLp.topMargin = rowStart == 0 ? rowTop : gap;
            row.setLayoutParams(rowLp);
            for (int c = 0; c < 2 && rowStart + c < mFields.size(); c++) {
                final int pos = rowStart + c;
                final Field field = mFields.get(pos);
                LinearLayout cell = new LinearLayout(context);
                cell.setOrientation(LinearLayout.HORIZONTAL);
                cell.setBackgroundResource(R.drawable.shape_dialog_cell);
                cell.setClickable(true);
                cell.setFocusable(true);
                cell.setPadding(padH, padV, padH, padV);
                LinearLayout.LayoutParams cellLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                if (c == 1) cellLp.leftMargin = gap;
                cell.setLayoutParams(cellLp);

                TextView label = new TextView(context);
                label.setText(field.label);
                label.setTextColor(0xFFFFFFFF);
                label.setTextSize(TypedValue.COMPLEX_UNIT_PX, textPx);
                cell.addView(label);

                final TextView value = new TextView(context);
                LinearLayout.LayoutParams valueLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                value.setLayoutParams(valueLp);
                value.setGravity(Gravity.END);
                value.setSingleLine(true);
                value.setText(field.options[field.index]);
                value.setTextColor(0xFFFFFFFF);
                value.setTextSize(TypedValue.COMPLEX_UNIT_PX, textPx);
                cell.addView(value);
                mValueViews.add(value);

                cell.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        field.index = (field.index + 1) % field.options.length;
                        value.setText(field.options[field.index]);
                    }
                });
                row.addView(cell);
                if (firstCell == null) firstCell = cell;
            }
            container.addView(row);
        }
        if (firstCell != null) firstCell.requestFocus();
    }
}
