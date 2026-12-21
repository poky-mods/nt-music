package bin.nt.plus.music.widget;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.ColorInt;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.core.widget.TextViewCompat;

import bin.nt.plus.music.R;

public class FileRowView extends ViewGroup {

    private static final int GLYPH_ON_LIGHT = 0xFF3B3B3B;
    private static final int LIGHT_TILE_THRESHOLD = 220;
    private static final int TILE_SHADOW_ALPHA = Math.round(255 * 0.20f);
    private static final int SHADOW_STEPS = 12;

    private final int shadowColor;
    private int tileColor;
    private int glyphColor = Color.WHITE;

    @DrawableRes
    private int glyphRes;

    private final Paint tilePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF tileRect = new RectF();
    private final float tileRadius;
    private final int shadowGap;
    private final int glyphPad;

    private final FrameLayout iconFrame;
    private final ImageView icon;

    @DrawableRes
    private int badgeRes;
    private final ImageView badge;

    private final TextView name;
    private final TextView date;
    private final TextView size;
    private final TextView marker;

    @Nullable
    private ColorStateList nameColor;
    private boolean sessionModified;

    private final int iconSize;
    private final int iconInset;
    private final int iconGap;
    private final int paddingVertical;
    private final int sizeGap;
    private final int badgeSize;
    private final int badgeInset;

    public FileRowView(@NonNull Context context) {
        this(context, false);
    }

    public FileRowView(@NonNull Context context, boolean large) {
        this(context, null, large);
    }

