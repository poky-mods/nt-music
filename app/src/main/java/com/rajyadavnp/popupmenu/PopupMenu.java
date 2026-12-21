package com.rajyadavnp.popupmenu;

import android.app.Dialog;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.TextView;

import bin.nt.plus.music.R;

public class PopupMenu {

    public enum PopupAnimation {
        TRANSLATE,
        SCALE
    }

    public interface DismissListener {
        void onDismiss();
    }

    public static final int ALIGN_CENTER = 0;
    public static final int ALIGN_ANCHOR = 1;
    public static final int ALIGN_START = 2;
    public static final int ALIGN_END = 3;

    private final Context context;
    private final LinearLayout list;
    private final ScrollView scroll;
    private PopupWindow window;
    private DismissListener dismissListener;
    private int widthPx;
    private int maxHeightPx = -1;
    private int bottomMarginPx;
    private int horizontalOffsetPx;
    private int alignment = ALIGN_CENTER;

    public PopupMenu(Context context) {
        this.context = context;
        float density = context.getResources().getDisplayMetrics().density;
        widthPx = dp(280f);
        bottomMarginPx = dp(8f);

        list = new LinearLayout(context);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setBackgroundResource(R.drawable.popup_bg);
        list.setElevation(8f * density);
        list.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        scroll = new ScrollView(context);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        PopupWindow popup = new PopupWindow(context);
        popup.setOutsideTouchable(true);
        popup.setFocusable(true);
        popup.setTouchable(true);
        popup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        popup.setContentView(scroll);
        popup.setOnDismissListener(() -> {
            if (dismissListener != null) {
                dismissListener.onDismiss();
            }
        });
        window = popup;
        setAnimation(PopupAnimation.TRANSLATE);
    }

    public PopupMenu setWidthDp(float dp) {
        return setWidth(dp(dp));
    }

    public PopupMenu setWidth(int px) {
        widthPx = px > 0 ? px : -1;
        list.setLayoutParams(new FrameLayout.LayoutParams(
                widthPx > 0 ? widthPx : ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        if (window != null) {
            window.setWidth(widthPx);
        }
        return this;
    }

    public PopupMenu setMaxHeightDp(float dp) {
        maxHeightPx = dp > 0 ? dp(dp) : -1;
        return this;
    }

    public PopupMenu setBottomMarginDp(float dp) {
        bottomMarginPx = Math.max(0, dp(dp));
        return this;
    }

    public PopupMenu setHorizontalOffsetDp(float dp) {
        horizontalOffsetPx = dp(dp);
        return this;
    }

    public PopupMenu setHorizontalAlignment(int value) {
        alignment = value;
        return this;
    }

    public PopupMenu addMenu(Option item) {
        if (item == null || !item.visible) {
            return this;
        }
        float density = context.getResources().getDisplayMetrics().density;

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding((int) (12 * density), 0, (int) (12 * density), 0);
        row.setMinimumHeight((int) (44 * density));
        row.setClickable(item.enabled);
        row.setFocusable(item.enabled);
        row.setEnabled(item.enabled);
        row.setAlpha(item.enabled ? 1f : 0.45f);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        TypedArray typed = context.obtainStyledAttributes(
                new int[]{android.R.attr.selectableItemBackground});
        row.setBackground(typed.getDrawable(0));
        typed.recycle();

        TextView title = new TextView(context);
        title.setText(item.title);
        title.setTextColor(item.color);
        title.setTextSize(16f);
        title.setMaxLines(1);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setCompoundDrawablesWithIntrinsicBounds(item.icon, 0, 0, 0);
        title.setCompoundDrawablePadding((int) (12 * density));
        title.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(title);

        if (item.trailing != null) {
            View trailing = item.trailing;
            trailing.setClickable(false);
            trailing.setFocusable(false);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            params.gravity = Gravity.CENTER_VERTICAL;
            row.addView(trailing, params);
        } else if (item.checked) {
            TextView check = new TextView(context);
            check.setText("✓");
            check.setTextColor(item.color);
            check.setTextSize(16f);
            check.setPadding((int) (8 * density), 0, 0, 0);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            params.gravity = Gravity.CENTER_VERTICAL;
            row.addView(check, params);
        }

        row.setOnClickListener(v -> {
            if (!item.enabled) {
                return;
            }
            if (item.listener != null) {
                item.listener.onSelect();
            }
            dismiss();
        });

        list.addView(row);
        return this;
    }

    public PopupMenu addDivider() {
        View divider = new View(context);
        divider.setBackgroundColor(Color.argb(40, 0, 0, 0));
        divider.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                Math.max(1, dp(1f))));
        list.addView(divider);
        return this;
    }

