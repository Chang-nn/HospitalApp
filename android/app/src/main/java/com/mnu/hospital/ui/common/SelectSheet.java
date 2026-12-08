// 담당: 고영창 (공통) | 선택 시트 — 기본 목록 팝업·달력·시계 대신 한 줄에 하나씩 세로로 고르는 앱 스타일 창
// 사용법:
//   SelectSheet.show(this, getText(R.string.xxx_title), labels, selectedIndex, index -> { ... });
// labels 의 순서대로 카드가 한 줄씩 나오고, selectedIndex(없으면 -1) 는 파란 테두리로 표시된다.
package com.mnu.hospital.ui.common;

import android.app.Activity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.widget.NestedScrollView;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.card.MaterialCardView;
import com.mnu.hospital.R;

import java.util.List;

/**
 * 제목과 세로 카드 목록으로 된 아래쪽 선택 시트. 하나를 누르면 닫히고 그 순번을 알려 준다.
 */
public final class SelectSheet {
    /** 항목을 골랐을 때 불린다. */
    public interface OnSelect {
        /**
         * @param index 고른 항목의 순번 (0부터)
         */
        void onSelect(int index);
    }

    private SelectSheet() {
    }

    /**
     * 선택 시트를 띄운다. 화면이 닫히는 중이면 띄우지 않는다.
     *
     * @param activity      시트를 띄울 화면
     * @param title         제목
     * @param labels        한 줄에 하나씩 보일 항목 문구
     * @param selectedIndex 지금 고른 항목 순번 (없으면 -1)
     * @param listener      항목을 고르면 할 일
     * @return 띄운 시트 (띄우지 않았으면 null)
     */
    public static BottomSheetDialog show(Activity activity, CharSequence title, List<? extends CharSequence> labels,
                                         int selectedIndex, OnSelect listener) {
        if (activity.isFinishing()) {
            return null;
        }
        BottomSheetDialog dialog = new BottomSheetDialog(activity);
        // 시트의 테마(흰 바탕, 색 덧칠 없음)가 카드에도 적용되도록 시트 Context 로 만든다
        LayoutInflater inflater = LayoutInflater.from(dialog.getContext());
        View view = inflater.inflate(R.layout.sheet_select, null);
        ((TextView) view.findViewById(R.id.textSheetTitle)).setText(title);
        LinearLayout list = view.findViewById(R.id.sheetSelectList);

        View selectedRow = null;
        for (int i = 0; i < labels.size(); i++) {
            MaterialCardView row = (MaterialCardView) inflater.inflate(R.layout.item_sheet_choice, list, false);
            ((TextView) row.findViewById(R.id.textSheetChoice)).setText(labels.get(i));
            row.setChecked(i == selectedIndex);
            int index = i;
            row.setOnClickListener(v -> {
                dialog.dismiss();
                listener.onSelect(index);
            });
            list.addView(row);
            if (i == selectedIndex) {
                selectedRow = row;
            }
        }
        dialog.setContentView(view);

        // 고른 항목이 목록 아래쪽에 있으면 보이도록 내려 준다
        if (selectedRow != null) {
            NestedScrollView scroll = view.findViewById(R.id.scrollSheetList);
            View target = selectedRow;
            scroll.post(() -> scroll.scrollTo(0, Math.max(0, target.getTop() - target.getHeight())));
        }
        dialog.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        dialog.getBehavior().setSkipCollapsed(true);
        dialog.show();
        return dialog;
    }
}
