package com.samarid.shotmark;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.service.voice.VoiceInteractionSession;

import java.io.File;
import java.io.FileOutputStream;

public class AssistSession extends VoiceInteractionSession {

    public AssistSession(Context context) {
        super(context);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        setUiEnabled(false); // no assistant overlay, we open our own editor
    }

    @Override
    public void onHandleScreenshot(Bitmap screenshot) {
        if (screenshot == null) {
            finish();
            return;
        }
        try {
            File f = new File(getContext().getCacheDir(), "pending.png");
            FileOutputStream out = new FileOutputStream(f);
            screenshot.compress(Bitmap.CompressFormat.PNG, 100, out);
            out.close();

            Intent i = new Intent(getContext(), MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            i.putExtra("shot", f.getAbsolutePath());
            startAssistantActivity(i);
        } catch (Exception ignored) {
        }
        finish();
    }
}
