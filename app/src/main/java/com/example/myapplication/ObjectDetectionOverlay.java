package com.example.myapplication;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

public class ObjectDetectionOverlay extends View {

    private List<DetectedObjectInfo> detectedObjects = new ArrayList<>();
    private Paint boxPaint, textPaint, backgroundPaint;
    private OnObjectClickListener listener;

    public interface OnObjectClickListener {
        void onObjectClicked(String objectLabel);
    }

    public ObjectDetectionOverlay(Context context) {
        super(context);
        init();
    }

    public ObjectDetectionOverlay(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        boxPaint = new Paint();
        boxPaint.setColor(Color.GREEN);
        boxPaint.setStyle(Paint.Style.STROKE);
        boxPaint.setStrokeWidth(5f);

        textPaint = new Paint();
        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(40f);

        backgroundPaint = new Paint();
        backgroundPaint.setColor(Color.GREEN);
    }

    public void setOnObjectClickListener(OnObjectClickListener listener) {
        this.listener = listener;
    }

    public void updateDetections(List<DetectedObjectInfo> objects) {
        this.detectedObjects = objects;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        for (DetectedObjectInfo obj : detectedObjects) {
            canvas.drawRect(obj.boundingBox, boxPaint);
            String label = obj.label + " " + (int)(obj.confidence*100) + "%";
            float w = textPaint.measureText(label), h = textPaint.getTextSize();
            canvas.drawRect(
                    obj.boundingBox.left, obj.boundingBox.top - h - 10,
                    obj.boundingBox.left + w + 10, obj.boundingBox.top,
                    backgroundPaint
            );
            canvas.drawText(label, obj.boundingBox.left+5, obj.boundingBox.top-5, textPaint);
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction()==MotionEvent.ACTION_DOWN) {
            for (DetectedObjectInfo obj:detectedObjects) {
                if (obj.boundingBox.contains(event.getX(),event.getY())) {
                    if (listener!=null) listener.onObjectClicked(obj.label);
                    return true;
                }
            }
        }
        return super.onTouchEvent(event);
    }

    public static class DetectedObjectInfo {
        public RectF boundingBox;
        public String label;
        public float confidence;
        public DetectedObjectInfo(RectF box, String label, float conf){
            this.boundingBox=box; this.label=label; this.confidence=conf;
        }
    }
}