    public FileRowView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, false);
    }

    public FileRowView(@NonNull Context context, @Nullable AttributeSet attrs, boolean large) {
        this(context, attrs, 0, large);
    }

    public FileRowView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        this(context, attrs, defStyleAttr, false);
    }

    public FileRowView(
            @NonNull Context context,
            @Nullable AttributeSet attrs,
            int defStyleAttr,
            boolean large
    ) {
        super(context, attrs, defStyleAttr);

        final Resources res = context.getResources();
        final float density = res.getDisplayMetrics().density;
        iconSize = large ? Math.round(40 * density)
                : res.getDimensionPixelSize(R.dimen.row_icon_size);
        iconInset = large ? Math.round(5 * density)
                : res.getDimensionPixelSize(R.dimen.row_icon_inset);
        iconGap = large ? Math.round(10 * density)
                : res.getDimensionPixelSize(R.dimen.row_icon_gap);
        paddingVertical = large ? Math.round(8 * density)
                : res.getDimensionPixelSize(R.dimen.row_padding_vertical);
        sizeGap = large ? Math.round(10 * density)
                : res.getDimensionPixelSize(R.dimen.row_size_gap);
        badgeSize = large ? Math.round(22 * density)
                : res.getDimensionPixelSize(R.dimen.row_badge_size);
        badgeInset = large ? Math.round(2 * density)
                : res.getDimensionPixelSize(R.dimen.row_badge_inset);
        shadowGap = large ? Math.round(3 * density)
                : res.getDimensionPixelSize(R.dimen.row_tile_shadow_gap);
        tileRadius = large ? 10 * density : res.getDimension(R.dimen.row_tile_radius);
        shadowColor = ContextCompat.getColor(context, R.color.pane_seam_shadow);
        tileColor = ContextCompat.getColor(context, R.color.icon_tile);
        glyphPad = large ? Math.round(10 * density)
                : Math.max(0, (iconSize - res.getDimensionPixelSize(R.dimen.row_glyph_size)) / 2);

        applySelectableBackground(context);
        setWillNotDraw(false);

        iconFrame = new FrameLayout(context);

        icon = new ImageView(context);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setPadding(glyphPad, glyphPad, glyphPad, glyphPad);
        icon.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);

        iconFrame.addView(icon, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        badge = new ImageView(context);
        badge.setScaleType(ImageView.ScaleType.FIT_CENTER);
        badge.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        badge.setVisibility(GONE);

        name = new TextView(context);
        TextViewCompat.setTextAppearance(name, R.style.RowTitle);
        nameColor = name.getTextColors();
        name.setSingleLine(false);
        name.setMaxLines(2);
        name.setEllipsize(TextUtils.TruncateAt.END);

        date = new TextView(context);
        TextViewCompat.setTextAppearance(date, R.style.RowMeta);
        date.setSingleLine(true);
        date.setEllipsize(TextUtils.TruncateAt.END);

        size = new TextView(context);
        TextViewCompat.setTextAppearance(size, R.style.RowMeta);
        size.setSingleLine(true);
        size.setEllipsize(TextUtils.TruncateAt.END);

        marker = new TextView(context);
        TextViewCompat.setTextAppearance(marker, R.style.RowMeta);
        marker.setSingleLine(true);
        marker.setEllipsize(TextUtils.TruncateAt.END);
        marker.setVisibility(GONE);

        if (large) {
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
            date.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            size.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            marker.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        }

        addView(iconFrame);
        addView(badge);
        addView(name);
        addView(date);
        addView(size);
        addView(marker);
    }

    private void applySelectableBackground(@NonNull Context context) {
        final TypedValue value = new TypedValue();
        if (context.getTheme().resolveAttribute(
                android.R.attr.selectableItemBackground, value, true) && value.resourceId != 0) {
            setBackgroundResource(value.resourceId);
        }
    }

    public void setName(@Nullable CharSequence text) {
        name.setText(text);
    }

    public void setSessionModified(boolean modified) {
        if (modified == sessionModified) {
            return;
        }
        sessionModified = modified;
        if (modified) {
            name.setTextColor(ContextCompat.getColor(getContext(), R.color.file_modified));
        } else if (nameColor != null) {
            name.setTextColor(nameColor);
        }
    }

    public void setDate(@Nullable CharSequence text) {
        setOptionalText(date, text);
    }

    public void setSize(@Nullable CharSequence text) {
        setOptionalText(size, text);
    }

    public void setMarker(@Nullable CharSequence text) {
        setOptionalText(marker, text);
    }

    private void setOptionalText(@NonNull TextView view, @Nullable CharSequence text) {
        if (text == null || text.length() == 0) {
            view.setText(null);
            view.setVisibility(GONE);
            return;
        }
        view.setText(text);
        view.setVisibility(VISIBLE);
    }

    public void setGlyph(@DrawableRes int drawableRes) {
        glyphRes = drawableRes;
        applyGlyph();
    }

    public void setTileTint(@ColorInt int color) {
        setTileTint(color, 0);
    }

    public void setTileTint(@ColorInt int color, @ColorInt int glyph) {
        tileColor = color;
        if (glyph != 0) {
            glyphColor = glyph;
        } else {
            final int r = Color.red(color);
            final int g = Color.green(color);
            final int b = Color.blue(color);
            final int luminance = (r * 299 + g * 587 + b * 114) / 1000;
            glyphColor = luminance > LIGHT_TILE_THRESHOLD ? GLYPH_ON_LIGHT : Color.WHITE;
        }
        applyGlyph();
        invalidate();
    }

    public void setBadge(@DrawableRes int drawableRes) {
        badgeRes = drawableRes;
        badge.animate().cancel();
        badge.setAlpha(1f);
        if (drawableRes == 0) {
            badge.setImageDrawable(null);
            badge.setVisibility(GONE);
            return;
        }
        badge.setImageResource(drawableRes);
        badge.setVisibility(VISIBLE);
    }

    private void applyGlyph() {
        if (glyphRes == 0) {
            icon.setImageDrawable(null);
            return;
        }
        final Drawable vector = ContextCompat.getDrawable(getContext(), glyphRes);
        if (vector == null) {
            icon.setImageDrawable(null);
            return;
        }
        final Drawable tinted = DrawableCompat.wrap(vector).mutate();
        DrawableCompat.setTintMode(tinted, PorterDuff.Mode.SRC_IN);
        DrawableCompat.setTint(tinted, glyphColor);
        icon.setImageDrawable(tinted);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);

        if (Color.alpha(tileColor) == 0) {
            return;
        }

        final int width = getWidth();
        final int height = getHeight();
        if (width <= 0 || height <= 0) {
            return;
        }

        final boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        final int boxLeft = rtl ? width - iconInset - iconSize : iconInset;
        final int boxTop = (height - iconSize) / 2;

        tileRect.set(
                boxLeft + shadowGap,
                boxTop + shadowGap,
                boxLeft + iconSize - shadowGap,
                boxTop + iconSize - shadowGap);

        final int red = Color.red(shadowColor);
        final int green = Color.green(shadowColor);
        final int blue = Color.blue(shadowColor);
        final int bands = Math.max(2, Math.min(SHADOW_STEPS, shadowGap));
        tilePaint.setStyle(Paint.Style.STROKE);
        for (int band = 0; band < bands; band++) {
            final float inner = shadowGap * (band / (float) bands);
            final float outer = shadowGap * ((band + 1) / (float) bands);
            final float mid = (inner + outer) / 2f;
            final float falloff = 1f - (band + 0.5f) / bands;
            final int alpha = Math.round(TILE_SHADOW_ALPHA * falloff * falloff);
            if (alpha <= 0) {
                continue;
            }
            tilePaint.setStrokeWidth(outer - inner);
            tilePaint.setColor(Color.argb(alpha, red, green, blue));
            canvas.drawRoundRect(
                    tileRect.left - mid,
                    tileRect.top - mid,
                    tileRect.right + mid,
                    tileRect.bottom + mid,
                    tileRadius + mid,
                    tileRadius + mid,
                    tilePaint);
        }

        tilePaint.setStyle(Paint.Style.FILL);
        tilePaint.setColor(tileColor);
        canvas.drawRoundRect(tileRect, tileRadius, tileRadius, tilePaint);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        final int width = MeasureSpec.getSize(widthMeasureSpec);
        final int column = Math.max(0, width - iconInset * 2 - iconSize - iconGap);
        final int heightMode = MeasureSpec.getMode(heightMeasureSpec);
        final int contentHeight = heightMode == MeasureSpec.UNSPECIFIED
                ? 0
                : Math.max(0, MeasureSpec.getSize(heightMeasureSpec) - paddingVertical * 2);
        final int rowSpec = heightMode == MeasureSpec.UNSPECIFIED
                ? MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
                : MeasureSpec.makeMeasureSpec(contentHeight, MeasureSpec.AT_MOST);

        iconFrame.measure(
                MeasureSpec.makeMeasureSpec(iconSize, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(iconSize, MeasureSpec.EXACTLY));

        if (badge.getVisibility() == VISIBLE) {
            badge.measure(
                    MeasureSpec.makeMeasureSpec(badgeSize, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(badgeSize, MeasureSpec.EXACTLY));
        }

        final int cappedSpec = MeasureSpec.makeMeasureSpec(column, MeasureSpec.AT_MOST);
        marker.measure(cappedSpec, rowSpec);
        date.measure(cappedSpec, rowSpec);
        size.measure(cappedSpec, rowSpec);

        name.measure(
                MeasureSpec.makeMeasureSpec(
                        Math.max(0, column - marker.getMeasuredWidth()), MeasureSpec.AT_MOST),
                rowSpec);

        final int content = Math.max(iconSize, name.getMeasuredHeight() + date.getMeasuredHeight());
        final int height = content + paddingVertical * 2;

        setMeasuredDimension(
                resolveSize(width, widthMeasureSpec),
                resolveSize(height, heightMeasureSpec));
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        final int width = right - left;
        final int height = bottom - top;
        final boolean rtl = getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;

        final int iconLeft = rtl ? width - iconInset - iconSize : iconInset;
        final int iconTop = (height - iconSize) / 2;
        iconFrame.layout(iconLeft, iconTop, iconLeft + iconSize, iconTop + iconSize);

        if (badge.getVisibility() == VISIBLE) {
            final int badgeLeft = rtl
                    ? iconLeft + badgeInset
                    : iconLeft + iconSize - badgeSize - badgeInset;
            final int badgeTop = iconTop + iconSize - badgeSize - badgeInset;
            badge.layout(badgeLeft, badgeTop,
                    badgeLeft + badgeSize, badgeTop + badgeSize);
        }

        final int columnLeft = rtl ? iconLeft - iconGap : iconLeft + iconSize + iconGap;

        final int nameHeight = name.getMeasuredHeight();
        final int dateHeight = date.getMeasuredHeight();
        final int dateBlock = date.getVisibility() == VISIBLE ? dateHeight : 0;
        final int nameTop = (height - nameHeight - dateBlock) / 2;

        final int nameWidth = name.getMeasuredWidth();
        name.layout(columnLeft, nameTop, columnLeft + nameWidth, nameTop + nameHeight);

        final int secondLineTop = nameTop + nameHeight;
        final int dateWidth = date.getVisibility() == VISIBLE ? date.getMeasuredWidth() : 0;
        date.layout(columnLeft, secondLineTop,
                columnLeft + dateWidth, secondLineTop + dateHeight);

        final int sizeLeft = dateWidth == 0 ? columnLeft : columnLeft + dateWidth + sizeGap;
        size.layout(sizeLeft, secondLineTop,
                sizeLeft + size.getMeasuredWidth(),
                secondLineTop + size.getMeasuredHeight());

        if (marker.getVisibility() == VISIBLE) {
            final int markerWidth = marker.getMeasuredWidth();
            final int markerLeft = rtl ? iconInset : width - iconInset - markerWidth;
            final int markerTop = nameTop + name.getBaseline() - marker.getBaseline();
            marker.layout(markerLeft, markerTop,
                    markerLeft + markerWidth, markerTop + marker.getMeasuredHeight());
        }
    }

    @Override
    protected LayoutParams generateDefaultLayoutParams() {
        return new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
    }

    @Override
    public LayoutParams generateLayoutParams(AttributeSet attrs) {
        return new LayoutParams(getContext(), attrs);
    }

    @Override
    protected LayoutParams generateLayoutParams(LayoutParams params) {
        return new LayoutParams(params);
    }
}