    public PopupMenu addHeader(CharSequence title) {
        float density = context.getResources().getDisplayMetrics().density;
        TextView header = new TextView(context);
        header.setText(title);
        header.setTextColor(resolveColor(android.R.attr.textColorSecondary, Color.GRAY));
        header.setTextSize(12f);
        header.setPadding((int) (12 * density), (int) (8 * density), (int) (12 * density), (int) (4 * density));
        header.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        list.addView(header);
        return this;
    }

    public PopupMenu setAnimation(PopupAnimation style) {
        if (window != null) {
            window.setAnimationStyle(style == PopupAnimation.TRANSLATE
                    ? R.style.PopupWindowAnimationTranslate
                    : R.style.PopupWindowAnimation);
        }
        return this;
    }

    public PopupMenu setOnDismissListener(DismissListener listener) {
        dismissListener = listener;
        return this;
    }

    public boolean isShowing() {
        return window != null && window.isShowing();
    }

    public void showAt(View view) {
        showAtBottom(view, 0, 0);
    }

    public void showAt(View view, int offsetX, int offsetY) {
        showAtBottom(view, offsetX, offsetY);
    }

    public void showAtBottom(View view) {
        showAtBottom(view, 0, 0);
    }

    public void showAtBottom(View view, int offsetX, int offsetY) {
        PopupWindow popup = window;
        if (popup == null || popup.isShowing()) {
            return;
        }
        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        int margin = dp(16f);
        int width = widthPx > 0
                ? Math.min(widthPx, Math.max(1, metrics.widthPixels - margin * 2))
                : Math.min(measureWrapWidth(), Math.max(1, metrics.widthPixels - margin * 2));

        int widthSpec = View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY);
        int heightSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        scroll.measure(widthSpec, heightSpec);
        int measured = scroll.getMeasuredHeight();
        int limit = maxHeightPx > 0 ? maxHeightPx : (int) (metrics.heightPixels * 0.7f);
        int available = Math.max(1, metrics.heightPixels - margin - bottomMarginPx);
        int height = Math.max(1, Math.min(measured, Math.min(limit, available)));

        popup.setWidth(width);
        popup.setHeight(height);

        int x;
        if (alignment == ALIGN_ANCHOR) {
            int[] anchor = new int[2];
            view.getLocationOnScreen(anchor);
            x = anchor[0] + (view.getWidth() - width) / 2;
        } else if (alignment == ALIGN_START) {
            x = margin;
        } else if (alignment == ALIGN_END) {
            x = metrics.widthPixels - width - margin;
        } else {
            x = (metrics.widthPixels - width) / 2;
        }
        x += horizontalOffsetPx + offsetX;
        x = Math.max(margin, Math.min(x, metrics.widthPixels - width - margin));

