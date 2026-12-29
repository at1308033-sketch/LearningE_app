package com.learninge.app.ui.learn;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.widget.NestedScrollView;

import com.learninge.app.R;
import com.learninge.app.data.model.Deck;
import com.learninge.app.data.model.DeckSummary;
import com.learninge.app.domain.rules.TopicStars;
import com.learninge.app.ui.common.Motion;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Bản đồ 15 chủ đề pixel-art cuộn dọc của màn Chủ đề.
 */
public class TopicMapView extends NestedScrollView {
    private static final int MAP_WIDTH_DP = 360;
    private static final int MAP_HEIGHT_DP = 2304;
    private static final int TOP_START_DP = 16;
    private static final int STEP_Y_DP = 144;
    private static final int SIDE_MARGIN_DP = 16;
    private static final int BUILDING_SIZE_DP = 64;
    private static final int LABEL_WIDTH_DP = 136;
    private static final int STAR_SIZE_DP = 27;
    private static final int AVATAR_WIDTH_DP = 48;
    private static final int AVATAR_HEIGHT_DP = 64;
    private static final int BOTTOM_CLEARANCE_DP = 100;

    private static final Map<String, Integer> BUILDINGS = Map.ofEntries(
            Map.entry("t01-family", R.drawable.px_building_t01),
            Map.entry("t02-numbers", R.drawable.px_building_t02),
            Map.entry("t02-numbers-time", R.drawable.px_building_t02),
            Map.entry("t03-colors", R.drawable.px_building_t03),
            Map.entry("t03-colors-shapes", R.drawable.px_building_t03),
            Map.entry("t04-body", R.drawable.px_building_t04),
            Map.entry("t05-food-drinks", R.drawable.px_building_t05),
            Map.entry("t06-animals", R.drawable.px_building_t06),
            Map.entry("t07-house-home", R.drawable.px_building_t07),
            Map.entry("t08-school", R.drawable.px_building_t08),
            Map.entry("t09-clothes-shopping", R.drawable.px_building_t09),
            Map.entry("t10-weather-seasons", R.drawable.px_building_t10),
            Map.entry("t11-city-transport", R.drawable.px_building_t11),
            Map.entry("t12-hobbies-sports", R.drawable.px_building_t12),
            Map.entry("t13-work-jobs", R.drawable.px_building_t13),
            Map.entry("t14-travel", R.drawable.px_building_t14),
            Map.entry("t15-health", R.drawable.px_building_t15));

    private final FrameLayout canvas;
    private final ImageView terrainView;
    private boolean hasAutoScrolled;
    private Runnable pendingScroll;

    public TopicMapView(@NonNull Context context) {
        this(context, null);
    }

    public TopicMapView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public TopicMapView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setBackgroundColor(ContextCompat.getColor(context, R.color.map_grass));
        setClipToPadding(false);
        setPadding(0, 0, 0, dp(BOTTOM_CLEARANCE_DP));

        canvas = new FrameLayout(context);
        FrameLayout.LayoutParams canvasParams = new FrameLayout.LayoutParams(dp(MAP_WIDTH_DP), dp(MAP_HEIGHT_DP));
        canvasParams.gravity = Gravity.CENTER_HORIZONTAL;
        canvas.setLayoutParams(canvasParams);
        addView(canvas);

