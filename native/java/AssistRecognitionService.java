package com.samarid.shotmark;

import android.content.Intent;
import android.speech.RecognitionService;

// Required by Android so the app can be listed as a digital assistant. Does nothing.
public class AssistRecognitionService extends RecognitionService {
    @Override protected void onStartListening(Intent intent, Callback callback) { }
    @Override protected void onCancel(Callback callback) { }
    @Override protected void onStopListening(Callback callback) { }
}