        View root = view.getRootView();
        int[] rootLocation = new int[2];
        root.getLocationOnScreen(rootLocation);
        x -= rootLocation[0];
        int screenY = Math.max(0, metrics.heightPixels - height - bottomMarginPx - offsetY);
        int y = screenY - rootLocation[1];
        popup.showAtLocation(root, Gravity.TOP | Gravity.START, x, y);
    }

    public void showInDialog(View view, Dialog dialog) {
        PopupWindow popup = window;
        if (popup == null || popup.isShowing()) {
            return;
        }
        android.view.Window dialogWindow = dialog.getWindow();
        if (dialogWindow == null) {
            showAt(view);
            return;
        }
        View root = dialogWindow.getDecorView();
        if (root.getWidth() <= 0 || root.getHeight() <= 0) {
            if (dialog.isShowing()) {
                root.post(() -> showInDialog(view, dialog));
            }
            return;
        }

        int margin = dp(12f);
        int width = widthPx > 0
                ? Math.min(widthPx, Math.max(1, root.getWidth() - margin * 2))
                : Math.min(measureWrapWidth(), Math.max(1, root.getWidth() - margin * 2));

        int widthSpec = View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY);
        int heightSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        scroll.measure(widthSpec, heightSpec);
        int measured = scroll.getMeasuredHeight();
        int limit = maxHeightPx > 0
                ? maxHeightPx
                : root.getHeight() - margin * 2 - bottomMarginPx;
        int available = Math.max(1, root.getHeight() - margin - bottomMarginPx);
        int height = Math.max(1, Math.min(measured, Math.min(limit, available)));

        popup.setWidth(width);
        popup.setHeight(height);

        int[] rootLocation = new int[2];
        root.getLocationOnScreen(rootLocation);
        int[] anchor = new int[2];
        view.getLocationOnScreen(anchor);

        int x;
        if (alignment == ALIGN_ANCHOR) {
            x = anchor[0] - rootLocation[0] + (view.getWidth() - width) / 2;
        } else if (alignment == ALIGN_START) {
            x = margin;
        } else if (alignment == ALIGN_END) {
            x = root.getWidth() - width - margin;
        } else {
            x = (root.getWidth() - width) / 2;
        }
        x += horizontalOffsetPx;
        x = Math.max(margin, Math.min(x, root.getWidth() - width - margin));
        int y = Math.max(0, root.getHeight() - height - bottomMarginPx);
        popup.showAtLocation(root, Gravity.TOP | Gravity.START, x, y);
    }

    public void showAtAnchor(View view) {
        showAtAnchor(view, 0, 0);
    }

    public void showAtAnchor(View view, int offsetX, int offsetY) {
        PopupWindow popup = window;
        if (popup == null || popup.isShowing()) {
            return;
        }
        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        int margin = dp(16f);
        int width = widthPx > 0
                ? Math.min(widthPx, Math.max(1, metrics.widthPixels - margin * 2))
                : Math.min(measureWrapWidth(), Math.max(1, metrics.widthPixels - margin * 2));

        int widthSpec = View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY);
        int heightSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        scroll.measure(widthSpec, heightSpec);
        int measured = scroll.getMeasuredHeight();
        int limit = maxHeightPx > 0 ? maxHeightPx : (int) (metrics.heightPixels * 0.7f);
        int height = Math.max(1, Math.min(measured, limit));

        popup.setWidth(width);
        popup.setHeight(height);

        int[] anchor = new int[2];
        view.getLocationOnScreen(anchor);
        View root = view.getRootView();
        int[] rootLocation = new int[2];
        root.getLocationOnScreen(rootLocation);

        int x = anchor[0] + offsetX;
        x = Math.max(margin, Math.min(x, metrics.widthPixels - width - margin));
        x -= rootLocation[0];
        int y = anchor[1] + view.getHeight() + offsetY - rootLocation[1];
        int availableHeight = root.getHeight() > 0 ? root.getHeight() : metrics.heightPixels;
        if (y + height > availableHeight) {
            y = anchor[1] - height + offsetY - rootLocation[1];
        }
        popup.showAtLocation(root, Gravity.TOP | Gravity.START, x, Math.max(0, y));
    }

    public void dismiss() {
        if (window != null) {
            window.dismiss();
        }
    }

    private int measureWrapWidth() {
        int spec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        scroll.measure(spec, spec);
        return Math.max(dp(160f), scroll.getMeasuredWidth());
    }

    private int dp(float value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                value,
                context.getResources().getDisplayMetrics()));
    }

    private int resolveColor(int attribute, int fallback) {
        android.content.res.TypedArray typed = context.getTheme().obtainStyledAttributes(new int[]{attribute});
        try {
            return typed.getColor(0, fallback);
        } finally {
            typed.recycle();
        }
    }

    public static class Option {
        public int icon;
        public String title;
        public int color = Color.BLACK;
        public SelectListener listener;
        private View trailing;
        private boolean checked;
        private boolean enabled = true;
        private boolean visible = true;

        public Option() {
        }

        public Option(int icon, String title) {
            this.icon = icon;
            this.title = title;
        }

        public Option(int icon, String title, int color) {
            this.icon = icon;
            this.title = title;
            this.color = color;
        }

        public Option setTrailingView(View view) {
            trailing = view;
            return this;
        }

        public Option setSelectListener(SelectListener listener) {
            this.listener = listener;
            return this;
        }

        public Option setChecked(boolean value) {
            checked = value;
            return this;
        }

        public Option setEnabled(boolean value) {
            enabled = value;
            return this;
        }

        public Option setVisible(boolean value) {
            visible = value;
            return this;
        }

        public interface SelectListener {
            void onSelect();
        }
    }

    public static class SelectException extends Exception {
        public SelectException() {
            super();
        }

        public SelectException(String message) {
            super(message);
        }
    }
}
