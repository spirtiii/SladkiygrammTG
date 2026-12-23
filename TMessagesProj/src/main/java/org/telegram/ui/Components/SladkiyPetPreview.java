package org.telegram.ui.Components;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.content.Context;
import android.graphics.Outline;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;

import org.telegram.messenger.SladkiyHome;
import org.telegram.messenger.SladkiyPet;

/** SladkiyGram: питомец в настройках: гуляет по рисунку темы, его можно погладить. */
public class SladkiyPetPreview extends FrameLayout {

    public static final int HEIGHT = 156;
    private final SladkiyPet pet;

    public SladkiyPetPreview(Context context) {
        super(context);
        FrameLayout stage = new FrameLayout(context);
        stage.setClipToOutline(true);
        stage.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(16));
            }
        });
        stage.addView(new SladkiyHome(context), LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT));
        stage.addView(pet = new SladkiyPet(context, true), LayoutHelper.createFrame(SladkiyPet.WIDTH, SladkiyPet.HEIGHT, Gravity.LEFT | Gravity.BOTTOM, 0, 0, 0, 8));
        addView(stage, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT, 0, 16, 10, 16, 10));
    }

    /** Сменили питомца: пусть покажется. */
    public void show() {
        pet.refresh();
        pet.postDelayed(pet::react, 150);
    }
}