        terrainView = new ImageView(context);
        terrainView.setLayoutParams(new FrameLayout.LayoutParams(dp(MAP_WIDTH_DP), dp(MAP_HEIGHT_DP)));
        terrainView.setScaleType(ImageView.ScaleType.FIT_XY);
        terrainView.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        applyCrispTerrain(terrainView);
        terrainView.setColorFilter(ContextCompat.getColor(context, R.color.map_shade));
    }

    public void resetAutoScroll() {
        hasAutoScrolled = false;
        if (pendingScroll != null) {
            removeCallbacks(pendingScroll);
            pendingScroll = null;
        }
    }

    public void render(@NonNull List<DeckSummary> topics, @Nullable String userLevel,
                       @Nullable DeckSummary activeTopic, @NonNull Consumer<DeckSummary> onTopicClick) {
        canvas.removeAllViews();
        canvas.addView(terrainView);

        int activeIndex = -1;
        boolean activeIsLeft = true;
        int activeTopDp = TOP_START_DP;

        for (int i = 0; i < topics.size(); i++) {
            DeckSummary item = topics.get(i);
            boolean isLeft = (i % 2 == 0);
            int topDp = TOP_START_DP + i * STEP_Y_DP;
            boolean unlocked = TopicStars.isUnlocked(item.deck().level(), userLevel);
            boolean isActive = activeTopic != null && item.deck().id() == activeTopic.deck().id();

            canvas.addView(buildTopicNode(item, isLeft, topDp, unlocked, isActive, onTopicClick));
            if (isActive) {
                activeIndex = i;
                activeIsLeft = isLeft;
                activeTopDp = topDp;
            }
        }

        if (activeIndex >= 0) {
            addActiveAvatar(activeIsLeft, activeTopDp);
            if (!hasAutoScrolled) {
                hasAutoScrolled = true;
                int targetIndex = activeIndex;
                if (pendingScroll != null) {
                    removeCallbacks(pendingScroll);
                }
                pendingScroll = () -> {
                    pendingScroll = null;
                    scrollToIndex(targetIndex);
                };
                post(pendingScroll);
            }
        }
    }

    private View buildTopicNode(DeckSummary item, boolean isLeft, int topDp, boolean unlocked,
                                boolean isActive, Consumer<DeckSummary> onTopicClick) {
        Context context = getContext();
        Resources res = getResources();

        LinearLayout container = new LinearLayout(context);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setGravity(isLeft ? Gravity.START : Gravity.END);
        container.setClickable(true);
        container.setFocusable(true);
        container.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        container.setDescendantFocusability(FOCUS_BLOCK_DESCENDANTS);
        applyRippleForeground(container);

        FrameLayout.LayoutParams containerParams = new FrameLayout.LayoutParams(
                dp(LABEL_WIDTH_DP), FrameLayout.LayoutParams.WRAP_CONTENT);
        containerParams.gravity = Gravity.TOP | Gravity.START;
        containerParams.leftMargin = dp(isLeft ? SIDE_MARGIN_DP : (MAP_WIDTH_DP - SIDE_MARGIN_DP - LABEL_WIDTH_DP));
        containerParams.topMargin = dp(topDp);
        container.setLayoutParams(containerParams);

        ImageView building = new ImageView(context);
        LinearLayout.LayoutParams buildingParams = new LinearLayout.LayoutParams(
                dp(BUILDING_SIZE_DP), dp(BUILDING_SIZE_DP));
        building.setLayoutParams(buildingParams);
        building.setImageResource(unlocked ? buildingDrawable(item.deck()) : R.drawable.px_building_locked);
        building.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        container.addView(building);

        LinearLayout labelCard = new LinearLayout(context);
        labelCard.setOrientation(LinearLayout.VERTICAL);
        labelCard.setGravity(isLeft ? Gravity.START : Gravity.END);
        labelCard.setPadding(dp(8), dp(6), dp(8), dp(6));
        labelCard.setElevation(dp(2));
        labelCard.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                dp(LABEL_WIDTH_DP), LinearLayout.LayoutParams.WRAP_CONTENT);
        labelParams.topMargin = dp(4);
        labelCard.setLayoutParams(labelParams);

        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setCornerRadius(dp(12));
        cardBg.setColor(ContextCompat.getColor(context, unlocked ? R.color.surface : R.color.surface_variant));
        cardBg.setStroke(dp(isActive ? 2 : 1),
                ContextCompat.getColor(context, isActive ? R.color.feat_learn : R.color.outline));
        labelCard.setBackground(cardBg);

        TextView nameView = new TextView(context);
        nameView.setTextAppearance(R.style.TextAppearance_LearningE_Label);
        nameView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        nameView.setTextColor(ContextCompat.getColor(context, R.color.on_surface));
        nameView.setMaxLines(2);
        nameView.setEllipsize(TextUtils.TruncateAt.END);
        nameView.setGravity(isLeft ? Gravity.START : Gravity.END);
        nameView.setText(item.deck().name());
        labelCard.addView(nameView);

        int learned = item.mastered() + item.learning();
        int stars = TopicStars.stars(learned, item.total());
        if (unlocked) {
            LinearLayout starsRow = new LinearLayout(context);
            starsRow.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams starsParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            starsParams.topMargin = dp(4);
            starsRow.setLayoutParams(starsParams);
            for (int s = 0; s < 3; s++) {
                ImageView star = new ImageView(context);
                LinearLayout.LayoutParams starParams = new LinearLayout.LayoutParams(dp(STAR_SIZE_DP), dp(STAR_SIZE_DP));
                if (s < 2) {
                    starParams.setMarginEnd(dp(2));
                }
                star.setLayoutParams(starParams);
                star.setImageResource(s < stars ? R.drawable.px_star : R.drawable.px_star_empty);
                if (s >= stars) {
                    star.setColorFilter(ContextCompat.getColor(context, R.color.star_empty_shade));
                }
                starsRow.addView(star);
            }
            labelCard.addView(starsRow);

            TextView countView = new TextView(context);
            countView.setTextAppearance(R.style.TextAppearance_LearningE_Caption);
            countView.setTextColor(ContextCompat.getColor(context, R.color.on_surface_variant));
            LinearLayout.LayoutParams countParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            countParams.topMargin = dp(2);
            countView.setLayoutParams(countParams);
            countView.setText(res.getString(R.string.learn_map_words_count, learned, item.total()));
            labelCard.addView(countView);

            int descRes = isActive ? R.string.learn_map_desc_active : R.string.learn_map_desc_unlocked;
            container.setContentDescription(res.getString(descRes, item.deck().name(), item.deck().level(),
                    learned, item.total(), stars));
        } else {
            LinearLayout lockRow = new LinearLayout(context);
            lockRow.setOrientation(LinearLayout.HORIZONTAL);
            lockRow.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams lockParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lockParams.topMargin = dp(4);
            lockRow.setLayoutParams(lockParams);

            ImageView lockIcon = new ImageView(context);
            LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(14), dp(14));
            iconParams.setMarginEnd(dp(4));
            lockIcon.setLayoutParams(iconParams);
            lockIcon.setImageResource(R.drawable.ic_lock);
            lockIcon.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(context, R.color.on_surface_variant)));
            lockRow.addView(lockIcon);

            TextView lockText = new TextView(context);
            lockText.setTextAppearance(R.style.TextAppearance_LearningE_Caption);
            lockText.setTextColor(ContextCompat.getColor(context, R.color.on_surface_variant));
            lockText.setText(res.getString(R.string.learn_map_locked_level, item.deck().level()));
            lockRow.addView(lockText);

            labelCard.addView(lockRow);
            container.setContentDescription(res.getString(R.string.learn_map_desc_locked,
                    item.deck().name(), item.deck().level()));
        }

        container.addView(labelCard);
        container.setOnClickListener(v -> onTopicClick.accept(item));
        return container;
    }

    private void addActiveAvatar(boolean isLeft, int topDp) {
        Context context = getContext();
        int avatarLeftDp = isLeft
                ? (SIDE_MARGIN_DP + BUILDING_SIZE_DP + 8)
                : (MAP_WIDTH_DP - SIDE_MARGIN_DP - BUILDING_SIZE_DP - 8 - AVATAR_WIDTH_DP);

        ImageView avatar = new ImageView(context);
        FrameLayout.LayoutParams avatarParams = new FrameLayout.LayoutParams(
                dp(AVATAR_WIDTH_DP), dp(AVATAR_HEIGHT_DP));
        avatarParams.gravity = Gravity.TOP | Gravity.START;
        avatarParams.leftMargin = dp(avatarLeftDp);
        avatarParams.topMargin = dp(topDp);
        avatar.setLayoutParams(avatarParams);
        avatar.setImageResource(R.drawable.px_avatar);
        avatar.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        canvas.addView(avatar);

        TextView youHere = new TextView(context);
        youHere.setTextAppearance(R.style.TextAppearance_LearningE_Caption);
        youHere.setTextColor(ContextCompat.getColor(context, R.color.on_feat_learn));
        youHere.setBackgroundResource(R.drawable.bg_pill);
        youHere.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(context, R.color.feat_learn)));
        youHere.setPadding(dp(10), dp(4), dp(10), dp(4));
        youHere.setElevation(dp(2));
        youHere.setText(R.string.learn_map_you_are_here);
        youHere.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);

        FrameLayout.LayoutParams pillParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        pillParams.topMargin = dp(topDp + 18);
        if (isLeft) {
            pillParams.gravity = Gravity.TOP | Gravity.START;
            pillParams.leftMargin = dp(avatarLeftDp + AVATAR_WIDTH_DP + 4);
        } else {
            pillParams.gravity = Gravity.TOP | Gravity.END;
            pillParams.rightMargin = dp(MAP_WIDTH_DP - avatarLeftDp + 4);
        }
        youHere.setLayoutParams(pillParams);
        canvas.addView(youHere);
    }

    @Override
    protected void onDetachedFromWindow() {
        if (pendingScroll != null) {
            removeCallbacks(pendingScroll);
            pendingScroll = null;
        }
        super.onDetachedFromWindow();
    }

    private void scrollToIndex(int index) {
        if (!isAttachedToWindow()) {
            return;
        }
        int itemTop = dp(TOP_START_DP + index * STEP_Y_DP);
        int availableHeight = Math.max(0, getHeight() - dp(BOTTOM_CLEARANCE_DP));
        int targetY = Math.max(0, itemTop - availableHeight / 3);
        int maxScroll = Math.max(0, canvas.getHeight() + getPaddingBottom() - getHeight());
        targetY = Math.min(targetY, maxScroll);
        if (Motion.isEnabled(getContext())) {
            smoothScrollTo(0, targetY);
        } else {
            scrollTo(0, targetY);
        }
    }

    private void applyCrispTerrain(ImageView imageView) {
        Bitmap bitmap = BitmapFactory.decodeResource(getResources(), R.drawable.px_map_terrain);
        if (bitmap != null) {
            BitmapDrawable drawable = new BitmapDrawable(getResources(), bitmap);
            drawable.setFilterBitmap(false);
            drawable.setAntiAlias(false);
            imageView.setImageDrawable(drawable);
        } else {
            imageView.setImageResource(R.drawable.px_map_terrain);
        }
    }

    private void applyRippleForeground(View view) {
        TypedValue outValue = new TypedValue();
        if (getContext().getTheme().resolveAttribute(android.R.attr.selectableItemBackground, outValue, true)) {
            view.setForeground(ContextCompat.getDrawable(getContext(), outValue.resourceId));
        }
    }

    @DrawableRes
    private static int buildingDrawable(Deck deck) {
        return deck.icon() == null
                ? R.drawable.px_building_t01
                : BUILDINGS.getOrDefault(deck.icon(), R.drawable.px_building_t01);
    }

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics()));
    }
}
