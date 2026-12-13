package net.basov.whatcoloristhis;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;

final class ReticleView extends View {
    private final AppSettings settings;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    ReticleView(Context context, AppSettings settings) {
        super(context);
        this.settings = settings;
        paint.setColor(Color.WHITE);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(4f);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float inner;
        float outer;
        if (settings.isRectSampling()) {
            inner = Math.max(12f, settings.rectHalfSize() * 4.4f);
            outer = inner + 20f;
            canvas.drawRect(cx - inner, cy - inner, cx + inner, cy + inner, paint);
        } else {
            inner = 12f;
            outer = 40f;
            canvas.drawCircle(cx, cy, 24f, paint);
        }

        canvas.drawLine(cx - outer, cy, cx - inner, cy, paint);
        canvas.drawLine(cx + inner, cy, cx + outer, cy, paint);
        canvas.drawLine(cx, cy - outer, cx, cy - inner, paint);
        canvas.drawLine(cx, cy + inner, cx, cy + outer, paint);
    }
}
