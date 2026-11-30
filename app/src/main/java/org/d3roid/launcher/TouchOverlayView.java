package org.d3roid.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

import org.libsdl.app.SDLActivity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Transparent input layer above SDL's SurfaceView.
 *
 * Gameplay: left thumb drives a floating WASD stick, the right side produces
 * relative SDL_MOUSEMOTION deltas, and on-screen buttons emit mouse/key events.
 * UI mode (menus, PDA, terminals): every touch is forwarded as an absolute
 * cursor position with a left click. The mode is queried from the engine
 * through JNI, so the renderer is never involved.
 */
public class TouchOverlayView extends View {
    private static final int STICK_NONE = -1;
    private static final float STICK_DEADZONE = 0.22f;
    private static final float LOOK_ZONE_START = 0.40f;
    private static final float STICK_ZONE_END = 0.40f;

    private static final int[] MOVE_KEYCODES = {
            KeyEvent.KEYCODE_W,
            KeyEvent.KEYCODE_A,
            KeyEvent.KEYCODE_S,
            KeyEvent.KEYCODE_D
    };
    private static final int[] MOVE_KEYS = {0, 1, 2, 3};

    private static final class Button {
        final String label;
        final int keyCode;      // used when mouse == false
        final boolean mouse;    // true => left mouse button
        final float nx, ny, nr; // normalized to width/height/min dimension

        Button(String label, int keyCode, boolean mouse, float nx, float ny, float nr) {
            this.label = label;
            this.keyCode = keyCode;
            this.mouse = mouse;
            this.nx = nx;
            this.ny = ny;
            this.nr = nr;
        }
    }

    private final List<Button> buttons = new ArrayList<>();
    private final Map<Integer, Button> activeButtons = new HashMap<>();
    private final boolean[] moveKeyState = new boolean[4];

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private float density;
    private float minDim;

    private float stickBaseX;
    private float stickBaseY;
    private float stickRadius;
    private float stickOriginX;
    private float stickOriginY;
    private float knobX;
    private float knobY;
    private int stickPointer = STICK_NONE;

    private int lookPointer = STICK_NONE;
    private float lookLastX;
    private float lookLastY;
    private float lookAccumX;
    private float lookAccumY;

    private int uiPointer = STICK_NONE;
    private float uiLastX;
    private float uiLastY;

    private boolean uiMode;
    private boolean wasUiMode;

    public TouchOverlayView(Context context) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        setClickable(true);
        setFocusable(false);
        setBackgroundColor(Color.TRANSPARENT);

        fillPaint.setStyle(Paint.Style.FILL);
        fillPaint.setColor(0x33FFFFFF);

        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(2.0f * density);
        strokePaint.setColor(0x88FFFFFF);

        textPaint.setColor(0xEEFFFFFF);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setFakeBoldText(true);

        // Basic configurable set. Positions are normalized so the layout scales
        // across screens; stage 4 exposes per-button editing in the launcher.
        buttons.add(new Button("FIRE", 0, true, 0.90f, 0.74f, 0.075f));
        buttons.add(new Button("JUMP", KeyEvent.KEYCODE_SPACE, false, 0.82f, 0.88f, 0.060f));
        buttons.add(new Button("USE", KeyEvent.KEYCODE_E, false, 0.70f, 0.83f, 0.050f));
        buttons.add(new Button("MENU", KeyEvent.KEYCODE_ESCAPE, false, 0.94f, 0.16f, 0.050f));
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        minDim = Math.min(w, h);

        stickBaseX = w * 0.17f;
        stickBaseY = h * 0.74f;
        stickRadius = minDim * 0.14f;

        stickOriginX = stickBaseX;
        stickOriginY = stickBaseY;
        knobX = stickBaseX;
        knobY = stickBaseY;

        textPaint.setTextSize(Math.max(11.0f * density, minDim * 0.028f));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        boolean nowUi = NativeBridge.isUiMode();
        if (nowUi != wasUiMode) {
            wasUiMode = nowUi;
            applyUiMode(nowUi);
        }
        uiMode = nowUi;

        if (!uiMode) {
            drawStick(canvas);
            drawButtons(canvas);
        }

        postInvalidateOnAnimation();
    }

    private void drawStick(Canvas canvas) {
        canvas.drawCircle(stickBaseX, stickBaseY, stickRadius, fillPaint);
        canvas.drawCircle(stickBaseX, stickBaseY, stickRadius, strokePaint);

        if (stickPointer != STICK_NONE) {
            canvas.drawLine(stickBaseX, stickBaseY, knobX, knobY, strokePaint);
        }
        canvas.drawCircle(knobX, knobY, stickRadius * 0.42f, fillPaint);
        canvas.drawCircle(knobX, knobY, stickRadius * 0.42f, strokePaint);
    }

    private void drawButtons(Canvas canvas) {
        for (Button button : buttons) {
            float cx = button.nx * getWidth();
            float cy = button.ny * getHeight();
            float radius = buttonRadius(button);

            fillPaint.setColor(activeButtons.containsValue(button) ? 0x66FF6A00 : 0x33FFFFFF);
            canvas.drawCircle(cx, cy, radius, fillPaint);
            canvas.drawCircle(cx, cy, radius, strokePaint);
            canvas.drawText(button.label, cx, cy + textPaint.getTextSize() * 0.35f, textPaint);
        }
        fillPaint.setColor(0x33FFFFFF);
    }

    private float buttonRadius(Button button) {
        return Math.max(button.nr * minDim, 24.0f * density);
    }

    private Button hitButton(float x, float y) {
        for (Button button : buttons) {
            float cx = button.nx * getWidth();
            float cy = button.ny * getHeight();
            float r = buttonRadius(button);
            float dx = x - cx;
            float dy = y - cy;
            if (dx * dx + dy * dy <= r * r) {
                return button;
            }
        }
        return null;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        final int action = event.getActionMasked();

        switch (action) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: {
                int index = event.getActionIndex();
                handleDown(event.getPointerId(index), event.getX(index), event.getY(index));
                break;
            }
            case MotionEvent.ACTION_MOVE: {
                for (int i = 0; i < event.getPointerCount(); i++) {
                    handleMove(event.getPointerId(i), event.getX(i), event.getY(i));
                }
                break;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP: {
                int index = event.getActionIndex();
                handleUp(event.getPointerId(index), event.getX(index), event.getY(index));
                break;
            }
            case MotionEvent.ACTION_CANCEL: {
                resetInput();
                break;
            }
            default:
                break;
        }

        invalidate();
        return true;
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }

    private void handleDown(int pointerId, float x, float y) {
        if (uiMode) {
            if (uiPointer == STICK_NONE) {
                uiPointer = pointerId;
                uiLastX = x;
                uiLastY = y;
                SDLActivity.onNativeMouse(1, MotionEvent.ACTION_DOWN, x, y, false);
            }
            return;
        }

        Button button = hitButton(x, y);
        if (button != null) {
            activeButtons.put(pointerId, button);
            sendButton(button, true);
            return;
        }

        if (stickPointer == STICK_NONE && x <= getWidth() * STICK_ZONE_END) {
            stickPointer = pointerId;
            stickOriginX = x;
            stickOriginY = y;
            updateStick(x, y);
            return;
        }

        if (lookPointer == STICK_NONE && x >= getWidth() * LOOK_ZONE_START) {
            lookPointer = pointerId;
            lookLastX = x;
            lookLastY = y;
            lookAccumX = 0.0f;
            lookAccumY = 0.0f;
        }
    }

    private void handleMove(int pointerId, float x, float y) {
        if (uiMode) {
            if (pointerId == uiPointer) {
                uiLastX = x;
                uiLastY = y;
                SDLActivity.onNativeMouse(0, MotionEvent.ACTION_MOVE, x, y, false);
            }
            return;
        }

        if (pointerId == stickPointer) {
            updateStick(x, y);
            return;
        }

        if (pointerId == lookPointer) {
            float dx = x - lookLastX;
            float dy = y - lookLastY;
            lookLastX = x;
            lookLastY = y;

            lookAccumX += dx;
            lookAccumY += dy;

            int ix = (int) lookAccumX;
            int iy = (int) lookAccumY;
            if (ix != 0 || iy != 0) {
                lookAccumX -= ix;
                lookAccumY -= iy;
                SDLActivity.onNativeMouse(0, MotionEvent.ACTION_MOVE, ix, iy, true);
            }
        }
    }

    private void handleUp(int pointerId, float x, float y) {
        if (uiMode) {
            if (pointerId == uiPointer) {
                uiLastX = x;
                uiLastY = y;
                SDLActivity.onNativeMouse(0, MotionEvent.ACTION_UP, x, y, false);
                uiPointer = STICK_NONE;
            }
            return;
        }

        Button button = activeButtons.remove(pointerId);
        if (button != null) {
            sendButton(button, false);
            return;
        }

        if (pointerId == stickPointer) {
            stickPointer = STICK_NONE;
            knobX = stickBaseX;
            knobY = stickBaseY;
            clearMoveKeys();
            return;
        }

        if (pointerId == lookPointer) {
            lookPointer = STICK_NONE;
            lookAccumX = 0.0f;
            lookAccumY = 0.0f;
        }
    }

    private void updateStick(float x, float y) {
        float dx = x - stickOriginX;
        float dy = y - stickOriginY;
        float len = (float) Math.hypot(dx, dy);

        if (len > stickRadius) {
            dx = dx / len * stickRadius;
            dy = dy / len * stickRadius;
        }

        knobX = stickOriginX + dx;
        knobY = stickOriginY + dy;

        float nx = dx / stickRadius;
        float ny = dy / stickRadius;

        setMoveKey(MOVE_KEYS[0], ny < -STICK_DEADZONE); // W
        setMoveKey(MOVE_KEYS[1], nx < -STICK_DEADZONE); // A
        setMoveKey(MOVE_KEYS[2], ny > STICK_DEADZONE);  // S
        setMoveKey(MOVE_KEYS[3], nx > STICK_DEADZONE);  // D
    }

    private void setMoveKey(int index, boolean pressed) {
        if (moveKeyState[index] == pressed) {
            return;
        }
        moveKeyState[index] = pressed;
        if (pressed) {
            SDLActivity.onNativeKeyDown(MOVE_KEYCODES[index]);
        } else {
            SDLActivity.onNativeKeyUp(MOVE_KEYCODES[index]);
        }
    }

    private void clearMoveKeys() {
        for (int i = 0; i < moveKeyState.length; i++) {
            setMoveKey(i, false);
        }
    }

    private void sendButton(Button button, boolean pressed) {
        if (button.mouse) {
            if (pressed) {
                SDLActivity.onNativeMouse(1, MotionEvent.ACTION_DOWN, 0.0f, 0.0f, true);
            } else {
                SDLActivity.onNativeMouse(0, MotionEvent.ACTION_UP, 0.0f, 0.0f, true);
            }
        } else {
            if (pressed) {
                SDLActivity.onNativeKeyDown(button.keyCode);
            } else {
                SDLActivity.onNativeKeyUp(button.keyCode);
            }
        }
    }

    private void applyUiMode(boolean enabled) {
        uiMode = enabled;

        if (enabled) {
            clearMoveKeys();
            for (Button button : activeButtons.values()) {
                sendButton(button, false);
            }
            activeButtons.clear();
            stickPointer = STICK_NONE;
            lookPointer = STICK_NONE;
            knobX = stickBaseX;
            knobY = stickBaseY;

            if (uiPointer != STICK_NONE) {
                SDLActivity.onNativeMouse(0, MotionEvent.ACTION_UP, uiLastX, uiLastY, false);
                uiPointer = STICK_NONE;
            }
        } else {
            if (uiPointer != STICK_NONE) {
                SDLActivity.onNativeMouse(0, MotionEvent.ACTION_UP, uiLastX, uiLastY, false);
                uiPointer = STICK_NONE;
            }
        }

        invalidate();
    }

    private void resetInput() {
        clearMoveKeys();
        for (Button button : activeButtons.values()) {
            sendButton(button, false);
        }
        activeButtons.clear();

        if (uiPointer != STICK_NONE) {
            SDLActivity.onNativeMouse(0, MotionEvent.ACTION_UP, uiLastX, uiLastY, false);
        }

        uiPointer = STICK_NONE;
        stickPointer = STICK_NONE;
        lookPointer = STICK_NONE;
        knobX = stickBaseX;
        knobY = stickBaseY;
        lookAccumX = 0.0f;
        lookAccumY = 0.0f;
    }
}
